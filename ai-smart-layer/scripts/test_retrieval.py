#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""测试生活语文教材 RAG 召回质量"""
import sys
import io
from pathlib import Path
from dotenv import load_dotenv

# 强制 UTF-8 输出
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')

# 加载 .env
load_dotenv(Path(__file__).parent.parent / ".env")

sys.path.insert(0, str(Path(__file__).parent.parent))

from app.rag.embedder import get_embedder
from app.rag.retriever import get_retriever

# 测试查询
queries = [
    "三年级上册 教师节主题教案",
    "课外活动 丰富",
    "课间安全",
    "鞋 爸爸",
    "语文小天地 复习",
]

embedder = get_embedder()
retriever = get_retriever()

print("=" * 60)
print("生活语文教材 RAG 召回测试")
print("=" * 60)

for query in queries:
    print(f"\n【查询】{query}")
    vec = embedder.embed(query)
    results = retriever.retrieve(vec, category="TEXTBOOK", top_k=3)

    if not results:
        print("  ❌ 无召回结果")
        continue

    for i, doc in enumerate(results, 1):
        print(f"\n  [{i}] {doc.get('docId', 'N/A')}")
        print(f"      来源: {doc.get('source', 'N/A')}")
        print(f"      内容: {doc.get('content', '')[:100]}...")
        print(f"      相似度: {doc.get('distance', 'N/A')}")

print("\n" + "=" * 60)
