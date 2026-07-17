@echo off
REM ============================================================
REM SELLM 平台栈一键启动(每个服务开独立 cmd 窗口)
REM 双击运行。依赖(Nacos/Redis/MySQL/Milvus/MinIO/smart-layer)需已在 docker 跑。
REM 关闭某服务:关掉它对应的窗口即可。出错时窗口保持打开(cmd /k),可看日志。
REM ============================================================
setlocal
set ROOT=%~dp0

echo 启动 agent-assessment (8080, 含 AI 生成题目)...
start "agent-assessment" cmd /k "cd /d %ROOT%backend & set SELLM_NACOS_ENABLED=true & java -jar target\asd-assistant-backend-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev"

echo 启动 agent-teaching (8081)...
start "agent-teaching" cmd /k "cd /d %ROOT%sellm-agent-teaching & set SELLM_NACOS_ENABLED=true & java -jar target\sellm-agent-teaching-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev"

echo 启动 agent-aids (8083)...
start "agent-aids" cmd /k "cd /d %ROOT%sellm-agent-aids & set SELLM_NACOS_ENABLED=true & java -jar target\sellm-agent-aids-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev"

echo 等待 3 个 agent 注册 Nacos (30 秒)...
timeout /t 30 /nobreak >nul

echo 启动 gateway (8888)...
start "gateway" cmd /k "cd /d %ROOT%sellm-gateway & java -jar target\sellm-gateway-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev"

echo 启动 frontend (5173)...
start "frontend" cmd /k "cd /d %ROOT%frontend & npm run dev"

echo.
echo 全部已发起。各服务在独立窗口启动中,约 40 秒后就绪。
echo 若某窗口报错,窗口会保持打开显示日志,把报错发给我。
echo 访问 http://localhost:5173  (admin / admin123)
pause
