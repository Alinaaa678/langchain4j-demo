@echo off
chcp 65001 >nul
title Linux Assistant Launcher
setlocal

cd /d "%~dp0"

echo Starting backend and frontend in two windows...
echo Close those windows to stop the services.

start "Linux Assistant Backend" /d "%~dp0" "%~dp0run-backend.cmd"
timeout /t 6 /nobreak >nul
start "Linux Assistant Frontend" /d "%~dp0" "%~dp0run-frontend.cmd"
timeout /t 2 /nobreak >nul
exit /b 0
