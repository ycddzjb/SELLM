"""SELLM MCP Server — 把平台评估能力包成 MCP tool,供外部 AI 客户端标准化调用。

设计红线:
- **不绕过鉴权**:所有 tool 要求调用方传 JWT(bearer),透传给 Java 评估服务,
  由其端点 RBAC + 行级 AccessGuard 把关。外部客户端只能访问其身份有权的数据。
- **只读 + 已脱敏**:暴露 profile-anon(脱敏画像,无明文 PII)/ 量表推荐 / 量表列表等
  只读能力;不暴露写操作,不暴露含明文 PII 的端点。
- **不入内部模型路由关键路径**:这是平台对外的能力暴露层,与 ModelRouter 解耦。

依赖 mcp SDK;缺失时本模块不影响 smart-layer 其余功能(惰性导入)。
"""
import httpx
from app.config import settings


async def _get_json(path: str, token: str) -> dict:
    """带 bearer token 调 Java 评估服务(经其行级权限把关)。返回 data 或抛错。"""
    url = settings.assessment_service_url.rstrip("/") + path
    headers = {"Authorization": f"Bearer {token}"} if token else {}
    async with httpx.AsyncClient(http1=True, http2=False, timeout=10) as client:
        resp = await client.get(url, headers=headers)
        if resp.status_code == 401:
            raise PermissionError("未认证:需提供有效 JWT")
        if resp.status_code == 403:
            raise PermissionError("无权访问该资源(行级权限)")
        if resp.status_code // 100 != 2:
            raise RuntimeError(f"评估服务返回 {resp.status_code}")
        body = resp.json()
        return body.get("data") if isinstance(body, dict) else body


def build_server():
    """构建 MCP Server(惰性导入 mcp SDK)。返回 FastMCP 实例或 None(SDK 缺失)。"""
    try:
        from mcp.server.fastmcp import FastMCP
    except ImportError:
        return None

    mcp = FastMCP("sellm-assessment")

    @mcp.tool()
    async def get_child_anon_profile(child_id: int, jwt: str) -> dict:
        """获取儿童脱敏画像(障碍类型+脱敏概要,无明文姓名/监护人)。jwt:调用者身份令牌。"""
        return await _get_json(f"/api/children/{child_id}/profile-anon", jwt)

    @mcp.tool()
    async def get_recommended_scales(child_id: int, jwt: str) -> list:
        """按儿童障碍类型推荐适配量表。jwt:调用者身份令牌(行级权限)。"""
        return await _get_json(f"/api/children/{child_id}/recommended-scales", jwt)

    @mcp.tool()
    async def list_scales(jwt: str) -> list:
        """列出量表库全部量表。jwt:调用者身份令牌。"""
        return await _get_json("/api/scales", jwt)

    return mcp
