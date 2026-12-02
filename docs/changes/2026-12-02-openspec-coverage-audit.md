# 最近界面修改的OpenSpec覆盖审计

本文件是2026-12-02上传前的事后覆盖核对，不冒充事前规格。核对范围是当前相对 `e48bb938fcfd494e47184f1396ec515cbb63eb91` 的全部待上传修改；各轮事前提案、用户确认和增量规范保留在对应归档中。

## 四轮变更链

| 归档 | 用户要求与实施边界 | 主要验收与记录 |
|---|---|---|
| `2026-12-02-company-calendar-header-layout` | 完整月/周/日标签，宽度不足调整操作排列；美化建议先给用户确认 | 标签单行、原切换保留；最初布局策略后续暴露的问题仍保留记录 |
| `2026-12-02-product-ui-consistency` | 仅实施获批前四项：按钮、搜索筛选、字体间距、点击语义；补充中文和标签行要求 | 客户详情直接展示、会员全套权益、权限和服务跳转保留；未批准图表/任务卡片/插画不实施 |
| `2026-12-02-calendar-control-label-regression` | 显式完整标签，今天单行；用户指定三个入口棕底和日志筛选浅底深字 | 新颜色要求覆盖上一轮的次按钮选择；加入实际文字和控件边界检查，不删除历史决策 |
| `2026-12-02-company-tabs-width-reservation` | 根据再次反馈定位正式测量时标签区域归零，预留标签和按钮各自宽度 | 完整页面及同一实例反复窄宽切换；之前修复未到根因的事实保留 |

这些归档的主要求已同步到 `openspec/specs/crm/spec.md`。纯建议、构建交付和本次审计分别是建议/证据文档，不作为额外功能授权。

## 如何防止偏移

以公司视图标签为例，不变的目标一直是“完整保留月视图、周视图、日视图，单行，不缩字，原切换可用”。初次改布局、之后补显式文字、再修正零宽测量，都是围绕同一目标推进，不能把目标偷换为删掉标签。用户后来指定入口按钮改棕底，作为明确的新要求记录并覆盖原次按钮选择；未批准的统计图仍被排除。每轮归档把当前规则同步到主规范，下一轮以主规范和最新用户要求核对。

OpenSpec可以固定目标、范围、变更理由和验收条件，不能保证实现一次成功。此次标签问题多次未解决也说明：结构校验和编译不能代替设备界面验收。未执行的仪器测试始终注明“仅编译”，不改写为已通过真机测试。

## 上传前证据

- OpenSpec全部13项主规范严格校验通过；四份新增归档均保留提案、增量规范、已完成任务和实施/验收记录。
- Android Java、资源、仪器测试源码编译通过；278项JVM测试通过，失败/错误/跳过均0。
- 管理员端36项测试、生产构建和18项隔离浏览器检查通过；未将隔离数据验证冒充正式服务数据验收。
- 用户随后明确授权桌面APK，应用debug构建成功，签名校验通过且桌面副本SHA256一致。交付证据追加在宽度修复记录，未生成测试APK、未安装到设备。
- 此次上传代码、测试、OpenSpec和文档；本机缓存、正式数据、密钥、构建目录及桌面APK不加入Git历史。不重复打包，不部署云端。
- 当前远程为 `yangnayangnay/Project-Pandora`。用户最后链接 `Project-Pandor` 未找到可访问仓库，因此沿用此前反复确认且已核验的现有仓库。

## 文件覆盖清单

下表由当前差异清单核对生成；每个生产代码、资源或测试修改都必须有对应变更，存在未映射文件时停止提交。

| 文件 | 对应OpenSpec变更（2026-12-02） |
|---|---|
| `app/src/androidTest/java/com/example/project_pandora/ui/crm/CrmRecordPresentationTest.java` | `product-ui-consistency` |
| `app/src/androidTest/java/com/example/project_pandora/ui/widget/CalendarControlsTest.java` | `calendar-control-label-regression` |
| `app/src/androidTest/java/com/example/project_pandora/ui/widget/CompanyCalendarHeaderTest.java` | `company-calendar-header-layout`, `calendar-control-label-regression`, `company-tabs-width-reservation` |
| `app/src/main/java/com/example/project_pandora/ui/crm/CrmActivity.java` | `product-ui-consistency` |
| `app/src/main/java/com/example/project_pandora/ui/crm/CrmDetailActivity.java` | `product-ui-consistency` |
| `app/src/main/java/com/example/project_pandora/ui/crm/CrmDetailBusinesses.java` | `product-ui-consistency` |
| `app/src/main/java/com/example/project_pandora/ui/crm/CrmRecordCards.java` | `product-ui-consistency` |
| `app/src/main/java/com/example/project_pandora/ui/crm/CrmScreen.java` | `product-ui-consistency` |
| `app/src/main/java/com/example/project_pandora/ui/crm/CrmTaskPickerActivity.java` | `product-ui-consistency` |
| `app/src/main/java/com/example/project_pandora/ui/crm/CrmTypeStyles.java` | `product-ui-consistency` |
| `app/src/main/java/com/example/project_pandora/ui/log/LogFragment.java` | `product-ui-consistency` |
| `app/src/main/java/com/example/project_pandora/ui/task/TaskDetailsActivity.java` | `product-ui-consistency` |
| `app/src/main/java/com/example/project_pandora/ui/view/ViewFragment.java` | `company-calendar-header-layout`, `calendar-control-label-regression` |
| `app/src/main/java/com/example/project_pandora/ui/widget/ActionButtons.java` | `product-ui-consistency` |
| `app/src/main/java/com/example/project_pandora/ui/widget/CalendarDateHeader.java` | `calendar-control-label-regression` |
| `app/src/main/java/com/example/project_pandora/ui/widget/CalendarHeaderMetrics.java` | `company-calendar-header-layout` |
| `app/src/main/java/com/example/project_pandora/ui/widget/CompanyCalendarHeader.java` | `company-calendar-header-layout`, `calendar-control-label-regression`, `company-tabs-width-reservation` |
| `app/src/main/java/com/example/project_pandora/ui/widget/FilterActions.java` | `product-ui-consistency` |
| `app/src/main/java/com/example/project_pandora/ui/widget/SectionActionRow.java` | `product-ui-consistency` |
| `app/src/main/java/com/example/project_pandora/ui/widget/TaskScheduleView.java` | `calendar-control-label-regression` |
| `app/src/main/res/color/company_calendar_tab_text.xml` | `company-calendar-header-layout` |
| `app/src/main/res/color/record_tab_text.xml` | `product-ui-consistency` |
| `app/src/main/res/layout/activity_company_person_logs.xml` | `calendar-control-label-regression` |
| `app/src/main/res/layout/activity_crm.xml` | `product-ui-consistency` |
| `app/src/main/res/layout/fragment_log.xml` | `product-ui-consistency`, `calendar-control-label-regression` |
| `app/src/main/res/layout/fragment_mindmap.xml` | `calendar-control-label-regression` |
| `app/src/main/res/layout/fragment_view.xml` | `company-calendar-header-layout`, `product-ui-consistency`, `calendar-control-label-regression`, `company-tabs-width-reservation` |
| `app/src/main/res/layout/preview_schedule_month.xml` | `calendar-control-label-regression` |
| `app/src/main/res/layout/view_calendar_today_button.xml` | `calendar-control-label-regression` |
| `app/src/main/res/layout/view_company_calendar_tab.xml` | `company-calendar-header-layout`, `calendar-control-label-regression` |
| `app/src/main/res/layout/view_crm_record.xml` | `product-ui-consistency` |
| `app/src/main/res/layout/view_crm_secondary_action.xml` | `product-ui-consistency`, `calendar-control-label-regression` |
| `app/src/main/res/layout/view_crm_tabs.xml` | `product-ui-consistency` |
| `app/src/main/res/layout/view_record_tab.xml` | `product-ui-consistency` |
| `app/src/main/res/layout/view_text_action_button.xml` | `product-ui-consistency` |
| `app/src/main/res/values/calendar_controls.xml` | `calendar-control-label-regression` |
| `app/src/main/res/values/company_calendar_header.xml` | `company-calendar-header-layout` |
| `app/src/main/res/values/pandora_styles.xml` | `product-ui-consistency` |
| `app/src/main/res/values/ui_consistency.xml` | `product-ui-consistency` |
| `app/src/test/java/com/example/project_pandora/ui/widget/CalendarHeaderMetricsTest.java` | `company-calendar-header-layout` |
| `openspec/specs/crm/spec.md` | `company-calendar-header-layout`, `product-ui-consistency`, `calendar-control-label-regression`, `company-tabs-width-reservation` |
| `pandora-web/src/App.vue` | `product-ui-consistency` |
| `pandora-web/src/components/FilterToggle.vue` | `product-ui-consistency` |
| `pandora-web/src/components/RecordStatus.vue` | `product-ui-consistency` |
| `pandora-web/src/views/crm/AssociatedBusinesses.vue` | `product-ui-consistency` |
| `pandora-web/src/views/crm/BusinessTaskForm.vue` | `product-ui-consistency` |
| `pandora-web/src/views/crm/CrmView.vue` | `product-ui-consistency` |
| `pandora-web/src/views/crm/CustomerRecordGroup.vue` | `product-ui-consistency` |
| `pandora-web/src/views/crm/MembershipOptionsPanel.vue` | `product-ui-consistency` |
| `pandora-web/src/views/crm/RecordLinks.vue` | `product-ui-consistency` |
| `pandora-web/src/views/crm/ServiceRecords.vue` | `product-ui-consistency` |

核对结果：51个代码/资源/测试/主规范文件全部映射，未映射0个；其余文件为对应归档、建议及验收/交付/审计文档。
