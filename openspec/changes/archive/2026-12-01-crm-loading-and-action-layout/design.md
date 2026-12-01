## Context
只读核对云端jar SHA为bbd36de，缺少CrmController和CrmMigration。手机默认地址指向该云端。CRM水平操作栏三个按钮等分宽度但无外边距；日志筛选固定104dp，通讯录随文字测量。
## Decisions
- 完成云端副本迁移、真实鉴权接口和旧表摘要验证再更新；启动仅允许新增CRM表，原表内容必须不变。冷备与程序回滚保留，不在运行后盲目覆盖用户业务数据。
- 用可换行等宽操作栏统一间距和行高，自适应可用宽度和字体。日志将两个动作放在独立顶部横栏，避免压缩标题；同一按钮资源样式，不在全项目统一加边框。
- CRM初始化采用可取消请求和明确状态，失败时隐藏新增、禁用依赖未加载元数据的筛选，保留查询重试，重新初始化成功后再加载列表。HTTP异常读取服务端错误；404解释为当前服务暂不可用，不泄露部署细节到产品流程。
## Risks
云端包含旧版本原表 → 副本比对、冷备、启动后摘要核验；UI设备约束 → 任务图先检、编译和JVM布局策略测试，仪器测试仅编译，未执行设备验收如实说明。

## Runtime regression found in isolated validation
- `/crm/meta` additionally failed under Spring's transactional CGLIB proxy because the controller read `service.access` directly. Proxy field access does not dispatch to the initialized service target.
- Inject `CrmAccess` into the controller independently and make the service dependency private. The real authenticated embedded-server regression now asserts the service is proxied and requests metadata as both administrator and employee, including action permissions and personnel data.
