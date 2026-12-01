## 1. 修复与验证
- [x] 1.1 核对真实端点及旧后端，建立加载错误和恢复场景测试。
- [x] 1.2 实现统一操作栏、CRM初始化恢复和页面UI自查，覆盖窄屏、大字号、隐藏按钮布局策略。
- [x] 1.3 后端全量回归、网页构建、无APK任务图及Android编译/JVM测试。
- [x] 1.4 云端副本验收与备份更新，核对旧表摘要及接口可用，记录未做设备验收和手机包生效边界。

## Evidence
See `docs/changes/2026-12-01-crm-loading-and-action-layout.md`. Backend: 514 passed; Android JVM: 264 passed plus Java/resources and instrumented-source compilation; web: 30 passed and build. Isolated authenticated CRM smoke passed. Production deployed and live version/health/web verified; all existing table hashes unchanged. No APK generated or installed; device UI execution remains outside this validation.
