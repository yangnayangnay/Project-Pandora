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