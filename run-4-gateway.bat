@echo off
title gateway-8888
cd /d "%~dp0sellm-gateway"
echo Starting gateway on 8888 ...
java -jar target\sellm-gateway-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev
echo.
echo process exited, press any key to close
pause
