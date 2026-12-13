@echo off
setlocal
 title Random Thinking Game - Local Launcher
color 0B
cd /d "%~dp0"
echo ========================================================
echo       RANDOM THINKING GAME - LOCAL LAUNCHER
echo ========================================================
echo This launcher starts only localhost services.
echo It does NOT create a public tunnel or modify Docker.
echo.
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-local.ps1"
set "EXITCODE=%ERRORLEVEL%"
echo.
if not "%EXITCODE%"=="0" echo Launcher stopped with exit code %EXITCODE%.
pause
exit /b %EXITCODE%
