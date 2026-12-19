#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""分析 .m2 中重复构件（同一 artifact 存在多版本），用于精确构建运行 classpath。"""
import os
import re
from collections import defaultdict

repo = os.path.expanduser('~/.m2/repository')
groups = defaultdict(list)
for d, _, fs in os.walk(repo):
    for f in fs:
        if not f.endswith('.jar'):
            continue
        if f.endswith('-sources.jar') or f.endswith('-javadoc.jar'):
            continue
        # 路径形如 .../groupId/artifactId/version/file.jar
        parts = os.path.relpath(os.path.join(d, f), repo).replace('\\', '/').split('/')
        if len(parts) < 3:
            continue
        version = parts[-2]
        artifact = parts[-3]
        group = '/'.join(parts[:-3])
        groups[(group, artifact)].append((version, os.path.join(d, f)))

dups = {k: v for k, v in groups.items() if len(v) > 1}
print('重复构件数量:', len(dups))
for (g, a), vs in sorted(dups.items()):
    print('%s:%s -> %s' % (g, a, sorted(v[0] for v in vs)))