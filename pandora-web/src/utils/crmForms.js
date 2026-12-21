export const customerTypes = [{ value: 'PERSON', label: '个人客户' }, { value: 'ENTERPRISE', label: '企业客户' }]
export const statuses = [{ value: 'PLANNED', label: '待开展' }, { value: 'IN_PROGRESS', label: '进行中' }, { value: 'COMPLETED', label: '已完成' }, { value: 'CANCELLED', label: '已取消' }]
const enumLabels={CUSTOMER:'客户',MALL_MEMBER:'未关联商城会员',BUSINESS:'业务',EMPLOYEE:'员工',CONTRACT:'合同',ADMIN:'系统管理员',FOUNDER:'创始人',DEPT_HEAD:'部门负责人',TEAM_LEADER:'团队负责人',READ:'查看基本资料',EDIT:'编辑资料',CONTACT:'查看联系方式',ORDER:'查看订单',CONTRACT_READ:'查看合同',CONTRACT_EDIT:'编辑合同',PENDING:'待审核',APPROVED:'已通过',REJECTED:'已退回',NOT_CONNECTED:'未接入',NOT_CONFIGURED:'未配置',MONTHLY:'按月',YEARLY:'按年',ONE_TIME:'一次性',OTHER:'其他',PRE_TAX:'税前',POST_TAX:'税后',UNSPECIFIED:'未注明'}
export const labels = value => [...customerTypes, ...statuses].find(o => o.value === value)?.label || enumLabels[value] || value || '—'
export const contractSections = [
  ['甲方', [
    ['party_a_name', '甲方名称'],
    ['party_a_representative', '法定代表人或主要负责人']
  ]],
  ['乙方', [
    ['party_b_name', '姓名'],
    ['party_b_gender', '性别'],
    ['party_b_id_number', '公民身份号码'],
    ['party_b_contact', '联系方式'],
    ['party_b_address', '住址', 'textarea']
  ]],
  ['协议期限', [
    ['signed_on', '签署日期', 'date'],
    ['starts_on', '生效日期', 'date'],
    ['ends_on', '终止日期', 'date']
  ]],
  ['约定条款', [
    ['duties', '约定职责', 'textarea'],
    ['compensation', '劳务报酬', 'textarea'],
    ['compensation_amount', '劳务报酬金额', 'money'],
    ['compensation_currency', '币种代码'],
    ['compensation_period', '发放周期', 'compensationPeriod'],
    ['compensation_tax_basis', '税前或税后', 'compensationTaxBasis'],
    ['notes', '合同说明', 'textarea']
  ]]
]
export const schemas = {
  customers: [['name', '客户名称', 'text', true], ['kind', '客户类型', 'customerTypes', true], ['owner_id', '负责人', 'people'], ['collaborator_ids', '协同负责人', 'customerPeopleMulti'], ['phone', '联系方式'], ['wechat','微信'], ['city','城市'], ['company','公司'], ['referrer','介绍人'], ['preferences','偏好','textarea'], ['birthday', '生日', 'date'], ['birthday_calendar', '生日历法', 'birthdayCalendar'], ['email', '邮箱'], ['address', '地址'], ['notes', '备注', 'textarea'], ['source', '数据来源'], ['external_id', '外部编号']],
  collaborators: [['collaborator_ids', '协同负责人', 'customerPeopleMulti']],
  businesses: [['name', '业务名称', 'text', true], ['kind', '业务类型', 'businessTypes', true], ['owner_id', '主要负责人', 'people', true], ['participant_ids', '参与员工', 'peopleMulti'], ['customer_ids', '关联客户', 'customersMulti'], ['task_ids', '关联任务', 'tasksMulti'], ['status', '开展情况', 'status', true], ['starts_on', '开始日期', 'date'], ['ends_on', '结束日期', 'date'], ['notes', '业务说明', 'textarea']],
  contacts: [['name', '联系人姓名', 'text', true], ['title', '职务/关系说明'], ['phone', '联系方式'], ['email', '邮箱']],
  memberships: [['option_id', '会员资格', 'catalogMemberships', true], ['starts_on', '生效日期', 'date'], ['ends_on', '到期日期', 'date']],
  entitlements: [['membership_id', '所属会员资格', 'memberships', true], ['name', '权益名称', 'text', true], ['description', '权益说明', 'textarea']],
  services: [['name', '服务名称', 'text', true], ['membership_id', '关联会员资格', 'memberships'], ['entitlement_id', '关联权益', 'entitlements'], ['occurred_on', '服务日期', 'date', true], ['status', '完成情况', 'serviceStatus', true], ['quantity', '实际服务数量', 'quantity', true], ['notes', '交付说明', 'textarea']],
  contracts: [['employee_id', '员工', 'people', true], ['name', '合同名称', 'text', true], ...contractSections.flatMap(([, fields]) => fields)],
  employees: [['hired_on', '入职日期', 'date'], ['left_on', '离职日期', 'date'], ['duties', '岗位职责', 'textarea'], ['business_identity', '业务身份说明']],
  grants: [['resource_type', '对象类型', 'resourceTypes', true], ['resource_id', '对象编号', 'number', true], ['user_id', '授权人员', 'grantPeople', true], ['permission', '权限', 'permissions', true]]
}
export function formPayload(kind, form) {
  const result = Object.fromEntries(schemas[kind].filter(([key]) => form[key] !== undefined).map(([key, , type]) => [key, type?.endsWith('Multi') ? [...(form[key] || [])] : form[key]]))
  for (const key of ['revision', 'task_ids']) if (form[key] !== undefined) result[key] = Array.isArray(form[key]) ? [...form[key]] : form[key]
  if(kind==='customers' && form.birthday_basis!==undefined) result.birthday_basis=form.birthday_basis
  return result
}
export function validDates(form) {
  return (!form.starts_on || !form.ends_on || form.starts_on <= form.ends_on)
    && (!form.hired_on || !form.left_on || form.hired_on <= form.left_on)
}
export function fieldLimit(kind,key) {
  if(key==='notes')return ['memberships','services'].includes(kind)?1000:2000
  if(key==='name')return ['businesses','services','contracts'].includes(kind)?160:120
  if(kind==='contracts')return {party_a_name:160,party_b_gender:32,party_b_id_number:32,party_b_contact:80,party_b_address:300,compensation:1000,compensation_currency:3,duties:2000}[key] || 120
  return {preferences:500,content:2000,next_action:300,duties:2000,description:1000,address:300,phone:32,email:128,external_id:128,source:64,business_identity:200,system_name:80}[key] || 120
}
