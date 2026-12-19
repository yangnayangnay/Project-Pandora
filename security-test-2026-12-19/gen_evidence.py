#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""生成“截图取证_文本证据.txt”：抓取关键接口响应，作为报告第八节截图的文本佐证。"""
import os
import time
import requests

requests.packages.urllib3.disable_warnings()
BASE = os.environ.get("PANDORA_BASE", "https://127.0.0.1:8080/api").rstrip("/")
LINES = []


def login(u, p="admin123", ct="WEB"):
    r = requests.post(BASE + "/auth/login",
                      json={"clientType": ct, "username": u, "password": p}, verify=False, timeout=10)
    j = r.json()
    return (j.get("data") or {}).get("token")


def show(title, method, path, token=None, params=None):
    h = {"Authorization": "Bearer " + token} if token else {}
    r = requests.request(method, BASE + path, headers=h, params=params, verify=False, timeout=10)
    body = r.text.replace("\n", " ")[:220]
    block = "[%s] %s %s\n    -> HTTP %s\n    -> body: %s\n" % (title, method, path, r.status_code, body)
    print(block)
    LINES.append(block)


def main():
    LINES.append("Project Pandora 安全测试 —— 截图取证文本证据")
    LINES.append("=" * 66)
    LINES.append("时间: " + time.strftime("%Y-%m-%d %H:%M:%S"))
    LINES.append("目标: " + BASE)
    LINES.append("-" * 66)
    show("图2 健康检查", "GET", "/actuator/health")
    et = login("employee4", "admin123", "WEB")
    at = login("admin0")
    show("图3 越权拦截-审批列表", "GET", "/approval/pending", et)
    show("图4 水平越权-他人面板", "GET", "/user/6/panel", et)
    show("图5a 类型注入参数", "GET", "/user/list", et, {"departmentId": "1 OR 1=1"})
    show("图5b 分页超限 size", "GET", "/audit/list", at, {"size": "999999"})
    LINES.append("-" * 66)
    with open("截图取证_文本证据.txt", "w", encoding="utf-8") as f:
        f.write("\n".join(LINES) + "\n")
    print("已生成 截图取证_文本证据.txt")


if __name__ == "__main__":
    main()