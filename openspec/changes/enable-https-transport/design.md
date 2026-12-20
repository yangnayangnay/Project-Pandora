# Design

## 目标

在不改动后端业务代码的前提下，让对外 `8080` 提供 HTTPS，使当前 APK 恢复可连接，并把「明文直连」升级为「加密传输」。受安全组仅放行 8080 的约束，对外端口固定为 8080。

## 拓扑

```
Android App --https(8080, 自签证书, IP SAN)--> Nginx(ECS) --http(127.0.0.1:18080)--> pandora-backend
         网页端 --http(80)--> Nginx(ECS)  --http(127.0.0.1:18080)--> pandora-backend
                                              └─ context-path: /api
```

- 后端只监听本机回环 `127.0.0.1:18080`（明文），由 Nginx 终止 TLS 并反代；后端代码零改动。
- 对外只暴露 8080（HTTPS）、80（网页）。18080 为本地回环，不经安全组，不受“端口限制”影响。

## 关键决策

| 决策 | 取值 | 理由 |
|---|---|---|
| 实现路线 | Nginx 反代 + 后端迁移 18080 | 后端代码零改动、TLS 由 Nginx 统一管理、证书复用、易回滚 |
| 对外端口 | 8080 | 安全组仅放行 8080，用户确认其他端口不允许使用 |
| 后端端口 | 127.0.0.1:18080 | 让出 8080 给 Nginx；仅回环，安全 |
| 证书 | 自签，`subjectAltName=IP:123.56.153.138`，`basicConstraints=CA:TRUE`，10 年 | 纯公网 IP 无域名，无法签发受信任 DV 证书；CA:TRUE 使其可同时作服务器证书与客户端信任锚 |
| 客户端信任 | `network_security_config` 仅对 `123.56.153.138` 增加内嵌证书 | minSdk=24/targetSdk=36 下 App 不信任用户 CA，必须内嵌；作用域限定该 IP |
| 明文策略 | 保持 `usesCleartextTraffic=false` + https-only 归一化 | 与 B 契合，安全不回退 |

## 实施步骤（deploy/deploy_https_8080.sh 已执行）

1. 备份 unit 与 nginx 配置到 `/root/pandora_https_backup_<ts>/`。
2. unit ExecStart 增 `--server.port=18080 --server.address=127.0.0.1`，daemon-reload、重启后端，等待 `127.0.0.1:18080` health=UP。
3. `pandora.conf` 两处 `proxy_pass` 8080→18080。
4. `pandora-https.conf` `listen 8443 ssl → 8080 ssl`，反代 18080。
5. `nginx -t` 通过后 reload。
6. 本机与公网验证。

## 证书与私钥

- `server.crt`（公钥）内嵌 `app/src/main/res/raw/server_cert.pem`；同时部署到 `/etc/nginx/ssl/server.crt`。
- `server.key`（私钥）不入仓；部署到 `/etc/nginx/ssl/server.key`（600）。
- 有效期 10 年（至 2036-12-17）；过期或更换需重签并重新发版。

## 验证

- 服务端本机：`curl -k https://127.0.0.1:8080/api/actuator/health` = UP；`http://127.0.0.1/` = 200。
- 公网：`curl -k https://123.56.153.138:8080/api/actuator/health` = 200；明文 http 打 8080 返回 400。
- 客户端：真机登录，请求走 8080 且证书校验通过；`https://` 保存成功、`http://` 被拒。
- 构建：仅 Java/资源编译（`compileDebugJavaWithJavac`），不生成/安装 APK。

## 回滚

- 恢复 `/root/pandora_https_backup_<ts>/` 下 unit 与 nginx 配置；`systemctl daemon-reload && systemctl restart pandora-backend`；`nginx -t && systemctl reload nginx`。

## 风险

- 自签证书需随证书更新重发客户端；换 IP 需同步默认地址与信任域。
- ECS 仅 2G 内存，部署 Nginx 后建议按需开启 swap。