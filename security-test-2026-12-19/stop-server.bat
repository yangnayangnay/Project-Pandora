@echo off
REM 停止监听 8080 端口（后端）的进程
chcp 65001 >nul
echo [INFO] 查找并结束占用 8080 端口的进程 ...
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":8080" ^| findstr "LISTENING"') do (
  echo [INFO] 结束 PID %%a
  taskkill /F /PID %%a
)
echo [OK] 完成。