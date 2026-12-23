## 验收记录

- OpenSpec 变更严格校验通过。对照代码确认仅在客户档案操作行启用单行布局，未回访与新增均由 CrmScreen.button 创建。下拉选项跳过 PENDING，保留统计和回访记录所用的原标签与模式编号。
- 检查 Gradle 任务图后，compileDebugJavaWithJavac、compileDebugUnitTestJavaWithJavac、compileDebugAndroidTestJavaWithJavac 及其资源处理通过。未生成或安装 APK。
- JUnitCore 执行安卓 CRM 测试及 ActionRowMetricsTest，共 54 项通过，覆盖未完成回访的日期范围、已完成记录排除及按钮间距计算。
- SpacedActionRowTest 新增 288dp 可用宽度下带计数、选中及新增权限变化的同排布局用例，覆盖 1、1.5 和 2 倍字号。仅完成编译，未做设备界面验收。设备上还需核对筛选展开和折叠、再次点击退出、重置和打开回访菜单。
