#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
自动解析 16 本生活语文教材目录,生成结构化 JSON
"""
import sys
import re
import json
from pathlib import Path
import fitz  # PyMuPDF

PDF_ROOT = Path(__file__).parent.parent.parent / "RAG" / "培智学校" / "生活语文"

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


def extract_toc(pdf_path: Path):
    """提取目录原文"""
    doc = fitz.open(str(pdf_path))
    toc_text = ""
    for page_idx in range(min(10, len(doc))):
        text = doc[page_idx].get_text()
        if "目录" in text or text.count("单元") >= 2:
            toc_text += text + "\n"
    return toc_text


def parse_toc_structure(toc_text: str, grade: int, semester: str):
    """
    解析目录文本为结构化数据
    实际格式(课次和标题可能分两行):
      第一单元  学校生活
      8
       1
      老师同学......10
       ◎
      语文小天地一..19
      口语交际  自我介绍
      40
    """
    lines = [ln.strip() for ln in toc_text.split("\n") if ln.strip()]

    toc = []
    current_unit = 0
    cn_map = {"一": 1, "二": 2, "三": 3, "四": 4, "五": 5, "六": 6, "七": 7, "八": 8}

    i = 0
    while i < len(lines):
        line = lines[i]

        # 跳过表头
        if "目录" in line or "更多课件" in line or "社学" in line or "我上学了" in line:
            i += 1
            continue

        # 第X单元
        m = re.match(r'第([一二三四五六七八])单元', line)
        if m:
            current_unit = cn_map.get(m.group(1), 0)
            i += 1
            continue

        # 纯数字行 → 可能是单元起始页或课次
        if re.match(r'^\d+$', line):
            num = int(line)
            # 判断下一行:如果是中文/标题,则这是课次;否则跳过
            if i + 1 < len(lines) and re.search(r'[一-龥]', lines[i + 1]):
                # 是课次,继续下一行解析标题
                lesson_num = num
                i += 1
                if i >= len(lines):
                    break
                title_line = lines[i]
                # 提取标题和页码: "老师同学......10"
                m_title = re.match(r'([一-龥a-zA-Z]+).*?(\d+)\s*$', title_line)
                if m_title:
                    title = m_title.group(1).strip()
                    start_page = int(m_title.group(2))
                    toc.append({
                        "unit": current_unit,
                        "lesson": lesson_num,
                        "title": title,
                        "start": start_page,
                        "type": "lesson"
                    })
            i += 1
            continue

        # ◎ 标记(语文小天地)
        if line in ["◎", "●"]:
            i += 1
            if i < len(lines):
                review_line = lines[i]
                m_review = re.match(r'(语文小天地[一二三四五六]?).*?(\d+)', review_line)
                if m_review:
                    toc.append({
                        "unit": current_unit,
                        "lesson": 0,
                        "title": m_review.group(1),
                        "start": int(m_review.group(2)),
                        "type": "review"
                    })
                i += 1
            continue

        # 口语交际(可能跨两行)
        if "口语交际" in line:
            # 尝试从当前行提取
            m_speaking = re.search(r'口语交际\s+([一-龥一-龥]+)', line)
            if m_speaking:
                topic = m_speaking.group(1).strip()
                # 页码可能在下一行
                i += 1
                if i < len(lines) and re.match(r'^\d+$', lines[i]):
                    start_page = int(lines[i])
                    toc.append({
                        "unit": 0,
                        "lesson": 0,
                        "title": f"口语交际-{topic}",
                        "start": start_page,
                        "type": "speaking"
                    })
                    i += 1
                    continue
            i += 1
            continue

        i += 1

    # 推算结束页
    for idx in range(len(toc) - 1):
        toc[idx]["end"] = toc[idx + 1]["start"] - 1
    if toc:
        toc[-1]["end"] = toc[-1]["start"] + 5

    return toc


def main():
    all_tocs = {}

    for filename, grade, semester in TEXTBOOKS:
        pdf_path = PDF_ROOT / filename
        if not pdf_path.exists():
            print(f"[SKIP] {filename}")
            continue

        print(f"[处理] {grade}年级{semester}册...")
        toc_text = extract_toc(pdf_path)
        toc = parse_toc_structure(toc_text, grade, semester)

        key = f"{grade}年级{semester}册"
        all_tocs[key] = {
            "grade": grade,
            "semester": semester,
            "toc": toc
        }

        print(f"  提取 {len(toc)} 个条目")

    # 保存为JSON
    output_file = Path(__file__).parent / "textbook_tocs.json"
    with open(output_file, "w", encoding="utf-8") as f:
        json.dump(all_tocs, f, ensure_ascii=False, indent=2)

    print(f"\n[OK] 目录结构已保存: {output_file}")
    print(f"共处理 {len(all_tocs)} 本教材")


if __name__ == "__main__":
    main()
