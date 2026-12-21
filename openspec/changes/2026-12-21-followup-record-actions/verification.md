# 跟进与回访记录验收

2026-12-21 在本地隔离环境完成。

- 服务端离线 Maven 运行 AuthLoginPolicyTest、CrmWorkflowTest、CrmHttpIntegrationTest，合计 87 项通过，零跳过。覆盖 V15 迁移、他人或跨客户删除、修订冲突、删除后附件与历史入口保护、统计及提醒、双向保留另一条记录、回访附件原子保存、拒绝跟进任务参数和独立任务审批。
- 网页生产构建通过，node --test 45 项通过。LocalCustomerBrowserTest 在 Chrome、回环服务和隔离 H2 下通过。使用《客户档案与商城订单-20261217实测.xlsx》确认两笔订单可从档案查看。写跟进只填回访日期，完成回访后核对两条记录的管理操作，修改回访、取消再确认删除、修改原跟进并验证提醒未重启、删除原跟进，数据库核实两条删除标记和一条完成时间。原企业联系人流程通过。
- 安卓先检查 Gradle --dry-run，编译主程序、资源、单测、仪器测试源码成功。JUnitCore 执行 CRM、人员和任务表单测试共 58 项通过。两个入口共用 CrmEditActivity.completeAndRecord，回访草稿无旧正文、提醒及任务参数。仪器测试仅编译，未做真机验收。
- OpenSpec 变更及 CRM 主规范严格校验通过，git diff --check 通过。
- 本地验收时未生成或安装 APK。删除保留数据库审计历史和附件存储，原记录和附件不再对外可见。

## 后续发布

按用户授权已发布网页端及后端，完成 V15 迁移及公网核验，见[发布记录](../../../docs/deployments/2026-12-21-followup-record-actions.md)。安卓界面仍需更新客户端。
