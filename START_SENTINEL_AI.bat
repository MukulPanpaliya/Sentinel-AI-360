@echo off
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\start.ps1" -AI
if errorlevel 1 echo Startup did not complete. Check the error above.
pause
