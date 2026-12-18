<template>
  <div class="account-create-container">
    <el-card>
      <template #header><span class="card-title">创建账号</span></template>
      <p class="form-description">工号由系统按最小可用编号自动分配（000001、000002…）；离职账号保留原工号。创始人直属公司，不设置部门；部门负责人不设置团队。</p>
      <el-alert v-if="orgError" :title="orgError" type="error" :closable="false" show-icon class="org-error">
        <el-button link type="primary" :loading="orgLoading" @click="loadOrganizations">重新加载部门与团队</el-button>
      </el-alert>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px" :disabled="submitting" @submit.prevent="handleSubmit">
        <h3>签署合同</h3>
        <el-form-item label="合同原件" required>
          <div class="contract-file">
            <input ref="fileInput" type="file" aria-label="选择已签署的合同"
              accept=".pdf,.png,.jpg,.jpeg" :disabled="submitting" @change="chooseContract" />
            <el-button v-if="original" link type="primary" @click="previewVisible = true">预览原件</el-button>
          </div>
          <span v-if="!original && !contractError" class="file-hint">PDF、PNG 或 JPEG，最多 5 MB。</span>
          <span v-if="contractStatus" class="file-hint" role="status">{{ contractStatus }}</span>
          <span v-if="contractError" class="file-error" role="alert">{{ contractError }}</span>
        </el-form-item>
        <el-form-item label="合同名称" prop="contract.name" :rules="[required('请输入合同名称')]">
          <el-input v-model.trim="form.contract.name" :maxlength="fieldLimit('contracts', 'name')" />
        </el-form-item>
        <el-form-item v-for="[key, label, type] in agreementFields" :key="key" :label="label">
          <el-date-picker v-if="type === 'date'" v-model="form.contract[key]" type="date" value-format="YYYY-MM-DD" />
          <el-input v-else v-model.trim="form.contract[key]" :type="type === 'textarea' ? 'textarea' : 'text'"
            :maxlength="fieldLimit('contracts', key)" />
        </el-form-item>
        <h3>员工账号</h3>
        <el-form-item label="工号" prop="employeeNo">
          <el-input v-model.trim="form.employeeNo" readonly placeholder="正在生成工号…" autocomplete="off" />
        </el-form-item>
        <el-alert v-if="numberError" :title="numberError" type="error" :closable="false" show-icon class="org-error">
          <el-button link type="primary" :loading="numberLoading" @click="loadEmployeeNumber">重新生成工号</el-button>
        </el-alert>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="请输入密码（6-16位）" autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="角色" prop="role">
          <el-select v-model="form.role" placeholder="请选择角色">
            <el-option label="普通员工" value="EMPLOYEE" /><el-option label="团队负责人" value="TEAM_LEADER" />
            <el-option label="部门负责人" value="DEPT_HEAD" /><el-option label="创始人" value="FOUNDER" />
          </el-select>
        </el-form-item>
        <el-form-item label="真实姓名" prop="realName"><el-input v-model.trim="form.realName" placeholder="请输入真实姓名" /></el-form-item>
        <el-form-item label="邮箱" prop="email"><el-input v-model.trim="form.email" maxlength="128" placeholder="请输入邮箱" /></el-form-item>
        <el-form-item label="手机号" prop="phone"><el-input v-model.trim="form.phone" maxlength="11" placeholder="请输入手机号" inputmode="tel" /></el-form-item>
        <el-form-item label="身份证号" prop="idCard"><el-input v-model.trim="form.idCard" maxlength="18" placeholder="请输入18位身份证号" /></el-form-item>
        <el-form-item label="生日" prop="birthday">
          <el-date-picker v-model="form.birthday" type="date" value-format="YYYY-MM-DD" placeholder="请选择生日" :disabled-date="isFutureBirthday" />
        </el-form-item>
        <el-form-item v-if="hasDepartment(form.role)" label="部门" prop="departmentId">
          <el-select v-model="form.departmentId" filterable clearable :loading="orgLoading" :disabled="orgLoading || !!orgError"
            placeholder="请选择部门" no-data-text="暂无可用部门" @change="onDepartmentChange">
            <el-option v-for="department in departments" :key="department.id" :label="department.name" :value="department.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="hasTeam(form.role)" label="团队" prop="teamId">
          <el-select v-model="form.teamId" filterable clearable :disabled="form.departmentId == null || orgLoading || !!orgError"
            placeholder="请先选择部门，再选择团队" no-data-text="所选部门暂无可用团队">
            <el-option v-for="team in availableTeams" :key="team.id" :label="team.name" :value="team.id" />
          </el-select>
        </el-form-item>
        <el-form-item><el-button type="primary" native-type="submit" :loading="submitting" :disabled="reading || orgLoading || !!orgError || numberLoading || !!numberError">创建账号并归档</el-button>
          <el-button @click="handleReset">重置</el-button></el-form-item>
      </el-form>
    </el-card>
    <ContractFilePreview v-model="previewVisible" :file="original" title="合同原件" />
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { hasDepartment, hasTeam } from '@/utils/organization'
import { ElMessage, ElMessageBox } from 'element-plus'
import { onboardEmployee } from '@/api/user'
import ContractFilePreview from '@/components/ContractFilePreview.vue'
import { contractMediaType } from '@/utils/contractFiles'
import { contractSections, fieldLimit, validDates } from '@/utils/crmForms'
import request from '@/utils/request'
import { emptyAccountForm, teamsForDepartment, accountPayload, isFutureBirthday, birthdayFromIdCard, allocatedEmployeeNumber, validRealName, validPassword, validIdCard } from '@/utils/accountCreation'

const numberError = ref(''), numberLoading = ref(false)
const archivedAccounts = ref([])
const formRef = ref(), submitting = ref(false), orgLoading = ref(false), orgError = ref('')
const departments = ref([]), teams = ref([])
const form = reactive({ ...emptyAccountForm(), contract: {} })
const fileInput = ref(), original = ref(), previewVisible = ref(false)
const contractError = ref(''), contractStatus = ref(''), reading = ref(false)
const agreementFields = contractSections.flatMap(([, fields]) => fields)
  .filter(([key]) => !['party_b_name', 'party_b_id_number'].includes(key))
let readingController
let autoFilled = {}

async function chooseContract(event) {
  const file = event.target.files?.[0]
  if (!file) return
  readingController?.abort()
  const controller = new AbortController()
  readingController = controller
  original.value = undefined
  if (form.idCard === autoFilled.idCard && form.birthday === birthdayFromIdCard(form.idCard)) form.birthday = ''
  Object.assign(form, Object.fromEntries(Object.entries(autoFilled)
    .filter(([field, value]) => form[field] === value).map(([field]) => [field, ''])))
  autoFilled = {}
  form.contract = {}
  contractError.value = ''
  contractStatus.value = ''
  reading.value = true
  try {
    const mediaType = await contractMediaType(file)
    if (controller.signal.aborted) return
    original.value = new File([file], file.name, { type: mediaType })
    contractStatus.value = '正在此浏览器中识别合同…'
    const { readContract } = await import('@/utils/readContract')
    const { party_b_name: realName, party_b_id_number: idCard, ...agreement } =
      await readContract(original.value, mediaType, controller.signal)
    if (controller.signal.aborted) return
    for (const [field, value] of Object.entries(agreement)) {
      if (!form.contract[field]) form.contract[field] = value
    }
    for (const [field, value] of Object.entries({ realName, idCard })) {
      if (value) {
        form[field] = value
        autoFilled[field] = value
      }
    }
    const phone = form.contract.party_b_contact?.replace(/[\s-]/g, '')
    if (!form.phone && /^1[3-9]\d{9}$/.test(phone)) {
      form.phone = phone
      autoFilled.phone = phone
    }
    contractStatus.value = realName || idCard || Object.keys(agreement).length
      ? '请对照原件核对合同和账号字段，并补齐空项。'
      : '未识别到明确的合同字段，请对照原件填写。'
  } catch (error) {
    if (controller.signal.aborted) return
    contractStatus.value = ''
    contractError.value = original.value ? '无法识别原件，请预览后填写所需字段。' : error.message
  } finally {
    if (!controller.signal.aborted) reading.value = false
  }
}
const availableTeams = computed(() => teamsForDepartment(teams.value, form.departmentId))
const required = (message, trigger = 'blur') => ({ required: true, message, trigger })
const rules = {
  employeeNo: [required('请输入工号'), { pattern: /^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$/, message: '工号须为1至64位字母、数字、点、下划线或短横线', trigger: 'blur' }],
  password: [required('请输入密码'), { validator: (_rule, value, done) => done(validPassword(value) ? undefined : new Error('密码格式错误')), trigger: 'blur' }],
  role: [required('请选择角色', 'change')], realName: [required('请输入真实姓名'),
    { validator: (_rule, value, done) => done(validRealName(value) ? undefined : new Error('真实姓名格式错误')), trigger: 'blur' }],
  email: [required('请输入邮箱'), { type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
  phone: [required('请输入手机号'), { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  idCard: [required('请输入身份证号'), { validator: (_rule, value, done) => done(validIdCard(value) ? undefined : new Error('身份证号格式错误')), trigger: 'blur' }],
  birthday: [required('请选择生日', 'change')],
  departmentId: [{ validator: (_rule, value, done) => done(hasDepartment(form.role) && value == null ? new Error('请选择部门') : undefined), trigger: 'change' }],
  teamId: [{ validator: (_rule, value, done) => done(!hasTeam(form.role) ? undefined : value == null ? new Error('请选择团队')
    : !availableTeams.value.some(team => String(team.id) === String(value)) ? new Error('团队必须属于所选部门') : undefined), trigger: 'change' }]
}
const onDepartmentChange = () => { form.teamId = null; formRef.value?.clearValidate('teamId') }
watch(() => form.role, role => {
  if (!hasDepartment(role)) form.departmentId = null
  if (!hasTeam(role)) form.teamId = null
  formRef.value?.clearValidate(['departmentId', 'teamId'])
})
const loadOrganizations = async () => {
  orgLoading.value = true; orgError.value = ''
  try {
    const response = await request.get('/user/directory/options')
    departments.value = response.data?.departments || []; teams.value = response.data?.teams || []
  } catch { orgError.value = '部门与团队加载失败，请重试。' }
  finally { orgLoading.value = false }
}
watch(() => form.idCard, value => {
  const birthday = birthdayFromIdCard(value)
  if (birthday) form.birthday = birthday
})
const loadEmployeeNumber = async () => {
  numberLoading.value = true; numberError.value = ''
  try { const response = await request.get('/user/next-employee-number'); form.employeeNo = allocatedEmployeeNumber(response.data) }
  catch (error) { form.employeeNo = ''; numberError.value = error.response?.status === 404
    ? '服务器尚未提供自动工号接口，请更新后端后重试' : '工号生成失败，请点击重试' }
  finally { numberLoading.value = false }
}
const handleSubmit = async () => {
  if (submitting.value || reading.value || orgLoading.value || orgError.value || !formRef.value) return
  if (!original.value) {
    contractError.value = '请先选择已签署的合同原件。'
    fileInput.value?.focus()
    return
  }
  if (!validDates(form.contract)) {
    contractError.value = '终止日期不能早于生效日期。'
    return
  }
  try { await formRef.value.validate() } catch { return }
  submitting.value = true
  try {
    const payload = accountPayload(form)
    const historical = archivedAccounts.value.filter(person => person.real_name === payload.realName)
    if (historical.length) {
      try {
        await ElMessageBox.confirm(`存在同名离职账号：${historical.map(person => person.username).join('、')}。如为误操作，请在人员管理的离职档案中恢复原账号，原任务和日志会随原工号恢复。继续新建将分配新工号，且不继承历史数据。`, '核对历史账号', { confirmButtonText: '确认是独立新账号', cancelButtonText: '取消并核对', type: 'warning' })
      } catch { return }
      payload.acknowledgeArchivedName = true
    }
    // Preview is not a reservation; the server selects the smallest available number atomically.
    delete payload.employeeNo; delete payload.username
    const response = await onboardEmployee(payload, form.contract, original.value)
    ElMessage.success(`账号和合同已归档，工号：${allocatedEmployeeNumber(response.data)}`)
    handleReset()
  } catch { /* The request interceptor displays the server validation error. */ }
  finally { submitting.value = false }
}
const handleReset = () => {
  readingController?.abort()
  reading.value = false
  original.value = undefined
  previewVisible.value = false
  contractError.value = contractStatus.value = ''
  autoFilled = {}
  if (fileInput.value) fileInput.value.value = ''
  formRef.value?.resetFields()
  Object.assign(form, emptyAccountForm(), { contract: {} })
  loadEmployeeNumber()
}
onBeforeUnmount(() => readingController?.abort())
onMounted(() => {
  loadOrganizations(); loadEmployeeNumber()
  request.get('/user/archived').then(response => { archivedAccounts.value = response.data || [] }).catch(() => {})
})
</script>

<style scoped>
.account-create-container { max-width: 680px; margin: 20px auto; }
.card-title { font-size: 18px; font-weight: bold; }
.form-description { margin: 0 0 20px; color: var(--el-text-color-secondary); line-height: 1.6; }
.org-error { margin-bottom: 16px; }
.contract-file { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; width: 100%; }
.contract-file input { max-width: 100%; }
.file-hint, .file-error { line-height: 1.5; margin-top: 4px; }
.file-hint { color: var(--el-text-color-secondary); }
.file-error { color: var(--el-color-danger); }
:deep(.el-select), :deep(.el-date-editor) { width: 100%; }
@media (max-width: 600px) { .account-create-container { margin: 0; } }
</style>
