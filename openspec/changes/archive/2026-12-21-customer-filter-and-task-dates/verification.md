# 验证记录

- 客户筛选移除按跟进员工、筛选天数及旧候选/天数输入实现；状态只保存/恢复客户范围模式，不读取旧archive.staff、archive.quiet、archive.expiry。默认30天阈值保留，回访菜单不再携带隐藏作者条件。
- 保留对接人员筛选和跟进记录页的作者/方式下拉；重置和客户统计深色同排样式不变。
- 已有任务和待创建任务日期均经过DateCompat.toLocalDateTime，复用任务详情的本地分钟格式，空值显示未登记。
- Gradle dry-run确认无APK生成/安装任务，安卓源码、资源和仪器测试源码编译以及JVM测试成功。新增DateCompatTest覆盖偏移/UTC标记、毫秒、本地时间、日期和空值。未执行设备UI验收。
- 本次仅核对已省金额链路，未修改金额计算、导入或权限逻辑。说明记录在docs/changes/customer-savings-logic.md，包括快照覆盖、重复行与空值边界。
- docs/changes/customer-archive-ui-review.md已撤回筛选天数提案，并细化前三组说明；其余额外美化继续待审核，没有实施。
- 之前修改、未提交报告和测试资料保留，未部署、未打包APK、未上传GitHub。
