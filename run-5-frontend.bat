@echo off
title frontend-5173
cd /d "%~dp0frontend"
echo Starting frontend on 5173 ...
call npm run dev
echo.
echo process exited, press any key to close
pause
