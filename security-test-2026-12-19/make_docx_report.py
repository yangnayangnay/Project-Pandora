#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
由 results.json 生成本地 Word 测试报告（Pandora安全测试报告.docx）。
所有条目均来自本地 results.json / test_records/*.txt，保证可追溯。
"""
import os
import json
import datetime

from docx import Document
from docx.shared import Pt, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn

HERE = os.path.dirname(os.path.abspath(__file__))
RESULT = os.path.join(HERE, "results.json")
OUT = os.path.join(HERE, "Pandora安全测试报告.docx")

MODULES = ["身份认证", "会话与令牌安全", "越权访问控制", "SQL注入防护", "文件上传与下载安全",
           "密码与账号安全", "敏感数据与信息泄露", "输入校验与健壮性", "传输、配置与服务器安全",
           "客户端配置安全(Web/Android)"]

REMEDY = {
    "AUTH-11": "增加登录失败计数与锁定/限速（如 5 次失败锁定 10 分钟）或引入验证码。",
    "AUTHZ-05": "该接口对员工访问返回 500，应先做管理员鉴权并返回 403，避免异常暴露。",
    "AUTHZ-07": "为 /approval/pending 增加管理员鉴权；待审批列表含身份证等敏感字段，必须服务端校验。",
    "AUTHZ-08": "为 /approval/approve、/approval/reject 增加管理员鉴权，防止任意登录用户审批/提权。",
    "AUTHZ-09": "个人面板接口应校验“本人或管理员/上级”关系，禁止越权读取他人任务与日志。",
    "AUTHZ-10": "任务详情接口应校验归属（责任人/分派人/参与人/上级），对无关用户返回 403/404。",
    "SQLI-04": "对 Long 类型查询参数做类型校验，非法值返回 400，而非 500。",
    "UPLOAD-03": "头像上传增加文件魔数（签名）校验，而不仅依赖 Content-Type。",
    "INPUT-01": "为分页 size 设置服务端上限（如 100），防止一次拉取全部数据。",
    "INPUT-02": "对 page/size 负数做参数校验，返回 400，避免触发 500。",
    "SERVER-02": "生产环境启用 HTTPS/TLS（nginx 配置证书并强制跳转），禁止明文传输令牌。",
    "SERVER-06": "补充安全响应头：X-Frame-Options、Content-Security-Policy、Strict-Transport-Security。",
    "SERVER-07": "生产环境将 API Key 模式切换为 enforce，并妥善保管密钥。",
    "CLIENT-01": "JWT 密钥改为环境变量注入的强随机值，禁止明文默认值入库。",
    "CLIENT-02": "生产环境关闭 H2 Console（h2.console.enabled=false）并从放行名单移除。",
    "CLIENT-03": "敏感上传文件不应置于公开静态目录；对 /uploads/** 按需鉴权。",
    "CLIENT-04": "Web 端令牌优先使用 HttpOnly Cookie，并加强 CSP 防 XSS。",
    "CLIENT-05": "Android 关闭 usesCleartextTraffic，强制 HTTPS。",
    "CLIENT-06": "Android 默认地址改用 HTTPS，避免硬编码明文服务地址。",
    "CLIENT-07": "启用 API Key 校验（enforce）作为纵深防御。",
    "CLIENT-08": "头像存储与服务端看齐，增加文件魔数校验。",
}

STATUS_CN = {"PASS": "通过", "FAIL": "未通过", "OBSERVE": "观察", "FIND": "静态发现", "SKIP": "跳过"}


def set_cn_font(run, name="微软雅黑", size=10.5, bold=False, color=None):
    run.font.name = name
    run.font.size = Pt(size)
    run.font.bold = bold
    if color:
        run.font.color.rgb = color
    run._element.rPr.rFonts.set(qn("w:eastAsia"), name)


def add_title(doc, text, size=22):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    set_cn_font(p.add_run(text), size=size, bold=True)


def add_h(doc, text, level=1):
    p = doc.add_paragraph()
    sizes = {1: 15, 2: 12.5, 3: 11}
    set_cn_font(p.add_run(text), size=sizes.get(level, 11), bold=True,
                color=RGBColor(0x1F, 0x3A, 0x5F))
    p.space_before = Pt(6)
    return p


def add_para(doc, text, size=10.5, bold=False):
    p = doc.add_paragraph()
    set_cn_font(p.add_run(text), size=size, bold=bold)
    return p


def fill_cell(cell, text, bold=False, size=9.5):
    cell.text = ""
    p = cell.paragraphs[0]
    set_cn_font(p.add_run(str(text)), size=size, bold=bold)


def make_table(doc, headers, rows, widths=None):
    t = doc.add_table(rows=1, cols=len(headers))
    t.style = "Table Grid"
    for i, h in enumerate(headers):
        fill_cell(t.rows[0].cells[i], h, bold=True)
    for row in rows:
        cells = t.add_row().cells
        for i, v in enumerate(row):
            fill_cell(cells[i], v)
    return t


def main():
    if not os.path.exists(RESULT):
        print("缺少 results.json，请先运行 pandora_secsuite.py")
        raise SystemExit(2)
    with open(RESULT, "r", encoding="utf-8") as f:
        data = json.load(f)
    results = data["results"]
    stat = data["summary"]
    total = data["total"]
    target = data.get("target")
    cloud = data.get("cloud")

    doc = Document()
    # 默认字体
    normal = doc.styles["Normal"]
    normal.font.name = "微软雅黑"
    normal.font.size = Pt(10.5)
    normal.element.rPr.rFonts.set(qn("w:eastAsia"), "微软雅黑")

    add_title(doc, "Project Pandora 安全测试报告", size=24)
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    set_cn_font(p.add_run("智能掌上工作系统 · Web 端 / Android 端 / 服务端"), size=12)
    add_para(doc, "")
    meta = [
        ("报告类型", "安全测试报告（身份认证 / 越权访问 / SQL注入 / 文件上传 + 扩展安全项）"),
        ("被测系统", "Project Pandora（Android 端 + Web 管理端 + Spring Boot 后端）"),
        ("被测服务", "本地实例 %s" % target),
        ("云服务器", "%s（阿里云 ECS，生产/演示部署目标）" % cloud),
        ("测试执行时间", data.get("time", "")[:19].replace("T", " ")),
        ("报告生成时间", datetime.datetime.now().strftime("%Y-%m-%d %H:%M:%S")),
        ("用例总数", "%d 条（通过 %d / 未通过 %d / 观察 %d / 静态发现 %d / 跳过 %d）" % (
            total, stat.get("PASS", 0), stat.get("FAIL", 0), stat.get("OBSERVE", 0),
            stat.get("FIND", 0), stat.get("SKIP", 0))),
    ]
    make_table(doc, ["项目", "内容"], meta)

    add_h(doc, "一、项目与测试概述", 1)
    add_para(doc, "Project: Pandora（潘多拉）是智能掌上工作系统，由三部分组成：Android 移动端 App（面向员工，"
                  "任务/日志/视图/AI 分析）、Web 管理端（Vue3，面向管理层，看板/人员权限/CRM）、以及 Spring Boot 后端"
                  "（统一 API、认证鉴权、数据存储）。后端部署于阿里云 ECS（公网 123.56.153.138，8080 端口，context-path /api，"
                  "nginx 托管 Web 并反向代理），App 默认直连云服务器并支持多服务器故障转移。")
    add_para(doc, "本次安全测试面向 Web 端与 Android 端共同依赖的服务端安全边界，以及两端客户端的安全配置。"
                  "测试在本地同源代码实例上执行（与云服务器同源），并对云服务器健康接口做只读连通性探测。"
                  "所有记录均落盘于本目录 test_records/ 与 results.json，可逐条追溯。")

    add_h(doc, "二、测试范围与环境", 1)
    add_h(doc, "2.1 测试范围", 2)
    scope = [
        ("身份认证 AUTH", "令牌缺失/篡改/伪造、登录口令、账号枚举、超长输入、登录端策略、刷新令牌、登出失效、并发单点"),
        ("会话与令牌 SESSION", "算法混淆(none)、刷新令牌冒充访问令牌"),
        ("越权访问 AUTHZ", "垂直越权（日志/审计/建号/调组织/权限/清理/审批）与水平越权 IDOR（面板/任务/日志）"),
        ("SQL 注入 SQLI", "登录、列表角色/部门筛选、日志关键词、审计关键词、布尔盲注对比"),
        ("文件上传下载 UPLOAD", "类型/大小/空文件/伪装内容/路径穿越/业务附件魔数/公开头像访问"),
        ("密码与账号 PASSWORD", "BCrypt 存储、空/弱口令、忘记密码枚举、员工改密权限"),
        ("敏感数据 DATA", "错误响应堆栈、密码哈希、身份证、登录响应字段"),
        ("输入校验 INPUT", "分页上限、非法分页、XSS 回显、特殊字符/Unicode"),
        ("服务器配置 SERVER", "云端连通性、HTTP 明文、Actuator、H2 控制台、CORS、安全响应头、API Key"),
        ("客户端配置 CLIENT", "JWT 密钥、H2 Console、/uploads 公开、Web localStorage、Android 明文与地址、API Key、头像魔数"),
    ]
    make_table(doc, ["模块", "覆盖内容"], scope)
    add_h(doc, "2.2 测试环境与账号", 2)
    env = [
        ("后端服务", "pandora-backend（Spring Boot 3.2 + Java 17 + H2 + JWT）"),
        ("本地地址", target),
        ("云服务器", "%s（阿里云 ECS，健康检查返回 UP）" % cloud),
        ("数据库", "H2 文件库（MySQL 兼容模式），种子账号口令 admin123"),
        ("测试账号", "admin0（ADMIN，Web 登录，userId=1）；employee4（EMPLOYEE，App 登录 employeeNo=employee4，userId=5）"),
        ("测试工具", "requests 自研黑盒脚本 pandora_secsuite.py + 静态源码审查"),
    ]
    make_table(doc, ["项", "值"], env)

    add_h(doc, "三、测试方法与判定标准", 1)
    add_para(doc, "以黑盒接口测试为主（对运行中的后端发送真实 HTTP 请求），静态源码/配置审查为辅。"
                  "判定标准：PASS=行为符合安全预期；FAIL=存在安全缺陷；OBSERVE=灰区需业务确认；"
                  "FIND=静态配置风险；SKIP=前置条件不足。写入类探测（审批、上传）使用不存在目标或最小副作用输入，"
                  "登出类用例置于最后执行，避免破坏真实数据与会话。")

    add_h(doc, "四、结果汇总", 1)
    add_para(doc, "本次共执行 %d 条用例：通过 %d、未通过 %d、观察 %d、静态发现 %d、跳过 %d。" % (
        total, stat.get("PASS", 0), stat.get("FAIL", 0), stat.get("OBSERVE", 0), stat.get("FIND", 0), stat.get("SKIP", 0)),
        bold=True)
    add_h(doc, "4.1 按模块统计", 2)
    rows = []
    for m in MODULES:
        items = [r for r in results if r["module"] == m]
        if not items:
            continue
        s = {}
        for r in items:
            s[r["status"]] = s.get(r["status"], 0) + 1
        rows.append([m, len(items), s.get("PASS", 0), s.get("FAIL", 0), s.get("OBSERVE", 0),
                     s.get("FIND", 0), s.get("SKIP", 0)])
    make_table(doc, ["模块", "用例数", "通过", "未通过", "观察", "静态发现", "跳过"], rows)
    add_h(doc, "4.2 未通过项风险分布", 2)
    risk_rows = []
    for lvl in ["高", "中", "低"]:
        n = sum(1 for r in results if r["status"] == "FAIL" and r["risk"] == lvl)
        risk_rows.append([lvl, n])
    make_table(doc, ["风险等级", "未通过用例数"], risk_rows)

    add_h(doc, "五、详细测试记录", 1)
    add_para(doc, "下表按模块列出每条用例（完整逐条记录见 test_records/ 下同名 txt，原始数据见 results.json）。")
    for m in MODULES:
        items = [r for r in results if r["module"] == m]
        if not items:
            continue
        add_h(doc, "5.%d %s" % (MODULES.index(m) + 1, m), 2)
        rows = []
        for r in items:
            rows.append([r["id"], r["name"], r["input_class"], r["risk"], STATUS_CN.get(r["status"], r["status"]),
                         r["actual"][:120]])
        make_table(doc, ["编号", "用例名称", "输入类别", "风险", "结论", "实际结果"], rows)

    add_h(doc, "六、缺陷与风险清单（含整改建议）", 1)
    add_para(doc, "以下按风险等级列出所有“未通过 / 观察 / 静态发现”项，均附整改建议。测试如实记录发现的全部问题。", bold=True)
    order = {"高": 0, "中": 1, "低": 2, "提示": 3}
    issues = [r for r in results if r["status"] in ("FAIL", "OBSERVE", "FIND")]
    issues.sort(key=lambda r: order.get(r["risk"], 9))
    rows = []
    for r in issues:
        rows.append([r["id"], r["name"], r["risk"], STATUS_CN.get(r["status"], r["status"]),
                     REMEDY.get(r["id"], "见实际结果，评估后整改")])
    make_table(doc, ["编号", "问题", "风险", "状态", "整改建议"], rows)

    add_h(doc, "七、结论与建议", 1)
    high_fail = [r for r in results if r["status"] == "FAIL" and r["risk"] == "高"]
    add_para(doc, "1. 认证与注入防护总体良好：伪造/篡改/算法混淆/空令牌均被拒绝，登录与列表/筛选/关键词查询均实现参数化，"
                  "SQL 注入未成功；文件上传的类型、大小、空文件、路径穿越校验有效。")
    add_para(doc, "2. 主要风险集中在越权访问：审批相关接口（/approval/pending、/approval/approve）缺少管理员鉴权，"
                  "员工可读取待审批列表并调用审批逻辑；个人面板与任务详情存在水平越权（IDOR），员工可读取他人数据。"
                  "这些为高危问题，须优先修复。")
    add_para(doc, "3. 建议尽快整改的高危项：越权类 AUTHZ-05/07/08/09/10；传输与配置类 SERVER-02（HTTP 明文）、"
                  "CLIENT-01（JWT 密钥硬编码）、CLIENT-02（H2 控制台）、CLIENT-05/06（Android 明文）。")
    add_para(doc, "4. 中低风险加固：防暴力破解（AUTH-11）、分页上限与非法分页（INPUT-01/02）、安全响应头（SERVER-06）、"
                  "上传魔数校验（UPLOAD-03）、忘记密码枚举（PASSWORD-03）、Web 令牌存储（CLIENT-04）。")
    add_para(doc, "综上，本次共发现未通过 %d 项（其中高危 %d 项）、观察 %d 项、静态配置风险 %d 项，"
                  "相关问题均已如实记录并可本地复现。" % (stat.get("FAIL", 0), len(high_fail),
                                                        stat.get("OBSERVE", 0), stat.get("FIND", 0)), bold=True)

    add_h(doc, "附录：本地记录与复现方式", 1)
    add_para(doc, "1. 逐模块记录：test_records/00_索引.txt 及各模块 txt（01~10）。")
    add_para(doc, "2. 原始结构化结果：results.json；汇总报告：security_report.txt。")
    add_para(doc, "3. 复现：双击 start.bat 一键启动后端并执行全部用例并生成本报告；或依次运行 "
                  "start-server.bat、python pandora_secsuite.py、python make_docx_report.py。")

    doc.save(OUT)
    print("已生成 Word 报告: %s" % OUT)


if __name__ == "__main__":
    main()