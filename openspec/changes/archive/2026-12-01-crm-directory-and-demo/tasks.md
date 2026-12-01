## Implementation
- [x] 1. 核对二期原文、现有规范、云端人员及数据差异。
- [x] 2. 修复人员来源、组织规范化、工号、人数与搜索筛选，保留权限范围。
- [x] 3. 收集UI确认并按确认范围实现，或明确保留待确认方案。
- [x] 4. 制作并验证幂等测试数据，备份后填充，提供账号测试路径。
- [x] 5. 完成后端回归、前端检查、无APK编译与规范校验，记录线上与源码生效边界。

## Evidence
See `docs/changes/2026-12-01-crm-directory-and-demo.md`. Backend 517 passed; Android JVM 264 passed plus Java/resources/instrumented-source compilation after no-APK task graph inspection; web 32 passed and browser fixtures passed. Isolated authenticated demo and repeat-fill checks passed. Production backend/web deployed and verified, existing table hashes unchanged at deployment; demo rows then explicitly added after backup with full original-row retention checks. No APK generated or installed; no Android device execution.
