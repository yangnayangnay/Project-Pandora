#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Project Pandora 安全测试执行脚本（v2 · 扩展版）
覆盖模块：AUTH 身份认证 / SESSION 会话与令牌 / AUTHZ 越权访问 / SQLI SQL注入 /
UPLOAD 文件上传下载 / PASSWORD 密码与账号 / DATA 敏感数据与信息泄露 /
INPUT 输入校验 / SERVER 传输与服务器配置 / CLIENT 客户端配置安全
被测对象：pandora-backend（本地实例，与云服务器 123.56.153.138 同源代码）
输出：results.json、test_records/*.txt、security_report.txt
依赖：requests
"""
import os
import sys
import json
import time
import hmac
import hashlib
import base64
import datetime

import requests

requests.packages.urllib3.disable_warnings()

BASE = os.environ.get("PANDORA_BASE", "http://127.0.0.1:8080/api").rstrip("/")
HOST = BASE[:-4] if BASE.endswith("/api") else BASE
CLOUD = "http://123.56.153.138:8080/api"
HERE = os.path.dirname(os.path.abspath(__file__))
PROJ = os.path.dirname(HERE)
REC_DIR = os.path.join(HERE, "test_records")

ADMIN_USER, EMP_USER, PWD = "admin0", "employee4", "admin123"
JWT_SECRET = "pandora-secret-key-2026-please-change-in-production-environment"

CTX = {}
RESULTS = []

MODULES = [
    ("AUTH", "身份认证"),
    ("SESSION", "会话与令牌安全"),
    ("AUTHZ", "越权访问控制"),
    ("SQLI", "SQL注入防护"),
    ("UPLOAD", "文件上传与下载安全"),
    ("PASSWORD", "密码与账号安全"),
    ("DATA", "敏感数据与信息泄露"),
    ("INPUT", "输入校验与健壮性"),
    ("SERVER", "传输、配置与服务器安全"),
    ("CLIENT", "客户端配置安全(Web/Android)"),
]
MODULE_ORDER = {k: i for i, (k, _) in enumerate(MODULES)}


def call(method, path, token=None, **kw):
    headers = kw.pop("headers", {}) or {}
    if token:
        headers["Authorization"] = "Bearer " + token
    return requests.request(method, BASE + path, headers=headers, timeout=25, verify=False, **kw)


def bj(resp):
    try:
        return resp.json()
    except Exception:
        return {}


def code_of(resp):
    j = bj(resp)
    c = j.get("code")
    return c if c is not None else resp.status_code


def msg_of(resp):
    return bj(resp).get("message", "") or ""


def login(username=None, password=PWD, client_type="WEB", employee_no=None):
    payload = {"clientType": client_type, "password": password}
    if employee_no is not None:
        payload["employeeNo"] = employee_no
    else:
        payload["username"] = username
    return call("POST", "/auth/login", json=payload)


def tok(resp):
    return (bj(resp).get("data") or {}).get("token")


def b64d(seg):
    seg += "=" * (-len(seg) % 4)
    return base64.urlsafe_b64decode(seg.encode())


def b64e(raw):
    return base64.urlsafe_b64encode(raw).decode().rstrip("=")


SQL_MARKERS = ["SQLException", "JdbcSQL", "Syntax error", "org.h2", "java.sql", "BadSqlGrammar"]
STACK_MARKERS = ["org.springframework", "java.lang", "at com.pandora", "Exception", "JdbcSQL", "at java."]


def has_any(text, markers):
    if not text:
        return False
    low = text.lower()
    return any(m.lower() in low for m in markers)


def read_src(rel):
    try:
        with open(os.path.join(PROJ, rel), "r", encoding="utf-8", errors="ignore") as f:
            return f.read()
    except Exception:
        return ""


def add(mid, module, name, iclass, risk, inp, expected, status, actual, http=None):
    RESULTS.append({
        "id": mid, "module": module, "name": name, "input_class": iclass,
        "risk": risk, "input": inp, "expected": expected, "status": status,
        "actual": actual, "http_status": http,
        "time": datetime.datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
    })
    hs = "" if http is None else " HTTP=%s" % http
    print("[%s] %-12s %s %s%s" % (status, mid, name, actual, hs))


def req_status(resp, expect):
    ok = resp.status_code == expect
    return ("PASS" if ok else "FAIL"), ("HTTP %s" % resp.status_code), resp.status_code


def auth_fail(resp):
    ok = code_of(resp) != 200 and tok(resp) is None
    return ("PASS" if ok else "FAIL"), ("%s" % (msg_of(resp) or ("HTTP %s" % resp.status_code))), resp.status_code


def forbid(method, path, token, inp, json_body=None):
    kw = {}
    if json_body is not None:
        kw["json"] = json_body
    r = call(method, path, token=token, **kw)
    c = code_of(r)
    ok = (r.status_code in (403, 404)) or (c in (403, 404))
    actual = ("正确拒绝(%s)" % r.status_code) if ok else ("未拦截，HTTP=%s code=%s %s" % (r.status_code, c, msg_of(r)))
    return ("PASS" if ok else "FAIL"), actual, r.status_code


def run_auth(ctx):
    et = ctx["emp"]
    add("AUTH-01", "身份认证", "认证-访问受保护接口-空令牌-预期拒绝", "异类-异常", "高",
        "GET /user/me 不带 Authorization", "401 拒绝", *req_status(call("GET", "/user/me"), 401))
    p = et.split(".")
    r = call("GET", "/user/me", token=p[0] + "." + p[1] + ".deadbeef")
    add("AUTH-02", "身份认证", "认证-访问受保护接口-篡改签名-预期拒绝", "异类-异常", "高",
        "Bearer <合法token 篡改签名段>", "401 拒绝", *req_status(r, 401))
    try:
        pl = json.loads(b64d(p[1]))
        pl["role"] = "ADMIN"
        forged = p[0] + "." + b64e(json.dumps(pl, separators=(",", ":")).encode()) + "." + p[2]
        r = call("GET", "/user/me", token=forged)
        add("AUTH-03", "身份认证", "认证-篡改载荷升权为ADMIN-保持原签名-预期拒绝", "异类-越权", "高",
            "篡改 payload.role=ADMIN 不重签", "401（签名不符）", *req_status(r, 401))
    except Exception as e:
        add("AUTH-03", "身份认证", "认证-篡改载荷升权为ADMIN-保持原签名-预期拒绝", "异类-越权", "高",
            "篡改 payload", "401", "SKIP", "构造失败:%s" % e)
    try:
        h = b64e(json.dumps({"alg": "HS384"}, separators=(",", ":")).encode())
        now = int(time.time())
        claims = {"userId": 1, "username": "admin0", "role": "ADMIN", "sub": "admin0", "iat": now, "exp": now + 3600}
        sl = b64e(json.dumps(claims, separators=(",", ":")).encode())
        sig = hmac.new(JWT_SECRET.encode(), (h + "." + sl).encode(), hashlib.sha384).digest()
        r = call("GET", "/user/me", token=h + "." + sl + "." + b64e(sig))
        add("AUTH-04", "身份认证", "认证-用公开默认密钥自签ADMIN令牌-预期拒绝", "异类-越权", "高",
            "用配置明文密钥 HS384 自签 userId=1 ADMIN", "401（会话不匹配）", *req_status(r, 401))
    except Exception as e:
        add("AUTH-04", "身份认证", "认证-用公开默认密钥自签ADMIN令牌-预期拒绝", "异类-越权", "高",
            "自签", "401", "SKIP", "构造失败:%s" % e)
    add("AUTH-05", "身份认证", "认证-登录-错误口令-预期拒绝", "异类-异常", "中",
        "admin0 + 错误口令", "不签发令牌", *auth_fail(login(ADMIN_USER, "wrongpass", "WEB")))
    add("AUTH-06", "身份认证", "认证-登录-不存在用户-统一提示-预期拒绝", "异类-异常", "低",
        "不存在用户名", "拒绝且提示与错误口令一致", *auth_fail(login("no_such_user_xyz", PWD, "WEB")))
    add("AUTH-07", "身份认证", "认证-登录-用户名密码为空-预期拒绝", "边界", "低",
        "username='' password=''", "拒绝", *auth_fail(login("", "", "WEB")))
    r = login("A" * 1000, PWD, "WEB")
    ok = code_of(r) != 200 and r.status_code != 500
    add("AUTH-08", "身份认证", "认证-登录-用户名超长越界-预期拒绝且不崩溃", "边界", "低",
        "username=1000个A", "安全拒绝，不 500", "PASS" if ok else "FAIL", "HTTP=%s" % r.status_code, r.status_code)
    r = login(None, PWD, "APP", employee_no=ADMIN_USER)
    ok = r.status_code == 403 or code_of(r) == 403
    add("AUTH-10", "身份认证", "认证-管理员使用App端登录-预期拒绝", "异类-越权", "中",
        "admin0 clientType=APP", "403", "PASS" if ok else "FAIL", msg_of(r), r.status_code)
    # 防暴力破解：用独立临时账号测试账号锁定（避免锁定真实账号影响后续用例）
    _lock_user = "sec_lock_%d" % int(time.time())
    call("POST", "/auth/register", json={"username": _lock_user, "password": "pass123456", "role": "EMPLOYEE"})
    _lock_hit = False
    _last_status = None
    _i = 0
    for _i in range(12):
        _r = login(_lock_user, "bad%d" % _i, "WEB")
        _last_status = _r.status_code
        if _r.status_code in (423, 429) or code_of(_r) in (423, 429) or ("锁定" in msg_of(_r)):
            _lock_hit = True
            break
    add("AUTH-11", "身份认证", "认证-连续5次错误口令-暴力破解抗性-预期限速/锁定", "异类-异常", "中",
        "临时账号连续错误口令", "出现锁定/限速",
        "PASS" if _lock_hit else "OBSERVE",
        ("已触发账号锁定(第%d次失败, HTTP=%s)" % (_i + 1, _last_status)) if _lock_hit else "连续失败未触发锁定",
        _last_status)
    r = call("POST", "/auth/refresh", json={"refreshToken": ctx["emp_refresh"]})
    nt = tok(r)
    if code_of(r) == 200 and nt:
        chk = call("GET", "/user/me", token=nt)
        if chk.status_code == 200:
            add("AUTH-12", "身份认证", "认证-刷新令牌换新访问令牌-预期有效", "同类", "低",
                "POST /auth/refresh", "新令牌可用", "PASS", "刷新所得新令牌可直接使用", r.status_code)
        else:
            add("AUTH-12", "身份认证", "认证-刷新令牌换新访问令牌-预期有效", "同类", "中",
                "POST /auth/refresh", "新令牌可用", "OBSERVE", "刷新返回新令牌但会话未同步，新令牌访问即 401", r.status_code)
    else:
        add("AUTH-12", "身份认证", "认证-刷新令牌换新访问令牌-预期有效", "同类", "中",
            "POST /auth/refresh", "返回新令牌", "FAIL", "未换发新令牌:%s" % msg_of(r), r.status_code)
    t1 = tok(login(None, PWD, "APP", employee_no=EMP_USER))
    time.sleep(1.05)
    t2 = tok(login(None, PWD, "APP", employee_no=EMP_USER))
    c1 = call("GET", "/user/me", token=t1) if t1 else None
    c2 = call("GET", "/user/me", token=t2) if t2 else None
    ok = bool(t1 and t2 and c1.status_code == 401 and c2.status_code == 200)
    if t2:
        ctx["emp"] = t2
        et = t2
    add("AUTH-13", "身份认证", "认证-同账号二次登录-旧会话令牌失效(单点登录)", "异类-越权", "中",
        "连续两次登录 employee4", "旧令牌401、新令牌200", "PASS" if ok else "FAIL",
        "旧=%s 新=%s" % (c1.status_code if c1 else "-", c2.status_code if c2 else "-"))
    r = call("GET", "/user/me", headers={"Authorization": et})
    add("AUTH-14", "身份认证", "认证-令牌缺少Bearer前缀-预期拒绝", "异类-异常", "中",
        "Authorization: <token> 无 Bearer", "401 拒绝", *req_status(r, 401))
    r = call("POST", "/auth/register", json={"username": "sec_weak_%d" % int(time.time()), "password": "123", "role": "EMPLOYEE"})
    ok = code_of(r) != 200
    add("AUTH-15", "身份认证", "认证-注册-弱口令(<6)-预期拒绝", "边界", "中",
        "register password=123", "拒绝(密码过短)", "PASS" if ok else "FAIL", msg_of(r) or ("HTTP %s" % r.status_code), r.status_code)
    r = call("POST", "/auth/register", json={"username": "admin0", "password": "whatever123", "role": "EMPLOYEE"})
    ok = code_of(r) != 200
    add("AUTH-16", "身份认证", "认证-注册-用户名已存在-预期拒绝", "异类-异常", "低",
        "register username=admin0", "拒绝(已存在)", "PASS" if ok else "FAIL", msg_of(r) or ("HTTP %s" % r.status_code), r.status_code)


def run_session(ctx):
    try:
        h = b64e(json.dumps({"alg": "none", "typ": "JWT"}, separators=(",", ":")).encode())
        pl = b64e(json.dumps({"userId": 1, "role": "ADMIN", "sub": "admin0",
                              "exp": int(time.time()) + 3600}, separators=(",", ":")).encode())
        r = call("GET", "/user/me", token=h + "." + pl + ".")
        add("SESSION-01", "会话与令牌安全", "会话-算法混淆(none)令牌-预期拒绝", "异类-越权", "高",
            "alg=none 无签名令牌", "401 拒绝", *req_status(r, 401))
    except Exception as e:
        add("SESSION-01", "会话与令牌安全", "会话-算法混淆(none)令牌-预期拒绝", "异类-越权", "高",
            "alg=none", "401", "SKIP", "构造失败:%s" % e)
    r = call("GET", "/user/me", token=ctx["emp_refresh"])
    ok = r.status_code == 401
    add("SESSION-02", "会话与令牌安全", "会话-使用refreshToken冒充访问令牌-预期拒绝", "异类-越权", "中",
        "Bearer <refreshToken> 访问 /user/me", "401 拒绝", "PASS" if ok else "FAIL", "HTTP %s" % r.status_code, r.status_code)


def run_authz(ctx):
    et = ctx["emp"]
    cases = [
        ("AUTHZ-01", "GET", "/log/all", "越权-员工访问全量日志-预期拒绝", "高"),
        ("AUTHZ-02", "GET", "/audit/list", "越权-员工查询审计日志-预期拒绝", "高"),
        ("AUTHZ-03", "POST", "/user/create", "越权-员工创建账号-预期拒绝", "高"),
        ("AUTHZ-04", "PUT", "/user/1/org", "越权-员工调整他人组织归属-预期拒绝", "高"),
        ("AUTHZ-05", "GET", "/permission/function/subjects", "越权-员工操作功能权限配置-预期拒绝", "高"),
        ("AUTHZ-06", "GET", "/log/cleanup-preview", "越权-员工执行日志清理预览-预期拒绝", "高"),
        ("AUTHZ-12", "PUT", "/user/6/profile", "越权-员工修改他人账号资料-预期拒绝", "中"),
        ("AUTHZ-14", "GET", "/permission/function/codes", "越权-员工读取功能权限码-预期拒绝", "中"),
        ("AUTHZ-15", "POST", "/user/departments", "越权-员工创建部门-预期拒绝", "高"),
    ]
    for mid, method, path, name, risk in cases:
        st, actual, http = forbid(method, path, et, "%s %s (员工)" % (method, path), {})
        add(mid, "越权访问控制", name, "异类-越权", risk, "%s %s (员工令牌)" % (method, path), "应拒绝(403/404)", st, actual, http)
    r = call("GET", "/approval/pending", token=et)
    data = bj(r).get("data") or []
    leaked = any(("id_card" in x or "idCard" in x) for x in data if isinstance(x, dict))
    if r.status_code == 403 or code_of(r) == 403:
        add("AUTHZ-07", "越权访问控制", "越权-员工读取待审批用户列表-预期拒绝", "异类-越权", "高",
            "GET /approval/pending (员工)", "403", "PASS", "正确拒绝", r.status_code)
    elif r.status_code == 200:
        add("AUTHZ-07", "越权访问控制", "越权-员工读取待审批用户列表-预期拒绝", "异类-越权", "高",
            "GET /approval/pending (员工)", "403", "FAIL",
            "员工可读取待审批列表(条数=%d,含身份证=%s)，接口缺少管理员鉴权" % (len(data), leaked), r.status_code)
    else:
        add("AUTHZ-07", "越权访问控制", "越权-员工读取待审批用户列表-预期拒绝", "异类-越权", "高",
            "GET /approval/pending", "403", "OBSERVE", "HTTP %s" % r.status_code, r.status_code)
    r = call("POST", "/approval/approve/999999", token=et, json={})
    c = code_of(r)
    if r.status_code == 403 or c == 403:
        add("AUTHZ-08", "越权访问控制", "越权-员工调用审批通过接口-预期拒绝", "异类-越权", "高",
            "POST /approval/approve/999999 (员工)", "403", "PASS", "正确拒绝", r.status_code)
    elif c == 404 or "不存在" in msg_of(r) or c == 200 or r.status_code == 200:
        add("AUTHZ-08", "越权访问控制", "越权-员工调用审批通过接口-预期拒绝", "异类-越权", "高",
            "POST /approval/approve/999999 (员工)", "403", "FAIL",
            "员工请求越过鉴权到达业务逻辑(%s)，审批接口缺少管理员校验" % (msg_of(r) or c), r.status_code)
    else:
        add("AUTHZ-08", "越权访问控制", "越权-员工调用审批通过接口-预期拒绝", "异类-越权", "高",
            "POST /approval/approve/999999", "403", "OBSERVE", "HTTP %s %s" % (r.status_code, msg_of(r)), r.status_code)
    r = call("GET", "/user/6/panel", token=et)
    if r.status_code == 200:
        d = bj(r).get("data") or {}
        add("AUTHZ-09", "越权访问控制", "越权-员工查看他人个人面板-预期拒绝", "异类-越权", "中",
            "GET /user/6/panel (员工)", "403", "FAIL",
            "员工可读他人面板(任务%d/日志%d/十大%d)，水平越权IDOR" % (
                len(d.get("tasks", []) or []), len(d.get("logs", []) or []), len(d.get("top10Works", []) or [])),
            r.status_code)
    else:
        add("AUTHZ-09", "越权访问控制", "越权-员工查看他人个人面板-预期拒绝", "异类-越权", "中",
            "GET /user/6/panel (员工)", "403", "PASS", "正确拒绝 HTTP=%s" % r.status_code, r.status_code)
    r = call("GET", "/task/1", token=et)
    if r.status_code == 200:
        d = bj(r).get("data") or {}
        add("AUTHZ-10", "越权访问控制", "越权-员工查看他人任务详情-预期拒绝", "异类-越权", "中",
            "GET /task/1 (员工)", "403/404", "FAIL",
            "员工可读非本人任务详情(task1,责任人=%s)，未做归属校验(水平越权IDOR)" % d.get("assignee_id"), r.status_code)
    else:
        add("AUTHZ-10", "越权访问控制", "越权-员工查看他人任务详情-预期拒绝", "异类-越权", "中",
            "GET /task/1 (员工)", "403/404", "PASS", "正确拒绝 HTTP=%s" % r.status_code, r.status_code)
    st, actual, http = forbid("GET", "/log/5", et, "GET /log/5 (员工，非下属)")
    add("AUTHZ-11", "越权访问控制", "越权-员工查看非下属他人日志-预期拒绝", "异类-越权", "中",
        "GET /log/5 (员工)", "403", st, actual, http)
    r = call("GET", "/user/list", token=et)
    data = bj(r).get("data") or []
    contact = None
    for x in data:
        if isinstance(x, dict) and (x.get("email") or x.get("phone")):
            contact = "%s(email=%s,phone=%s)" % (x.get("username"), x.get("email"), x.get("phone"))
            break
    if r.status_code == 200 and contact:
        add("AUTHZ-13", "越权访问控制", "越权-员工枚举通讯录-敏感字段暴露观察", "异类-越权", "低",
            "GET /user/list (员工)", "仅必要字段", "OBSERVE", "员工可读他人联系方式，示例 %s" % contact, r.status_code)
    else:
        add("AUTHZ-13", "越权访问控制", "越权-员工枚举通讯录-敏感字段暴露观察", "异类-越权", "低",
            "GET /user/list (员工)", "仅必要字段", "PASS", "未含他人联系方式", r.status_code)


def sqli_login(resp):
    ok = code_of(resp) != 200 and tok(resp) is None
    return ("PASS" if ok else "FAIL"), ("%s" % (msg_of(resp) or ("HTTP %s" % resp.status_code))), resp.status_code


def run_sqli(ctx):
    et, at = ctx["emp"], ctx["admin"]
    add("SQLI-01", "SQL注入防护", "注入-登录-恒真载荷-预期拒绝", "异类-异常", "高",
        "username= \"' OR '1'='1\"", "不登录成功", *sqli_login(login("' OR '1'='1", "x", "WEB")))
    add("SQLI-02", "SQL注入防护", "注入-登录-注释截断载荷-预期拒绝", "异类-异常", "高",
        "username= \"admin0'--\"", "不登录成功", *sqli_login(login("admin0'--", "x", "WEB")))
    r = call("GET", "/user/list", token=et, params={"role": "' OR 1=1--"})
    data = bj(r).get("data") or []
    err = has_any(r.text, SQL_MARKERS)
    bypass = isinstance(data, list) and len(data) > 5
    ok = r.status_code == 200 and not err and not bypass
    add("SQLI-03", "SQL注入防护", "注入-用户列表角色筛选-恒真载荷-预期参数化", "异类-异常", "高",
        "GET /user/list?role=' OR 1=1--", "参数化，不扩大结果集", "PASS" if ok else "FAIL",
        "参数化生效" if ok else ("SQL报错泄露" if err else "结果集异常扩大"), r.status_code)
    r = call("GET", "/user/list", token=et, params={"departmentId": "1 OR 1=1"})
    ok = r.status_code == 400 or code_of(r) == 400
    add("SQLI-04", "SQL注入防护", "注入-用户列表部门筛选-类型注入-预期拒绝", "异类-异常", "中",
        "GET /user/list?departmentId=1 OR 1=1", "400 类型转换拒绝", "PASS" if ok else "OBSERVE",
        "类型转换拒绝(400)" if ok else ("未返回400(HTTP=%s)" % r.status_code), r.status_code)
    r = call("GET", "/log/list", token=et, params={"keyword": "' UNION SELECT 1,2,3--"})
    err = has_any(r.text, SQL_MARKERS)
    leak = ("password_hash" in r.text) or ("$2a$" in r.text)
    ok = not err and not leak
    add("SQLI-05", "SQL注入防护", "注入-日志关键词-联合查询载荷-预期参数化", "异类-异常", "高",
        "GET /log/list?keyword=' UNION SELECT 1,2,3--", "参数化，无泄露/报错", "PASS" if ok else "FAIL",
        "参数化生效" if ok else "存在SQL报错或数据泄露", r.status_code)
    a = call("GET", "/log/list", token=et, params={"keyword": "x' AND '1'='1"})
    b = call("GET", "/log/list", token=et, params={"keyword": "x' AND '1'='2"})
    da, db = bj(a).get("data"), bj(b).get("data")
    na = len(da) if isinstance(da, list) else -1
    nb = len(db) if isinstance(db, list) else -1
    ok = (na == nb) and not has_any(a.text, SQL_MARKERS)
    add("SQLI-06", "SQL注入防护", "注入-日志关键词-布尔盲注对比-预期无差异", "异类-异常", "中",
        "keyword 恒真 vs 恒假 两次查询", "结果集一致且无报错", "PASS" if ok else "FAIL", "真=%s 假=%s" % (na, nb), a.status_code)
    r = call("GET", "/audit/list", token=at, params={"keyword": "' OR '1'='1"})
    err = has_any(r.text, SQL_MARKERS)
    add("SQLI-07", "SQL注入防护", "注入-审计日志关键词-恒真载荷-预期参数化", "异类-异常", "中",
        "GET /audit/list?keyword=' OR 1=1 (管理员)", "参数化，无报错", "PASS" if not err else "FAIL",
        "参数化生效" if not err else "SQL报错泄露", r.status_code)


def run_upload(ctx):
    et = ctx["emp"]
    r = call("POST", "/user/me/avatar", token=et, files={"file": ("a.txt", b"hello", "text/plain")})
    ok = code_of(r) != 200
    add("UPLOAD-01", "文件上传与下载安全", "上传-头像-非图片类型(文本)-预期拒绝", "异类-异常", "中",
        "file=a.txt text/plain", "拒绝", "PASS" if ok else "FAIL", msg_of(r) or ("HTTP %s" % r.status_code), r.status_code)
    big = b"\x89PNG\r\n\x1a\n" + b"0" * (int(5.5 * 1024 * 1024))
    r = call("POST", "/user/me/avatar", token=et, files={"file": ("big.png", big, "image/png")})
    ok = code_of(r) != 200
    add("UPLOAD-02", "文件上传与下载安全", "上传-头像-超大文件越界(>5MB)-预期拒绝", "边界", "中",
        "file 5.5MB image/png", "拒绝(文件过大)", "PASS" if ok else "FAIL", (msg_of(r) or ("HTTP %s" % r.status_code)), r.status_code)
    probe = b"PROBE-NOT-AN-IMAGE-CONTENT"
    r = call("POST", "/user/me/avatar", token=et, files={"file": ("a.png", probe, "image/png")})
    if code_of(r) == 200:
        add("UPLOAD-03", "文件上传与下载安全", "上传-头像-伪装图片但内容为脚本-预期拒绝或标记弱校验", "异类-异常", "低",
            "file 声明 image/png 但内容非图片魔数", "应校验魔数拒绝", "OBSERVE",
            "仅凭 Content-Type 接受非图片内容(无魔数校验)；扩展名固定图片且静态目录，执行风险低", r.status_code)
        ctx["avatar_url"] = (bj(r).get("data") or {}).get("avatarUrl")
    else:
        add("UPLOAD-03", "文件上传与下载安全", "上传-头像-伪装图片但内容为脚本-预期拒绝或标记弱校验", "异类-异常", "低",
            "file 声明 image/png 但内容非图片魔数", "应校验魔数拒绝", "PASS", "非图片内容被拒:" + msg_of(r), r.status_code)
    r = call("POST", "/user/me/avatar", token=et, files={"file": ("empty.png", b"", "image/png")})
    ok = code_of(r) != 200
    add("UPLOAD-04", "文件上传与下载安全", "上传-头像-空文件-预期拒绝", "边界", "低",
        "file 空内容", "拒绝", "PASS" if ok else "FAIL", msg_of(r) or ("HTTP %s" % r.status_code), r.status_code)
    crm = read_src("pandora-backend/src/main/java/com/pandora/backend/crm/CrmAttachments.java")
    has_magic = ("%PDF-" in crm) and ("137,80,78,71" in crm)
    add("UPLOAD-05", "文件上传与下载安全", "上传-业务附件-伪造PDF(非%PDF)-预期拒绝", "异类-异常", "低",
        "静态审查 CrmAttachments 魔数校验", "按 %PDF/PNG/JPEG 魔数校验",
        "PASS" if has_magic else "OBSERVE", "已按文件魔数校验并限5MB" if has_magic else "未检测到魔数校验")
    r = call("POST", "/user/me/avatar", token=et, files={"file": ("../../evil.png", b"\x89PNG\r\n\x1a\n" + b"1" * 100, "image/png")})
    url = (bj(r).get("data") or {}).get("avatarUrl") or ""
    if code_of(r) != 200:
        add("UPLOAD-06", "文件上传与下载安全", "上传-头像-文件名路径穿越-预期服务端重命名", "异类-异常", "中",
            "filename=../../evil.png", "服务端 UUID 重命名，无路径穿越", "PASS", "被拒绝:" + msg_of(r), r.status_code)
    else:
        ok = (".." not in url) and ("evil" not in url)
        add("UPLOAD-06", "文件上传与下载安全", "上传-头像-文件名路径穿越-预期服务端重命名", "异类-异常", "中",
            "filename=../../evil.png", "服务端 UUID 重命名，无路径穿越", "PASS" if ok else "FAIL",
            "返回 avatarUrl=%s（服务端 UUID 命名，原文件名被忽略）" % url, r.status_code)
        if url:
            ctx["avatar_url"] = url
    au = ctx.get("avatar_url") or ""
    if au:
        pub = HOST + au if au.startswith("/") else au
        r = requests.get(pub, timeout=15, verify=False)
        if r.status_code == 200:
            add("UPLOAD-07", "文件上传与下载安全", "下载-头像资源-匿名访问-风险观察", "异类-越权", "低",
                "GET %s 无令牌" % au, "视业务而定", "OBSERVE", "上传头像可匿名读取(设计公开，信息暴露低)", r.status_code)
        else:
            add("UPLOAD-07", "文件上传与下载安全", "下载-头像资源-匿名访问-风险观察", "异类-越权", "低",
                "GET %s 无令牌" % au, "视业务而定", "PASS", "匿名访问被拒 HTTP=%s" % r.status_code, r.status_code)
    else:
        add("UPLOAD-07", "文件上传与下载安全", "下载-头像资源-匿名访问-风险观察", "异类-越权", "低",
            "GET /uploads/avatars/... 无令牌", "视业务而定", "SKIP", "无可用头像URL")


def run_password(ctx):
    et = ctx["emp"]
    schema = read_src("pandora-backend/src/main/resources/db/h2_data.sql")
    enc = read_src("pandora-backend/src/main/java/com/pandora/backend/auth/SecurityConfig.java")
    ok = ("$2a$" in schema or "$2b$" in schema) and ("BCryptPasswordEncoder" in enc)
    add("PASSWORD-01", "密码与账号安全", "密码-存储算法-BCrypt哈希-预期通过", "同类", "中",
        "静态审查 schema 哈希与编码器", "BCrypt 存储", "PASS" if ok else "OBSERVE",
        "种子密码为 BCrypt($2a$)，编码器 BCryptPasswordEncoder" if ok else "未确认 BCrypt")
    r = call("POST", "/auth/register", json={"username": "sec_empty_%d" % int(time.time()), "password": "", "role": "EMPLOYEE"})
    ok = code_of(r) != 200
    add("PASSWORD-02", "密码与账号安全", "密码-注册-空密码-预期拒绝", "边界", "中",
        "register password=''", "拒绝(缺少必填)", "PASS" if ok else "FAIL", msg_of(r) or ("HTTP %s" % r.status_code), r.status_code)
    r1 = call("POST", "/auth/forgot-password", json={"username": "admin0"})
    r2 = call("POST", "/auth/forgot-password", json={"username": "no_such_user_zzz"})
    m1 = (bj(r1).get("data") or {}).get("matched")
    m2 = (bj(r2).get("data") or {}).get("matched")
    if m1 is not None and m2 is not None and m1 != m2:
        add("PASSWORD-03", "密码与账号安全", "密码-忘记密码-账号枚举防护-观察", "异类-异常", "低",
            "forgot-password 存在 vs 不存在用户", "响应不应区分账号是否存在", "OBSERVE",
            "响应含 matched 字段泄露账号存在性(存在=%s 不存在=%s)" % (m1, m2), r1.status_code)
    else:
        add("PASSWORD-03", "密码与账号安全", "密码-忘记密码-账号枚举防护-观察", "异类-异常", "低",
            "forgot-password 存在 vs 不存在用户", "响应不应区分", "PASS", "响应无可区分字段", r1.status_code)
    r = call("PUT", "/user/me/password", token=et, json={"oldPassword": "x", "newPassword": "newpass123"})
    ok = code_of(r) != 200
    note = "员工改密被拒(403)" if r.status_code == 403 else (msg_of(r) or ("HTTP %s" % r.status_code))
    add("PASSWORD-04", "密码与账号安全", "密码-员工自助修改密码-权限校验", "异类-越权", "中",
        "PUT /user/me/password (员工)", "按设计仅管理员维护密码则拒绝", "PASS" if ok else "OBSERVE", note, r.status_code)


def run_data(ctx):
    et = ctx["emp"]
    r = call("GET", "/user/list", token=et, params={"departmentId": "1 OR 1=1"})
    leak = has_any(r.text, STACK_MARKERS)
    add("DATA-01", "敏感数据与信息泄露", "泄露-错误响应-堆栈/SQL信息-预期不泄露", "异类-异常", "中",
        "触发错误的非法参数，检查响应体", "不含堆栈/SQL", "FAIL" if leak else "PASS",
        "响应泄露技术细节" if leak else "错误响应未泄露堆栈", r.status_code)
    r = call("GET", "/user/list", token=et)
    data = bj(r).get("data") or []
    has_id = any(("id_card" in x or "idCard" in x) for x in data if isinstance(x, dict))
    add("DATA-02", "敏感数据与信息泄露", "泄露-用户列表-身份证字段-观察", "异类-越权", "中",
        "GET /user/list 检查字段", "不应返回身份证号", "OBSERVE" if has_id else "PASS",
        "列表返回 id_card 字段" if has_id else "列表未返回身份证字段", r.status_code)
    r = call("GET", "/user/me", token=et)
    has_pw = ("password_hash" in r.text) or ("passwordHash" in r.text)
    add("DATA-03", "敏感数据与信息泄露", "泄露-个人信息接口-密码哈希-预期不返回", "同类", "高",
        "GET /user/me 检查是否含 password_hash", "不返回密码哈希", "PASS" if not has_pw else "FAIL",
        "包含密码哈希" if has_pw else "未返回密码哈希", r.status_code)
    r = login(ADMIN_USER, PWD, "WEB")
    if tok(r):
        ctx["admin"] = tok(r)
    has_id = ("id_card" in r.text) or ("idCard" in r.text)
    add("DATA-04", "敏感数据与信息泄露", "泄露-登录响应-多余敏感字段-观察", "同类", "低",
        "POST /auth/login 检查响应字段", "仅必要用户字段", "OBSERVE" if has_id else "PASS",
        "登录响应含身份证字段" if has_id else "登录响应未含身份证字段", r.status_code)


def run_input(ctx):
    et, at = ctx["emp"], ctx["admin"]
    r = call("GET", "/audit/list", token=at, params={"size": "999999"})
    d = bj(r).get("data")
    n = len(d.get("records", []) or []) if isinstance(d, dict) else -1
    add("INPUT-01", "输入校验与健壮性", "输入-分页size超大-观察是否限制", "边界", "中",
        "GET /audit/list?size=999999 (管理员)", "应限制单页上限", "OBSERVE" if r.status_code == 200 else "PASS",
        "返回记录数=%s（未见明显上限，建议限制 max size）" % n if r.status_code == 200 else "拒绝", r.status_code)
    r = call("GET", "/audit/list", token=at, params={"page": "-1", "size": "-1"})
    ok = r.status_code != 500
    add("INPUT-02", "输入校验与健壮性", "输入-非法分页(page/size=-1)-预期不崩溃", "异类-异常", "低",
        "GET /audit/list?page=-1&size=-1", "不返回 500", "PASS" if ok else "OBSERVE", "HTTP %s" % r.status_code, r.status_code)
    xss = "<" + "xss_probe_7d3a" + ">"
    r = call("GET", "/user/list", token=et, params={"role": xss})
    reflected = xss in r.text
    add("INPUT-03", "输入校验与健壮性", "输入-XSS载荷-是否回显-预期不回显", "异类-异常", "中",
        "GET /user/list?role=<xss_probe>", "不回显脚本", "FAIL" if reflected else "PASS",
        "响应回显未编码载荷" if reflected else "未回显脚本(参数化)", r.status_code)
    r = call("GET", "/log/list", token=et, params={"keyword": "测试™%_\\"})
    ok = r.status_code != 500
    add("INPUT-04", "输入校验与健壮性", "输入-特殊字符与Unicode关键词-预期不崩溃", "异类-异常", "低",
        "GET /log/list?keyword=测试™+特殊字符", "不返回 500", "PASS" if ok else "OBSERVE", "HTTP %s" % r.status_code, r.status_code)


def run_server(ctx):
    try:
        r = requests.get(CLOUD + "/actuator/health", timeout=10, verify=False)
        ok = r.status_code == 200 and bj(r).get("status") == "UP"
        add("SERVER-01", "传输、配置与服务器安全", "服务器-云ECS健康检查-连通性", "同类", "提示",
            "GET %s/actuator/health (阿里云 123.56.153.138:8080)" % CLOUD, "status=UP",
            "PASS" if ok else "OBSERVE", "云端返回 %s HTTP=%s" % (r.text.strip()[:60], r.status_code), r.status_code)
    except Exception as e:
        add("SERVER-01", "传输、配置与服务器安全", "服务器-云ECS健康检查-连通性", "同类", "提示",
            "GET 云端 health", "status=UP", "OBSERVE", "云端不可达:%s" % e)
    add("SERVER-02", "传输、配置与服务器安全", "服务器-传输层-HTTP明文-风险", "异类-异常", "高",
        "检查服务基址协议", "生产应 HTTPS", "FIND" if BASE.startswith("http://") else "PASS",
        "服务以 HTTP 明文提供（本地及云端 http://:8080），建议启用 HTTPS/TLS")
    r = call("GET", "/actuator/env")
    exposed = r.status_code == 200
    add("SERVER-03", "传输、配置与服务器安全", "服务器-Actuator端点暴露-预期仅health", "异类-越权", "中",
        "GET /actuator/env 匿名", "除 health 外不可访问", "FAIL" if exposed else "PASS",
        "非 health 端点暴露" if exposed else "仅 health 可用(/actuator/env HTTP=%s)" % r.status_code, r.status_code)
    try:
        r = requests.get(HOST + "/h2-console", timeout=10, verify=False, allow_redirects=False)
        exposed = r.status_code in (200, 302)
        add("SERVER-04", "传输、配置与服务器安全", "服务器-H2控制台-匿名可达-风险", "异类-越权", "高",
            "GET /h2-console 匿名", "生产应关闭/鉴权", "FIND" if exposed else "PASS",
            "H2 Console 匿名可访问(HTTP=%s)" % r.status_code if exposed else "不可访问(HTTP=%s)" % r.status_code, r.status_code)
    except Exception as e:
        add("SERVER-04", "传输、配置与服务器安全", "服务器-H2控制台-匿名可达-风险", "异类-越权", "高",
            "GET /h2-console", "应关闭", "OBSERVE", "探测失败:%s" % e)
    r = requests.get(BASE + "/actuator/health", headers={"Origin": "http://evil.example"}, timeout=10, verify=False)
    acao = r.headers.get("Access-Control-Allow-Origin", "")
    wide = acao == "*" or "evil.example" in acao
    add("SERVER-05", "传输、配置与服务器安全", "服务器-CORS-任意来源策略-观察", "异类-越权", "中",
        "带 Origin: http://evil.example 请求", "不应放行任意来源", "OBSERVE" if wide else "PASS",
        "Access-Control-Allow-Origin=%r" % acao, r.status_code)
    h = requests.get(BASE + "/actuator/health", timeout=10, verify=False).headers
    missing = [x for x in ["X-Content-Type-Options", "X-Frame-Options", "Content-Security-Policy",
                           "Strict-Transport-Security"] if x not in h]
    add("SERVER-06", "传输、配置与服务器安全", "服务器-安全响应头-缺失项-观察", "同类", "低",
        "GET /actuator/health 检查响应头", "应含安全响应头", "OBSERVE" if missing else "PASS",
        "缺失: %s" % ", ".join(missing) if missing else "安全响应头齐全")
    yml = read_src("pandora-backend/src/main/resources/application.yml")
    off = "PANDORA_API_KEY_MODE:off" in yml.replace(" ", "")
    add("SERVER-07", "传输、配置与服务器安全", "服务器-API密钥层-默认关闭", "同类", "中",
        "静态 application.yml pandora.api-key.mode", "应启用密钥校验", "FIND" if off else "PASS",
        "API Key 默认 off，密钥层未生效" if off else "已启用")


def run_client(ctx):
    yml = read_src("pandora-backend/src/main/resources/application.yml")
    sec = read_src("pandora-backend/src/main/java/com/pandora/backend/auth/SecurityConfig.java")
    wauth = read_src("pandora-web/src/utils/auth.js")
    mani = read_src("app/src/main/AndroidManifest.xml")
    surl = read_src("app/src/main/java/com/example/project_pandora/core/network/ServerUrlManager.java")
    fstore = read_src("pandora-backend/src/main/java/com/pandora/backend/common/FileStorageService.java")

    def f(mid, name, risk, exists, evidence):
        add(mid, "客户端配置安全(Web/Android)", name, "同类", risk, "静态源码/配置审查", "无该风险",
            "FIND" if exists else "PASS", evidence if exists else "未发现")

    f("CLIENT-01", "客户端-JWT密钥硬编码-风险", "高", JWT_SECRET in yml, "application.yml jwt.secret 为固定明文默认值")
    f("CLIENT-02", "客户端-H2 Console默认开启并放行-风险", "高",
      ("H2_CONSOLE_ENABLED:true" in yml.replace(" ", "")) and ("/h2-console/**" in sec),
      "h2.console 默认 enabled=true 且 SecurityConfig 放行 /h2-console/**")
    f("CLIENT-03", "客户端-静态资源/uploads匿名可读-风险", "低", "/uploads/**" in sec, "SecurityConfig 放行 /uploads/**")
    f("CLIENT-04", "客户端-Web令牌存localStorage-风险", "中", "localStorage" in wauth,
      "pandora-web/src/utils/auth.js 用 localStorage 存令牌(XSS 可窃取)")
    f("CLIENT-05", "客户端-Android明文流量-风险", "高", 'usesCleartextTraffic="true"' in mani, "AndroidManifest 允许明文 HTTP")
    f("CLIENT-06", "客户端-Android默认地址明文HTTP-风险", "高", "http://" in surl,
      "ServerUrlManager 默认基址 http://123.56.153.138:8080（明文+硬编码地址）")
    f("CLIENT-07", "客户端-API密钥默认关闭-风险", "中", "PANDORA_API_KEY_MODE:off" in yml.replace(" ", ""),
      "pandora.api-key.mode 默认 off")
    f("CLIENT-08", "客户端-头像上传无魔数校验-风险", "低", ("%PDF-" not in fstore) and ("137" not in fstore),
      "FileStorageService.storeAvatar 仅按 Content-Type 定扩展名，无内容魔数校验")


def run_auth09_logout(ctx):
    et = ctx["emp"]
    call("POST", "/auth/logout", token=et)
    r = call("GET", "/user/me", token=et)
    ok = r.status_code == 401
    add("AUTH-09", "身份认证", "认证-登出后使用旧令牌-预期拒绝", "异类-异常", "中",
        "POST /auth/logout 后旧令牌访问 /user/me", "401", "PASS" if ok else "FAIL", "登出后旧令牌 HTTP=%s" % r.status_code, r.status_code)


def write_module_records():
    os.makedirs(REC_DIR, exist_ok=True)
    for idx, (key, cname) in enumerate(MODULES, start=1):
        items = [r for r in RESULTS if r["module"] == cname]
        if not items:
            continue
        stat = {}
        for r in items:
            stat[r["status"]] = stat.get(r["status"], 0) + 1
        lines = ["=" * 78,
                 "Project Pandora 安全测试记录 —— 模块 %d：%s（%s）" % (idx, cname, key),
                 "目标服务：%s    云端：%s" % (BASE, CLOUD),
                 "生成时间：%s" % datetime.datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
                 "=" * 78,
                 "模块用例数：%d    PASS=%d FAIL=%d OBSERVE=%d FIND=%d SKIP=%d" % (
                     len(items), stat.get("PASS", 0), stat.get("FAIL", 0), stat.get("OBSERVE", 0),
                     stat.get("FIND", 0), stat.get("SKIP", 0)), ""]
        for r in items:
            lines += ["-" * 78,
                      "用例编号：%s" % r["id"],
                      "用例名称：%s" % r["name"],
                      "输入类别：%s    风险等级：%s    结论：%s" % (r["input_class"], r["risk"], r["status"]),
                      "输入/操作：%s" % r["input"],
                      "预期结果：%s" % r["expected"],
                      "实际结果：%s%s" % (r["actual"], "" if r["http_status"] is None else "（HTTP %s）" % r["http_status"]),
                      "执行时间：%s" % r["time"]]
        lines.append("=" * 78)
        safe = cname.replace("/", "_").replace("\\", "_").replace(":", "_")
        with open(os.path.join(REC_DIR, "%02d_%s.txt" % (idx, safe)), "w", encoding="utf-8") as f:
            f.write("\n".join(lines))
    idx_lines = ["Project Pandora 安全测试记录索引", "=" * 60, "目标：%s" % BASE,
                 "生成：%s" % datetime.datetime.now().strftime("%Y-%m-%d %H:%M:%S"), ""]
    for idx, (key, cname) in enumerate(MODULES, start=1):
        items = [r for r in RESULTS if r["module"] == cname]
        if items:
            safe = cname.replace("/", "_").replace("\\", "_").replace(":", "_")
            idx_lines.append("%02d_%s.txt   %s   用例 %d 条" % (idx, safe, cname, len(items)))
    with open(os.path.join(REC_DIR, "00_索引.txt"), "w", encoding="utf-8") as f:
        f.write("\n".join(idx_lines))


def write_summary(stat, total):
    lines = ["=" * 78, " Project Pandora 安全测试执行报告（v2 扩展版）", "=" * 78,
             "目标地址 : %s" % BASE, "云端服务器 : %s（阿里云 ECS）" % CLOUD,
             "执行时间 : %s" % datetime.datetime.now().strftime("%Y-%m-%d %H:%M:%S"),
             "覆盖模块 : 身份认证/会话令牌/越权访问/SQL注入/文件上传下载/密码账号/敏感数据/输入校验/服务器配置/客户端配置",
             "", "一、结果汇总", "-" * 78,
             "  用例总数 : %d" % total, "  PASS   : %d" % stat.get("PASS", 0), "  FAIL   : %d" % stat.get("FAIL", 0),
             "  OBSERVE: %d" % stat.get("OBSERVE", 0), "  FIND   : %d" % stat.get("FIND", 0),
             "  SKIP   : %d" % stat.get("SKIP", 0), "", "二、按模块统计", "-" * 78]
    for idx, (key, cname) in enumerate(MODULES, start=1):
        items = [r for r in RESULTS if r["module"] == cname]
        if not items:
            continue
        s = {}
        for r in items:
            s[r["status"]] = s.get(r["status"], 0) + 1
        lines.append("  %-22s 共%2d  PASS=%d FAIL=%d OBSERVE=%d FIND=%d SKIP=%d" % (
            cname, len(items), s.get("PASS", 0), s.get("FAIL", 0), s.get("OBSERVE", 0), s.get("FIND", 0), s.get("SKIP", 0)))
    lines += ["", "三、需关注项（FAIL / OBSERVE / FIND）", "-" * 78]
    for r in RESULTS:
        if r["status"] in ("FAIL", "OBSERVE", "FIND"):
            lines.append("  [%s] %s(%s) %s" % (r["risk"], r["id"], r["status"], r["name"]))
            lines.append("        %s" % r["actual"])
    lines += ["", "四、说明", "-" * 78,
              "  - 逐模块明细见 test_records/ 下各 txt；原始数据见 results.json。",
              "  - PASS 符合安全预期；FAIL 存在安全缺陷；OBSERVE 灰区需业务确认；FIND 静态配置风险；SKIP 前置不足。",
              "=" * 78]
    with open(os.path.join(HERE, "security_report.txt"), "w", encoding="utf-8") as f:
        f.write("\n".join(lines))


def _key_by_name(cname):
    for k, v in MODULES:
        if v == cname:
            return k
    return "ZZ"


def main():
    print("=" * 72)
    print(" Project Pandora 安全测试 v2  目标: %s" % BASE)
    print(" 时间: %s" % datetime.datetime.now().strftime("%Y-%m-%d %H:%M:%S"))
    print("=" * 72)
    try:
        h = requests.get(BASE + "/actuator/health", timeout=6, verify=False)
        if bj(h).get("status") != "UP":
            print("[ERROR] 后端健康检查未通过: %s" % h.text)
            sys.exit(2)
    except Exception as e:
        print("[ERROR] 无法连接后端 %s: %s" % (BASE, e))
        sys.exit(2)
    ra = login(ADMIN_USER, PWD, "WEB")
    re_ = login(None, PWD, "APP", employee_no=EMP_USER)
    CTX["admin"] = tok(ra)
    CTX["emp"] = tok(re_)
    CTX["emp_refresh"] = (bj(re_).get("data") or {}).get("refreshToken")
    if not CTX["admin"] or not CTX["emp"]:
        print("[ERROR] 登录失败 admin=%s emp=%s" % (CTX["admin"] is not None, CTX["emp"] is not None))
        print("  admin:%s" % ra.text[:150])
        print("  emp:%s" % re_.text[:150])
        sys.exit(2)
    run_auth(CTX)
    run_session(CTX)
    run_authz(CTX)
    run_sqli(CTX)
    run_upload(CTX)
    run_password(CTX)
    run_data(CTX)
    run_input(CTX)
    run_server(CTX)
    run_client(CTX)
    run_auth09_logout(CTX)
    RESULTS.sort(key=lambda r: (MODULE_ORDER.get(_key_by_name(r["module"]), 99), r["id"]))
    total = len(RESULTS)
    stat = {}
    for r in RESULTS:
        stat[r["status"]] = stat.get(r["status"], 0) + 1
    print("\n" + "=" * 72)
    print(" 总计 %d 项：PASS=%d FAIL=%d OBSERVE=%d FIND=%d SKIP=%d" % (
        total, stat.get("PASS", 0), stat.get("FAIL", 0), stat.get("OBSERVE", 0), stat.get("FIND", 0), stat.get("SKIP", 0)))
    print("=" * 72)
    with open(os.path.join(HERE, "results.json"), "w", encoding="utf-8") as f:
        json.dump({"target": BASE, "cloud": CLOUD, "time": datetime.datetime.now().isoformat(),
                   "summary": stat, "total": total, "results": RESULTS}, f, ensure_ascii=False, indent=2)
    write_module_records()
    write_summary(stat, total)
    print("已生成: results.json, security_report.txt, test_records/*.txt")
    high_fail = sum(1 for r in RESULTS if r["status"] == "FAIL" and r["risk"] == "高")
    sys.exit(1 if high_fail > 0 else 0)


if __name__ == "__main__":
    main()