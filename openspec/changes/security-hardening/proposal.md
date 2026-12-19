# Proposal

> 事后补录（backfill）：本变更记录 2026-12-19 已实施并通过回归的安全修复，用于补齐 OpenSpec 规格与验收证据，**不作为事前规格**；历史时点如实标注。

## Why

安全测试（见 `security-test-suite` 变更）在 `pandora-backend`、`pandora-web`、`app` 中发现越权访问、输入健壮性、文件上传、传输与客户端配置等风险。需在既有权限与业务规则不变的前提下整改，并使安全测试回归全部通过。

## What Changes

- 越权访问：审批/功能权限接口仅限管理员（`SecurityConfig` 过滤器层 `hasRole("ADMIN")` + `ApprovalController` 方法级 `@PreAuthorize`）；个人面板、任务详情增加归属校验（修复 IDOR）。
- 输入健壮性：`GlobalExceptionHandler` 将缺参/类型转换异常统一返回 400；`AuditService` 分页 page/size 边界收敛（page≥1，1≤size≤100，超限 400）。
- 文件上传：`FileStorageService` 头像增加文件魔数（JPEG/PNG/WEBP）校验。
- 认证：`AuthController` 登录失败计数锁定（10 次/15 分钟）；刷新令牌后同步会话，使新访问令牌立即可用。
- 配置：`application.yml` 关闭 H2 控制台默认、JWT 密钥与 API Key 改环境变量注入（默认 log）；`SecurityConfig` 补充安全响应头（X-Frame-Options/CSP/HSTS）并将 `/uploads/**` 收敛为仅 `/uploads/avatars/**`。
- 客户端：`pandora-web` `auth.js` 令牌改会话级存储；`AndroidManifest` 关闭明文流量；`ServerUrlManager` 强制 https 并去明文默认地址。

## Capabilities

### Modified Capabilities

- `role-permission` 与 `audit`：敏感管理接口仅管理员可访问；越权访问返回 403/404。

### New Capabilities

- `security-hardening`：服务端与客户端安全加固基线（鉴权与归属、输入健壮、上传魔数、认证锁定、传输与配置）。

## Impact

- 修改文件：`pandora-backend`（SecurityConfig、GlobalExceptionHandler、ApprovalController、UserController、TaskController、AuthController、AuditService、FileStorageService、application.yml）、`pandora-web/src/utils/auth.js`、`app`（AndroidManifest.xml、ServerUrlManager.java）。
- 保留既有账号、密码、任务、日志、人员关系与审批规则；数据库仅增量，无破坏性变更。
- 未生成/安装 APK；后端以本地编译产物验证。

- Epic：Epic-5 角色权限（主），兼及 Epic-1 任务、Epic-2 日志
- User Story：`US-SEC-02` 作为安全负责人，我希望修复已发现的安全缺陷并可回归验证，从而保证 Web/Android 共用服务端的安全边界。

## Confirmed

- 2026-12-19 用户要求：根据安全测试问题清单完成修复，跑安全测试与性能测试直至全部通过，并提交仓库。
- 已确认：审批与功能权限接口仅管理员访问（默认 ADMIN）。
- 已确认：修复与既有业务规则不冲突，数据库仅增量。

## Open Questions

- `/approval/**`、`/permission/function/**` 是否允许“在职创始人(FOUNDER)”访问？当前按仅 ADMIN，待确认。
- 个人面板/任务详情是否允许上级（DEPT_HEAD/FOUNDER）查看下属？当前按“本人或 ADMIN”，待确认。
- `CLIENT-04` 彻底方案（HttpOnly Cookie）、`SERVER-02` 生产 HTTPS 需前端联调与运维部署。