"""ModelRouter — 「意图识别 → 任务分级 → 选模型」自动路由。

规则优先:task_type/modality 多为结构化已知,零成本路由;仅意图不明(qa 自由提问)
才需上层 LLM 兜底分类(此处不实现兜底,由 qa Agent 决定是否预分类)。

选不到 enabled 模型(空表/全 disabled/拉取失败)→ 返回 None,调用方回退现有 mock 适配器
(默认不外联,现状不变)。密钥不在此解析(注册表只给 api_key_ref 别名);真实出网由
适配器按 provider 处理,密钥经环境注入。
"""
from app.routing.model_registry_client import get_registry_cache

# 任务类型 → 默认模态(结构化已知,规则路由的核心)
TASK_MODALITY = {
    "report": "TEXT", "iep": "TEXT", "family_iep": "TEXT",
    "diagnosis": "TEXT", "stage_eval": "TEXT",
    "qa": "TEXT", "teaching": "TEXT", "research": "TEXT",
    "IMAGE": "IMAGE", "PICTUREBOOK": "IMAGE",
    "VIDEO": "VIDEO", "AUDIO": "AUDIO",
}

# 任务类型 → 默认档位(长文推理用 POWERFUL,简单交互 FAST,生成类 STANDARD)
TASK_TIER = {
    "report": "POWERFUL", "iep": "POWERFUL", "family_iep": "POWERFUL",
    "diagnosis": "POWERFUL", "research": "POWERFUL",
    "qa": "FAST",
    "teaching": "STANDARD", "stage_eval": "STANDARD",
    "IMAGE": "STANDARD", "PICTUREBOOK": "STANDARD", "VIDEO": "STANDARD", "AUDIO": "STANDARD",
}

_TIER_ORDER = {"FAST": 0, "STANDARD": 1, "POWERFUL": 2}


def _pick(candidates: list[dict], cost_policy: str | None) -> dict:
    """按策略排序选第一个。cheap→cost升序;fast→latency升序;默认→priority升序。"""
    if cost_policy == "cheap":
        keyf = lambda m: (m.get("costPer1k") if m.get("costPer1k") is not None else 1e9, m.get("priority", 100))
    elif cost_policy == "fast":
        keyf = lambda m: (m.get("avgLatencyMs") if m.get("avgLatencyMs") is not None else 1e9, m.get("priority", 100))
    else:
        keyf = lambda m: (m.get("priority", 100), m.get("costPer1k") or 1e9)
    return sorted(candidates, key=keyf)[0]


class ModelRouter:
    def __init__(self, cache=None):
        self._cache = cache or get_registry_cache()

    async def route(self, task_type: str, modality: str | None = None,
                    tier_hint: str | None = None, cost_policy: str | None = None) -> dict | None:
        """返回选中的模型 dict(注册表条目),或 None(回退 mock)。"""
        modality = modality or TASK_MODALITY.get(task_type, "TEXT")
        tier = tier_hint or TASK_TIER.get(task_type, "STANDARD")

        models = await self._cache.get_models()
        if not models:
            return None   # 空表/拉取失败 → 回退 mock

        same_modality = [m for m in models if m.get("modality") == modality]
        if not same_modality:
            return None

        # 优先精确档位;无则取该模态任意 enabled(降级,不空手)
        exact = [m for m in same_modality if m.get("tier") == tier]
        candidates = exact or same_modality
        return _pick(candidates, cost_policy)


_router = ModelRouter()


def get_router() -> ModelRouter:
    return _router
