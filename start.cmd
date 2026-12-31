@echo off
cd /d "%~dp0"
start "" powershell -NoProfile -WindowStyle Hidden -Command "Start-Sleep -Milliseconds 600; Start-Process 'http://127.0.0.1:8907/index.html'"
py -3.13 -m http.server 8907 --bind 127.0.0.1
