# Proposal

> 事前规格：本变更记录 2026-12-20 用户确认「走 B（服务端 HTTPS）」后的传输层升级方案；方案与验收场景先于实施建立，非事后补录。

## Why

当前 APK 无法连接服务器。根因是协议不匹配：

- 客户端默认地址为 `https://123.56.153.138:8080/api/`（`ServerUrlManager.java:35,37`）。
- 云端 `123.56.153.138` 的 8080 为明文 HTTP，`application.yml` 未配置 `server.ssl`（无 TLS）。
- 实测：`https://123.56.153.138:8080/api/actuator/health` TLS 握手失败；`http://123.56.153.138:8080/api/actuator/health` 返回 `200 {"status":"UP"}`。

即服务器在线，但客户端用 HTTPS 去连一个只提供 HTTP 的端口，每个请求都在 TLS 阶段失败。本变更延续 `security-hardening` 中未完成的 `SERVER-02`（生产 HTTPS 需运维部署）。

## What Changes

用户确认：**沿用 8080，其他端口不允许使用**。故对外仍只暴露 8080，由 8080 承载 HTTPS。

- **服务端（后端代码不改，仅运行参数与 Nginx 配置）**：
  - 后端 `pandora-backend.service` 迁移到 `127.0.0.1:18080`（systemd ExecStart 增 `--server.port=18080 --server.address=127.0.0.1`，仅本机回环、不经安全组）。
  - Nginx 在 `8080` 终止 TLS（自签证书，`subjectAltName=IP:123.56.153.138`）并反代 `127.0.0.1:18080`。
  - 80 端口网页端 `/api` 反代目标同步改为 `127.0.0.1:18080`。
- **客户端**：新增内嵌自签证书作为信任锚（`network_security_config` 仅对 `123.56.153.138`）；默认地址为 `https://123.56.153.138:8080/api/`；保持既有「仅 https、禁止明文」策略。
- **文案**：`strings.xml` 默认地址说明与 https/8080 一致。

## Capabilities

### New Capabilities

- `transport-security`：生产传输 HTTPS——服务端 TLS 终止（Nginx 8080 反代 18080）+ 客户端自签证书信任锚 + 明文禁用。

## Impact

- 服务端：`/etc/systemd/system/pandora-backend.service`（端口参数）、`/etc/nginx/conf.d/pandora.conf`、`/etc/nginx/conf.d/pandora-https.conf`、`/etc/nginx/ssl/server.{crt,key}`；`pandora-backend` 源码不改。
- 客户端文件：`AndroidManifest.xml`、`res/xml/network_security_config.xml`（新增）、`res/raw/server_cert.pem`（新增）、`ServerUrlManager.java`、`res/values/strings.xml`。
- 私钥不入仓（`server.crt` 公钥入仓无害，`server.key` 仅本机临时目录并须上传服务器）；自签证书有效期至 2036-12-17，换 IP/换证书需重新发客户端。
- 不改打包/安装流程；以 Java/资源编译验证，不生成/安装 APK。
- 后端迁移需重启一次（约数秒~十几秒中断），已备份可回滚。

## Confirmed

- 2026-12-20 用户确认：按业界常规走 B（服务端 HTTPS），授权自主决定实现方式，并要求使用 OpenSpec 记录。
- 2026-12-20 用户确认：沿用 8080（其他端口不允许使用），故 8080 承载 HTTPS、后端移回环 18080。

## Open Questions

- 无（服务端已由智能体通过 SSH 部署并公网验证 200）。