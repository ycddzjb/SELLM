import pytest
from app.routing.model_router import ModelRouter


class FakeCache:
    def __init__(self, models):
        self._models = models
    async def get_models(self, force=False):
        return self._models


TEXT_POWERFUL = {"name": "qwen-max", "modality": "TEXT", "tier": "POWERFUL", "priority": 10, "costPer1k": 0.02, "avgLatencyMs": 3000}
TEXT_FAST = {"name": "qwen-turbo", "modality": "TEXT", "tier": "FAST", "priority": 10, "costPer1k": 0.003, "avgLatencyMs": 1200}
TEXT_POWERFUL_CHEAP = {"name": "cheap-max", "modality": "TEXT", "tier": "POWERFUL", "priority": 20, "costPer1k": 0.01, "avgLatencyMs": 5000}
IMAGE_STD = {"name": "wanx", "modality": "IMAGE", "tier": "STANDARD", "priority": 10}


@pytest.mark.asyncio
async def test_空表回退None():
    r = ModelRouter(cache=FakeCache([]))
    assert await r.route(task_type="report") is None


@pytest.mark.asyncio
async def test_按task默认模态档位命中():
    r = ModelRouter(cache=FakeCache([TEXT_POWERFUL, TEXT_FAST]))
    # report 默认 TEXT/POWERFUL
    picked = await r.route(task_type="report")
    assert picked["name"] == "qwen-max"
    # qa 默认 TEXT/FAST
    picked = await r.route(task_type="qa")
    assert picked["name"] == "qwen-turbo"


@pytest.mark.asyncio
async def test_priority优先():
    r = ModelRouter(cache=FakeCache([TEXT_POWERFUL, TEXT_POWERFUL_CHEAP]))
    picked = await r.route(task_type="report")
    assert picked["name"] == "qwen-max"   # priority 10 < 20


@pytest.mark.asyncio
async def test_cost_policy_cheap按成本():
    r = ModelRouter(cache=FakeCache([TEXT_POWERFUL, TEXT_POWERFUL_CHEAP]))
    picked = await r.route(task_type="report", cost_policy="cheap")
    assert picked["name"] == "cheap-max"   # cost 0.01 < 0.02


@pytest.mark.asyncio
async def test_无精确档位降级同模态():
    r = ModelRouter(cache=FakeCache([TEXT_FAST]))
    # report 想要 POWERFUL,但只有 FAST → 降级取同模态
    picked = await r.route(task_type="report")
    assert picked["name"] == "qwen-turbo"


@pytest.mark.asyncio
async def test_模态不匹配返回None():
    r = ModelRouter(cache=FakeCache([IMAGE_STD]))
    assert await r.route(task_type="report", modality="TEXT") is None


@pytest.mark.asyncio
async def test_显式tier_hint覆盖默认():
    r = ModelRouter(cache=FakeCache([TEXT_POWERFUL, TEXT_FAST]))
    picked = await r.route(task_type="report", tier_hint="FAST")
    assert picked["name"] == "qwen-turbo"
