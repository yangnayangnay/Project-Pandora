# Design

## 目标

在不改变既有业务规则前提下，关闭安全测试发现的高危越权、输入异常、上传弱校验与不安全默认配置。

## 关键设计

1. **鉴权前置**：`SecurityConfig` 对 `/permission/function/**`、`/approval/**` 配置 `hasRole("ADMIN")`，在过滤器层先于参数绑定拦截并返回 403；`ApprovalController` 类级 `@PreAuthorize` 双保险。
2. **归属校验（IDOR）**：`UserController.getUserPanel` 非 ADMIN 且非本人 → `USER_NOT_FOUND`(404)；`TaskController.getTask` 校验 `assignee_id`/`dispatcher_id`/`task_assignees`/ADMIN，否则 404。
3. **异常归一**：`GlobalExceptionHandler` 增 `MissingServletRequestParameterException`/`MethodArgumentTypeMismatchException` → 400。
4. **分页边界**：`AuditService.queryAuditLogs` 入口 `page=max(1)`、`size∈[1,100]`，超限 `BAD_REQUEST`。
5. **上传魔数**：`FileStorageService.storeAvatar` 读前 12 字节校验 JPEG(FFD8FF)/PNG(89504E47)/WEBP(RIFF..WEBP)，不符返回 400。
6. **认证**：`AuthController` 用内存 `ConcurrentHashMap` 记录失败计数，≥10 次锁定 15 分钟（403 含“锁定”）；`refresh` 生成新 token 后 `sessionStore.put` 同步会话。
7. **配置**：`application.yml` `h2.console` 默认 false、`jwt.secret=${JWT_SECRET:...}`、`api-key` 默认 log；`SecurityConfig.headers` 增 CSP/HSTS/Content-Type-Options、`frameOptions SAMEORIGIN`，`/uploads/**`→`/uploads/avatars/**`。
8. **客户端**：`auth.js` `localStorage`→`sessionStorage`；`AndroidManifest` `usesCleartextTraffic=false`；`ServerUrlManager` 默认 https 且仅接受 https。

## 影响与回退

- 兼容性：仅收紧安全边界，正常授权路径不变；密钥/API Key 走环境变量，缺省值仅本地开发可用。
- 回退：各改动相互独立，可按文件回退；配置项均可用环境变量覆盖。

## 验证

- javac 全量编译（`-parameters`）通过；后端 HTTPS 启动健康 UP；安全测试 74/74 PASS；性能冒烟 7 类接口 100% 成功。