#!/usr/bin/env bash
# 将对外 8080 切换为 HTTPS：后端迁到 127.0.0.1:18080，Nginx 在 8080 终止 TLS。
# 幂等、带备份；失败可用 /root/pandora_https_backup_* 回滚。
set -uo pipefail

TS=$(date +%Y%m%d%H%M%S)
BK="/root/pandora_https_backup_$TS"
mkdir -p "$BK"

echo "[1/7] 备份到 $BK"
cp -a /etc/systemd/system/pandora-backend.service "$BK"/ 2>/dev/null || true
cp -a /etc/nginx/conf.d/pandora.conf "$BK"/ 2>/dev/null || true
cp -a /etc/nginx/conf.d/pandora-https.conf "$BK"/ 2>/dev/null || true
ls -l "$BK"

echo "[2/7] 后端迁移到 127.0.0.1:18080"
UNIT=/etc/systemd/system/pandora-backend.service
sed -i -E 's/ --server\.port=[0-9]+//g; s/ --server\.address=[^ ]+//g' "$UNIT"
sed -i -E '/^ExecStart=/ s#$# --server.port=18080 --server.address=127.0.0.1#' "$UNIT"
grep -n '^ExecStart=' "$UNIT"

echo "[3/7] 重启后端并等待就绪"
systemctl daemon-reload
systemctl restart pandora-backend
for i in $(seq 1 30); do
  if curl -sf -m2 http://127.0.0.1:18080/api/actuator/health >/dev/null 2>&1; then
    echo "后端 18080 已就绪(第 ${i} 次探测)"
    break
  fi
  sleep 2
done
echo -n "health18080: "; curl -s -m3 http://127.0.0.1:18080/api/actuator/health; echo
ss -lntp | grep -E ':8080|:18080' || true

echo "[4/7] Nginx 反代目标改 18080"
sed -i 's#http://127.0.0.1:8080#http://127.0.0.1:18080#g' /etc/nginx/conf.d/pandora.conf
grep -nE 'proxy_pass' /etc/nginx/conf.d/pandora.conf

echo "[5/7] 8080 端口切 SSL"
sed -i -E 's/^([[:space:]]*)listen[[:space:]]+8443[[:space:]]+ssl;/\1listen 8080 ssl;/' /etc/nginx/conf.d/pandora-https.conf
sed -i 's#http://127.0.0.1:8080#http://127.0.0.1:18080#g' /etc/nginx/conf.d/pandora-https.conf
grep -nE 'listen|proxy_pass' /etc/nginx/conf.d/pandora-https.conf

echo "[6/7] 校验并 reload Nginx"
if nginx -t; then
  systemctl reload nginx && echo "nginx reloaded"
else
  echo "nginx -t 失败，未 reload"
fi
sleep 1

echo "[7/7] 本机验证"
echo -n "https8080: "; curl -sk -m5 https://127.0.0.1:8080/api/actuator/health; echo
echo -n "web80: "; curl -s -m5 -o /dev/null -w '%{http_code}\n' http://127.0.0.1/
echo "DONE (备份目录: $BK)"