"""RAG 问答管线:嵌入 → 检索 → 拼上下文 → LLM 生成(带引用)。
按 provider 切换真实/Mock(get_embedder/get_retriever),默认不外联。Python 侧只见脱敏文本,不还原。"""
from typing import List

from app.rag.embedder import get_embedder
from app.rag.retriever import get_retriever
from app.adapters.llm import get_llm_for
from app.routing.model_router import get_router
from app.routing.model_registry_client import invoke_and_report


async def retrieve(query: str, category: str = None, top_k: int = 5) -> List[dict]:
    """嵌入 + 检索,返回文档列表(向量或降级 Mock)。"""
    vec = get_embedder().embed(query)
    return get_retriever().retrieve(vec, category=category, top_k=top_k)


async def answer_question(question: str, top_k: int = 5) -> dict:
    """完整 RAG:检索 → 拼上下文 → LLM 生成 → {answer, sources}。"""
    docs = await retrieve(question, category="POLICY_ETHICS", top_k=top_k)
    context = "\n".join(f"- {d.get('content', '')}" for d in docs)
    prompt = (
        "你是特殊教育政策与常识问答助手。基于以下资料回答问题,并在末尾标注引用来源。\n"
        f"资料:\n{context}\n\n问题:{question}\n回答:"
    )
    # 路由:qa→TEXT/FAST(简单问答用快模型省成本),选不到回退 mock
    picked = await get_router().route(task_type="qa", modality="TEXT")
    llm = get_llm_for(picked)
    answer = await invoke_and_report(llm, prompt, picked)
    sources = [{"title": d.get("docId", ""), "source": d.get("source", "")} for d in docs]
    return {"answer": answer, "sources": sources}
