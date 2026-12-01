<template>
  <section class="crm-page">
    <el-alert v-if="meta.can_grant" title="客户、业务和合同按显式授权展示。新增授权时可搜索选择对象；管理员身份不自动开放资料。" type="info" :closable="false" />
    <p class="workflow-guide">客户是服务对象，业务是一次活动或服务，任务是具体待办。先建客户，再在业务中选择客户、参与员工及相关任务；各页面只展示你有权查看的关联。</p>
    <el-tabs v-model="section" @tab-change="changeSection"><el-tab-pane v-for="tab in tabs" :key="tab[0]" :label="tab[1]" :name="tab[0]" /></el-tabs>
    <div class="tools"><el-button :loading="loading" aria-label="刷新" title="刷新" @click="load"><el-icon><Refresh /></el-icon></el-button><el-button :aria-expanded="filtersOpen" aria-controls="crm-filters" @click="filtersOpen=!filtersOpen">筛选{{ activeFilters ? ` (${activeFilters})` : '' }}<el-icon class="filter-arrow"><ArrowUp v-if="filtersOpen"/><ArrowDown v-else/></el-icon></el-button><el-button v-if="(meta.can_create && ['customers','businesses'].includes(section))||section==='grants'" type="primary" @click="edit(section)">新增</el-button><span class="result-count" role="status">{{ section==='employees' ? `筛选 ${rows.length} 人 / 在职员工 ${employeeTotal} 人` : `${section==='businesses'?selectedBusinessDay+' · ':''}共 ${filteredRows.length} 条可见记录` }}</span></div>
    <div v-show="filtersOpen" id="crm-filters" class="filter-panel">
      <el-input v-model="query" clearable :placeholder="section==='grants'?'姓名/工号/对象编号':section==='employees'?'搜索姓名或工号':'名称/联系方式查询'" :aria-label="section==='grants'?'搜索授权':section==='employees'?'搜索姓名或工号':'名称或联系方式查询'" @keyup.enter="load" />
      <template v-if="section==='grants'">
        <el-select v-model="grantType" clearable placeholder="全部对象类型" aria-label="授权对象类型" @change="load"><el-option v-for="item in resourceTypes" :key="item.value" v-bind="item" /></el-select>
        <el-select v-model="grantPermission" clearable placeholder="全部权限" aria-label="授权权限" @change="load"><el-option v-for="item in permissions" :key="item.value" v-bind="item" /></el-select>
        <el-select v-model="grantRecipient" filterable clearable placeholder="全部授权人员" aria-label="授权人员筛选" @change="load"><el-option v-for="item in options('grantPeople')" :key="item.value" v-bind="item" /></el-select>
      </template>
      <el-select v-if="['customers','businesses'].includes(section)" v-model="customerKind" placeholder="全部类型" clearable aria-label="类型筛选" @change="load"><el-option v-for="t in section==='customers'?customerTypes:(meta.business_type_catalog||[]).map(item=>({value:item.name,label:item.name}))" :key="t.value" v-bind="t" /></el-select>
      <BusinessRelationshipFilters v-if="['customers','businesses'].includes(section)" v-model="relationshipFilters" :customers-only="section==='customers'" :people="meta.people||[]" :customers="filterCustomers" :tasks="filterTasks" @change="load"/>
      <template v-if="section==='employees'">
        <el-select v-model="employeeRole" placeholder="全部职级" clearable aria-label="职级筛选" @change="load"><el-option v-for="(label,value) in employeeRoles" :key="value" :value="value" :label="label" /></el-select>
        <el-select v-model="employeeDepartment" placeholder="全部部门" clearable aria-label="部门筛选" @change="()=>{employeeTeam='';load()}"><el-option v-for="item in departments" :key="item.id" :value="item.id" :label="item.name" /></el-select>
        <el-select v-model="employeeTeam" placeholder="全部团队" clearable aria-label="团队筛选" @change="load"><el-option v-for="item in teams" :key="item.id" :value="item.id" :label="item.name" /></el-select>
      </template>
      <el-button @click="resetFilters">重置</el-button>
    </div>
    <div v-if="section==='businesses'" class="tools"><el-button @click="calendarVisible=!calendarVisible">日历 / 列表</el-button><el-button v-if="meta.can_grant" @click="typesVisible=true">业务类型管理</el-button><span v-for="type in meta.business_type_catalog||[]" :key="type.id" class="business-type-label" :style="{background:businessColor(meta.business_type_catalog,type.name),color:'#2c2823'}">{{ type.name }}</span></div>
    <BusinessCalendar v-model:selected-day="selectedBusinessDay" v-if="section==='businesses'&&calendarVisible" :records="rows" :types="meta.business_type_catalog||[]" @open="id=>open('businesses',id)"/>
    <div v-if="meta.can_grant&&section==='customers'" class="tools"><el-button @click="membershipOptionsVisible=true">会员资格与权益选项</el-button></div>
    <MembershipOptionsPanel v-if="meta.can_grant" v-model="membershipOptionsVisible"/>
    <BusinessTypesPanel v-model="typesVisible" @saved="load"/>
    <BusinessTaskForm v-model="taskFormVisible" :business="detailKind==='businesses'?detail:{}" :task="editingTask" :people="meta.people||[]" @saved="()=>{load();if(detailVisible)loadDetail()}"/>
    <el-alert v-if="error" :title="error" type="error" :closable="false" />
    <div v-if="section==='employees'" v-loading="loading" class="employee-grid"><button v-for="person in rows" :key="person.id" type="button" class="employee-card" @click="openRow(person)"><strong>{{ person.real_name||person.username }}</strong><span>工号 {{ person.employee_no||person.username }}</span><span class="employee-role">{{ employeeRoles[person.role]||person.role }}</span><span>{{ employeeOrganization(person) }}</span><span class="card-action">查看档案 →</span></button><el-empty v-if="!rows.length&&!loading" description="暂无符合条件的员工" /></div>
    <el-table v-else :data="filteredRows" v-loading="loading" stripe :empty-text="section==='businesses'?'当天暂无符合条件的业务，可切换日期或筛选':'暂无权限范围内的记录'" @row-click="openRow">
      <el-table-column prop="id" label="编号" width="80" /><el-table-column :prop="section==='grants'?'real_name':'name'" label="名称/人员" min-width="160" show-overflow-tooltip />
      <el-table-column v-if="['customers','businesses'].includes(section)" label="类型"><template #default="{row}">{{ labels(row.kind) }}</template></el-table-column>
      <el-table-column v-if="section==='businesses'" label="状态"><template #default="{row}">{{ labels(row.status) }}</template></el-table-column>
      <el-table-column v-if="section==='customers'" prop="owner_name" label="负责人" /><el-table-column v-if="section==='employees'" prop="department_name" label="部门" />
      <el-table-column v-if="section==='contracts'" prop="employee_name" label="员工" /><el-table-column v-if="section==='contracts'" prop="ends_on" label="到期日期" />
      <el-table-column v-if="section==='grants'" label="对象类型"><template #default="{row}">{{ labels(row.resource_type) }}</template></el-table-column><el-table-column v-if="section==='grants'" prop="resource_id" label="对象编号" /><el-table-column v-if="section==='grants'" label="权限"><template #default="{row}">{{ permissionLabel(row.permission) }}</template></el-table-column>
      <el-table-column v-if="section==='grants'" prop="username" label="工号" min-width="110" />
      <el-table-column label="操作" width="90"><template #default="{row}"><el-button v-if="section==='grants'" text type="danger" @click.stop="revoke(row)">撤销</el-button><el-button v-else text type="primary" @click.stop="openRow(row)">查看</el-button></template></el-table-column>
    </el-table>
    <el-drawer v-model="detailVisible" :title="detail.name||detail.person?.real_name||'档案详情'" size="min(880px, 95vw)" destroy-on-close>
      <el-alert v-if="detailError" :title="detailError" type="error" :closable="false" /><div v-loading="detailLoading">
      <div class="tools"><el-button v-if="detailTrail.length" @click="backToRecord">返回上一档案</el-button><el-button v-if="detail.can_edit" type="primary" @click="edit(detailKind,detail)">编辑资料</el-button><el-button @click="loadDetail" aria-label="刷新" title="刷新"><el-icon><Refresh /></el-icon></el-button></div>
      <p class="record-context">{{ detailKind==='customers'?'客户档案':detailKind==='businesses'?'业务与服务':detailKind==='employees'?'员工档案':'合同档案' }}<span v-if="detailTrail.length"> · 来自 {{ detailTrail[detailTrail.length-1].name }}</span></p>
      <h3>基础资料</h3><el-descriptions :column="1" border><el-descriptions-item v-for="[key,label] in visibleDetailFields" :key="key" :label="key==='kind'&&detailKind==='businesses'?'业务类型':label">{{ key==='source'&&String(detail[key]).startsWith('CODEX_CRM_')?'\u624b\u5de5\u5f55\u5165':labels(detail[key]) }}</el-descriptions-item><template v-if="detailKind==='employees'"><el-descriptions-item label="工号">{{ detail.person?.employee_no||detail.person?.username }}</el-descriptions-item><el-descriptions-item label="职级">{{ employeeRoles[detail.person?.role] }}</el-descriptions-item><el-descriptions-item label="组织归属">{{ employeeOrganization(detail.person||{}) }}</el-descriptions-item></template><el-descriptions-item v-else label="档案编号">{{ detail.id }}</el-descriptions-item></el-descriptions>
      <template v-if="detailKind==='customers'">
        <el-alert v-if="!detail.can_contact" title="联系方式等字段未授权，已隐藏" type="info" :closable="false" />
        <el-collapse v-model="expandedSections" class="customer-record-sections"><el-collapse-item v-for="group in groups" :key="group.key" :name="group.key"><template #title><div class="group-title"><strong>{{ group.label }}（{{ detail[group.key]?.length||0 }}）</strong><el-button v-if="group.key!=='entitlements'&&detail.can_manage&&(group.key!=='contacts'||(detail.kind==='ENTERPRISE'&&detail.can_contact))" text type="primary" @click.stop="edit(group.key)">{{ group.key==='memberships'?'录入会员资格':group.key==='entitlements'?'录入权益定义':group.key==='services'?'记录服务交付':'新增联系人' }}</el-button></div></template><el-table :data="detail[group.key]||[]" size="small" empty-text="暂无记录"><el-table-column prop="name" label="名称" min-width="130"/><el-table-column v-for="col in group.cols" :key="col[0]" :label="col[1]" min-width="110" show-overflow-tooltip><template #default="{row}">{{ labels(row[col[0]]) }}</template></el-table-column></el-table></el-collapse-item></el-collapse>
        <el-collapse v-if="secondaryDetailFields.length"><el-collapse-item title="更多资料" name="more"><el-descriptions :column="1" border><el-descriptions-item v-for="[key,label] in secondaryDetailFields" :key="key" :label="label">{{ key==='source'&&String(detail[key]).startsWith('CODEX_CRM_')?'手工录入':detail[key] }}</el-descriptions-item></el-descriptions></el-collapse-item></el-collapse>
        <h3>关联业务</h3><AssociatedBusinesses :key="`${detailKind}-${detailId}`" :records="detail.businesses||[]" :types="meta.business_type_catalog||[]" :customers="detailCustomers" :tasks="detailTasks" @open="id=>open('businesses',id)"/>
        <h3>订单与消费记录</h3><el-alert title="商城尚未接入，不计算营收或虚构订单同步结果。订单字段需单独授权。" :closable="false" type="info" /><el-table v-if="detail.can_order" :data="detail.orders||[]" empty-text="暂无已接入订单"><el-table-column v-for="col in [['source','来源'],['external_id','订单号'],['order_amount','订单金额'],['paid_amount','实收'],['refund_amount','退款']]" :key="col[0]" :prop="col[0]" :label="col[1]" /></el-table>
      </template>
      <template v-if="detailKind==='businesses'"><h3>主要负责人</h3><RecordLinks :records="[{id:detail.owner_id,real_name:detail.owner_name,username:meta.people.find(p=>p.id===detail.owner_id)?.username}]" employee @open="id=>open('employees',id)"/><h3>关联客户</h3><RecordLinks :records="detail.customers" @open="id=>open('customers',id)" /><h3>参与员工</h3><RecordLinks :records="detail.participants" employee @open="id=>open('employees',id)" /><h3>服务交付记录</h3><ServiceRecords :records="detail.services" /><div class="group-title"><h3>关联任务（本人可见）</h3><el-button v-if="detail.can_edit" type="primary" @click="()=>{editingTask=null;taskFormVisible=true}">创建任务并关联</el-button></div><el-table :data="detail.tasks||[]" empty-text="没有你可查看的关联任务"><el-table-column prop="id" label="编号" /><el-table-column prop="name" label="名称" /><el-table-column label="操作"><template #default="{row}"><el-button text type="primary" @click="openTask(row.id)">查看任务</el-button></template></el-table-column></el-table></template>
      <template v-if="detailKind==='employees'"><h3>岗位职责与业务身份</h3><p>{{ detail.profile?.[0]?.duties||'暂无可查看职责' }}</p><p>{{ detail.profile?.[0]?.business_identity }}</p><h3>负责或参与的业务（当前可见范围）</h3><AssociatedBusinesses :key="`${detailKind}-${detailId}`" :records="detail.businesses||[]" :types="meta.business_type_catalog||[]" :customers="detailCustomers" :tasks="detailTasks" @open="id=>open('businesses',id)"/><h3>参与的服务记录（当前可见范围）</h3><ServiceRecords :records="detail.services" /><div class="group-title"><h3>合同档案</h3><el-button v-if="detail.can_contract_create" type="primary" @click="edit('contracts',{employee_id:detail.person.id})">新增合同</el-button></div><RecordLinks :records="detail.contracts" @open="id=>open('contracts',id)" /></template>
      <template v-if="detailKind==='contracts'"><el-alert title="合同自动提醒尚未配置，当前仅保存期限和档案。" type="info" :closable="false" /><h3>合同附件</h3><el-upload v-if="detail.can_edit" :http-request="upload" :show-file-list="false" accept=".pdf,.png,.jpg,.jpeg" :disabled="uploading"><el-button :loading="uploading">上传PDF或图片（不超过5MB）</el-button></el-upload><el-table :data="detail.attachments||[]" empty-text="暂无合同附件"><el-table-column prop="name" label="附件" /><el-table-column prop="byte_size" label="字节数" /><el-table-column label="操作"><template #default="{row}"><el-button text type="primary" @click="download(row)">下载</el-button></template></el-table-column></el-table></template>
      </div>
    </el-drawer>
    <el-dialog v-model="taskVisible" title="关联任务详情" width="min(620px, 95vw)"><div v-loading="taskLoading"><el-alert v-if="taskError" :title="taskError" type="error" :closable="false"/><el-descriptions v-else :column="1" border><el-descriptions-item label="任务">{{ taskRecord.name }}</el-descriptions-item><el-descriptions-item label="状态">{{ labels(taskRecord.status) }}</el-descriptions-item><el-descriptions-item label="负责人">{{ taskRecord.assignee_real_name||taskRecord.assignee_name }}</el-descriptions-item><el-descriptions-item label="进度说明">{{ taskRecord.progress_note||'暂无' }}</el-descriptions-item></el-descriptions><el-button v-if="detailKind==='businesses'&&detail.can_edit" @click="()=>{editingTask=null;taskFormVisible=true}">创建任务并关联当前业务</el-button><el-button v-if="taskRecord.id" @click="()=>{editingTask=taskRecord;taskFormVisible=true}">修改任务及业务关联</el-button></div></el-dialog>
    <el-dialog v-model="editing" :title="formId?'编辑资料':'新增资料'" width="min(640px, 95vw)" :close-on-click-modal="false" :before-close="closeEditor">
      <el-alert v-if="formError" :title="formError" type="error" :closable="false" />
      <el-form ref="formRef" :model="form" label-position="top" :disabled="saving"><el-form-item v-for="[key,label,type,required] in schemas[formKind]||[]" :key="key" :label="label" :prop="key" :rules="required?[{required:true,message:`请填写${label}`,trigger:'change'}]:[]">
        <el-select v-if="formKind==='grants'&&key==='resource_id'" v-model="form.resource_id" filterable remote :remote-method="searchTargets" :loading="targetsLoading" :disabled="!form.resource_type" style="width:100%" placeholder="输入对象名称或编号搜索" @visible-change="visible=>visible&&searchTargets('')"><el-option v-for="item in grantTargets" :key="item.id" :value="item.id" :label="`${item.name||item.real_name||item.username} · ${item.employee_no||item.username||'#'+item.id}`" /></el-select>
        <el-select v-else-if="isChoice(type)" v-model="form[key]" :multiple="type.endsWith('Multi')" filterable clearable style="width:100%" :placeholder="`请选择${label}`"><el-option v-for="opt in options(type)" :key="opt.value" :value="opt.value" :label="opt.label"><span v-if="type==='businessTypes'" class="business-type-label" :style="{background:businessColor(meta.business_type_catalog,opt.value),color:'#2c2823'}">{{ opt.label }}</span><span v-else>{{ opt.label }}</span></el-option></el-select>
        <el-date-picker v-else-if="type==='date'" v-model="form[key]" type="date" value-format="YYYY-MM-DD" style="width:100%" /><el-input-number v-else-if="type==='number'||type==='quantity'" v-model="form[key]" :min="type==='quantity'?0.01:1" :precision="type==='quantity'?2:0" /><el-input v-else v-model="form[key]" :type="type==='textarea'?'textarea':'text'" :rows="3" :maxlength="fieldLimit(formKind,key)" />
      </el-form-item><el-form-item v-if="formKind==='memberships'&&form.option_id" label="包含权益"><div>{{ membershipCatalog.entitlements.filter(item=>item.enabled&&item.membership_option_id===form.option_id).map(item=>item.name).join('、')||'该会员暂未配置启用权益' }}</div></el-form-item><el-checkbox v-if="formKind==='customers'" v-model="form.acknowledge_duplicate">如联系方式重复，我已核对并确认为独立客户</el-checkbox></el-form>
      <template #footer><el-button :disabled="saving" @click="closeEditor()">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
    </el-dialog>
  </section>
</template>
<script setup>
import { ref, computed, onMounted, onBeforeUnmount,watch } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { crmGet,crmSave,crmRevoke,crmUpload,crmDownload } from '@/api/crm'
import { schemas,formPayload,customerTypes,statuses,labels,validDates,fieldLimit } from '@/utils/crmForms'
import RecordLinks from './RecordLinks.vue'
import ServiceRecords from './ServiceRecords.vue'
import { employeeRoles,employeeOrganization,organizationOptions } from '@/utils/crmDirectory'
import { getTask } from '@/api/task'
import BusinessRelationshipFilters from './BusinessRelationshipFilters.vue'
import BusinessTypesPanel from './BusinessTypesPanel.vue'
import MembershipOptionsPanel from './MembershipOptionsPanel.vue'
import BusinessCalendar from './BusinessCalendar.vue'
import AssociatedBusinesses from './AssociatedBusinesses.vue'
import {businessOnDay} from '@/utils/businessCalendarLayout'
import BusinessTaskForm from './BusinessTaskForm.vue'
import {businessColor} from '@/utils/crmBusinessTypes' 
const meta=ref({people:[],business_types:[]}),section=ref('customers'),query=ref(''),customerKind=ref(''),rows=ref([]),error=ref(''),loading=ref(false)
const membershipOptionsVisible=ref(false),membershipCatalog=ref({memberships:[],entitlements:[]})
const relationshipFilters=ref({}),filterCustomers=ref([]),filterTasks=ref([]),typesVisible=ref(false),calendarVisible=ref(true),taskFormVisible=ref(false),editingTask=ref(null)
const selectedBusinessDay=ref(new Date().toLocaleDateString('en-CA')),detailCustomers=ref([]),detailTasks=ref([]),expandedSections=ref([])
const filtersOpen=ref(true),employeeRole=ref(''),employeeDepartment=ref(''),employeeTeam=ref(''),employeeTotal=ref(0)
const grantType=ref(''),grantPermission=ref(''),grantRecipient=ref(''),grantTargets=ref([]),targetsLoading=ref(false)
const resourceTypes=[{value:'CUSTOMER',label:'客户'},{value:'BUSINESS',label:'业务'},{value:'EMPLOYEE',label:'员工档案/合同'},{value:'CONTRACT',label:'指定合同'}]
const departments=computed(()=>organizationOptions(meta.value.people,'department'))
const teams=computed(()=>organizationOptions(meta.value.people,'team',employeeDepartment.value))
const activeFilters=computed(()=>[query.value,customerKind.value,employeeRole.value,employeeDepartment.value,employeeTeam.value,grantType.value,grantPermission.value,grantRecipient.value,...Object.values(relationshipFilters.value)].filter(Boolean).length)
const detailVisible=ref(false),detail=ref({}),detailKind=ref('customers'),detailId=ref(),detailLoading=ref(false),detailError=ref('')
const detailTrail=ref([])
const taskVisible=ref(false),taskRecord=ref({}),taskLoading=ref(false),taskError=ref('')
async function openTask(id){taskVisible.value=true;taskLoading.value=true;taskError.value='';taskRecord.value={};try{taskRecord.value=(await getTask(id)).data}catch(e){taskError.value=errorMessage(e)}finally{taskLoading.value=false}}
const editing=ref(false),form=ref({}),formRef=ref(),formKind=ref('customers'),formId=ref(),formError=ref(''),saving=ref(false),uploading=ref(false),customerChoices=ref([]),businessChoices=ref([]),taskChoices=ref([])
let listSequence=0,detailSequence=0,original='',savePath='',queryTimer,targetSequence=0
watch(query,()=>{clearTimeout(queryTimer);listSequence++;queryTimer=setTimeout(load,350)})
watch(()=>form.value.resource_type,()=>{if(formKind.value==='grants'){form.value.resource_id=undefined;form.value.permission=undefined;grantTargets.value=[];targetSequence++}})
async function searchTargets(q){if(!form.value.resource_type)return;const seq=++targetSequence;targetsLoading.value=true;try{const res=await crmGet('grant-targets',{resource_type:form.value.resource_type,q});if(seq===targetSequence)grantTargets.value=res.data}catch(e){if(seq===targetSequence)formError.value=errorMessage(e)}finally{if(seq===targetSequence)targetsLoading.value=false}}
const tabs=computed(()=>[['customers','客户档案'],['businesses','业务与服务'],['employees','员工参与与档案'],['contracts','合同档案'],...(meta.value.can_grant?[['grants','业务授权']]:[])])
const detailFields=[['name','名称'],['kind','类型'],['status','状态'],['phone','联系方式'],['email','邮箱'],['address','地址'],['source','来源'],['external_id','外部编号'],['starts_on','开始日期'],['ends_on','结束日期'],['notes','说明']]
const visibleDetailFields=computed(()=>detailFields.filter(([key])=>detail.value[key]&&!(detailKind.value==='customers'&&['source','external_id','notes'].includes(key))))
const secondaryDetailFields=computed(()=>detailFields.filter(([key])=>detail.value[key]&&['source','external_id','notes'].includes(key)))
const errorMessage=error=>error.response?.data?.message||error.message||'请求失败，请重试'
const permissions=[{value:'READ',label:'查看基本资料'},{value:'EDIT',label:'编辑资料'},{value:'CONTACT',label:'查看联系方式'},{value:'ORDER',label:'查看订单字段'},{value:'CONTRACT_READ',label:'查看员工合同'},{value:'CONTRACT_EDIT',label:'管理员工合同'}]
const permissionLabel=value=>permissions.find(p=>p.value===value)?.label||value
const filteredRows=computed(()=>section.value==='businesses'?businessOnDay(rows.value,selectedBusinessDay.value):section.value==='contracts'?rows.value.filter(r=>`${r.name||''}${r.employee_name||''}`.toLowerCase().includes(query.value.trim().toLowerCase())):rows.value)
const groups=[{key:'contacts',label:'企业联系人',cols:[['title','职务/关系'],['phone','联系方式']]},{key:'memberships',label:'会员资格',cols:[['system_name','体系'],['starts_on','生效日期'],['ends_on','到期日期']]},{key:'entitlements',label:'权益定义',cols:[['membership_id','会员编号'],['description','说明']]},{key:'services',label:'权益使用与服务交付',cols:[['occurred_on','日期'],['quantity','数量'],['status','状态']]}]
async function load(){clearTimeout(queryTimer);const seq=++listSequence,selected=section.value;loading.value=true;error.value='';rows.value=[];try{const [metadata,res]=await Promise.all([crmGet('meta'),crmGet(selected,{q:query.value.trim(),kind:customerKind.value||undefined,role:employeeRole.value||undefined,department:employeeDepartment.value||undefined,team:employeeTeam.value||undefined,resource_type:grantType.value||undefined,permission:grantPermission.value||undefined,user_id:grantRecipient.value||undefined,...relationshipFilters.value})]);if(seq===listSequence){meta.value=metadata.data;if(selected==='businesses'){const [clients,work]=await Promise.all([crmGet('customers'),crmGet('tasks')]);if(seq!==listSequence)return;filterCustomers.value=clients.data;filterTasks.value=work.data}rows.value=selected==='employees'?res.data.people:res.data||[];if(selected==='employees')employeeTotal.value=res.data.total}}catch(e){if(seq===listSequence){error.value=errorMessage(e);meta.value={people:[],business_types:[]}}}finally{if(seq===listSequence)loading.value=false}}
function resetFilters(){relationshipFilters.value={};query.value='';customerKind.value='';employeeRole.value='';employeeDepartment.value='';employeeTeam.value='';grantType.value='';grantPermission.value='';grantRecipient.value='';load()}
function changeSection(){rows.value=[];resetFilters()}
function openRow(row){if(section.value!=='grants'){detailTrail.value=[];detailVisible.value=false;open(section.value,row.id)}}
function open(kind,id){if(detailVisible.value&&detailId.value)detailTrail.value.push({kind:detailKind.value,id:detailId.value,name:detail.value.name||detail.value.person?.real_name||'档案'});detailKind.value=kind;detailId.value=id;detail.value={};detailVisible.value=true;loadDetail()}
function backToRecord(){const previous=detailTrail.value.pop();if(previous){detailKind.value=previous.kind;detailId.value=previous.id;detail.value={};loadDetail()}}
async function loadDetail(){const seq=++detailSequence;detailLoading.value=true;detailError.value='';try{const res=await crmGet(`${detailKind.value}/${detailId.value}`);if(seq===detailSequence){detail.value=res.data;expandedSections.value=[];detailCustomers.value=[];detailTasks.value=[];if(['customers','employees'].includes(detailKind.value)){const [customers,tasks]=await Promise.all([crmGet('customers'),crmGet('tasks')]);if(seq===detailSequence){detailCustomers.value=customers.data;detailTasks.value=tasks.data}}}}catch(e){if(seq===detailSequence)detailError.value=errorMessage(e)}finally{if(seq===detailSequence)detailLoading.value=false}}
function isChoice(type){return type&&!['text','textarea','date','number','quantity'].includes(type)}
function options(type){const people=meta.value.people.map(p=>({value:p.id,label:`${p.real_name||p.username} · ${p.employee_no||p.username} · ${employeeOrganization(p)}`}));
 if(type==='people'||type==='peopleMulti')return people
 if(type==='grantPeople')return [...people,{value:meta.value.actor_id,label:'系统管理员（显式授权）'}].filter(p=>p.value)
 if(type==='customerTypes')return customerTypes
 if(type==='status'||type==='serviceStatus')return statuses.filter(p=>type!=='serviceStatus'||p.value!=='IN_PROGRESS')
 if(type==='businessTypes')return meta.value.business_types.map(value=>({value,label:value}))
 if(type==='tasksMulti')return taskChoices.value.map(t=>({value:t.id,label:t.name}))
 if(type==='customersMulti')return customerChoices.value.map(c=>({value:c.id,label:c.name}))
 if(type==='businesses')return businessChoices.value.map(c=>({value:c.id,label:c.name}))
 if(type==='catalogMemberships')return membershipCatalog.value.memberships.filter(item=>item.enabled).map(item=>({value:item.id,label:`${item.system_name} · ${item.name}`}))
 if(type==='memberships')return (detail.value.memberships||[]).map(c=>({value:c.id,label:`${c.name} · ${c.system_name}`}))
 if(type==='entitlements')return (detail.value.entitlements||[]).filter(e=>e.membership_id===form.value.membership_id).map(c=>({value:c.id,label:c.name}))
 if(type==='resourceTypes')return resourceTypes
 if(type==='permissions')return permissions.filter(p=>['READ','EDIT'].includes(p.value)||(form.value.resource_type==='CUSTOMER'&&['CONTACT','ORDER'].includes(p.value))||(form.value.resource_type==='EMPLOYEE'&&p.value.startsWith('CONTRACT_')))
 return []}
async function edit(kind,row={}){if(kind==='memberships'){try{membershipCatalog.value=(await crmGet('membership-options')).data}catch(e){ElMessage.error(errorMessage(e));return}}formKind.value=kind;formId.value=row.id;formError.value='';form.value={...formPayload(kind,row)};
 if(kind==='employees'){formId.value=detail.value.person.id;form.value={duties:detail.value.profile?.[0]?.duties||'',business_identity:detail.value.profile?.[0]?.business_identity||'',...(detail.value.profile?.[0]?{revision:detail.value.profile[0].revision}:{})}}
 if(kind==='businesses'){try{const [customers,tasks]=await Promise.all([crmGet('customers'),crmGet('tasks')]);customerChoices.value=customers.data;taskChoices.value=tasks.data}catch{return}form.value.status||='PLANNED';form.value.owner_id||=meta.value.actor_id;form.value.customer_ids||=[];form.value.participant_ids||=[]}
 if(kind==='services'){try{businessChoices.value=(await crmGet('businesses')).data}catch{return}form.value.status||='COMPLETED';form.value.quantity||=1}
 if(kind==='customers')form.value.kind||='PERSON'
 savePath=['contacts','memberships','entitlements','services'].includes(kind)?`customers/${detailId.value}/${kind}`:`${kind}${formId.value?'/'+formId.value:''}`;original=JSON.stringify(form.value);editing.value=true}
async function allowDiscard(){if(saving.value)return false;if(JSON.stringify(form.value)!==original){try{await ElMessageBox.confirm('尚有未保存修改，确定放弃？','离开编辑',{type:'warning'})}catch{return false}}return true}
async function closeEditor(done){if(!await allowDiscard())return;editing.value=false;if(typeof done==='function')done()}
async function save(){if(saving.value)return;try{await formRef.value.validate()}catch{return}if(!validDates(form.value)){formError.value='结束日期不能早于开始日期';return}saving.value=true;formError.value='';try{const payload=formPayload(formKind.value,form.value);if(formKind.value==='customers')payload.acknowledge_duplicate=!!form.value.acknowledge_duplicate;await crmSave(savePath,payload,!!formId.value);editing.value=false;ElMessage.success('保存成功');await load();if(detailVisible.value)await loadDetail()}catch(e){formError.value=errorMessage(e)}finally{saving.value=false}}
async function revoke(row){try{await ElMessageBox.confirm('撤销后该人员将失去此项授权，是否继续？','撤销授权');await crmRevoke(row.id);load()}catch{}}
async function upload({file,onSuccess,onError}){uploading.value=true;try{await crmUpload(detailId.value,file);onSuccess({});loadDetail()}catch(e){onError(e)}finally{uploading.value=false}}
async function download(row){try{const res=await crmDownload(row.id);const url=URL.createObjectURL(res.data);const a=document.createElement('a');a.href=url;a.download=row.name;a.click();setTimeout(()=>URL.revokeObjectURL(url),1000)}catch{ElMessage.error('下载失败或无访问权限')}}
const beforeUnload=e=>{if(editing.value&&JSON.stringify(form.value)!==original){e.preventDefault();e.returnValue=''}}
onBeforeRouteLeave(async()=>!editing.value||await allowDiscard())
onMounted(async()=>{window.addEventListener('beforeunload',beforeUnload);await load()})
onBeforeUnmount(()=>{clearTimeout(queryTimer);listSequence++;targetSequence++;window.removeEventListener('beforeunload',beforeUnload)})
</script>
<style scoped>
.crm-page{max-width:1440px;margin:0 auto}.tools,.group-title{display:flex;align-items:center;flex-wrap:wrap;gap:12px;margin:16px 0}.tools .el-input{width:240px;max-width:100%}.tools .el-select{width:160px}.group-title{justify-content:space-between}h3{margin:20px 0 12px;font-size:16px;font-weight:600}:deep(.el-alert){margin:12px 0}:deep(.el-descriptions__content),p{white-space:pre-wrap;overflow-wrap:anywhere}
.crm-page{color:var(--el-text-color-primary)}.tools :deep(.el-button+.el-button){margin-left:0}.filter-panel{display:flex;flex-wrap:wrap;gap:12px;padding:16px;margin-bottom:16px;border:1px solid var(--el-border-color-light);border-radius:16px;background:var(--el-bg-color)}.filter-panel .el-input{width:260px;max-width:100%}.filter-panel .el-select{width:160px}.result-count{color:var(--el-text-color-regular);font-size:14px;margin-left:auto}.employee-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(min(260px,100%),1fr));gap:16px}.employee-card{display:flex;flex-direction:column;align-items:flex-start;gap:8px;min-width:0;padding:20px;text-align:left;border:1px solid var(--el-border-color-light);border-radius:16px;background:var(--el-bg-color);color:var(--el-text-color-regular);font:inherit;cursor:pointer;overflow-wrap:anywhere;transition:border-color .16s ease,background-color .16s ease}.employee-card strong{font-size:18px;color:var(--el-text-color-primary)}.employee-role{font-weight:600;color:var(--el-text-color-primary)}.card-action{color:var(--el-color-primary);font-size:14px;margin-top:4px}.employee-card:hover{border-color:var(--el-color-primary)}.employee-card:focus-visible{outline:2px solid var(--el-color-primary);outline-offset:3px}.employee-card:active{background:var(--el-fill-color-light)}:deep(.el-drawer__body){background:var(--el-bg-color);color:var(--el-text-color-primary)}@media(prefers-reduced-motion:reduce){.employee-card{transition:none}}
.business-type-label{display:inline-flex;padding:5px 10px;border-radius:8px;font-size:13px;border:1px solid var(--el-border-color)}
.customer-record-sections{margin-top:20px}.customer-record-sections .group-title{width:100%;padding-right:12px;margin:8px 0;gap:8px}.customer-record-sections :deep(.el-collapse-item__header){min-height:56px;height:auto}.customer-record-sections :deep(.el-collapse-item__content){padding:12px 0 20px}.employee-card{background:var(--el-bg-color)}
</style>
