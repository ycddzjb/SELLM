#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""测试 teaching agent 教材 RAG 集成"""
import sys
import asyncio
from pathlib import Path
from dotenv import load_dotenv

# 加载 .env
load_dotenv(Path(__file__).parent.parent / ".env")

sys.path.insert(0, str(Path(__file__).parent.parent))

from app.agents.teaching import invoke_teaching


async def main():
    """对比启用/不启用 RAG 的教案生成"""

    # 测试 payload
    payload = {
        "task": "lesson",
        "requirement": "三年级上册 教师节主题教案",
        "options": {
            "specialEduType": "培智",
            "stage": "三年级",
            "subject": "生活语文",
            "schedule": "35分钟",
            "field": "生活适应",
            "scene": "课堂教学",
            "classComposition": "总15人,其中轻度5人、中度7人、重度3人",
        }
    }

    print("=" * 80)
    print("【测试1】不启用教材 RAG")
    print("=" * 80)
    payload["options"]["useTextbookRag"] = False
    result1 = await invoke_teaching(payload)
    print(f"\n模型: {result1.get('model')}")
    print(f"\n生成内容(前500字):\n{result1.get('content', '')[:500]}...\n")

    print("\n" + "=" * 80)
    print("【测试2】启用教材 RAG")
    print("=" * 80)
    payload["options"]["useTextbookRag"] = True
    result2 = await invoke_teaching(payload)
    print(f"\n模型: {result2.get('model')}")
    print(f"\n生成内容(前500字):\n{result2.get('content', '')[:500]}...\n")

    # 保存完整结果
    output_dir = Path(__file__).parent.parent / "test_output"
    output_dir.mkdir(exist_ok=True)

    with open(output_dir / "lesson_without_rag.txt", "w", encoding="utf-8") as f:
        f.write(result1.get("content", ""))
    print(f"[OK] 不启用 RAG 结果已保存: {output_dir / 'lesson_without_rag.txt'}")

    with open(output_dir / "lesson_with_rag.txt", "w", encoding="utf-8") as f:
        f.write(result2.get("content", ""))
    print(f"[OK] 启用 RAG 结果已保存: {output_dir / 'lesson_with_rag.txt'}")

    print("\n" + "=" * 80)
    print("对比要点:")
    print("- 启用 RAG 版本应引用「9月10日是教师节」等第1课具体内容")
    print("- 不启用版本为通用教案,可能缺少教材具体细节")
    print("=" * 80)


if __name__ == "__main__":
    asyncio.run(main())
