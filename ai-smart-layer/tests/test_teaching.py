import pytest
from httpx import AsyncClient, ASGITransport
from app.main import app
from app.agents.teaching import invoke_teaching


@pytest.mark.asyncio
async def test_invoke_lesson_plan():
    out = await invoke_teaching({
        "task": "lesson_plan", "iepContent": "长期目标:共同注意",
        "disorderType": "ASD", "scene": "SCHOOL", "mode": "ONE_ON_ONE",
    })
    assert "content" in out and isinstance(out["content"], str) and out["content"]
    assert out.get("model") == "mock"   # 无注册表→回退mock


@pytest.mark.asyncio
async def test_invoke_optimize_lesson():
    # 功能2:教师初稿优化(初稿经 iepContent 字段承载)
    out = await invoke_teaching({
        "task": "optimize_lesson", "iepContent": "我的教案初稿:先点名再做手指操",
        "disorderType": "ASD", "scene": "SCHOOL", "mode": "ONE_ON_ONE",
    })
    assert "content" in out and isinstance(out["content"], str) and out["content"]
    assert out.get("model") == "mock"


@pytest.mark.asyncio
async def test_invoke_courseware():
    out = await invoke_teaching({
        "task": "courseware", "lessonPlanContent": "教案正文",
        "disorderType": "ASD", "scene": "HOME", "mode": "GROUP",
    })
    assert "content" in out and isinstance(out["content"], str) and out["content"]


@pytest.mark.asyncio
async def test_teaching_invoke_endpoint():
    transport = ASGITransport(app=app)
    async with AsyncClient(transport=transport, base_url="http://test") as client:
        resp = await client.post("/v1/agents/teaching/invoke",
                                 json={"task": "lesson_plan", "iepContent": "[儿童1] 的目标",
                                       "disorderType": "ASD", "scene": "SCHOOL", "mode": "ONE_ON_ONE"})
    assert resp.status_code == 200
    assert "content" in resp.json()


@pytest.mark.asyncio
async def test_python_no_restore():
    # Python 不还原占位符
    out = await invoke_teaching({
        "task": "lesson_plan", "iepContent": "[儿童1] 的目标",
        "disorderType": "ASD", "scene": "SCHOOL", "mode": "ONE_ON_ONE",
    })
    assert isinstance(out["content"], str)  # 结构合规;无 restore 逻辑


@pytest.mark.asyncio
async def test_invoke_training_plan_new_options():
    # 训练方案(微技能密集干预):新表单 options + requirement,走新分支 task=plan
    out = await invoke_teaching({
        "task": "plan",
        "requirement": "训练主题:主动用手指指认目标物",
        "options": {
            "disorderTypes": ["孤独症"], "disorderLevels": ["需支持(一级)"],
            "stage": "学前", "trainingScene": "个训室(一对一)",
            "trainingCycle": "月份", "trainingCount": 20,
            "dimensions": ["社会交往", "语言与沟通"]
        }
    })
    assert "content" in out and isinstance(out["content"], str) and out["content"]
    assert out.get("model") == "mock"


@pytest.mark.asyncio
async def test_training_plan_optimize_mode():
    # 训练方案初稿优化(mode=optimize)
    out = await invoke_teaching({
        "task": "plan", "mode": "optimize",
        "requirement": "初稿:每次训练做10个回合", "advice": "提高试次密度,加数据记录表",
        "options": {"disorderTypes": ["孤独症"]}
    })
    assert out["content"] and out.get("model") == "mock"


@pytest.mark.asyncio
async def test_plan_education_vs_training_split():
    # 学期→IEP教育计划(宏观);月份→IEP训练计划(专项)
    edu = await invoke_teaching({"task": "plan", "requirement": "综合发展",
        "options": {"trainingCycle": "学期", "disorderTypes": ["孤独症"]}})
    tr = await invoke_teaching({"task": "plan", "requirement": "构音训练",
        "options": {"trainingCycle": "月份", "disorderTypes": ["孤独症"]}})
    assert edu["content"] and tr["content"]
    assert edu.get("model") == "mock" and tr.get("model") == "mock"


@pytest.mark.asyncio
async def test_invoke_vr_prescription():
    # VR 交互训练处方生成(task=vr_prescription)
    out = await invoke_teaching({
        "task": "vr_prescription",
        "requirement": "障碍类型:ASD;训练目标:社交沟通;场景:greeting;画像:",
    })
    assert "content" in out and isinstance(out["content"], str) and out["content"]
    assert out.get("model") == "mock"
