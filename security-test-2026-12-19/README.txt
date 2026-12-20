================================================================================
Project Pandora 安全测试任务  —  说明（README）
================================================================================
任务：针对本项目 Web 端与 Android 端（共用 pandora-backend，后端部署于阿里云 ECS
      123.56.153.138:8080），设计并执行安全测试（身份认证、越权访问、SQL 注入、
      文件上传，并据项目类型扩展多项），生成分模块 txt 记录与 docx 报告。
      所有生成文件均位于本文件夹。

一、目录内容
--------------------------------------------------------------------------------
  安全测试方案.txt             方案：概述/范围/风险分级/逐条用例/端点清单
  pandora_secsuite.py          测试执行脚本（10 模块 74 条用例；输出分模块 txt、results.json、汇总报告）
  make_docx_report.py          由 results.json 生成本地 Word 报告
  start.bat                    一键：启动后端→执行用例→生成 docx→释放端口
  start-server.bat             单独启动后端（后台）
  run-backend.bat              后端启动内层脚本
  stop-server.bat              停止占用 8080 的后端进程
  run_security_test.bat        单独执行安全测试（需后端已启动）
  gen_classpath.py             生成后端运行 classpath（cp.txt）
  analyze_dups.py              辅助：分析 .m2 重复构件
  cp.txt                       生成的运行时 classpath
  Pandora安全测试报告.docx     Word 测试报告（由 make_docx_report.py 生成）
  security_report.txt          汇总报告（由 pandora_secsuite.py 生成）
  results.json                 原始结构化结果（由 pandora_secsuite.py 生成）
  test_records\                按模块拆分的测试记录
      00_索引.txt
      01_身份认证.txt           02_会话与令牌安全.txt      03_越权访问控制.txt
      04_SQL注入防护.txt        05_文件上传与下载安全.txt  06_密码与账号安全.txt
      07_敏感数据与信息泄露.txt 08_输入校验与健壮性.txt    09_传输、配置与服务器安全.txt
      10_客户端配置安全(Web_Android).txt
  logs\backend.log             后端运行日志

二、测试环境
--------------------------------------------------------------------------------
  后端：pandora-backend（Spring Boot 3.2 + Java 17 + JdbcTemplate + H2 + JWT）
  本地地址：http://127.0.0.1:8080/api      健康：/actuator/health
  云服务器：http://123.56.153.138:8080/api（阿里云 ECS，nginx 80 托管 Web）
  测试账号（种子数据，口令 admin123）：
     ADMIN    : admin0    （Web 登录，userId=1）
     EMPLOYEE : employee4 （App 登录，employeeNo=employee4，userId=5）

三、一键执行（推荐）
--------------------------------------------------------------------------------
  双击 start.bat：自动检测/启动后端 → 运行全部用例 → 生成 docx 报告 → 释放端口。
  结果：test_records\ 各 txt、security_report.txt、results.json、Pandora安全测试报告.docx

四、分步执行
--------------------------------------------------------------------------------
  1) start-server.bat     （等待日志出现 Started PandoraBackendApplication）
  2) python pandora_secsuite.py       生成分模块 txt / results.json / security_report.txt
  3) python make_docx_report.py       生成 Pandora安全测试报告.docx
  4) stop-server.bat      （停止后端）

五、结果判定
--------------------------------------------------------------------------------
  PASS=符合安全预期；FAIL=存在安全缺陷；OBSERVE=灰区需业务确认；
  FIND=静态配置风险；SKIP=前置条件不足。

六、OpenSpec
--------------------------------------------------------------------------------
  openspec/changes/security-test-suite/（proposal/design/tasks/specs/security-testing），
  已 openspec validate 通过；仅记录测试资产，不改动产品运行代码。

七、说明
--------------------------------------------------------------------------------
  测试对本地同源代码实例执行，与云服务器同源；仅对云服务器健康接口做只读探测。
  本次已发现的越权等缺陷均如实记录于报告与各模块 txt，可本地复现。

--------------------------------------------------------------------------------
八、客户端运行时（真机/模拟器）测试（2026-12-20 补充）
--------------------------------------------------------------------------------
  新增模块 11：test_records\11_客户端运行时安全(真机_模拟器).txt
  设备：Android 模拟器 pandora36（Android 16 / API 36，x86_64），emulator-5554
  被测 APK：app-debug.apk（内嵌自签证书，默认地址 https://123.56.153.138:8080/api/）
  方式：adb + uiautomator + logcat + 截图（test_records/device_screenshots/）
  说明：云端服务器已升级为 8080 HTTPS（Nginx TLS 自签 → 后端 127.0.0.1:18080）。
        本模块在模拟器 App 内用有效员工账号 000004/admin123 验证：证书信任、成功登录、
        错误口令/管理员越权拒绝、明文禁止、令牌加密存储、退出登录令牌清除，共 7 项 PASS。
================================================================================