"""SELLM MCP Server 独立启动入口。

独立运行(不绑进 smart-layer 主服务,避免耦合):
    python -m app.mcp.run

需先装 mcp SDK(requirements 已含 mcp==1.2.0)。默认 stdio 传输,供 MCP 客户端
(如 Claude Desktop / 其他 Agent 平台)接入。tool 调用经 JWT 透传到 Java 评估服务,
由其行级权限把关 —— MCP 不绕过任何鉴权。
"""
from app.mcp.server import build_server


def main():
    server = build_server()
    if server is None:
        raise SystemExit("未安装 mcp SDK:pip install mcp==1.2.0")
    server.run()   # 默认 stdio 传输


if __name__ == "__main__":
    main()
