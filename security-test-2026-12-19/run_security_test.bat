@echo off
REM 一键执行安全测试（需后端已启动）
chcp 65001 >nul
cd /d "%~dp0"
python security_test.py
echo.
echo [DONE] 退出码 %errorlevel% （1=存在高危未通过项，0=无高危未通过项，2=后端不可用）
echo [OUT] 结果: results.json  报告: security_report.txt
pause