@echo off
title aids-8083
cd /d "%~dp0sellm-agent-aids"
set SELLM_NACOS_ENABLED=true
set SELLM_SMARTLAYER_URL=http://localhost:8090
echo Starting agent-aids on 8083 (AI via smartlayer 8090) ...
java -jar target\sellm-agent-aids-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev
echo.
echo process exited, press any key to close
pause
