@echo off
cd /d "%~dp0"
powershell -NoProfile -WindowStyle Hidden -Command "try { Invoke-WebRequest 'http://127.0.0.1:8907/index.html' -UseBasicParsing -TimeoutSec 1 | Out-Null } catch { Start-Process -WindowStyle Hidden -FilePath 'py' -ArgumentList '-3.13','-m','http.server','8907','--bind','127.0.0.1'; Start-Sleep -Milliseconds 900 }; Start-Process 'http://127.0.0.1:8907/index.html'"
