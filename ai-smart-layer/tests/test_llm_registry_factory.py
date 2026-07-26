import os
import pytest
from app.adapters.llm import get_llm_for, MockLLM, RegistryLLM


def test_无条目回退mock():
    assert isinstance(get_llm_for(None), MockLLM)


def test_非兼容协议回退mock():
    assert isinstance(get_llm_for({"provider": "wanx", "modality": "IMAGE"}), MockLLM)


def test_缺key回退mock(monkeypatch):
    monkeypatch.delenv("SELLM_MODELKEY_NOKEY", raising=False)
    entry = {"provider": "openai-compatible", "baseUrl": "https://x", "modelId": "m", "apiKeyRef": "NOKEY"}
    assert isinstance(get_llm_for(entry), MockLLM)


def test_有key建RegistryLLM(monkeypatch):
    monkeypatch.setenv("SELLM_MODELKEY_HASKEY", "sk-real")
    entry = {"provider": "openai-compatible", "baseUrl": "https://x", "modelId": "qwen-max", "apiKeyRef": "HASKEY"}
    llm = get_llm_for(entry)
    assert isinstance(llm, RegistryLLM)
