@echo off
cd /d "%~dp0"
docker compose --profile ai --profile monitoring down
pause
