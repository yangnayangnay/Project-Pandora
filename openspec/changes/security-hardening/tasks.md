# Tasks

> 事后补录：以下任务均已于 2026-12-19 完成并回归通过。

## 1. 越权与鉴权（Epic-5）

- [x] 1.1 `SecurityConfig` 对 `/permission/function/**`、`/approval/**` 配置 `hasRole("ADMIN")`。（30 分钟）
- [x] 1.2 `ApprovalController` 加类级 `@PreAuthorize("hasRole('ADMIN')")` 双保险。（15 分钟）
- [x] 1.3 `UserController.getUserPanel` 增加本人/管理员归属校验。（30 分钟）
- [x] 1.4 `TaskController.getTask` 增加责任人/派发人/负责人/管理员归属校验。（45 分钟）

## 2. 输入健壮性与上传

- [x] 2.1 `GlobalExceptionHandler` 缺参/类型转换异常 → 400。（30 分钟）
- [x] 2.2 `AuditService` 分页 page/size 边界收敛。（30 分钟）
- [x] 2.3 `FileStorageService` 头像文件魔数校验。（45 分钟）

## 3. 认证

- [x] 3.1 `AuthController` 登录失败计数锁定（10 次/15 分钟）。（60 分钟）
- [x] 3.2 `AuthController.refresh` 同步会话使新令牌可用。（30 分钟）

## 4. 配置与客户端

- [x] 4.1 `application.yml`：H2 默认关闭、JWT/API Key 环境变量、api-key 默认 log。（30 分钟）
- [x] 4.2 `SecurityConfig` 安全响应头 + 收敛 `/uploads` 放行。（30 分钟）
- [x] 4.3 `pandora-web` `auth.js` 令牌会话级存储；Android 关闭明文、`ServerUrlManager` 强制 https。（45 分钟）

## 5. 验证与交付

- [x] 5.1 javac `-parameters` 全量编译通过；后端启动健康 UP。（45 分钟）
- [x] 5.2 安全测试回归 74/74 PASS（HTTPS）；性能冒烟 100%。（60 分钟）
- [x] 5.3 更新测试报告与截图取证；提交并推送仓库。（45 分钟）