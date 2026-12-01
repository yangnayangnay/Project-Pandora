# 二期验收记录（2026-12-01）

## 已执行

- 后端完整回归514项，0失败、0错误、0跳过。其中CRM业务测试23项和实际HTTP集成测试1项；使用独立内存数据库，不修改正式数据。
- 后端覆盖：增量DDL重复执行保持既有密码和任务；客户重复联系方式确认与外部键唯一；多客户/多员工关联回显及失败回滚；修订冲突；搜索、详情、关联回查、权限撤销、离职账号和附件越权；合同上传格式拒绝与事务回滚文件清理；会员/权益跨客户校验；离职参与人历史查询与不可再次分配。
- 实际HTTP测试包含真实登录、原JWT与会话过滤链、服务事务代理、客户/业务/会员/服务接口、参与可见范围及合同独立授权。仅内存测试账号，无云端调用。
- Android任务图检查无APK生成/安装任务；Java及资源编译、仪器测试源码编译通过；258项JVM单元测试通过。
- Web30项测试通过，Vite生产构建通过；仍有原有大文件块提示，无构建失败。
- 隔离浏览器7项检查通过：客户入口与范围提示、客户详情会员及未接入提示、错误保留草稿、保存回显、多客户与多员工回显、小屏抽屉边界、现有夜间主题变量。浏览器使用明确的测试接口夹具；不将此当作真实后端集成，后端另由上述HTTP测试验证。
- OpenSpec变更严格校验通过；AGENTS.md与OpenSpec上下文共同固化全项目后续变更约束和用户确认边界。
- 完成后同步crm、employee-contracts及personnel-audit主规范并归档至`2026-12-01-crm-phase-two`，补写新能力Purpose，主规范严格校验通过。

本地日志：`.build-temp/crm-backend-final.log`、`crm-android-taskgraph.log`、`crm-android-final.log`、`crm-web-tests.log`、`crm-web-final.log`、`crm-browser-result.json`。浏览器截图：`.build-temp/crm-browser.png`。

## 明确未执行

- 没有生成、复制或安装应用APK或仪器测试APK；没有真机UI、息屏或设备无障碍验收。手机端主题和大字号采用原资源并完成源码编译，不能替代设备验收。
- 没有部署云端、运行本机正常业务库升级、改动正式账号或推送GitHub。当前仅工作区源码与文档变更。
- 没有接入未提供文档的商城API；没有虚构订单同步、自动权益扣减退款、营收统计或合同自动提醒。

## 主要实现位置

- `pandora-backend/src/main/java/com/pandora/backend/crm/` 和 `src/main/resources/db/crm_v1.sql`。
- `app/src/main/java/com/example/project_pandora/ui/crm/`、`data/remote/CrmApi.java`、公司/日志/通讯录入口及复用的选人页。
- `pandora-web/src/views/crm/`、`src/api/crm.js`、`src/utils/crmForms.js` 与菜单路由。
- 业务范围、权限矩阵、接口和迁移说明：`docs/changes/2026-12-01-crm-phase-two.md`。
