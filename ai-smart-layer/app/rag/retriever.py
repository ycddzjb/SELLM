"""向量检索适配器:接口 + Mock(桩文档) + Milvus 真实实现(可切换)。

Milvus collection 字段:id(主键,doc_id 哈希) / doc_id / category / content / source / vector。
检索按 query 向量 + category 标量过滤;COSINE 相似度。
"""
from typing import List, Optional, Protocol

from app.config import settings


class Retriever(Protocol):
    def retrieve(self, query_vec: List[float], category: Optional[str], top_k: int) -> List[dict]: ...


class MockRetriever:
    """返回固定桩文档,供骨架与测试。真实实现查 Milvus。"""

    _STUB_DOCS = [
        {"docId": "kb_policy/inclusive-edu-2020", "category": "POLICY_ETHICS",
         "content": "推进残疾儿童少年随班就读,完善融合教育支持保障体系。", "source": "kb_policy", "score": 1.0},
        {"docId": "kb_policy/sped-plan", "category": "POLICY_ETHICS",
         "content": "扩大特殊教育资源,提高特殊教育质量,健全经费投入机制。", "source": "kb_policy", "score": 0.9},
    ]

    def retrieve(self, query_vec, category=None, top_k=5):
        return self._STUB_DOCS[:top_k]


def _hash_id(doc_id: str) -> int:
    import hashlib
    return int(hashlib.sha256((doc_id or "").encode("utf-8")).hexdigest()[:15], 16)


class MilvusRetriever:
    """真实 Milvus 检索 + 灌库。connect 失败由调用方降级。"""

    def __init__(self):
        from pymilvus import connections
        connections.connect(alias="default", host=settings.milvus_host, port=str(settings.milvus_port))
        self._ensure_collection()

    def _ensure_collection(self):
        from pymilvus import Collection, CollectionSchema, FieldSchema, DataType, utility
        name = settings.milvus_collection
        if utility.has_collection(name):
            self._col = Collection(name)
            self._col.load()
            return
        fields = [
            FieldSchema(name="id", dtype=DataType.INT64, is_primary=True, auto_id=False),
            FieldSchema(name="doc_id", dtype=DataType.VARCHAR, max_length=128),
            FieldSchema(name="category", dtype=DataType.VARCHAR, max_length=32),
            FieldSchema(name="content", dtype=DataType.VARCHAR, max_length=8192),
            FieldSchema(name="source", dtype=DataType.VARCHAR, max_length=256),
            FieldSchema(name="vector", dtype=DataType.FLOAT_VECTOR, dim=settings.embed_dim),
        ]
        self._col = Collection(name, CollectionSchema(fields, description="SELLM 知识库向量索引"))
        self._col.create_index("vector", {"index_type": "HNSW", "metric_type": "COSINE",
                                          "params": {"M": 16, "efConstruction": 200}})
        self._col.load()

    def index(self, docs: List[dict], vectors: List[List[float]]) -> int:
        """幂等灌库:同 doc_id 先删后插。"""
        if not docs:
            return 0
        ids = [_hash_id(d["docId"]) for d in docs]
        self._col.delete(f"id in [{','.join(str(i) for i in ids)}]")
        self._col.insert([
            ids,
            [d.get("docId", "")[:128] for d in docs],
            [(d.get("category") or "")[:32] for d in docs],
            [(d.get("content") or "")[:8192] for d in docs],
            [(d.get("source") or "")[:256] for d in docs],
            vectors,
        ])
        self._col.flush()
        return len(docs)

    def retrieve(self, query_vec, category=None, top_k=5):
        expr = f'category == "{category}"' if category else None
        res = self._col.search(
            data=[query_vec], anns_field="vector",
            param={"metric_type": "COSINE", "params": {"ef": 64}},
            limit=top_k, expr=expr,
            output_fields=["doc_id", "category", "content", "source"],
        )
        out = []
        for hit in (res[0] if res else []):
            e = hit.entity
            out.append({"docId": e.get("doc_id"), "category": e.get("category"),
                        "content": e.get("content"), "source": e.get("source"),
                        "score": float(hit.score)})
        return out


_milvus_singleton = None


def get_retriever() -> Retriever:
    """Milvus 可连 → 真实;否则 Mock(降级)。连接失败不抛,返回 Mock。"""
    global _milvus_singleton
    if settings.embed_provider != "openai":
        return MockRetriever()
    if _milvus_singleton is not None:
        return _milvus_singleton
    try:
        _milvus_singleton = MilvusRetriever()
        return _milvus_singleton
    except Exception:
        return MockRetriever()
