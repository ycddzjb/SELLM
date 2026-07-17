import pytest
import app.mcp.server as mcpserver


class FakeResp:
    def __init__(self, status_code, json_body=None):
        self.status_code = status_code
        self._json = json_body or {}
    def json(self):
        return self._json


class FakeClient:
    """伪 httpx.AsyncClient:记录请求并返回预设响应。"""
    captured = {}
    next_resp = None

    def __init__(self, *a, **k):
        pass
    async def __aenter__(self):
        return self
    async def __aexit__(self, *a):
        return False
    async def get(self, url, headers=None):
        FakeClient.captured = {"url": url, "headers": headers or {}}
        return FakeClient.next_resp


@pytest.fixture(autouse=True)
def patch_httpx(monkeypatch):
    monkeypatch.setattr(mcpserver.httpx, "AsyncClient", FakeClient)


@pytest.mark.asyncio
async def test_透传jwt到java():
    FakeClient.next_resp = FakeResp(200, {"data": {"subjectRef": "[儿童1]", "disorderType": "ASD"}})
    data = await mcpserver._get_json("/api/children/1/profile-anon", "tok-abc")
    assert FakeClient.captured["headers"]["Authorization"] == "Bearer tok-abc"
    assert data["subjectRef"] == "[儿童1]"


@pytest.mark.asyncio
async def test_401映射为权限错误():
    FakeClient.next_resp = FakeResp(401)
    with pytest.raises(PermissionError):
        await mcpserver._get_json("/api/scales", "")


@pytest.mark.asyncio
async def test_403行级权限映射():
    FakeClient.next_resp = FakeResp(403)
    with pytest.raises(PermissionError):
        await mcpserver._get_json("/api/children/9/profile-anon", "tok")


def test_无mcp_sdk时build_server优雅返回None(monkeypatch):
    # 模拟 SDK 缺失:build_server 不应抛,返回 None
    import builtins
    real_import = builtins.__import__

    def fake_import(name, *a, **k):
        if name.startswith("mcp"):
            raise ImportError("no mcp")
        return real_import(name, *a, **k)

    monkeypatch.setattr(builtins, "__import__", fake_import)
    assert mcpserver.build_server() is None
