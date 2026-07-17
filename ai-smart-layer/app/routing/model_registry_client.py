"""模型注册表客户端 — 从 Java 评估服务拉取 enabled 模型清单并本地缓存(TTL)。

红线:Python 不直连业务库,经 Java /internal/models REST 取数(同 RAG 经 Java 取数)。
注册表为空 / 拉取失败 → 返回空清单,路由层据此回退 mock(默认不外联,现状不变)。
"""
import time
import httpx
from app.config import settings


class ModelRegistryCache:
    def __init__(self, ttl_seconds: int = 60):
        self._ttl = ttl_seconds
        self._models: list[dict] = []
        self._fetched_at: float = 0.0

    def _expired(self) -> bool:
        return (time.time() - self._fetched_at) > self._ttl

    async def _fetch(self) -> list[dict]:
        """GET {assessment_service_url}/internal/models → data:[{...}]。失败返回空。"""
        url = settings.assessment_service_url.rstrip("/") + "/internal/models"
        try:
            async with httpx.AsyncClient(http1=True, http2=False, timeout=5) as client:
                resp = await client.get(url)
                if resp.status_code // 100 != 2:
                    return []
                body = resp.json()
                data = body.get("data") if isinstance(body, dict) else None
                return data or []
        except Exception:
            return []   # 拉取失败 → 空清单 → 路由回退 mock(不阻断)

    async def get_models(self, force: bool = False) -> list[dict]:
        if force or self._expired() or not self._models:
            fetched = await self._fetch()
            # 拉取成功(含空表)才刷新时间戳;异常返回空时也刷,避免每请求重试打爆
            self._models = fetched
            self._fetched_at = time.time()
        return self._models

    def invalidate(self):
        """阶段三:收到 model.registry.changed 事件时主动失效缓存。"""
        self._fetched_at = 0.0


_cache = ModelRegistryCache(ttl_seconds=settings.model_registry_ttl)


def get_registry_cache() -> ModelRegistryCache:
    return _cache


async def report_usage(model_id, success: bool, latency_ms: int):
    """向 Java 上报一次调用统计(fire-and-forget,失败静默,不阻断业务)。mock(无 id)跳过。"""
    if not model_id:
        return
    url = settings.assessment_service_url.rstrip("/") + f"/internal/models/{model_id}/usage"
    try:
        async with httpx.AsyncClient(http1=True, http2=False, timeout=3) as client:
            await client.post(url, json={"success": success, "latencyMs": int(max(0, latency_ms))})
    except Exception:
        pass   # 统计上报失败不影响主流程


async def invoke_and_report(llm, prompt: str, model_entry):
    """调 llm.generate 并按耗时/成败上报统计。返回生成文本(异常上抛前也记一次失败)。"""
    import time
    mid = (model_entry or {}).get("id")
    t0 = time.time()
    try:
        out = await llm.generate(prompt)
        await report_usage(mid, True, (time.time() - t0) * 1000)
        return out
    except Exception:
        await report_usage(mid, False, (time.time() - t0) * 1000)
        raise
