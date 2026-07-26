"""智能教具 Agent — 文生素材描述 + 媒体生成(mock LLM/媒体,不挂 RAG)。

Python 只见脱敏文本,不还原。文本描述走 LLM;媒体(图/音)走可切换 MediaGenerator(默认 mock 占位)。
返回 content(文本)+ 可选 media_b64/mime_type/ext(Java 解码落 ObjectStorage)。
"""
from app.adapters.llm import get_llm_for
from app.adapters.media import get_media_generator_for
from app.routing.model_router import get_router
from app.routing.model_registry_client import invoke_and_report

# 资产类型 → 媒体模态(注册表路由用):绘本按图像生成
_ASSET_MODALITY = {"IMAGE": "IMAGE", "PICTUREBOOK": "IMAGE", "VIDEO": "VIDEO", "AUDIO": "AUDIO"}


async def invoke_aids(payload: dict) -> dict:
    asset_type = payload.get("type", "IMAGE")
    prompt = payload.get("prompt", "")
    descriptor = {
        "IMAGE": "教学插图",
        "PICTUREBOOK": "社交故事绘本",
        "VIDEO": "教学短视频脚本",
        "AUDIO": "听觉训练音频脚本",
    }.get(asset_type, "教学素材")
    llm_prompt = (
        f"你是特殊教育数字化教具设计助手。基于以下需求,生成一份 {descriptor} 的内容描述"
        f"(含主题、画面/情节要点、适配建议)。\n需求:{prompt}\n素材描述:"
    )
    # 文本描述:路由到 TEXT/STANDARD 模型(选不到回退 mock)
    picked = await get_router().route(task_type="teaching", modality="TEXT")
    llm = get_llm_for(picked)
    content = await invoke_and_report(llm, llm_prompt, picked)
    result = {"content": content, "model": (picked or {}).get("name", "mock")}

    # 媒体生成:按资产类型路由到 IMAGE/VIDEO/AUDIO 模态模型(选不到/缺key→回退 mock 占位)
    media_modality = _ASSET_MODALITY.get(asset_type, "IMAGE")
    media_pick = await get_router().route(task_type=asset_type, modality=media_modality)
    media = await get_media_generator_for(media_pick, asset_type).generate(asset_type, prompt)
    if media:
        result.update(media)  # media_b64 / mime_type / ext
        result["media_model"] = (media_pick or {}).get("name", "mock")
    return result
