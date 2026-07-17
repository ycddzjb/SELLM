@echo off
title assessment-8080
cd /d "%~dp0backend"
set SELLM_NACOS_ENABLED=true
set SELLM_AI_GATEWAY_MODE=smartlayer
set SELLM_SMARTLAYER_URL=http://localhost:8090
echo Starting agent-assessment on 8080 (AI via smartlayer 8090) ...
java -jar target\asd-assistant-backend-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev
echo.
echo process exited, press any key to close
pause
