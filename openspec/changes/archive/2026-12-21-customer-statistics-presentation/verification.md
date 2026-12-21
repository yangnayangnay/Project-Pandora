# 客户统计美化验收记录

## 用户确认与实施范围
用户明确“采纳客户统计的美化方案”。本变更在实施前建立，仅实施审核文档A1—A2；新增客户、其他筛选、任务选择页等额外美化均未实施。先前的修复与本地性能测试材料保留。

## 实现
- CrmArchiveFilters原有统计循环、来源source、权限及匹配条件不变，仍在原Material弹窗打开。
- 新增CrmStatisticsView仅接收原计数，顶部显示客户总数和跟进记录数；跟进状态6项、会员情况2项、服务结果4项，保留全部12项明细，原全部客户计数由顶部总数展示。
- 统计视图采用现有SpacedActionRow、SectionActionRow、字体和色彩资源；浅色白底、深色随主题。数字加粗，组间留白，组内分隔，数值与标签并列，窄宽度自动分行，内容可滚动。
- 只读卡片/统计行没有点击操作或导航箭头，朗读按统计行分组。统计说明明确分类可重叠、范围口径和既有30天阈值；删除旧说明中已失效的“点选项目”文案。
- 统计按钮仍为与重置同排等宽主按钮，仅增加主题着色的矢量柱形图标。未恢复已删除的跟进员工和天数按钮。

## 验证
- 先执行Gradle dry-run并核对无assemble、APK package、install、connectedAndroidTest等任务。packageDebugResources为编译中间资源，未生成APK。
- compileDebugJavaWithJavac、compileDebugAndroidTestJavaWithJavac、testDebugUnitTest成功；314项JVM测试全部通过。
- 静态核对12个明细分类索引完整且各出现一次；XML资源解析通过，git diff --check通过。
- 核对现有主题中主/次文字在统计卡片和页面背景的颜色对比，浅色/深色均达到4.5:1。无硬编码新文字颜色、字号缩小或省略策略。
- 新增CrmStatisticsViewTest包含浅色/深色、字号1/1.6/2倍、240/360/600dp宽度、0客户和大数值、分类标签/数量及只读语义检查。该仪器测试仅源码编译，未运行，不能作为设备验收通过证据。
- OpenSpec严格结构校验和主规范校验通过后归档。

## 交付边界
未生成、安装或复制APK，未上传或部署，未执行设备界面验收。真机/模拟器的小屏、横屏和大字体视觉效果仍需在后续获准构建上验收。

## 后续已授权交付
用户随后明确要求上传GitHub并打包APK。此后assembleDebug构建成功，签名校验通过，SHA256为52499f9f21d31c236a0a35bd45d88fe909253f962ec8152d8bdacbc46f20ecdb。APK通过Release作为测试包交付，不安装设备、不宣称设备验收通过。生日兼容修复仍需同步发布后端，详见docs/changes/customer-archive-apk-delivery.md。
