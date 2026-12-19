@echo off
REM 一键启动后端：后台运行并输出日志到 logs\backend.log
chcp 65001 >nul
cd /d "%~dp0"
if not exist "logs" mkdir "logs"
if not exist "cp.txt" (
  echo [INFO] 生成 classpath ...
  python "%~dp0gen_classpath.py"
)
echo [INFO] 启动后端 pandora-backend (http://127.0.0.1:8080/api) ...
start "PandoraBackend" cmd /c ""%~dp0run-backend.bat" > "%~dp0logs\backend.log" 2>&1"
echo [OK] 后端已在后台启动。
echo [OK] 请等待日志出现 "Started PandoraBackendApplication"，再运行 run_security_test.bat
echo [OK] 日志文件: %~dp0logs\backend.log