## Implementation
- [x] 1. 记录权限确认与保留规则。
- [x] 2. 手机自动筛选、合并计数与全产品刷新图标。
- [x] 3. 完善Web授权筛选、对象选择与关联导航。
- [x] 4. 备份并更新既有情境数据、关联任务及限定管理员查看授权。
- [x] 5. 完成回归、发布核验、说明文档与规范同步。

## Evidence
See `docs/changes/2026-12-01-crm-live-filter-and-workflow.md`. Backend: 518 passed; Android JVM: 264 passed plus source/resource/instrumented-source compilation after no-APK task graph inspection; web: 32 passed and actual browser fixture workflow passed. Production backend/web deployed with existing table hashes unchanged. Scenario curation then committed after backup with unrelated tables unchanged and repeat safety validated. Administrator has only 16 customer, 22 business and 5 contract READ grants for these records. No APK generated or installed; Android device UI not executed.
