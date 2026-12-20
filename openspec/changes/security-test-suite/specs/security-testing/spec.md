# Security Testing Delta

## ADDED Requirements

### Requirement: Security test coverage
The security test suite SHALL cover the shared server-side security boundaries used by the Web and Android clients across ten modules: identity authentication, session and token, unauthorized access (vertical and horizontal/IDOR), SQL injection, file upload/download, password and account, sensitive data leakage, input validation, server/transport configuration, and client-side configuration.

#### Scenario: Identity, session and password
- **WHEN** the suite validates authentication, session and password handling
- **THEN** it exercises missing/tampered/forged tokens, algorithm confusion, refresh-token misuse, concurrent single-sign-on, wrong/empty/overlong credentials, brute-force resistance, weak-password registration and password-change permissions

#### Scenario: Authorization and injection
- **WHEN** a lowest-privilege employee token calls administrative interfaces or accesses other users' resources, or injection payloads reach login/list/filter/keyword inputs
- **THEN** each case asserts whether the server returns 403/404 or exposes data, and asserts no authentication bypass, result-set expansion, or SQL error leakage

#### Scenario: Upload, data, input and configuration
- **WHEN** the suite validates uploads, data exposure, input validation and configuration
- **THEN** it exercises file type/size/magic-byte/path-traversal handling, password-hash and ID-card exposure, pagination bounds, XSS reflection, cloud-server connectivity, HTTP plaintext, Actuator/H2 console exposure, CORS, security headers and API-key mode

### Requirement: Per-module textual records
The suite SHALL persist every test record as locally readable text, split into separate files per module, and SHALL also persist a machine-readable results file.

#### Scenario: Records are traceable locally
- **WHEN** the suite finishes a run
- **THEN** it writes one txt per module under test_records/ plus an index, a results.json with full fields, and a summary security_report.txt, so that every item in the Word report can be traced to a local file

### Requirement: Word report reproducibility
The suite SHALL produce a Word (.docx) test report generated from the local results file, including overview, scope, environment, summary tables, per-module detail tables, a prioritized issue list with remediation suggestions, and conclusions.

#### Scenario: Report reflects only recorded results
- **WHEN** the Word report is generated
- **THEN** all of its items come from results.json / test_records produced by an actual run, and no result is reported without a local record

### Requirement: One-click execution
The suite SHALL provide a one-click starter that starts the backend if needed, runs all cases, generates the Word report, and releases the port it started.

#### Scenario: Backend not running
- **WHEN** the starter detects port 8080 is free
- **THEN** it generates the classpath, launches the backend, waits for health UP, runs the cases, generates the docx, and stops the backend it started

### Requirement: Non-destructive and honest reporting
The suite SHALL avoid corrupting real data while proving behavior, and SHALL report every discovered issue including high-risk defects without omission.

#### Scenario: Write-endpoint probing and logout ordering
- **WHEN** the suite probes write interfaces or validates logout
- **THEN** it uses non-existent target identifiers or minimal-side-effect inputs, performs logout-dependent cases last, and records all FAIL/OBSERVE/FIND findings in the report with remediation guidance
### Requirement: Device runtime security testing
客户端运行时安全（真机/模拟器）SHALL 作为安全测试的一部分，验证证书信任、仅 https、登录与角色拒绝策略，并如实记录因账户数据限制而跳过的用例。

#### Scenario: On-device TLS trust and login rejection
- **WHEN** the APK（内嵌自签证书，默认 https:8080）在 Android 设备/模拟器上运行
- **THEN** 验证经 https 的请求成功（证书信任生效，非 SSL 握手失败）、错误口令被拒且无令牌、管理员账号禁止 App 登录、明文传输被配置禁止；需登录后取令牌的用例若因缺少云端有效员工账号无法执行，则记为 SKIP 并说明原因