"""嵌入适配器:接口 + Mock(确定性伪向量,不外联) + DashScope 真实嵌入(可切换)。"""
import hashlib
from typing import List, Protocol

import httpx

from app.config import settings


class Embedder(Protocol):
    def embed(self, text: str) -> List[float]: ...


class MockEmbedder:
    """用文本 hash 生成确定性伪向量(固定 8 维),供测试与骨架,不调外部模型。"""
    DIM = 8

    def embed(self, text: str) -> List[float]:
        h = hashlib.sha256((text or "").encode("utf-8")).digest()
        # 取前 DIM 字节归一化到 [0,1)
        return [h[i] / 255.0 for i in range(self.DIM)]


class DashScopeEmbedder:
    """通义/OpenAI 兼容嵌入:POST {base_url}/v1/embeddings。HTTP/1.1 避免 HTTP/2 协商卡死。"""

    def embed(self, text: str) -> List[float]:
        with httpx.Client(http1=True, http2=False, timeout=settings.embed_timeout) as client:
            resp = client.post(
                settings.embed_base_url.rstrip("/") + "/v1/embeddings",
                headers={"Authorization": f"Bearer {settings.embed_api_key}"},
                json={"model": settings.embed_model, "input": [text or ""]},
            )
            resp.raise_for_status()
            return resp.json()["data"][0]["embedding"]


def get_embedder() -> Embedder:
    """provider=openai 且配了 key → 真实嵌入;否则 Mock(不外联)。"""
    if settings.embed_provider == "openai" and settings.embed_api_key:
        return DashScopeEmbedder()
    return MockEmbedder()
