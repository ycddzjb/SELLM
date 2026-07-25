#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
批量提取 16 本生活语文教材目录结构
策略:自动识别目录页 → 提取单元/课次/标题/页码 → 生成 JSON 配置
"""
import sys
import re
from pathlib import Path
import fitz  # PyMuPDF

PDF_ROOT = Path(__file__).parent.parent.parent / "RAG" / "培智学校" / "生活语文"

# 16本教材文件名 → (年级, 学期)
TEXTBOOKS = [
    ("培智学校义务教育实验教科书生活语文一年级上册.pdf", 1, "上"),
    ("培智学校义务教育实验教科书生活语文一年级下册.pdf", 1, "下"),
    ("培智学校义务教育实验教科书生活语文二年级上册.pdf", 2, "上"),
    ("培智学校义务教育实验教科书生活语文二年级下册.pdf", 2, "下"),
    ("培智学校义务教育实验教科书生活语文三年级上册.pdf", 3, "上"),
    ("培智学校义务教育实验教科书生活语文三年级下册.pdf", 3, "下"),
    ("培智学校义务教育实验教科书生活语文四年级上册.pdf", 4, "上"),
    ("培智学校义务教育实验教科书生活语文四年级下册.pdf", 4, "下"),
    ("培智学校义务教育实验教科书生活语文五年级上册.pdf", 5, "上"),
    ("培智学校义务教育实验教科书生活语文五年级下册.pdf", 5, "下"),
    ("培智学校义务教育实验教科书 生活语文 六年级 上册.pdf", 6, "上"),
    ("培智学校义务教育实验教科书 生活语文 六年级 下册.pdf", 6, "下"),
    ("培智学校义务教育实验教科书 生活语文 七年级 上册.pdf", 7, "上"),
    ("培智学校义务教育实验教科书 生活语文 七年级 下册.pdf", 7, "下"),
    ("培智学校义务教育实验教科书 生活语文 八年级 上册.pdf", 8, "上"),
    ("培智学校义务教育实验教科书 生活语文 八年级 下册.pdf", 8, "下"),
]


def extract_toc_from_pdf(pdf_path: Path, grade: int, semester: str):
    """
    自动提取目录结构
    步骤:
    1. 找到目录页(通常在前3-5页,包含"单元""课"等关键词)
    2. 解析文本,匹配 "第X单元" "X 课题" "...页码" 模式
    3. 返回结构化目录列表
    """
    doc = fitz.open(str(pdf_path))
    print(f"\n{'='*80}")
    print(f"处理: {pdf_path.name}")
    print(f"年级: {grade}  学期: {semester}  总页数: {len(doc)}")
    print(f"{'='*80}")

    # 扫描前10页找目录
    toc_text = ""
    toc_pages = []
    for page_idx in range(min(10, len(doc))):
        text = doc[page_idx].get_text()
        # 如果包含"目录"或多个"单元"/"课",认为是目录页
        if "目录" in text or text.count("单元") >= 2 or text.count("第") >= 5:
            toc_text += text
            toc_pages.append(page_idx)

    if not toc_text:
        print(f"  [WARN] 未找到目录页,显示前3页供人工判断:")
        for i in range(min(3, len(doc))):
            preview = doc[i].get_text()[:200].replace("\n", " ")
            print(f"    第{i}页: {preview}...")
        return []

    print(f"  [OK] 找到目录页: {toc_pages}")
    print(f"\n--- 目录原文 ---")
    print(toc_text[:800])
    print("..." if len(toc_text) > 800 else "")
    print("--- 结束 ---\n")

    # 尝试解析(模式可能因教材版本不同而异)
    # 常见模式:
    #   "第一单元 ......"  "1 课题 ......... 4"
    #   "第二单元"  "3 课题 ......... 10"
    # 需要人工验证后再编码

    print("  [TODO] 需人工编写解析规则,或手动录入目录")
    print("  建议: 复制上述目录原文 → 手动整理成:")
    print('    {"unit": 1, "lesson": 1, "title": "xxx", "start": 4, "end": 7},')

    return []


if __name__ == "__main__":
    output_file = Path(__file__).parent.parent / "test_output" / "toc_extraction.txt"
    output_file.parent.mkdir(exist_ok=True)

    with open(output_file, "w", encoding="utf-8") as f:
        sys.stdout = f  # 重定向到文件避免终端编码问题

        for filename, grade, semester in TEXTBOOKS:
            pdf_path = PDF_ROOT / filename
            if not pdf_path.exists():
                print(f"[SKIP] 文件不存在: {filename}")
                continue

            extract_toc_from_pdf(pdf_path, grade, semester)

        sys.stdout = sys.__stdout__  # 恢复标准输出

    print(f"[OK] 目录提取完成,保存至: {output_file}")
    print("请查看文件,手动整理目录结构")
