<template>
  <section class="crm-page">
    <template v-if="!archived">
    <el-alert v-if="!personnel && meta.can_grant" title="现有合同由管理员和创始人编辑，其他人员可按授权查看。" type="info" :closable="false" />
    <el-button v-if="personnel && canManagePersonnel" tag="router-link" to="/user" text>返回人员管理</el-button>
    <el-tabs class="crm-nav-tabs" v-model="section" @tab-change="changeSection"><el-tab-pane v-for="tab in tabs" :key="tab[0]" :label="tab[1]" :name="tab[0]" /></el-tabs>
    <div class="tools"><el-button :loading="loading" aria-label="刷新" title="刷新" @click="load"><el-icon><Refresh /></el-icon></el-button><FilterToggle v-model:expanded="filtersOpen" :count="activeFilters" controls="crm-filters"/><el-button v-if="section==='grants'" type="primary" @click="edit(section)">新增</el-button><span class="result-count" role="status">{{ section==='employees' ? `筛选 ${rows.length} 人 / 在职员工 ${employeeTotal} 人` : `${section==='businesses'?selectedBusinessDay+' · ':''}共 ${filteredRows.length} 条可见记录` }}</span></div>
    <div class="search-surface"><el-input v-model="query" clearable :placeholder="section==='grants'?'姓名/工号/对象编号':section==='employees'?'搜索姓名或工号':'搜索名称'" :aria-label="section==='grants'?'搜索授权':section==='employees'?'搜索姓名或工号':'搜索名称'" @keyup.enter="load" /></div>
    <div v-show="filtersOpen" id="crm-filters" class="filter-panel">

      <template v-if="section==='grants'">
        <el-select v-model="grantType" clearable placeholder="全部对象类型" aria-label="授权对象类型" @change="load"><el-option v-for="item in resourceTypes" :key="item.value" v-bind="item" /></el-select>
        <el-select v-model="grantPermission" clearable placeholder="全部权限" aria-label="授权权限" @change="load"><el-option v-for="item in permissions" :key="item.value" v-bind="item" /></el-select>
        <el-select v-model="grantRecipient" filterable clearable placeholder="全部授权人员" aria-label="授权人员筛选" @change="load"><el-option v-for="item in options('grantPeople')" :key="item.value" v-bind="item" /></el-select>
      </template>
      <el-select v-if="section==='businesses'" v-model="customerKind" placeholder="全部类型" clearable aria-label="类型筛选" @change="load"><el-option v-for="t in (meta.business_type_catalog||[]).map(item=>({value:item.name,label:item.name}))" :key="t.value" v-bind="t" /></el-select>
      <BusinessRelationshipFilters v-if="section==='businesses'" v-model="relationshipFilters" :people="meta.people" :customers="filterCustomers" :tasks="filterTasks" @change="load"/>
      <template v-if="section==='employees'">
        <el-select v-model="employeeRole" placeholder="全部职级" clearable aria-label="职级筛选" @change="load"><el-option v-for="(label,value) in employeeRoles" :key="value" :value="value" :label="label" /></el-select>
        <el-select v-model="employeeDepartment" placeholder="全部部门" clearable aria-label="部门筛选" @change="()=>{employeeTeam='';load()}"><el-option v-for="item in departments" :key="item.id" :value="item.id" :label="item.name" /></el-select>
        <el-select v-model="employeeTeam" placeholder="全部团队" clearable aria-label="团队筛选" @change="load"><el-option v-for="item in teams" :key="item.id" :value="item.id" :label="item.name" /></el-select>
      </template>
      <el-button text @click="resetFilters">重置</el-button>
    </div>
    <div v-if="section==='businesses'" class="tools"><el-button @click="calendarVisible=!calendarVisible">日历 / 列表</el-button><el-button @click="tasksVisible=true">查看关联任务</el-button><el-button v-if="meta.can_grant" @click="typesVisible=true">业务类型管理</el-button><span v-for="type in meta.business_type_catalog||[]" :key="type.id" class="business-type-label" :style="{background:businessColor(meta.business_type_catalog,type.name),color:'#2c2823'}">{{ type.name }}</span></div>
    <BusinessCalendar v-model:selected-day="selectedBusinessDay" v-if="section==='businesses'&&calendarVisible" :records="rows" :types="meta.business_type_catalog||[]" @open="id=>open('businesses',id)"/>
    <div v-if="meta.can_grant&&section==='grants'" class="tools"><el-button @click="membershipOptionsVisible=true">会员资格与权益选项</el-button></div>
    <MembershipOptionsPanel v-if="meta.can_grant" v-model="membershipOptionsVisible"/>
    <BusinessTypesPanel v-model="typesVisible" @saved="load"/>
    <el-alert v-if="error" :title="error" type="error" :closable="false" />
    <div v-if="section==='employees'" v-loading="loading" class="employee-grid"><button v-for="person in rows" :key="person.id" type="button" class="employee-card" @click="openRow(person)"><strong>{{ person.real_name||person.username }}</strong><span>工号 {{ person.employee_no||person.username }}</span><span class="employee-role">{{ employeeRoles[person.role]||person.role }}</span><span>{{ employeeOrganization(person) }}</span><span class="card-action">查看档案 →</span></button><el-empty v-if="!rows.length&&!loading" description="暂无符合条件的员工" /></div>
    <el-table v-else :data="filteredRows" v-loading="loading" stripe :empty-text="section==='businesses'?'当天暂无符合条件的业务，可切换日期或筛选':'暂无权限范围内的记录'" @row-click="openRow">
      <el-table-column prop="id" label="编号" width="80" /><el-table-column :prop="section==='grants'?'real_name':'name'" label="名称/人员" min-width="160" show-overflow-tooltip />
      <el-table-column v-if="section==='businesses'" label="类型"><template #default="{row}">{{ labels(row.kind) }}</template></el-table-column>
      <el-table-column v-if="section==='businesses'" label="状态"><template #default="{row}"><RecordStatus :value="row.status"/></template></el-table-column>
      <el-table-column v-if="section==='contracts'" label="员工"><template #default="{row}"><el-button text type="primary" @click.stop="open('employees',row.employee_id)">{{ row.employee_name }}</el-button></template></el-table-column><el-table-column v-if="section==='contracts'" prop="ends_on" label="到期日期" />
      <el-table-column v-if="section==='grants'" label="对象类型"><template #default="{row}">{{ labels(row.resource_type) }}</template></el-table-column><el-table-column v-if="section==='grants'" prop="resource_id" label="对象编号" /><el-table-column v-if="section==='grants'" label="权限"><template #default="{row}">{{ permissionLabel(row) }}</template></el-table-column>
      <el-table-column v-if="section==='grants'" prop="username" label="工号" min-width="110" />
      <el-table-column label="操作" width="90"><template #default="{row}"><el-button v-if="section==='grants'" text type="danger" @click.stop="revoke(row)">撤销</el-button><el-button v-else text type="primary" @click.stop="openRow(row)">查看</el-button></template></el-table-column>
    </el-table>
    </template>
    <BusinessTaskForm v-model="taskFormVisible" :business="detailKind==='businesses'?detail:{}" :task="editingTask" :people="meta.people||[]" @saved="()=>{load();if(detailVisible)loadDetail()}"/>
    <el-drawer v-model="detailVisible" :title="detailTitle" :append-to-body="!!archived"
      size="min(880px, 95vw)" destroy-on-close @closed="archived && emit('archive-closed')">
      <el-alert v-if="detailError" :title="detailError" type="error" :closable="false" /><div ref="detailBody" v-loading="detailLoading">
      <div class="tools"><el-button v-if="detailTrail.length" @click="backToRecord">返回上一档案</el-button><el-button v-if="detail.can_edit" @click="edit(detailKind,detail)">编辑资料</el-button><el-button @click="()=>loadDetail()" aria-label="刷新" title="刷新"><el-icon><Refresh /></el-icon></el-button></div>
      <p class="record-context">{{ detailKind==='businesses'?'业务关联':detailKind==='employees'?(archived?'离职档案':'员工档案'):detailKind==='services'?'服务交付':'合同档案' }}<span v-if="detailTrail.length"> · 来自 {{ detailTrail[detailTrail.length-1].name }}</span></p>
      <template v-if="detailKind==='employees' && employeePerson">
        <h3>基础资料</h3>
        <el-descriptions :column="1" border>
          <el-descriptions-item label="姓名">{{ employeePerson.real_name || employeePerson.username || '未登记' }}</el-descriptions-item>
          <el-descriptions-item :label="archived?'原工号':'工号'">{{ employeePerson.employee_no || employeePerson.username || '未登记' }}</el-descriptions-item>
          <el-descriptions-item label="职级">{{ employeeRoles[employeePerson.role] || employeePerson.role || '未登记' }}</el-descriptions-item>
          <el-descriptions-item label="组织归属">{{ employeeOrganization(employeePerson) }}</el-descriptions-item>
          <template v-if="archived">
            <el-descriptions-item label="账号状态">已离职</el-descriptions-item>
            <el-descriptions-item label="账号停用记录">{{ archived.updated_at || '未登记' }}</el-descriptions-item>
            <el-descriptions-item label="保留任务">{{ archived.task_count ?? '—' }}</el-descriptions-item>
            <el-descriptions-item label="保留日志">{{ archived.log_count ?? '—' }}</el-descriptions-item>
          </template>
        </el-descriptions>
      </template>
      <template v-else-if="detail.id && detailKind!=='contracts'">
        <h3>基础资料</h3>
        <el-descriptions :column="1" border>
          <el-descriptions-item v-for="[key,label] in visibleDetailFields" :key="key" :label="label">{{ labels(detail[key]) }}</el-descriptions-item>
          <el-descriptions-item label="档案编号">{{ detail.id }}</el-descriptions-item>
        </el-descriptions>
      </template>
      <template v-if="detailKind==='businesses' && detail.id"><h3>主要负责人</h3><RecordLinks :records="[{id:detail.owner_id,real_name:detail.owner_name,username:meta.people.find(p=>p.id===detail.owner_id)?.username}]" employee @open="openEmployee"/><h3>关联客户</h3><RecordLinks :records="detail.customers" names-only /><h3>参与员工</h3><RecordLinks :records="detail.participants" employee @open="openEmployee" /><div class="group-title"><h3>关联任务（本人可见）</h3><el-button v-if="detail.can_edit" type="primary" @click="()=>{editingTask=null;taskFormVisible=true}">创建任务并关联</el-button></div><el-table :data="detail.tasks||[]" empty-text="没有你可查看的关联任务"><el-table-column prop="id" label="编号" /><el-table-column prop="name" label="名称" /><el-table-column label="操作"><template #default="{row}"><el-button text type="primary" @click="openTask(row.id)">查看任务</el-button></template></el-table-column></el-table></template>
      <template v-if="detailKind==='employees' && detail.person"><el-descriptions v-if="detail.can_read_profile || detail.archived_employment" :column="2" border><el-descriptions-item label="入职日期">{{ employeeDates.hired_on || '未登记' }}</el-descriptions-item><el-descriptions-item label="离职日期">{{ employeeDates.left_on || '未登记' }}</el-descriptions-item></el-descriptions><h3>岗位职责与业务身份</h3><p>{{ detail.profile?.[0]?.duties||'暂无可查看职责' }}</p><p>{{ detail.profile?.[0]?.business_identity }}</p><h3>负责或参与的业务（当前可见范围）</h3><AssociatedBusinesses :key="`${detailKind}-${detailId}`" :records="detail.businesses||[]" :types="meta.business_type_catalog||[]" :customers="detailCustomers" :tasks="detailTasks" @open="id=>open('businesses',id)"/><h3>登记的服务记录（当前可见范围）</h3><ServiceRecords :records="detail.services" @open="id=>open('services',id)"/><div class="group-title"><h3>合同档案</h3><el-button v-if="detail.can_contract_create" type="primary" @click="edit('contracts',{employee_id:detail.person.id})">新增合同</el-button></div><el-table :data="detail.contracts || []" empty-text="暂无可查看的合同">
          <el-table-column prop="name" label="合同名称" />
          <el-table-column label="签署日期"><template #default="{row}">{{ row.signed_on || '未登记' }}</template></el-table-column>
          <el-table-column label="到期日期"><template #default="{row}">{{ row.ends_on || '未登记' }}</template></el-table-column>
          <el-table-column label="操作"><template #default="{row}"><el-button text type="primary" @click="open('contracts',row.id)">查看合同</el-button></template></el-table-column>
        </el-table></template>
      <template v-if="detailKind==='services' && detail.id"><el-descriptions :column="1" border><el-descriptions-item label="服务日期">{{ detail.occurred_on }}</el-descriptions-item><el-descriptions-item label="实际数量">{{ detail.quantity }}</el-descriptions-item><el-descriptions-item label="完成情况"><RecordStatus :value="detail.status"/></el-descriptions-item><el-descriptions-item v-if="detail.membership_name" label="会员资格">{{ detail.membership_name }}</el-descriptions-item><el-descriptions-item v-if="detail.entitlement_name" label="使用权益">{{ detail.entitlement_name }}</el-descriptions-item><el-descriptions-item v-if="detail.notes" label="交付说明">{{ detail.notes }}</el-descriptions-item></el-descriptions><h3>关联客户</h3><RecordLinks :records="detail.customer_name ? [{name:detail.customer_name}] : []" names-only /></template>
      <template v-if="detailKind==='contracts' && detail.id">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="合同名称">{{ detail.name }}</el-descriptions-item>
          <el-descriptions-item label="档案编号">{{ detail.id }}</el-descriptions-item>
        </el-descriptions>
        <section v-for="[heading, fields] in contractSections" :key="heading">
          <h3>{{ heading }}</h3>
          <el-descriptions :column="1" border>
            <el-descriptions-item v-for="[key,label] in fields" :key="key" :label="label">
              {{ String(detail[key] ?? '').trim() || '未登记' }}
            </el-descriptions-item>
          </el-descriptions>
        </section>
        <h3>合同附件</h3>
        <el-upload v-if="detail.can_edit" :http-request="upload" :show-file-list="false" accept=".pdf,.png,.jpg,.jpeg" :disabled="uploading">
          <el-button :loading="uploading">上传PDF或图片（不超过5MB）</el-button>
        </el-upload>
        <el-table :data="detail.attachments||[]" empty-text="暂无合同附件">
          <el-table-column prop="name" label="附件" />
          <el-table-column prop="byte_size" label="字节数" />
          <el-table-column label="操作" min-width="130"><template #default="{row}">
            <el-button text type="primary" :loading="previewLoading === row.id" @click="previewAttachment(row)">预览</el-button>
            <el-button text type="primary" @click="download(row)">下载</el-button>
          </template></el-table-column>
        </el-table>
      </template>
      </div>
    </el-drawer>
    <ContractFilePreview v-model="previewVisible" :file="previewFile" :title="previewTitle" @closed="previewFile = undefined" />
    <el-dialog v-model="tasksVisible" title="任务" width="min(620px,95vw)">
      <el-table :data="filterTasks" empty-text="暂无可见任务">
        <el-table-column prop="name" label="任务名称" />
        <el-table-column label="操作"><template #default="{row}"><el-button text type="primary" @click="openTask(row.id)">查看任务</el-button></template></el-table-column>
      </el-table>
    </el-dialog>
    <el-dialog v-model="taskVisible" title="关联任务详情" width="min(620px, 95vw)"><div v-loading="taskLoading"><el-alert v-if="taskError" :title="taskError" type="error" :closable="false"/><el-descriptions v-else :column="1" border><el-descriptions-item label="任务">{{ taskRecord.name }}</el-descriptions-item><el-descriptions-item label="状态"><RecordStatus :value="taskRecord.status"/></el-descriptions-item><el-descriptions-item label="负责人">{{ taskRecord.assignee_real_name||taskRecord.assignee_name }}</el-descriptions-item><el-descriptions-item label="进度说明">{{ taskRecord.progress_note||'暂无' }}</el-descriptions-item></el-descriptions><template v-if="taskRecord.id">
      <h3>关联业务</h3><RecordLinks :records="taskBusinesses" @open="id=>openTaskRelated('businesses',id)" />
      <h3>关联客户</h3><RecordLinks :records="taskCustomers" names-only />
      <el-button v-if="meta.can_create" @click="edit('businesses',{context_task_id:taskRecord.id, owner_id:meta.actor_id, participant_ids:taskAssignees})">新建业务关联</el-button>
    </template><el-button v-if="taskRecord.id" @click="()=>{editingTask=taskRecord;taskFormVisible=true}">修改任务及业务关联</el-button></div></el-dialog>
    <el-dialog v-model="editing" :title="formId?'编辑资料':'新增资料'" width="min(640px, 95vw)" :close-on-click-modal="false" :before-close="closeEditor">
      <el-alert v-if="formError" :title="formError" type="error" :closable="false" />
      <el-form ref="formRef" :model="form" label-position="top" :disabled="saving">
        <template v-for="[key,label,type,required] in editorFields" :key="key">
        <h3 v-if="formKind==='contracts' && contractHeadings[key]">{{ contractHeadings[key] }}</h3>
        <el-form-item :label="label" :prop="key" :rules="required?[{required:true,message:`请填写${label}`,trigger:'change'}]:[]">
        <el-select v-if="formKind==='grants'&&key==='resource_id'" v-model="form.resource_id" filterable remote :remote-method="searchTargets" :loading="targetsLoading" :disabled="!form.resource_type" style="width:100%" placeholder="输入对象名称或编号搜索" @visible-change="visible=>visible&&searchTargets('')"><el-option v-for="item in grantTargets" :key="item.id" :value="item.id" :label="`${item.name||item.real_name||item.username} · ${item.employee_no||item.username||'#'+item.id}`" /></el-select>
        <el-select v-else-if="isChoice(type)" v-model="form[key]" :disabled="formKind==='contracts' && key==='employee_id'" :multiple="type.endsWith('Multi')" filterable clearable style="width:100%" :placeholder="`请选择${label}`"><el-option v-for="opt in options(type)" :key="opt.value" :value="opt.value" :label="opt.label"><span v-if="type==='businessTypes'" class="business-type-label" :style="{background:businessColor(meta.business_type_catalog,opt.value),color:'#2c2823'}">{{ opt.label }}</span><span v-else>{{ opt.label }}</span></el-option></el-select>
        <el-date-picker v-else-if="type==='date'" v-model="form[key]" type="date" value-format="YYYY-MM-DD" style="width:100%" /><el-input-number v-else-if="type==='number'||type==='quantity'" v-model="form[key]" :min="type==='quantity'?0.01:1" :precision="type==='quantity'?2:0" /><el-input v-else v-model="form[key]" :type="type==='textarea'?'textarea':'text'" :rows="3" :maxlength="fieldLimit(formKind,key)" />
        </el-form-item>
        </template>
      </el-form>
      <template #footer><el-button text :disabled="saving" @click="closeEditor()">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
    </el-dialog>
  </section>
</template>
<script setup>
import { ref, computed, onMounted, onActivated, onDeactivated, onBeforeUnmount, watch, nextTick } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/userStore'
import { ElMessage, ElMessageBox } from 'element-plus'
import { crmGet,crmSave,crmRevoke,crmUpload,crmDownload } from '@/api/crm'
import { schemas,formPayload,statuses,labels,validDates,fieldLimit,contractSections } from '@/utils/crmForms'
import RecordLinks from './RecordLinks.vue'
import ContractFilePreview from '@/components/ContractFilePreview.vue'
import FilterToggle from '@/components/FilterToggle.vue'
import RecordStatus from '@/components/RecordStatus.vue'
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
const props = defineProps({ personnel: Boolean, archived: Object })
const emit = defineEmits(['archive-closed'])
const userStore = useUserStore()
const canManagePersonnel = computed(() => ['ADMIN','FOUNDER'].includes(userStore.role))
const route = useRoute(), router = useRouter()
const meta=ref({people:[],business_types:[]}),section=ref(props.personnel ? 'employees' : 'businesses'),query=ref(''),customerKind=ref(''),rows=ref([]),error=ref(''),loading=ref(false)
const membershipOptionsVisible=ref(false)
const relationshipFilters=ref({}),filterCustomers=ref([]),filterTasks=ref([]),typesVisible=ref(false),calendarVisible=ref(true),taskFormVisible=ref(false),editingTask=ref(null)
const selectedBusinessDay=ref(new Date().toLocaleDateString('en-CA')),detailCustomers=ref([]),detailTasks=ref([])
const filtersOpen=ref(true),employeeRole=ref(''),employeeDepartment=ref(''),employeeTeam=ref(''),employeeTotal=ref(0)
const grantType=ref(''),grantPermission=ref(''),grantRecipient=ref(''),grantTargets=ref([]),targetsLoading=ref(false)
const resourceTypes=[{value:'CUSTOMER',label:'客户'},{value:'MALL_MEMBER',label:'未关联商城会员'},{value:'BUSINESS',label:'业务'},{value:'EMPLOYEE',label:'员工档案/合同'},{value:'CONTRACT',label:'指定合同'}]
const departments=computed(()=>organizationOptions(meta.value.people,'department'))
const teams=computed(()=>organizationOptions(meta.value.people,'team',employeeDepartment.value))
const activeFilters=computed(()=>[query.value,customerKind.value,employeeRole.value,employeeDepartment.value,employeeTeam.value,grantType.value,grantPermission.value,grantRecipient.value,...Object.values(relationshipFilters.value)].filter(Boolean).length)
const detailVisible=ref(false),detail=ref({}),detailKind=ref('employees'),detailId=ref(),detailLoading=ref(false),detailError=ref('')
const previewVisible = ref(false), previewFile = ref(), previewTitle = ref(''), previewLoading = ref(null)
watch([detailVisible, detailKind, detailId], () => { previewVisible.value = false })
const detailBody=ref()
const employeePerson=computed(()=>detail.value.person ||
  (Number(detailId.value)===Number(props.archived?.id) ? props.archived : null))
const employeeDates=computed(()=>detail.value.profile?.[0] || detail.value.archived_employment || {})
const detailTitle=computed(()=>detail.value.name || employeePerson.value?.real_name || employeePerson.value?.username || '档案详情')
const contractHeadings=Object.fromEntries(contractSections.map(([heading,fields])=>[fields[0][0],heading]))
const detailTrail=ref([])
const taskVisible = ref(false), tasksVisible = ref(false), taskRecord = ref({}), taskLoading = ref(false), taskError = ref('')
const taskBusinesses = ref([]), taskCustomers = ref([])
const taskAssignees = computed(() => {
  const task = taskRecord.value
  const ids = task.assignees?.length ? task.assignees.map(person => person.id || person.user_id) : [task.assignee_id]
  return [...new Set(ids.filter(id => id && id !== meta.value.actor_id && meta.value.people.some(person => person.id === id)))]
})
let taskSequence = 0
async function openTask(id) {
  const sequence = ++taskSequence
  taskVisible.value = true
  taskLoading.value = true
  taskError.value = ''
  taskRecord.value = {}
  taskBusinesses.value = []
  taskCustomers.value = []
  try {
    const [businesses, customers] = await Promise.all([
      crmGet(`tasks/${id}/businesses`), crmGet(`tasks/${id}/customers`)
    ])
    const task = await getTask(id)
    if (sequence !== taskSequence) return
    taskBusinesses.value = businesses.data
    taskCustomers.value = customers.data
    taskRecord.value = task.data
  } catch (error) {
    if (sequence === taskSequence) taskError.value = errorMessage(error)
  } finally {
    if (sequence === taskSequence) taskLoading.value = false
  }
}
function openTaskRelated(kind,id) {
  taskVisible.value = false
  tasksVisible.value = false
  open(kind,id)
}
function openEmployee(id) {
  if (props.personnel) open('employees',id)
  else router.push({ name:'PersonnelArchives', query:{ employee:id } })
}
const editing=ref(false),form=ref({}),formRef=ref(),formKind=ref('contracts'),formId=ref(),formError=ref(''),saving=ref(false),uploading=ref(false),customerChoices=ref([]),taskChoices=ref([])
const contextTaskId = ref()
const editorFields = computed(() => (schemas[formKind.value] || []).filter(([key]) =>
  !(contextTaskId.value && key === 'task_ids')))
let listSequence=0,detailSequence=0,original='',savePath='',queryTimer,targetSequence=0
watch(query,()=>{clearTimeout(queryTimer);listSequence++;queryTimer=setTimeout(load,350)})
watch(()=>form.value.resource_type,()=>{if(formKind.value==='grants'){form.value.resource_id=undefined;form.value.permission=undefined;grantTargets.value=[];targetSequence++}})
async function searchTargets(q){if(!form.value.resource_type)return;const seq=++targetSequence;targetsLoading.value=true;try{const res=await crmGet('grant-targets',{resource_type:form.value.resource_type,q});if(seq===targetSequence)grantTargets.value=res.data}catch(e){if(seq===targetSequence)formError.value=errorMessage(e)}finally{if(seq===targetSequence)targetsLoading.value=false}}
const tabs = computed(() => props.personnel
  ? [['employees','员工档案'], ['contracts','合同档案']]
  : [['businesses','业务日历'], ...(meta.value.can_grant ? [['grants','业务授权']] : [])])
const detailFields=[['name','名称'],['kind','类型'],['status','状态'],['phone','联系方式'],['email','邮箱'],['address','地址'],['source','来源'],['external_id','外部编号'],['starts_on','开始日期'],['ends_on','结束日期'],['notes','说明']]
const visibleDetailFields=computed(()=>detailFields.filter(([key])=>detail.value[key]))
const errorMessage=error=>error.response?.data?.message||error.message||'请求失败，请重试'
const permissions=[{value:'READ',label:'查看基本资料'},{value:'EDIT',label:'编辑资料'},{value:'CONTACT',label:'查看联系方式'},{value:'ORDER',label:'查看订单字段'},{value:'CONTRACT_READ',label:'查看员工合同'},{value:'CONTRACT_EDIT',label:'员工合同授权'}]
function permissionLabel(row) {
  if (row.resource_type === 'CONTRACT') {
    if (row.permission === 'EDIT') return '查看合同（历史编辑授权）'
    if (row.permission === 'READ') return '查看合同'
  }
  return permissions.find(p => p.value === row.permission)?.label || row.permission
}
const filteredRows=computed(()=>section.value==='businesses'?(calendarVisible.value ? businessOnDay(rows.value,selectedBusinessDay.value) : rows.value):section.value==='contracts'?rows.value.filter(r=>`${r.name||''}${r.employee_name||''}`.toLowerCase().includes(query.value.trim().toLowerCase())):rows.value)
async function load() {
  clearTimeout(queryTimer)
  const sequence = ++listSequence, selected = section.value
  if (props.archived) {
    try {
      const result = await crmGet('meta')
      if (sequence === listSequence) meta.value = result.data
    } catch { /* Archived summary data is independent of CRM metadata. */ }
    return
  }
  loading.value = true
  error.value = ''
  const filters = {
    q: query.value.trim(), kind: customerKind.value || undefined,
    role: employeeRole.value || undefined, department: employeeDepartment.value || undefined,
    team: employeeTeam.value || undefined, resource_type: grantType.value || undefined,
    permission: grantPermission.value || undefined, user_id: grantRecipient.value || undefined,
    ...relationshipFilters.value
  }
  try {
    const list = crmGet(selected, filters)
    const scopedCustomers = selected === 'businesses' ? crmGet('customers') : null
    const [metadata, result, customers, tasks] = await Promise.all([
      crmGet('meta'), list, scopedCustomers, selected === 'businesses' ? crmGet('tasks') : null
    ])
    if (sequence !== listSequence) return
    meta.value = metadata.data
    rows.value = selected === 'employees' ? result.data.people : result.data || []
    if (selected === 'employees') employeeTotal.value = result.data.total
    if (selected === 'businesses') {
      filterCustomers.value = customers.data
      filterTasks.value = tasks.data
    }
  } catch (e) {
    if (sequence !== listSequence) return
    error.value = errorMessage(e)
    rows.value = []
    meta.value = { people: [], business_types: [] }
  } finally {
    if (sequence === listSequence) loading.value = false
  }
}
function resetFilters(){relationshipFilters.value={};query.value='';customerKind.value='';employeeRole.value='';employeeDepartment.value='';employeeTeam.value='';grantType.value='';grantPermission.value='';grantRecipient.value='';load()}
function changeSection(){rows.value=[];resetFilters()}
function openRow(row){if(section.value!=='grants'){detailTrail.value=[];detailVisible.value=false;open(section.value,row.id)}}
function drawerBody(){return detailBody.value?.closest('.el-drawer__body')}
function open(kind,id){if(detailVisible.value&&detailId.value)detailTrail.value.push({kind:detailKind.value,id:detailId.value,name:detailTitle.value,scroll:drawerBody()?.scrollTop||0});detailKind.value=kind;detailId.value=id;detail.value={};detailVisible.value=true;loadDetail()}
function backToRecord(){const previous=detailTrail.value.pop();if(previous){detailKind.value=previous.kind;detailId.value=previous.id;detail.value={};loadDetail(previous.scroll||0)}}
async function loadDetail(scroll=0){
  const seq=++detailSequence
  detailLoading.value=true
  detailError.value=''
  detailCustomers.value=[]
  detailTasks.value=[]
  try {
    const res=await crmGet(`${detailKind.value}/${detailId.value}`)
    if(seq!==detailSequence) return
    detail.value=res.data
    if(detailKind.value==='employees' && res.data.businesses?.length){
      const [customers,tasks]=await Promise.all([crmGet('customers'),crmGet('tasks')])
      if(seq===detailSequence){detailCustomers.value=customers.data;detailTasks.value=tasks.data}
    }
  } catch(e){
    if(seq===detailSequence) detailError.value=errorMessage(e)
  } finally {
    if(seq===detailSequence){
      detailLoading.value=false
      await nextTick()
      const drawer=drawerBody()
      if(drawer) drawer.scrollTop=scroll
    }
  }
}
function isChoice(type){return type&&!['text','textarea','date','number','quantity'].includes(type)}
function options(type){const people=meta.value.people.map(p=>({value:p.id,label:`${p.real_name||p.username} · ${p.employee_no||p.username} · ${employeeOrganization(p)}`}));
 if (type==='people' && formKind.value==='contracts' && form.value.employee_id &&
     !people.some(person=>person.value===form.value.employee_id)) {
   const person=props.archived || detail.value.person
   people.push({value:form.value.employee_id,label:person?.real_name || person?.username || `工号 #${form.value.employee_id}`})
 }
 if(type==='people'||type==='peopleMulti')return people
 if(type==='grantPeople')return [...people,{value:meta.value.actor_id,label:'系统管理员（显式授权）'}].filter(p=>p.value)
 if(type==='status'||type==='serviceStatus')return statuses.filter(p=>type!=='serviceStatus'||p.value!=='IN_PROGRESS')
 if(type==='businessTypes')return meta.value.business_types.map(value=>({value,label:value}))
 if(type==='tasksMulti')return taskChoices.value.map(t=>({value:t.id,label:t.name}))
 if(type==='customersMulti')return customerChoices.value.map(c=>({value:c.id,label:c.name}))
 if(type==='resourceTypes')return resourceTypes
 if(type==='permissions') {
   const resourceType = form.value.resource_type
   if (resourceType === 'CONTRACT') return [{ value: 'READ', label: '查看合同' }]
   if(resourceType==='MALL_MEMBER')return permissions.filter(p=>['CONTACT','ORDER'].includes(p.value))
   return permissions.filter(p=>['READ','EDIT'].includes(p.value)||(resourceType==='CUSTOMER'&&['CONTACT','ORDER'].includes(p.value))||(resourceType==='EMPLOYEE'&&p.value.startsWith('CONTRACT_')))
     .map(p => p.value === 'CONTRACT_EDIT' ? { ...p, label: '新增员工合同（管理员或创始人）' } : p)
 }
 return []}
async function edit(kind,row={}){formKind.value=kind;formId.value=row.id;contextTaskId.value=row.context_task_id;formError.value='';form.value={...formPayload(kind,row)};
 if (kind==='employees') {
   formId.value=detail.value.person.id
   const profile=detail.value.profile?.[0]
   form.value={ hired_on:profile?.hired_on ?? null, left_on:profile?.left_on ?? null,
     duties:profile?.duties || '', business_identity:profile?.business_identity || '',
     ...(profile ? {revision:profile.revision} : {}) }
 }
 if (kind==='contracts') {
   for (const field of ['signed_on','starts_on','ends_on']) form.value[field] ??= null
 }
 if(kind==='businesses'){try{const [customers,tasks]=await Promise.all([crmGet('customers'),crmGet('tasks')]);customerChoices.value=customers.data;taskChoices.value=tasks.data}catch{return}form.value.status||='PLANNED';form.value.owner_id||=meta.value.actor_id;form.value.customer_ids||=[];form.value.participant_ids||=[]}
 savePath=`${kind}${formId.value?'/'+formId.value:''}`;original=JSON.stringify(form.value);editing.value=true}
async function allowDiscard(){if(saving.value)return false;if(JSON.stringify(form.value)!==original){try{await ElMessageBox.confirm('尚有未保存修改，确定放弃？','离开编辑',{type:'warning'})}catch{return false}}return true}
async function closeEditor(done){if(!await allowDiscard())return;editing.value=false;if(typeof done==='function')done()}
async function save() {
  if (saving.value) return
  try { await formRef.value.validate() } catch { return }
  if (formKind.value==='businesses' && !formId.value && !form.value.customer_ids?.length) {
    formError.value = '请选择至少一个关联客户'
    return
  }
  if (!validDates(form.value)) {
    formError.value = formKind.value === 'employees' ? '离职日期不能早于入职日期' : '结束日期不能早于开始日期'
    return
  }
  saving.value = true
  formError.value = ''
  try {
    const payload = formPayload(formKind.value,form.value)
    for (const [field,,type] of schemas[formKind.value]) {
      if (type === 'date' && Object.hasOwn(form.value,field)) payload[field] = form.value[field] || null
    }
    if (formKind.value==='businesses' && !formId.value) payload.customer_context = true
    if (contextTaskId.value) payload.context_task_id = contextTaskId.value
    const response = await crmSave(savePath,payload,!!formId.value)
    editing.value = false
    const pending = response.data?.task_submissions?.some(item => item.approvalstatus === 'PENDING')
    ElMessage.success(pending ? '业务已保存，任务关联待审批' : '保存成功')
    await load()
    if (detailVisible.value) await loadDetail()
    if (contextTaskId.value && taskVisible.value) await openTask(contextTaskId.value)
  } catch (e) {
    formError.value = errorMessage(e)
  } finally {
    saving.value = false
  }
}
async function revoke(row){try{await ElMessageBox.confirm('撤销后该人员将失去此项授权，是否继续？','撤销授权');await crmRevoke(row.id);load()}catch{}}
async function upload({file,onSuccess,onError}){uploading.value=true;try{await crmUpload(detailId.value,file);onSuccess({});loadDetail()}catch(e){onError(e)}finally{uploading.value=false}}
async function download(row){try{const res=await crmDownload(row.id);const url=URL.createObjectURL(res.data);const a=document.createElement('a');a.href=url;a.download=row.name;a.click();setTimeout(()=>URL.revokeObjectURL(url),1000)}catch{ElMessage.error('下载失败或无访问权限')}}
async function previewAttachment(row) {
  if (previewLoading.value !== null) return
  const contractId = detailId.value
  previewLoading.value = row.id
  try {
    const { data } = await crmDownload(row.id)
    if (!detailVisible.value || detailKind.value !== 'contracts' || contractId !== detailId.value) return
    previewFile.value = data
    previewTitle.value = row.name
    previewVisible.value = true
  } catch {
    ElMessage.error('无法预览此附件')
  } finally {
    previewLoading.value = null
  }
}
const beforeUnload=e=>{if(editing.value&&JSON.stringify(form.value)!==original){e.preventDefault();e.returnValue=''}}
onBeforeRouteLeave(async()=>!editing.value||await allowDiscard())
function openEmployeeFromRoute() {
  const id = Number(route.query.employee)
  if (props.personnel && Number.isSafeInteger(id) && id > 0) open('employees',id)
}
watch(()=>route.query.employee, () => {
  if (!props.archived && route.name === 'PersonnelArchives') openEmployeeFromRoute()
})
let alreadyActivated = false
onMounted(async () => {
  if (props.archived) {
    open('employees',props.archived.id)
    await load()
  } else {
    await load()
    openEmployeeFromRoute()
  }
})
onActivated(() => {
  window.addEventListener('beforeunload', beforeUnload)
  if (alreadyActivated) {
    load()
    if (detailVisible.value) loadDetail()
  }
  alreadyActivated = true
})
onDeactivated(() => {
  clearTimeout(queryTimer)
  window.removeEventListener('beforeunload', beforeUnload)
})
onBeforeUnmount(() => {
  listSequence++
  detailSequence++
  taskSequence++
  targetSequence++
})
</script>
<style scoped>
.crm-page{max-width:1440px;margin:0 auto}.tools,.group-title{display:flex;align-items:center;flex-wrap:wrap;gap:12px;margin:16px 0}.tools .el-input{width:240px;max-width:100%}.tools .el-select{width:160px}.group-title{justify-content:space-between}h3{margin:20px 0 12px;font-size:16px;font-weight:600}:deep(.el-alert){margin:12px 0}:deep(.el-descriptions__content),p{white-space:pre-wrap;overflow-wrap:anywhere}
.crm-page{color:var(--el-text-color-primary)}.tools :deep(.el-button+.el-button){margin-left:0}.filter-panel{display:flex;flex-wrap:wrap;gap:12px;padding:16px;margin-bottom:16px;border:1px solid var(--el-border-color-light);border-radius:16px;background:var(--el-bg-color)}.filter-panel .el-input{width:260px;max-width:100%}.filter-panel .el-select{width:160px}.result-count{color:var(--el-text-color-regular);font-size:14px;margin-left:auto}.employee-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(min(260px,100%),1fr));gap:16px}.employee-card{display:flex;flex-direction:column;align-items:flex-start;gap:8px;min-width:0;padding:20px;text-align:left;border:1px solid var(--el-border-color-light);border-radius:16px;background:var(--el-bg-color);color:var(--el-text-color-regular);font:inherit;cursor:pointer;overflow-wrap:anywhere;transition:border-color .16s ease,background-color .16s ease}.employee-card strong{font-size:16px;color:var(--el-text-color-primary)}.employee-role{font-weight:600;color:var(--el-text-color-primary)}.card-action{color:var(--el-color-primary);font-size:14px;margin-top:4px}.employee-card:hover{border-color:var(--el-color-primary)}.employee-card:focus-visible{outline:2px solid var(--el-color-primary);outline-offset:3px}.employee-card:active{background:var(--el-fill-color-light)}:deep(.el-drawer__body){background:var(--el-bg-color);color:var(--el-text-color-primary)}@media(prefers-reduced-motion:reduce){.employee-card{transition:none}}
.business-type-label{display:inline-flex;padding:5px 10px;border-radius:8px;font-size:13px;border:1px solid var(--el-border-color)}
.customer-record-sections{margin-top:20px}.customer-record-sections .group-title{width:100%;padding-right:12px;margin:8px 0;gap:8px}.customer-record-sections :deep(.el-collapse-item__header){min-height:56px;height:auto}.customer-record-sections :deep(.el-collapse-item__content){padding:12px 0 20px}.employee-card{background:var(--el-bg-color)}
.crm-nav-tabs :deep(.el-tabs__nav){display:flex;flex-wrap:wrap;float:none;width:100%;transform:none!important}.crm-nav-tabs :deep(.el-tabs__nav-scroll){overflow:visible}.crm-nav-tabs :deep(.el-tabs__nav-wrap){overflow:visible;padding:0!important}.crm-nav-tabs :deep(.el-tabs__nav-prev),.crm-nav-tabs :deep(.el-tabs__nav-next){display:none}.crm-nav-tabs :deep(.el-tabs__item){flex:1 0 auto;height:auto;min-height:48px;padding:12px;white-space:nowrap;box-sizing:border-box}.crm-nav-tabs :deep(.el-tabs__active-bar){display:none}.crm-nav-tabs :deep(.el-tabs__item.is-active){box-shadow:inset 0 -2px var(--el-color-primary)}
.search-surface{background:var(--el-bg-color);border:1px solid var(--el-border-color-light);padding:16px;border-radius:16px;margin-bottom:12px}.search-surface{display:flex;align-items:center;flex-wrap:wrap;gap:12px}.search-surface .el-input{max-width:520px}.search-surface .el-select{width:160px}.record-context{color:var(--el-text-color-regular);font-size:14px}.crm-page h3{font-size:16px;line-height:1.5}.workflow-guide{font-size:14px;line-height:1.6;color:var(--el-text-color-regular)}
</style>
