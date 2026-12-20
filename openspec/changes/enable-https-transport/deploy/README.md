# 服务端部署记录：对外 8080 承载 HTTPS

> 2026-12-20 已实施并通过公网验证。对外端口固定 8080（安全组仅放行 8080，其他端口不允许使用）。

## 最终方案

- 后端：`pandora-backend.service` 迁到 `127.0.0.1:18080`（仅本机回环，systemd ExecStart 增 `--server.port=18080 --server.address=127.0.0.1`）。
- Nginx：`listen 8080 ssl` 终止 TLS，反代 `127.0.0.1:18080`；证书 `/etc/nginx/ssl/server.crt`、`server.key`。
- 80 端口网页端 `/api` 反代同步指向 `127.0.0.1:18080`。
- 证书：自签，`subjectAltName=IP:123.56.153.138`，`CA:TRUE`，有效期至 2036-12-17。

## 一键脚本

`deploy/deploy_https_8080.sh`（幂等，带备份到 `/root/pandora_https_backup_<ts>/`）。已在服务器执行：
```bash
bash /root/deploy_https_8080.sh
```

## 自检

```bash
curl -k https://127.0.0.1:8080/api/actuator/health      # 期望 {"status":"UP"}
curl -k https://123.56.153.138:8080/api/actuator/health # 公网期望 200
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1/  # 网页 200
```

## 回滚

```bash
BK=/root/pandora_https_backup_<ts>
cp "$BK"/pandora-backend.service /etc/systemd/system/pandora-backend.service
cp "$BK"/pandora.conf "$BK"/pandora-https.conf /etc/nginx/conf.d/
systemctl daemon-reload && systemctl restart pandora-backend
nginx -t && systemctl reload nginx
```

## 备注

- 私钥 `server.key` 不入仓，仅保留在服务器 `/etc/nginx/ssl/`。
- ECS 仅 2G 内存，建议按需开启 swap。