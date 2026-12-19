@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion
title Pandora 安全测试一键执行
cd /d "%~dp0"

echo ============================================================
echo   Project Pandora 安全测试 - 一键执行
echo   将自动启动后端(若未启动) -^> 执行全部用例 -^> 生成 docx 报告
echo ============================================================
echo.

set "STARTED=0"

rem 检测 8080 是否已有后端在监听
powershell -NoProfile -Command "if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { exit 0 } else { exit 1 }"
if not errorlevel 1 goto running

echo [INFO] 后端未启动，正在启动本地后端...
if not exist "logs" mkdir "logs"
if not exist "cp.txt" python gen_classpath.py
set "STARTED=1"
start "PandoraBackend" cmd /c ""%~dp0run-backend.bat" > "%~dp0logs\backend.log" 2>&1"
call :waithealth
if errorlevel 1 goto end
goto run

:running
echo [OK] 检测到后端已在运行。

:run
echo.
echo [RUN] 执行安全测试用例...
python pandora_secsuite.py
echo.
echo [RUN] 生成本地 Word 报告...
python make_docx_report.py

if "%STARTED%"=="1" (
  echo.
  echo [INFO] 停止本次启动的后端并释放 8080...
  call "%~dp0stop-server.bat"
)

echo.
echo ============================================================
echo [DONE] 全部完成。结果：
echo   - 逐模块记录: test_records\  （00_索引.txt 及 01~10）
echo   - 汇总报告  : security_report.txt
echo   - 原始数据  : results.json
echo   - Word 报告 : Pandora安全测试报告.docx
echo ============================================================
goto end

:waithealth
set /a WAIT=0
:wh
timeout /t 2 /nobreak >nul
set /a WAIT+=1
curl -s -m 3 http://127.0.0.1:8080/api/actuator/health | findstr "UP" >nul
if not errorlevel 1 (
  echo [OK] 后端已就绪。
  exit /b 0
)
if !WAIT! geq 60 (
  echo [ERROR] 后端启动超时，请查看 logs\backend.log
  exit /b 1
)
goto wh

:end
echo.
echo 按任意键退出...
pause >nul
endlocal