@echo off
REM 后端启动内层脚本：在 pandora-backend 目录下用 CLASSPATH 环境变量启动 Spring Boot。
REM 使用 set /p 从 cp.txt 读取 classpath，规避 Windows 命令行长度限制。
chcp 65001 >nul
cd /d "%~dp0..\pandora-backend"
if not exist "%~dp0cp.txt" (
  python "%~dp0gen_classpath.py"
)
set /p CLASSPATH=<"%~dp0cp.txt"
java com.pandora.backend.PandoraBackendApplication