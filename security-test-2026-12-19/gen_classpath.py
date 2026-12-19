#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""生成后端启动所需的 classpath（正斜杠、分号分隔），写入 cp.txt。

- 遍历本地 Maven 仓库 ~/.m2/repository 收集所有运行时 jar
- 对同一 artifact 的多个版本，仅保留最高版本，避免旧残留版本冲突
  （例如 slf4j-api 1.7.x 与 logback 2.x 不兼容会导致启动失败）
- 输出使用正斜杠 + 分号，规避 Windows 命令行 @argfile 反斜杠转义问题
"""
import os
import re
from collections import defaultdict

backend_dir = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', 'pandora-backend'))
repo = os.path.expanduser('~/.m2/repository')


def version_key(v):
    nums = re.findall(r'\d+', v)
    return tuple(int(n) for n in nums) if nums else (0,)


groups = defaultdict(list)
for d, _, fs in os.walk(repo):
    for f in fs:
        if not f.endswith('.jar') or f.endswith('-sources.jar') or f.endswith('-javadoc.jar'):
            continue
        parts = os.path.relpath(os.path.join(d, f), repo).replace('\\', '/').split('/')
        if len(parts) < 3:
            continue
        artifact = parts[-3]
        group = '/'.join(parts[:-3])
        groups[(group, artifact)].append((parts[-2], os.path.join(d, f)))

jars = []
for versions in groups.values():
    versions.sort(key=lambda x: version_key(x[0]))
    jars.append(versions[-1][1])

items = [os.path.join(backend_dir, 'target', 'classes')] + jars
items = [p.replace('\\', '/') for p in items]
cp = ';'.join(items)
out = os.path.join(os.path.dirname(__file__), 'cp.txt')
with open(out, 'w', encoding='utf-8') as w:
    w.write(cp)
print('classpath 已生成: %s' % out)
print('条目数=%d 总长度=%d' % (len(items), len(cp)))