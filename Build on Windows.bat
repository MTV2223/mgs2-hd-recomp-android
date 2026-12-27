@echo off
rem Drop your MGS HD Collection disc 1 ISO on this file.
if "%~1"=="" (echo Drop your disc 1 ISO file on this file.& pause & exit /b 1)
where wsl >nul 2>nul || (echo Windows Subsystem for Linux is missing. See README.md, step 1.& pause & exit /b 1)
cd /d "%~dp0"
wsl -d Ubuntu-24.04 -- bash ./build.sh "%~1"
pause
