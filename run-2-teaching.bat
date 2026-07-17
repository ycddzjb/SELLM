@echo off
title teaching-8081
cd /d "%~dp0sellm-agent-teaching"
set SELLM_NACOS_ENABLED=true
set SELLM_SMARTLAYER_URL=http://localhost:8090
echo Starting agent-teaching on 8081 (AI via smartlayer 8090) ...
java -jar target\sellm-agent-teaching-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev
echo.
echo process exited, press any key to close
pause
