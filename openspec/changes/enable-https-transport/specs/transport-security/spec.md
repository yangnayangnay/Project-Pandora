# Transport Security Delta

## ADDED Requirements

### Requirement: 生产传输使用 HTTPS

云端服务端 SHALL 在对外 8080 通过 TLS 提供 API；客户端 SHALL 仅以 `https://` 访问云端地址，禁止明文 HTTP。

#### Scenario: 云端健康检查经 HTTPS 可达
- **WHEN** 客户端或运维访问 `https://123.56.153.138:8080/api/actuator/health`
- **THEN** 在信任自签证书的前提下返回 `{"status":"UP"}`

#### Scenario: 明文地址被拒绝
- **WHEN** 用户在服务器地址配置中提交 `http://` 开头的地址
- **THEN** 归一化判定为非法并拒绝保存（沿用既有 https-only 规则）

### Requirement: 客户端信任自签证书

客户端 SHALL 通过 `network_security_config` 仅对域名 `123.56.153.138` 增加内嵌自签证书为信任锚，并保留系统信任锚用于其它 HTTPS 站点。

#### Scenario: 信任锚作用域限定云端地址
- **WHEN** 客户端访问 `https://123.56.153.138:8080/api/**`
- **THEN** 使用内嵌自签证书校验通过；访问其它 HTTPS 域名仍使用系统信任锚，不受影响

### Requirement: 服务端 TLS 终止与后端回环

服务端 SHALL 由 Nginx 在 8080 终止 TLS 并反代至 `127.0.0.1:18080`；后端仅监听回环端口，网页端 80 的 `/api` 反代亦指向 18080。

#### Scenario: 反代后业务接口可达
- **WHEN** 客户端登录并调用业务接口
- **THEN** 请求经 Nginx（8080）反代到后端 18080，功能与明文直连一致

### Requirement: Web 开发代理与云端协议一致

Web 开发代理 SHALL 将默认模式的 `/api` 请求转发到 `https://123.56.153.138:8080`，仅在该代理中信任项目已有的云端证书，并校验证书及目标 IP。明确选择本地后端时 SHALL 保留 `http://localhost:8080`。

#### Scenario: 管理端通过开发代理访问云端
- **WHEN** 开发服务器收到 `/api/auth/login` 或 `/api/actuator/health`
- **THEN** 保留原路径，以 HTTPS 连接云端，证书校验失败时终止连接，不降级到 HTTP

#### Scenario: 本地后端调试
- **WHEN** 开发者使用 `npm run dev:local`
- **THEN** 代理仅连接本机后端，无需云端证书
