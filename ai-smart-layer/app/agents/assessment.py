"""智能评估 Agent — 评估报告 / IEP / 诊断 / 阶段评估 草案生成。

Java 评估服务(SmartLayerAiGateway)在出网前已完成脱敏:payload.prompt 为含
[儿童N]/[学校N] 占位符的全文。Python 层只见脱敏文本,不还原、不落业务库。
还原在 Java 侧 SmartLayerAiGateway 内完成。
"""
from app.adapters.llm import get_llm_for
from app.routing.model_router import get_router
from app.routing.model_registry_client import invoke_and_report

# task → 草案体裁(prompt 主体已由 Java 侧拼好,这里仅按 task 补体裁定位语)
_TASK_INTRO = {
    "report": "你是特殊教育评估专家。基于以下评估信息,生成一份结构化评估报告草案,供教师编辑定稿。",
    "iep": "你是特殊教育 IEP 专家。基于以下信息,生成一份个别化教育计划(IEP)草案,供教师编辑定稿。",
    "family_iep": "你是特殊教育家庭支持专家。基于以下信息,生成一份家庭 IEP 草案,供家长编辑定稿。",
    "diagnosis": "你是特殊教育诊断专家。基于以下信息,生成一份诊断分析草案,供教师确认。",
    "stage_eval": "你是特殊教育训练评估专家。基于以下信息,生成一份阶段评估草案,供教师确认。",
}


async def invoke_assessment(payload: dict) -> dict:
    task = payload.get("task", "report")
    prompt_body = payload.get("prompt", "")
    intro = _TASK_INTRO.get(task, _TASK_INTRO["report"])
    # Java 侧已拼好含数据的 prompt_body(脱敏文本);此处仅前置体裁定位语
    prompt = f"{intro}\n{prompt_body}"

    # 路由:按 task 选模型(report/iep 等→TEXT/POWERFUL),选不到回退 mock
    picked = await get_router().route(task_type=task, modality="TEXT")
    llm = get_llm_for(picked)
    content = await invoke_and_report(llm, prompt, picked)
    return {"content": content, "task": task, "model": (picked or {}).get("name", "mock")}
