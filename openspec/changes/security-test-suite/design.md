# Design

## 测试策略

- 黑盒接口测试为主：对运行中的后端（`http://127.0.0.1:8080/api`）发送真实 HTTP 请求，覆盖 Web 与 Android 共用的认证、权限、数据、上传接口；另对云服务器 `123.56.153.138:8080` 健康接口做只读连通性探测，体现服务器维度。
- 客户端静态审查为辅：扫描 Web 令牌存储、Android 明文与地址、JWT 密钥、H2 控制台、API Key 等配置项。
- 判定：PASS 符合安全预期；FAIL 存在缺陷；OBSERVE 灰区待确认；FIND 静态配置风险；SKIP 前置不足。

## 模块与用例（10 模块 / 74 条）

- AUTH 身份认证、SESSION 会话与令牌、AUTHZ 越权访问（垂直 + 水平 IDOR）、SQLI SQL 注入、UPLOAD 文件上传下载、PASSWORD 密码与账号、DATA 敏感数据、INPUT 输入校验、SERVER 传输与服务器配置、CLIENT 客户端配置安全。

## 环境搭建

- 后端以本地已编译产物 `pandora-backend/target/classes` 加本地 Maven 仓库依赖启动；`gen_classpath.py` 生成去重后 classpath（同一构件保留最高版本，规避 slf4j-api 1.7.x 与 logback 冲突）。
- 使用 `CLASSPATH` 环境变量（正斜杠 + 分号）而非 `java @argfile`，规避 Windows 反斜杠转义导致的路径损坏。

## 记录与报告

- 运行后按模块写 `test_records/NN_模块名.txt`（含编号/名称/输入类别/风险/输入/预期/实际/HTTP/时间）并生成 `00_索引.txt`；另写 `results.json` 与 `security_report.txt`。
- `make_docx_report.py` 读取 `results.json` 生成 `Pandora安全测试报告.docx`（概述、范围、环境、汇总表、逐模块明细表、缺陷清单+整改建议、结论、附录）。所有条目均可回溯到本地记录。

## 数据安全与副作用控制

- 登录/越权测试以只读为主；审批通过与任务写入探测使用不存在的目标 id；上传用例聚焦拒绝路径；登出用例置于最后。
- 并发单点登录测试在两次登录之间间隔 >1 秒，避免同秒生成本完全相同的 JWT 而误判。

## 风险

- 全量 `.m2` classpath 依赖版本可能与生产不一致，结论针对本地测试库与依赖组合。
- 部分 OBSERVE 判定需业务规则确认，在报告 Open Questions 标注，不臆断为需求。