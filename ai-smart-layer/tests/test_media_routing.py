import pytest
from app.adapters.media import (
    get_media_generator_for, MockMediaGenerator, CompositeMediaGenerator,
    WanxImageGenerator, OpenAiImageGenerator, OpenAiVideoGenerator,
)


def test_无条目回退mock默认():
    g = get_media_generator_for(None, "IMAGE")
    # 默认 settings mock → MockMediaGenerator
    assert isinstance(g, (MockMediaGenerator, CompositeMediaGenerator))


def test_缺key回退(monkeypatch):
    monkeypatch.delenv("SELLM_MODELKEY_NOKEY", raising=False)
    entry = {"provider": "wanx", "baseUrl": "https://x", "modelId": "wanx-v1", "apiKeyRef": "NOKEY"}
    g = get_media_generator_for(entry, "IMAGE")
    assert isinstance(g, (MockMediaGenerator, CompositeMediaGenerator))


def test_wanx图像注册表驱动(monkeypatch):
    monkeypatch.setenv("SELLM_MODELKEY_W", "sk-w")
    entry = {"provider": "wanx", "baseUrl": "https://dashscope", "modelId": "wanx-v1", "apiKeyRef": "W"}
    g = get_media_generator_for(entry, "IMAGE")
    assert isinstance(g, CompositeMediaGenerator)
    assert isinstance(g.image_gen, WanxImageGenerator)
    # 覆盖值生效
    assert g.image_gen._base() == "https://dashscope"
    assert g.image_gen._model() == "wanx-v1"
    assert g.image_gen._key() == "sk-w"


def test_openai兼容图像(monkeypatch):
    monkeypatch.setenv("SELLM_MODELKEY_O", "sk-o")
    entry = {"provider": "openai-compatible", "baseUrl": "https://api", "modelId": "dall-e-3", "apiKeyRef": "O"}
    g = get_media_generator_for(entry, "IMAGE")
    assert isinstance(g.image_gen, OpenAiImageGenerator)


def test_video模态(monkeypatch):
    monkeypatch.setenv("SELLM_MODELKEY_V", "sk-v")
    entry = {"provider": "openai-compatible", "baseUrl": "https://api", "modelId": "sora", "apiKeyRef": "V"}
    g = get_media_generator_for(entry, "VIDEO")
    assert isinstance(g.video_gen, OpenAiVideoGenerator)
    assert g.video_gen._model() == "sora"


def test_audio无真实适配器回退(monkeypatch):
    monkeypatch.setenv("SELLM_MODELKEY_A", "sk-a")
    entry = {"provider": "openai-compatible", "baseUrl": "https://api", "modelId": "tts", "apiKeyRef": "A"}
    g = get_media_generator_for(entry, "AUDIO")
    # AUDIO 暂无真实适配器 → 回退
    assert isinstance(g, (MockMediaGenerator, CompositeMediaGenerator))
