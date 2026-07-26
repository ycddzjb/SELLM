#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
生活语文教材 RAG 知识库构建脚本
解析 16 本教材(一~八年级上下册) + 1 本课标,切块并入库 Milvus
"""
import sys
import json
import re
from pathlib import Path
import fitz  # PyMuPDF
from dotenv import load_dotenv

# 加载 .env 文件
load_dotenv(Path(__file__).parent.parent / ".env")

# 添加 app 到路径
sys.path.insert(0, str(Path(__file__).parent.parent))

from app.rag.embedder import get_embedder
from app.rag.retriever import get_retriever
from app.config import settings

# 打印配置验证
print(f"[CONFIG] EMBED_PROVIDER={settings.embed_provider}")
print(f"[CONFIG] MILVUS={settings.milvus_host}:{settings.milvus_port}")

# PDF 目录路径
PDF_ROOT = Path(__file__).parent.parent.parent / "RAG" / "培智学校" / "生活语文"

# 页码偏移量(正文页4对应PDF索引12,偏移量=8)
PAGE_OFFSET = 8

# 加载自动解析的目录结构
TOC_JSON = Path(__file__).parent / "textbook_tocs.json"
with open(TOC_JSON, "r", encoding="utf-8") as f:
    TEXTBOOK_TOCS = json.load(f)

# 16本教材文件名映射
TEXTBOOK_FILES = {
    "1年级上册": "培智学校义务教育实验教科书生活语文一年级上册.pdf",
    "1年级下册": "培智学校义务教育实验教科书生活语文一年级下册.pdf",
    "2年级上册": "培智学校义务教育实验教科书生活语文二年级上册.pdf",
    "2年级下册": "培智学校义务教育实验教科书生活语文二年级下册.pdf",
    "3年级上册": "培智学校义务教育实验教科书生活语文三年级上册.pdf",
    "3年级下册": "培智学校义务教育实验教科书生活语文三年级下册.pdf",
    "4年级上册": "培智学校义务教育实验教科书生活语文四年级上册.pdf",
    "4年级下册": "培智学校义务教育实验教科书生活语文四年级下册.pdf",
    "5年级上册": "培智学校义务教育实验教科书生活语文五年级上册.pdf",
    "5年级下册": "培智学校义务教育实验教科书生活语文五年级下册.pdf",
    "6年级上册": "培智学校义务教育实验教科书 生活语文 六年级 上册.pdf",
    "6年级下册": "培智学校义务教育实验教科书 生活语文 六年级 下册.pdf",
    "7年级上册": "培智学校义务教育实验教科书 生活语文 七年级 上册.pdf",
    "7年级下册": "培智学校义务教育实验教科书 生活语文 七年级 下册.pdf",
    "8年级上册": "培智学校义务教育实验教科书 生活语文 八年级 上册.pdf",
    "8年级下册": "培智学校义务教育实验教科书 生活语文 八年级 下册.pdf",
}


def parse_textbook(pdf_path: Path, grade: int, semester: str, toc: list) -> list:
    """
    解析一本教材,按目录切块
    返回: [{"grade", "semester", "unit", "lesson", "title", "type", "content", "pages", "char_count", "课时建议"}]
    """
    doc = fitz.open(str(pdf_path))
    chunks = []

    for item in toc:
        # 转换为PDF索引
        idx_start = item["start"] + PAGE_OFFSET
        idx_end = item["end"] + PAGE_OFFSET

        content_full = ""
        for p in range(idx_start, min(idx_end + 1, len(doc))):
            if 0 <= p < len(doc):
                content_full += doc[p].get_text()

        item_type = item.get("type", "lesson")

        if item_type == "lesson":
            # 分离正文与练习(以第一个"我会"为界)
            parts = re.split(r'(\s*我会读|\s*我会听|\s*我会说|\s*我会写)', content_full, maxsplit=1)
            main_text = parts[0].strip() if parts else content_full.strip()
            exercise_text = "".join(parts[1:]).strip() if len(parts) > 1 else ""

            # 课文主体块
            chunks.append({
                "grade": grade,
                "semester": semester,
                "unit": item["unit"],
                "lesson": item["lesson"],
                "title": item["title"],
                "type": "text",
                "content": main_text,
                "source": f"{grade}年级{semester}册 第{item['unit']}单元 第{item['lesson']}课",
                "pages": f"{item['start']}-{item['end']}",
                "char_count": len(main_text),
                "课时建议": "3-4课时"
            })

            # 练习块
            if exercise_text:
                chunks.append({
                    "grade": grade,
                    "semester": semester,
                    "unit": item["unit"],
                    "lesson": item["lesson"],
                    "title": f"{item['title']}-练习",
                    "type": "exercise",
                    "content": exercise_text,
                    "source": f"{grade}年级{semester}册 第{item['unit']}单元 第{item['lesson']}课练习",
                    "pages": f"{item['start']}-{item['end']}",
                    "char_count": len(exercise_text)
                })
        else:
            # 复习/口语整块
            chunks.append({
                "grade": grade,
                "semester": semester,
                "unit": item.get("unit", 0),
                "lesson": 0,
                "title": item["title"],
                "type": item_type,
                "content": content_full.strip(),
                "source": f"{grade}年级{semester}册 {item['title']}",
                "pages": f"{item['start']}-{item['end']}",
                "char_count": len(content_full),
                "课时建议": "2课时" if item_type == "review" else "1-2课时"
            })

    doc.close()
    return chunks


def parse_course_standard(pdf_path: Path) -> list:
    """
    解析课标PDF,按章节切块
    TODO: 课标结构需单独分析
    """
    # 暂时粗切,按每5页一块
    doc = fitz.open(str(pdf_path))
    chunks = []
    for i in range(0, len(doc), 5):
        content = ""
        for p in range(i, min(i + 5, len(doc))):
            content += doc[p].get_text()
        chunks.append({
            "grade": 0,  # 课标不分年级
            "semester": "",
            "unit": 0,
            "lesson": 0,
            "title": f"生活语文课标-第{i//5+1}部分",
            "type": "standard",
            "content": content.strip(),
            "source": "生活语文国家课程标准",
            "pages": f"{i+1}-{min(i+5, len(doc))}",
            "char_count": len(content)
        })
    doc.close()
    return chunks


def ingest_to_milvus(chunks: list, category: str = "TEXTBOOK"):
    """
    将切块向量化并入库 Milvus
    使用现有的 MilvusRetriever.index() 方法
    """
    embedder = get_embedder()
    retriever = get_retriever()

    # 检查是否是真实 Milvus(如果是 Mock 则跳过)
    if retriever.__class__.__name__ == "MockRetriever":
        print("[WARN] 当前使用 MockRetriever,跳过入库(需配置 EMBED_PROVIDER=openai 且 Milvus 可连)")
        return

    # 转换为 MilvusRetriever.index() 所需格式
    docs = []
    vectors = []

    for i, chunk in enumerate(chunks):
        # 构造 doc_id: grade3_s上_u1_l1_text
        doc_id = f"grade{chunk['grade']}_s{chunk['semester']}_u{chunk['unit']}_l{chunk['lesson']}_{chunk['type']}"

        # 向量化(增加错误处理和进度输出)
        try:
            print(f"  [{i+1}/{len(chunks)}] 向量化: {chunk['title'][:20]}...", end="", flush=True)
            vec = embedder.embed(chunk["content"])
            print(" OK")
        except Exception as e:
            print(f" FAIL: {e}")
            continue

        docs.append({
            "docId": doc_id,
            "category": category,
            "content": chunk["content"][:8192],  # Milvus VARCHAR 限制
            "source": chunk.get("source", "")[:256]
        })
        vectors.append(vec)

    # 批量入库(每批50个,避免单次太大)
    batch_size = 50
    total_indexed = 0
    for i in range(0, len(docs), batch_size):
        batch_docs = docs[i:i+batch_size]
        batch_vecs = vectors[i:i+batch_size]
        count = retriever.index(batch_docs, batch_vecs)
        total_indexed += count
        print(f"  已入库 {min(i+batch_size, len(docs))}/{len(docs)} 块")

    print(f"[OK] 共入库 {total_indexed} 块")


def main():
    """
    主流程:遍历 16 本教材 + 1 本课标,解析并入库
    """
    all_chunks = []

    # 1. 解析教材
    for book_key, config in TEXTBOOK_TOCS.items():
        pdf_filename = TEXTBOOK_FILES.get(book_key)
        if not pdf_filename:
            print(f"[SKIP] 未找到文件映射: {book_key}")
            continue

        pdf_file = PDF_ROOT / pdf_filename
        if not pdf_file.exists():
            print(f"[SKIP] 文件不存在: {pdf_file}")
            continue

        if not config["toc"]:
            print(f"[SKIP] 目录为空: {book_key}")
            continue

        print(f"[PARSE] {book_key} ({len(config['toc'])} 条目)")
        chunks = parse_textbook(pdf_file, config["grade"], config["semester"], config["toc"])
        all_chunks.extend(chunks)
        print(f"  -> 生成 {len(chunks)} 块")

    # 2. 解析课标 (可选,暂时跳过)
    # standard_pdf = PDF_ROOT / "33_培智学校义务教育生活语文课程标准（2016年版）.20220523162050.pdf"
    # if standard_pdf.exists():
    #     print("[PARSE] 生活语文国家课程标准")
    #     standard_chunks = parse_course_standard(standard_pdf)
    #     all_chunks.extend(standard_chunks)
    #     print(f"  -> 生成 {len(standard_chunks)} 块")

    # 3. 导出 JSON(备份)
    output_json = Path(__file__).parent.parent / "rag_shenghuoyuwen_all.json"
    with open(output_json, "w", encoding="utf-8") as f:
        json.dump({
            "metadata": {
                "total_chunks": len(all_chunks),
                "textbooks_parsed": len([k for k, v in TEXTBOOK_TOCS.items() if v["toc"]]),
                "note": "生活语文 1-8 年级上下册教材 RAG 知识库"
            },
            "chunks": all_chunks[:10]  # 仅保存前10块预览,避免文件过大
        }, f, ensure_ascii=False, indent=2)
    print(f"[JSON] 已导出预览: {output_json} (共 {len(all_chunks)} 块,仅存前10块)")

    # 4. 入库 Milvus
    if all_chunks:
        print(f"\n[MILVUS] 开始入库 {len(all_chunks)} 块...")
        ingest_to_milvus(all_chunks, category="TEXTBOOK")
        print(f"[DONE] 全部完成")
    else:
        print("[ERROR] 无数据可入库")


if __name__ == "__main__":
    main()
