# Tasks

## 1. 服务端（已完成，见 deploy/deploy_https_8080.sh）

- [x] 1.1 后端迁移到 `127.0.0.1:18080`（systemd ExecStart 增端口参数，已重启生效）。
- [x] 1.2 Nginx 在 `8080` 终止 TLS，反代 `127.0.0.1:18080`。
- [x] 1.3 80 端口网页端 `/api` 反代目标同步改 `127.0.0.1:18080`。
- [x] 1.4 自签证书（IP SAN=123.56.153.138）部署到 `/etc/nginx/ssl/`。
- [x] 1.5 公网自检 `https://123.56.153.138:8080/api/actuator/health` = 200（明文 http 打 8080 = 400）。

## 2. 客户端信任与地址

- [x] 2.1 新增 `res/raw/server_cert.pem`（内嵌自签证书）。
- [x] 2.2 新增 `res/xml/network_security_config.xml`（仅对 123.56.153.138 追加内嵌信任锚）。
- [x] 2.3 `AndroidManifest.xml` 增加 `android:networkSecurityConfig`。
- [x] 2.4 `ServerUrlManager.java` 默认地址 `https://123.56.153.138:8080/api/`。
- [x] 2.5 `strings.xml` 默认地址说明与 https/8080 对齐。

## 3. 验证与收尾

- [x] 3.1 资源与 Java 编译通过（`compileDebugJavaWithJavac`，不打包 APK）。
- [x] 3.2 `openspec validate enable-https-transport` 通过。
- [ ] 3.3 真机登录联调确认可连接。

## 4. Web 管理端登录 400 回归修复

用户要求解决管理端登录 400。云端已启用 TLS，Vite 仍用 HTTP 访问同一端口，导致请求被 Nginx 拒绝。沿用既有登录字段及本地调试模式，不改服务器。

- [x] 4.1 将 Vite 云端代理和启动提示改为 HTTPS，复用项目证书并保留校验。
- [x] 4.2 验证经代理的健康检查、登录路由、本地模式与 Web 构建。

验证记录

- 3000 和临时 3001 的 `/api/actuator/health` 均返回 HTTP 200 和 `UP`。
- 3000 登录页返回 HTTP 200。向 `/api/auth/login` 提交空 JSON 对象收到后端预期的 JSON 业务错误 4003「缺少必填字段」，确认请求已到达登录接口。未使用账号密码，未验收登录成功后的流程。
- Vite 本地模式配置解析为 `http://localhost:8080`，未设置云端证书代理。Web 构建和 OpenSpec 严格校验通过。
