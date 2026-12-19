#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Project Pandora 接口性能冒烟测试
对后端关键只读接口做串行采样，统计响应时间(min/avg/p95/max)、成功率与 QPS。
用途：验证安全修复后接口性能与稳定性未劣化。
目标：http://127.0.0.1:8080/api（本地实例）
输出：perf_report.txt
"""
import os
import time
import statistics
import requests

requests.packages.urllib3.disable_warnings()
BASE = os.environ.get("PANDORA_BASE", "http://127.0.0.1:8080/api").rstrip("/")
LINES = []


def out(s):
    print(s)
    LINES.append(s)


def login(username, password="admin123", client_type="WEB"):
    r = requests.post(BASE + "/auth/login",
                      json={"clientType": client_type, "username": username, "password": password},
                      timeout=10, verify=False)
    return (r.json().get("data") or {}).get("token")


def bench(name, method, path, token=None, n=100, **kw):
    headers = {}
    if token:
        headers["Authorization"] = "Bearer " + token
    lat = []
    ok = 0
    fail = 0
    for _ in range(n):
        t = time.perf_counter()
        try:
            r = requests.request(method, BASE + path, headers=headers, timeout=10, verify=False, **kw)
            dt = (time.perf_counter() - t) * 1000.0
            lat.append(dt)
            if r.status_code < 500:
                ok += 1
            else:
                fail += 1
        except Exception:
            fail += 1
    if not lat:
        out("%-26s n=%d 全部失败" % (name, n))
        return
    lat.sort()
    p95 = lat[max(0, int(len(lat) * 0.95) - 1)]
    total_s = sum(lat) / 1000.0
    qps = len(lat) / total_s if total_s > 0 else 0
    out("%-26s n=%3d 成功率=%5.1f%% min=%6.1fms avg=%6.1fms p95=%6.1fms max=%7.1fms QPS=%4.0f"
        % (name, n, ok / n * 100.0, lat[0], statistics.mean(lat), p95, lat[-1], qps))


def main():
    out("=" * 78)
    out(" Project Pandora 接口性能冒烟报告")
    out(" 目标: " + BASE)
    out(" 时间: " + time.strftime("%Y-%m-%d %H:%M:%S"))
    out("=" * 78)
    at = login("admin0")
    et = login("employee4", "admin123", "WEB")
    out(" 令牌获取: admin=%s employee=%s" % ("OK" if at else "FAIL", "OK" if et else "FAIL"))
    out("-" * 78)
    bench("登录 /auth/login", "POST", "/auth/login", None, 50,
          json={"clientType": "WEB", "username": "admin0", "password": "admin123"})
    bench("用户列表 /user/list", "GET", "/user/list", et, 100)
    bench("日志列表 /log/list", "GET", "/log/list", et, 100)
    bench("任务列表 /task/list", "GET", "/task/list", et, 100)
    bench("CRM任务 /crm/tasks", "GET", "/crm/tasks", et, 100)
    bench("审计列表 /audit/list", "GET", "/audit/list", at, 100)
    bench("个人面板 /user/5/panel", "GET", "/user/5/panel", et, 100)
    out("-" * 78)
    out(" 说明: 串行采样，仅统计 HTTP<500 视为成功；p95 为 95 分位延迟。")
    out("=" * 78)
    with open("perf_report.txt", "w", encoding="utf-8") as f:
        f.write("\n".join(LINES) + "\n")


if __name__ == "__main__":
    main()