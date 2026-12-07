@echo off
chcp 65001 >nul
title Linux Assistant Frontend
setlocal

cd /d "%~dp0frontend"
set "HELP_FILE=%~dp0run-frontend-help.txt"

where node >nul 2>nul
if errorlevel 1 goto no_node
where npm >nul 2>nul
if errorlevel 1 goto no_node

if exist "node_modules\.bin\vite.cmd" goto deps_ok
echo Installing frontend dependencies, please wait...
call npm install
if errorlevel 1 goto install_failed
:deps_ok

set "OPEN_OPT=--open"
if defined NO_BROWSER set "OPEN_OPT="

echo.
echo Starting frontend. Default address: http://localhost:7100
echo If port 7100 is busy, Vite picks the next free port and prints it below.
echo Close this window or press Ctrl+C to stop.
echo.

call npm run dev %OPEN_OPT%
set "EXIT_CODE=%ERRORLEVEL%"

echo.
echo Frontend exited with code %EXIT_CODE%.
pause
exit /b %EXIT_CODE%

:no_node
echo.
echo [ERROR] Node.js or npm not found in PATH.
echo.
type "%HELP_FILE%"
echo.
pause
exit /b 1

:install_failed
echo.
echo [ERROR] npm install failed.
echo.
type "%HELP_FILE%"
echo.
pause
exit /b 1
