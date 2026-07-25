"""SELLM AI 智能层 — FastAPI 入口"""
from fastapi import FastAPI
from app.config import settings
from app.agents.qa import invoke_qa
from app.agents.teaching import invoke_teaching
from app.agents.research import invoke_research
from app.agents.aids import invoke_aids
from app.agents.assessment import invoke_assessment

app = FastAPI(title="SELLM AI Smart Layer", version="0.1.0")


@app.on_event("startup")
async def _start_registry_subscriber():
    # 订阅模型注册表变更(RabbitMQ),收到即失效缓存;不可用则退化 TTL,不阻断启动
    from app.routing.registry_subscriber import start_subscriber
    start_subscriber()


@app.get("/health")
async def health():
    return {"service": "ai-smart-layer", "status": "UP", "ai_provider": settings.ai_provider}


@app.post("/v1/rag/index")
async def rag_index(payload: dict):
    """灌库:docs=[{docId,category,content,source}] → embed → upsert Milvus。"""
    from app.rag.embedder import get_embedder
    from app.rag.retriever import get_retriever, MilvusRetriever
    docs = payload.get("docs") or []
    retr = get_retriever()
    if not isinstance(retr, MilvusRetriever):
        return {"indexed": 0, "milvus": False}   # 无 Milvus,跳过
    emb = get_embedder()
    vectors = [emb.embed(d.get("content", "")) for d in docs]
    n = retr.index(docs, vectors)
    return {"indexed": n, "milvus": True}


@app.post("/v1/rag/retrieve")
async def rag_retrieve(payload: dict):
    """向量检索:{query, category?, topK} → embed → Milvus search → {docs:[...]}。"""
    from app.rag.embedder import get_embedder
    from app.rag.retriever import get_retriever
    query = payload.get("query", "")
    category = payload.get("category") or None
    top_k = int(payload.get("topK", 3))
    try:
        vec = get_embedder().embed(query)
        docs = get_retriever().retrieve(vec, category=category, top_k=top_k)
        return {"docs": docs}
    except Exception:
        return {"docs": []}   # 失败返空,Java 侧据空降级关键词


@app.post("/v1/agents/qa/invoke")
async def qa_invoke(payload: dict):
    """通用问答 Agent RAG 问答(接收脱敏后问题)。"""
    return await invoke_qa(payload)


@app.post("/v1/agents/teaching/invoke")
async def teaching_invoke(payload: dict):
    """教学训练 Agent 教案/课件生成(接收脱敏后文本)。"""
    import traceback
    try:
        print(f"[DEBUG] teaching_invoke received: {payload}")
        result = await invoke_teaching(payload)
        print(f"[DEBUG] teaching_invoke completed, keys: {list(result.keys()) if isinstance(result, dict) else type(result)}")
        return result
    except Exception as e:
        print(f"[ERROR] teaching_invoke failed: {e}")
        traceback.print_exc()
        raise


@app.post("/v1/agents/research/invoke")
async def research_invoke(payload: dict):
    """科研助手 Agent 课题申报书生成(接收脱敏后 topic)。"""
    return await invoke_research(payload)


@app.post("/v1/agents/aids/invoke")
async def aids_invoke(payload: dict):
    """智能教具 Agent 文生素材描述生成(接收脱敏后 type + prompt)。"""
    return await invoke_aids(payload)


@app.post("/v1/agents/assessment/invoke")
async def assessment_invoke(payload: dict):
    """智能评估 Agent 报告/IEP/诊断/阶段评估草案生成(接收脱敏后 task + prompt,不还原)。"""
    return await invoke_assessment(payload)


@app.post("/v1/agents/{agent_name}/invoke")
async def invoke_agent(agent_name: str, payload: dict):
    """
    统一 Agent 调用入口(P0 空壳返回 mock)。
    Java 业务服务经此 endpoint 触发 LLM 编排。
    """
    return {
        "agent": agent_name,
        "status": "mock",
        "result": f"[MOCK] {agent_name} agent invoked with keys: {list(payload.keys())}",
    }
