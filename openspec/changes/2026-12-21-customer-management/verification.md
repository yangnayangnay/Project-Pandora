# 2026-12-21 客户管理验证

## 结果

| 范围 | 结果 | 核对内容 |
| --- | --- | --- |
| OpenSpec | 通过 | 变更、CRM 主规范、任务主规范分别严格校验 |
| 后端隔离库 | 85 项通过 | AuthLoginPolicyTest 14 项、CrmWorkflowTest 60 项、CrmHttpIntegrationTest 11 项，无跳过 |
| 网页 | 构建成功，45 项 Node 测试通过 | 管理员独占登录、日期、生日历法、权限字段和既有表单等。Vite 有大于 500 kB 的分块提示 |
| Chrome 与真实本机服务 | LocalCustomerBrowserTest 1 项通过 | 浏览器登录、实际文件上传、按导入行打开档案、查看两笔订单、商城会员、仅日期回访、编辑、新增、确认删除及数据库断言 |
| Chrome 模拟接口 | 通过 | 非管理员旧会话返回登录，旧业务地址跳转客户管理，授权和员工页面无导入入口 |
| 安卓 | 主源码、资源、单元和仪器测试源码编译成功，54 项 JVM 测试通过 | CRM、人员和任务表单，覆盖权限、零金额、日期和生日边界 |

## 指定实测表

只使用工作区《客户档案与商城订单-20261217实测.xlsx》作为导入文件。原文件未修改。预置 4 份匹配客户档案，隔离库连续 3 次导入，每次 18 行、5 行匹配、13 行待核对。4 个关联会员的客户订单数依次为 0、1、1、2。另 1 笔订单初始未匹配，另有 12 行没有商城用户名称。共 5 笔订单，重复导入后没有增加。额外验证了补建对应客户后的重新关联、冲突绑定和同名歧义不覆盖原记录。浏览器独立验证使用全新的 H2 数据库。上述匹配数量基于测试预置档案，不代表生产库结果。

## 复核方式

- Maven 选测 AuthLoginPolicyTest、CrmWorkflowTest、CrmHttpIntegrationTest，并传入 -Dcrm.realWorkbook=true。浏览器回归单独选测 LocalCustomerBrowserTest，启用 -Dcrm.browserWorkbook=true。需让 Node 能加载 Playwright，CRM_WEB_BUILD 指向相对 pandora-web 的构建目录，CRM_TEST_CHROME 可指定本机 Chrome 可执行文件。测试启动仅监听回环地址的随机端口，测试账号只在隔离库生成。
- 网页使用 npm run build 及 node --test。安卓使用 Gradle 离线执行两个 Java 编译目标 compileDebugUnitTestJavaWithJavac、compileDebugAndroidTestJavaWithJavac，均先检查 --dry-run，随后以 JUnitCore 运行 JVM 测试。
- 删除按归档处理，校验修订号，保留历史及审计。新选回访日期按上海时间当日 23:59 保存。农历生日按登记月日匹配普通月，档案无闰月标记。
- 本地验收阶段未生成或安装 APK，实测数据仅写入隔离库。尚需安卓设备验证窄屏工具栏、日期选择器、卡片底部生日提醒、Android ICU 农历春节和删除交互。

## 后续发布

经用户授权，2026-12-21 19:42:36（北京时间）完成服务器后端和网页端更新。详见[发布记录](../../../docs/deployments/2026-12-21-customer-management.md)。
