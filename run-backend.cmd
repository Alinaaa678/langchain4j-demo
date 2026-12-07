@echo off
chcp 65001 >nul
title Linux Assistant Backend
setlocal

cd /d "%~dp0"

set "JAVA_HOME=%~dp0..\jdk-17.0.20.1+1"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "MAVEN_OPTS=-Dfile.encoding=UTF-8 %MAVEN_OPTS%"
set "MAVEN_CMD=%~dp0..\apache-maven-3.9.9\bin\mvn.cmd"
set "MAVEN_SETTINGS=%~dp0..\maven-settings.xml"
set "HELP_FILE=%~dp0run-backend-help.txt"

if exist "%JAVA_HOME%\bin\java.exe" goto jdk_ok
set "REASON=JDK not found: %JAVA_HOME%"
goto check_failed
:jdk_ok

if exist "%MAVEN_CMD%" goto maven_ok
set "REASON=Maven not found: %MAVEN_CMD%"
goto check_failed
:maven_ok

if defined DASHSCOPE_API_KEY goto key_ok
set "REASON=DASHSCOPE_API_KEY is not set"
goto check_failed
:key_ok

echo.
echo Starting backend at http://localhost:8080
echo First run may download dependencies. Close this window or press Ctrl+C to stop.
echo.

call "%MAVEN_CMD%" -s "%MAVEN_SETTINGS%" spring-boot:run
set "EXIT_CODE=%ERRORLEVEL%"

echo.
echo Backend exited with code %EXIT_CODE%.
pause
exit /b %EXIT_CODE%

:check_failed
echo.
echo [ERROR] %REASON%
echo.
type "%HELP_FILE%"
echo.
pause
exit /b 1
