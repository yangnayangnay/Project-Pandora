# Security Hardening Delta

## ADDED Requirements

### Requirement: Administrative interfaces are admin-only

审批与功能权限配置接口 SHALL 仅允许管理员（ADMIN）访问；非管理员 SHALL 收到 403，且拦截 SHALL 发生在参数绑定之前。

#### Scenario: Employee calls approval endpoint
- **WHEN** 员工令牌请求 `GET /approval/pending` 或 `POST /approval/approve/{id}`
- **THEN** 服务端返回 403，且不进入业务逻辑

#### Scenario: Employee calls function permission config
- **WHEN** 员工令牌请求 `GET /permission/function/subjects`
- **THEN** 返回 403（不再 500）

### Requirement: Ownership check prevents IDOR

个人面板与任务详情接口 SHALL 校验资源归属；非本人且非管理员 SHALL 收到 404。

#### Scenario: Employee reads another user's panel
- **WHEN** 员工请求 `GET /user/{otherId}/panel`
- **THEN** 返回 404

#### Scenario: Employee reads an unrelated task
- **WHEN** 员工请求 `GET /task/{id}` 且既非负责人、派发人也非参与人
- **THEN** 返回 404

### Requirement: Robust input handling

缺参/类型转换异常与非法分页 SHALL 返回 400；分页 size SHALL 限制在 1..100。

#### Scenario: Type injection and oversized page size
- **WHEN** `departmentId` 传入 `1 OR 1=1` 或 `size=999999`
- **THEN** 返回 400，且不产生 500

### Requirement: Upload magic-byte validation

头像上传 SHALL 校验文件魔数（JPEG/PNG/WEBP）；伪造 Content-Type 的非图片内容 SHALL 被拒绝。

#### Scenario: Fake image content
- **WHEN** 上传声明 `image/png` 但内容非图片
- **THEN** 返回 400

### Requirement: Authentication hardening

系统 SHALL 对连续登录失败计数并临时锁定；刷新令牌后签发的新访问令牌 SHALL 立即可用。

#### Scenario: Brute-force lockout
- **WHEN** 同一账号连续错误口令达到阈值
- **THEN** 后续登录被拒并提示锁定

#### Scenario: Refresh yields a usable token
- **WHEN** 使用有效的刷新令牌获取新的访问令牌
- **THEN** 新令牌可直接访问受保护接口

### Requirement: Secure defaults and client hardening

生产默认 SHALL 关闭 H2 控制台、密钥经环境变量注入、启用安全响应头；Android SHALL 禁用明文流量并强制 https；Web 令牌 SHALL 不以长期 localStorage 持久化。

#### Scenario: Configuration and client checks
- **WHEN** 复核配置与客户端源码
- **THEN** 无明文默认密钥、H2 默认关闭、安全响应头齐全、Android 无明文流量、Web 未使用 localStorage 存储令牌