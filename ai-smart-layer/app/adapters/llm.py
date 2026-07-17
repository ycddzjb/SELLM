"""LLM 适配器 — 可切换(mock/openai),默认 mock 不外联。"""
from app.config import settings


class MockLLM:
    async def generate(self, prompt: str) -> str:
        return f"[MOCK LLM] received prompt of {len(prompt)} chars"


class OpenAILLM:
    """OpenAI 兼容文本 LLM(provider=openai 且配 key 时启用)。强制 HTTP/1.1;
    发请求抽为 _send() 便于测试子类注入假响应、不真连网。
    ⚠️ 出网会把(已脱敏的)prompt 发往第三方 —— 合规由配置方承担。"""

    async def _send(self, payload: dict) -> dict:
        import httpx
        url = settings.ai_base_url.rstrip("/") + "/v1/chat/completions"
        headers = {
            "Content-Type": "application/json",
            "Authorization": f"Bearer {settings.ai_api_key}",
        }
        body = {"model": settings.ai_model, **payload}
        async with httpx.AsyncClient(http1=True, http2=False,
                                     timeout=settings.ai_timeout) as client:
            resp = await client.post(url, json=body, headers=headers)
            if resp.status_code // 100 != 2:
                raise RuntimeError(f"LLM 返回非 2xx: {resp.status_code}")
            return resp.json()

    async def generate(self, prompt: str) -> str:
        resp = await self._send({"messages": [{"role": "user", "content": prompt}]})
        return resp.get("choices", [{}])[0].get("message", {}).get("content", "")


def get_llm():
    if settings.ai_provider == "openai" and settings.ai_api_key:
        return OpenAILLM()
    return MockLLM()


class RegistryLLM(OpenAILLM):
    """由模型注册表条目驱动的 LLM:base_url/model_id 来自注册表,key 经别名从 env 取。
    与 OpenAILLM 同走 OpenAI 兼容协议 + HTTP/1.1;仅来源不同(动态 vs 全局配置)。"""

    def __init__(self, base_url: str, model_id: str, api_key: str, timeout: int = None):
        self._base_url = base_url
        self._model_id = model_id
        self._api_key = api_key
        self._timeout = timeout or settings.ai_timeout

    async def _send(self, payload: dict) -> dict:
        import httpx
        url = self._base_url.rstrip("/") + "/v1/chat/completions"
        headers = {"Content-Type": "application/json", "Authorization": f"Bearer {self._api_key}"}
        body = {"model": self._model_id, **payload}
        async with httpx.AsyncClient(http1=True, http2=False, timeout=self._timeout) as client:
            resp = await client.post(url, json=body, headers=headers)
            if resp.status_code // 100 != 2:
                raise RuntimeError(f"LLM 返回非 2xx: {resp.status_code}")
            return resp.json()


def _resolve_key(api_key_ref):
    """注册表别名 → env SELLM_MODELKEY_<REF> 真实 key(与 Java ModelKeyResolver 对齐)。"""
    if not api_key_ref:
        return None
    import os
    val = os.environ.get("SELLM_MODELKEY_" + api_key_ref.strip().upper())
    return val or None


def get_llm_for(model_entry):
    """据路由选中的注册表条目建 LLM;条目缺失/无可用 key/非兼容协议 → 回退 get_llm()(默认 mock)。"""
    if not model_entry:
        return get_llm()
    if model_entry.get("provider") != "openai-compatible":
        return get_llm()   # 非兼容协议(如 wanx)不在文本 LLM 路径,回退
    key = _resolve_key(model_entry.get("apiKeyRef"))
    base_url = model_entry.get("baseUrl")
    model_id = model_entry.get("modelId")
    if not (key and base_url and model_id):
        return get_llm()   # 缺 key/地址 → 回退 mock,不外联不报错
    return RegistryLLM(base_url, model_id, key)
