import pytest
from httpx import AsyncClient, ASGITransport
from app.main import app
from app.agents.assessment import invoke_assessment


@pytest.mark.asyncio
async def test_invoke_assessment_report():
    out = await invoke_assessment({
        "task": "report",
        "prompt": "量表: ABC; 总分: 30; [儿童1]在[学校1]的表现",
    })
    assert "content" in out and isinstance(out["content"], str) and out["content"]
    assert out.get("task") == "report"
    # 无注册表(测试环境)→ 路由回退 mock,model 标记为 mock
    assert out.get("model") == "mock"


@pytest.mark.asyncio
async def test_invoke_assessment_iep_task_kept():
    out = await invoke_assessment({"task": "iep", "prompt": "[儿童1] 的教育目标"})
    assert out.get("task") == "iep"


@pytest.mark.asyncio
async def test_assessment_invoke_endpoint():
    transport = ASGITransport(app=app)
    async with AsyncClient(transport=transport, base_url="http://test") as client:
        resp = await client.post(
            "/v1/agents/assessment/invoke",
            json={"task": "report", "prompt": "[儿童1]在[学校1]的评估信息"},
        )
    assert resp.status_code == 200
    assert "content" in resp.json()


@pytest.mark.asyncio
async def test_python_sees_placeholders_no_restore():
    # Python 层只见占位符,不还原(还原在 Java 侧)
    out = await invoke_assessment({"task": "report", "prompt": "[儿童1] 在 [学校1]"})
    assert isinstance(out["content"], str)


@pytest.mark.asyncio
async def test_unknown_task_falls_back_to_report():
    out = await invoke_assessment({"task": "weird", "prompt": "x"})
    assert out.get("task") == "weird"  # 回传原 task,体裁回落 report
    assert out["content"]
