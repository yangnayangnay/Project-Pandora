## Implementation
- [x] 1. 核对二期、复用点及权限/类型管理确认。
- [x] 2. 后端安全组合筛选、类型元数据及任务关联规则。
- [x] 3. 两端筛选/负责人跳转、日历、日期和任务侧选择器复用。
- [x] 4. 验证审批及权限回归、无APK编译、网页交互与迁移。
- [x] 5. 文档、规范同步与实际生效范围说明。

## Evidence
See `docs/changes/2026-12-01-crm-business-task-workflow.md`. Backend 522 tests, Android 265 JVM tests plus Java/resources/instrumented-source compilation, web 33 tests and build passed. No-APK task graph checked; Android device UI not executed. Browser fixtures passed relationship filters, calendar, type management and business-context task creation, including narrow/light/dark views. Production-copy migration, original-column hashes, type permissions and authenticated task association smoke passed. Backend/web deployed and final versions/health verified; production receipt confirms original-column values unchanged. No APK generated or installed.
