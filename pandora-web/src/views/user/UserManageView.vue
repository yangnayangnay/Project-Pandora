<template>
  <el-card v-loading="loading" class="directory-card">
    <template #header>
      <div class="directory-header">
        <div>
          <div class="eyebrow">组织人员总览</div>
          <h2>人员管理</h2>
          <p>查看全员资料与组织关系。管理员可调整公司岗位、部门与团队，直接上级按组织信息自动确定。</p>
        </div>
        <div class="header-actions">
          <el-button :tag="'router-link'" to="/user/archives">合同档案</el-button>
          <el-tag :type="isAdmin ? 'warning' : 'info'" effect="plain">{{ isAdmin ? '管理员可编辑' : '创始人只读' }}</el-tag>
          <el-button :loading="loading" @click="loadUsers" aria-label="刷新" title="刷新"><el-icon><Refresh /></el-icon></el-button>
        </div>
      </div>
    </template>

    <el-alert v-if="loadError" :title="loadError" type="error" :closable="false" show-icon class="load-alert" />
    <el-alert v-if="contractError" :title="contractError" type="warning" :closable="false" show-icon class="load-alert" />

    <el-dialog v-model="departureVisible" title="办理离职与工作交接" width="min(680px, 94vw)" :close-on-click-modal="!departing" :show-close="!departing" :close-on-press-escape="!departing">
      <div v-loading="departureLoading">
        <p>{{ departurePerson?.real_name || departurePerson?.username }} · {{ departurePerson?.username }}</p>
        <el-alert v-if="departureError" :title="departureError" type="error" :closable="false" />
        <el-form label-position="top" :disabled="departing || departureLoading">
          <el-form-item v-if="departurePreview?.positionrequired" label="岗位交接人" required>
            <el-select v-model="departureForm.positionSuccessorId" filterable clearable placeholder="请选择接任原岗位的在职人员" style="width:100%">
              <el-option v-for="person in departurePreview?.positioncandidates || []" :key="person.id" :value="person.id" :label="handoverLabel(person)" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="departurePreview?.tasks?.length" :label="`未完成任务交接人（${departurePreview.tasks.length}项，含执行及派发职责）`" required>
            <el-select v-model="departureForm.taskSuccessorId" filterable clearable placeholder="请选择承担未完成工作的人员" style="width:100%">
              <el-option v-for="person in departurePreview?.taskcandidates || []" :key="person.id" :value="person.id" :label="handoverLabel(person)" />
            </el-select>
          </el-form-item>
        </el-form>
        <el-alert v-if="departurePreview?.positionrequired && !departurePreview?.positioncandidates?.length" title="暂无符合条件的岗位交接人，请先配置或调入在职人员。" type="warning" :closable="false" />
        <p v-if="positionChangeNote">{{ positionChangeNote }}</p>
        <el-table :data="departurePreview?.tasks || []" max-height="260" empty-text="无未完成任务">
          <el-table-column prop="name" label="待交接任务" min-width="200" />
          <el-table-column label="当前职责" width="130"><template #default="{ row }">{{ departureTaskRole(row) }}</template></el-table-column>
        </el-table>
        <p>确认后将交接岗位、未完成任务及派发职责，再停用原账号。已完成任务和历史日志保留在原工号下；任务的其他协作人不变。</p>
      </div>
      <template #footer><el-button :disabled="departing" @click="departureVisible=false">取消</el-button><el-button type="primary" :loading="departing" :disabled="departureLoading || !departurePreview" @click="confirmDeparture">确认交接并离职</el-button></template>
    </el-dialog>

    <el-tabs v-model="activeTab" class="directory-tabs">
      <el-tab-pane label="人员总表" name="directory">
        <div class="filters">
          <el-input v-model="keyword" placeholder="搜索姓名、工号、邮箱或手机号" clearable aria-label="搜索人员" />
          <el-select v-model="filterRole" placeholder="全部职级" clearable aria-label="按职级筛选">
            <el-option v-for="(name, role) in roleMap" :key="role" :label="name" :value="role" />
          </el-select>
          <span class="result-count">共 {{ filteredUsers.length }} 人</span>
        </div>

        <el-table :data="filteredUsers" stripe row-key="id" empty-text="暂无符合条件的人员" style="width: 100%">
          <el-table-column prop="real_name" label="姓名" min-width="180" fixed><template #default="{row}">
            <span :class="{'contract-expiring-name':contractWarning(row)}">{{ row.real_name || row.username }}</span>
            <el-tooltip v-if="contractWarning(row)" :content="`${contractWarning(row).count}份合同临期，最近于${contractWarning(row).ends_on}到期`">
              <el-button class="contract-expiry-badge" type="danger" plain size="small" :tag="'router-link'" :to="{name:'PersonnelArchives',query:{employee:row.id}}">合同临期</el-button>
            </el-tooltip>
          </template></el-table-column>
          <el-table-column prop="username" label="工号" min-width="140" />
          <el-table-column label="职级" min-width="120"><template #default="{ row }">{{ roleMap[row.role] || row.role }}</template></el-table-column>
          <el-table-column label="部门" min-width="120"><template #default="{ row }">{{ hasDepartment(row.role) ? row.department_name || '—' : '不设部门' }}</template></el-table-column>
          <el-table-column label="团队" min-width="120"><template #default="{ row }">{{ hasTeam(row.role) ? row.team_name || '—' : '不设团队' }}</template></el-table-column>
          <el-table-column label="直接上级" min-width="140"><template #default="{ row }">{{ relationNames(row.superiors, 'superior_name', row) }}</template></el-table-column>
          <el-table-column label="直接下属" min-width="180"><template #default="{ row }">{{ relationNames(row.subordinates, 'subordinate_name', row) }}</template></el-table-column>
          <el-table-column prop="phone" label="手机号" min-width="140" />
          <el-table-column prop="email" label="邮箱" min-width="200" />
          <el-table-column label="账号状态" min-width="110"><template #default="{ row }">{{ statusNames[row.approval_status] || row.approval_status }}</template></el-table-column>
          <el-table-column label="操作" :width="isAdmin ? 340 : 110" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="detail = row">全部资料</el-button>
              <el-button v-if="isAdmin" link type="primary" @click="startProfileEdit(row)">编辑资料</el-button>
              <el-button v-if="isAdmin && businessRoles.includes(row.role)" link type="danger" @click="depart(row)">办理离职</el-button>
              <el-button v-if="isAdmin && businessRoles.includes(row.role)" link type="primary" @click="startEdit(row)">调整关系</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="组织视图" name="organization">
        <div class="organization-intro">
          <div><h3>部门与团队</h3><p>按组织结构浏览成员及上下级关系。</p></div>
          <span class="result-count">共 {{ users.length }} 人</span>
        </div>
        <el-empty v-if="!organizationDepartments.length && !unassignedUsers.length && !founders.length" description="暂无组织资料" />
        <div v-else class="organization-grid">
          <article v-if="founders.length" class="department-card">
            <div class="department-heading"><div><span class="card-kicker">公司</span><h3>创始人</h3></div><el-tag effect="plain">直属公司</el-tag></div>
            <div class="member-list"><div v-for="member in founders" :key="member.id" class="member-row">
              <span class="member-avatar">{{ memberInitial(member) }}</span><div class="member-copy"><strong>{{ member.real_name || member.username }}</strong><span>{{ relationSummary(member) }}</span></div><el-button link type="primary" @click="detail = member">查看</el-button>
            </div></div>
          </article>
          <article v-for="department in organizationDepartments" :key="department.id" class="department-card">
            <div class="department-heading">
              <div><span class="card-kicker">部门</span><h3>{{ department.name }}</h3></div>
              <el-tag effect="plain">{{ departmentMemberCount(department) }} 人</el-tag>
            </div>
            <section v-if="department.heads.length" class="team-card">
              <div class="team-heading"><strong>部门负责人</strong><span>{{ department.heads.length }} 人</span></div>
              <div class="member-list"><div v-for="member in department.heads" :key="member.id" class="member-row">
                <span class="member-avatar">{{ memberInitial(member) }}</span><div class="member-copy"><strong>{{ member.real_name || member.username }}</strong><span>{{ relationSummary(member) }}</span></div><el-button link type="primary" @click="detail = member">查看</el-button>
              </div></div>
            </section>
            <div v-if="department.teams.length" class="team-list">
              <section v-for="team in department.teams" :key="team.id" class="team-card">
                <div class="team-heading"><strong>{{ team.name }}</strong><span>{{ team.members.length }} 人</span></div>
                <div v-if="team.members.length" class="member-list">
                  <div v-for="member in team.members" :key="member.id" class="member-row">
                    <span class="member-avatar">{{ memberInitial(member) }}</span>
                    <div class="member-copy"><strong>{{ member.real_name || member.username }}</strong><span>{{ roleMap[member.role] || member.role }} · {{ relationSummary(member) }}</span></div>
                    <el-button link type="primary" @click="detail = member">查看</el-button>
                  </div>
                </div>
                <span v-else class="empty-team">暂无成员</span>
              </section>
            </div>
            <section v-if="department.members.length" class="team-card unassigned-card">
              <div class="team-heading"><strong>未分配团队</strong><span>{{ department.members.length }} 人</span></div>
              <div class="member-list">
                <div v-for="member in department.members" :key="member.id" class="member-row">
                  <span class="member-avatar">{{ memberInitial(member) }}</span>
                  <div class="member-copy"><strong>{{ member.real_name || member.username }}</strong><span>{{ roleMap[member.role] || member.role }} · {{ relationSummary(member) }}</span></div>
                  <el-button link type="primary" @click="detail = member">查看</el-button>
                </div>
              </div>
            </section>
          </article>

          <article v-if="unassignedUsers.length" class="department-card unassigned-card">
            <div class="department-heading"><div><span class="card-kicker">组织</span><h3>未分配部门</h3></div><el-tag effect="plain">{{ unassignedUsers.length }} 人</el-tag></div>
            <div class="member-list">
              <div v-for="member in unassignedUsers" :key="member.id" class="member-row">
                <span class="member-avatar">{{ memberInitial(member) }}</span>
                <div class="member-copy"><strong>{{ member.real_name || member.username }}</strong><span>{{ roleMap[member.role] || member.role }} · {{ relationSummary(member) }}</span></div>
                <el-button link type="primary" @click="detail = member">查看</el-button>
              </div>
            </div>
          </article>
        </div>
      </el-tab-pane>
      <el-tab-pane v-if="isAdmin" label="离职档案" name="archived">
        <el-alert title="历史任务和日志保留在原工号下。误操作请恢复原账号；同名新账号不会自动继承数据。" type="info" :closable="false" />
        <el-table :data="archivedUsers" row-key="id" empty-text="暂无离职档案">
          <el-table-column label="姓名" min-width="110"><template #default="{ row }">{{ row.real_name || row.username }}</template></el-table-column>
          <el-table-column prop="username" label="原工号" min-width="120" />
          <el-table-column label="原职级" min-width="120"><template #default="{ row }">{{ roleMap[row.role] || row.role }}</template></el-table-column>
          <el-table-column prop="task_count" label="保留任务" min-width="100" />
          <el-table-column prop="log_count" label="保留日志" min-width="100" />
          <el-table-column prop="updated_at" label="停用时间" min-width="180" />
          <el-table-column label="操作" width="190"><template #default="{ row }"><el-button link type="primary" @click="archivedDetail = row">查看档案</el-button><el-button link type="primary" @click="startRestore(row)">恢复原账号</el-button></template></el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
    <CrmView v-if="isAdmin && archivedDetail" :key="archivedDetail.id" personnel
      :archived="archivedDetail" @archive-closed="archivedDetail = null" />

    <el-dialog :model-value="!!detail" title="人员全部资料" width="min(800px, 94vw)" @close="detail = null">
      <el-descriptions v-if="detail" :column="1" border>
        <el-descriptions-item v-for="(label, key) in fieldLabels" :key="key" :label="label">{{ displayField(key, detail[key]) }}</el-descriptions-item>
        <el-descriptions-item label="直接上级">{{ relationNames(detail.superiors, 'superior_name', detail) }}</el-descriptions-item>
        <el-descriptions-item label="直接下属">{{ relationNames(detail.subordinates, 'subordinate_name', detail) }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="detail = null">关闭</el-button>
        <el-button v-if="detail && businessRoles.includes(detail.role)" :tag="'router-link'" :to="{ name: 'PersonnelArchives', query: { employee: detail.id } }">合同档案</el-button>
        <el-button v-if="isAdmin && detail" type="primary" @click="editDetailProfile">编辑资料</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="profileVisible" title="编辑账号资料" width="min(680px, 94vw)" destroy-on-close
      :close-on-click-modal="!profileSaving" :show-close="!profileSaving" :close-on-press-escape="!profileSaving">
      <p class="profile-intro">{{ profileSelected?.real_name || profileSelected?.username }} · 修改工号后，请使用新工号登录。</p>
      <el-alert v-if="profileError" :title="profileError" type="error" :closable="false" show-icon class="load-alert" />
      <el-form ref="profileFormRef" :model="profileForm" :rules="profileRules" label-position="top" :disabled="profileSaving" @submit.prevent="saveProfile">
        <div class="profile-grid">
          <el-form-item label="工号" prop="employeeNo"><el-input v-model.trim="profileForm.employeeNo" maxlength="64" placeholder="请输入工号，保留前导零" autocomplete="off" /></el-form-item>
          <el-form-item label="真实姓名" prop="realName"><el-input v-model.trim="profileForm.realName" maxlength="64" placeholder="请输入真实姓名" /></el-form-item>
          <el-form-item label="邮箱" prop="email"><el-input v-model.trim="profileForm.email" maxlength="128" placeholder="请输入邮箱" /></el-form-item>
          <el-form-item label="手机号" prop="phone"><el-input v-model.trim="profileForm.phone" maxlength="11" inputmode="tel" placeholder="请输入手机号" /></el-form-item>
          <el-form-item label="身份证号" prop="idCard"><el-input v-model.trim="profileForm.idCard" maxlength="18" placeholder="请输入18位身份证号" /></el-form-item>
          <el-form-item label="生日" prop="birthday"><el-date-picker v-model="profileForm.birthday" type="date" value-format="YYYY-MM-DD" placeholder="请选择生日" :disabled-date="isFutureBirthday" /></el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button :disabled="profileSaving" @click="profileVisible = false">取消</el-button>
        <el-button type="primary" :loading="profileSaving" @click="saveProfile">保存资料</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editVisible" :title="restoring ? '恢复原工号与历史数据' : '调整职级与人员关系'" width="min(540px, 94vw)" :close-on-click-modal="!saving" :show-close="!saving" :close-on-press-escape="!saving">
      <p>{{ selected?.real_name || selected?.username }} · 保存后在各端下一次请求时生效。</p>
      <el-form label-position="top" :model="form" :disabled="saving">
        <el-form-item label="职级"><el-select v-model="form.role" @change="onRoleChange"><el-option v-for="role in businessRoles" :key="role" :label="roleMap[role]" :value="role" /></el-select></el-form-item>
        <el-form-item v-if="hasDepartment(form.role)" label="部门" required><el-select v-model="form.departmentId" clearable @change="form.teamId = null"><el-option v-for="d in departments" :key="d.id" :label="d.name" :value="d.id" /></el-select></el-form-item>
        <el-form-item v-if="hasTeam(form.role)" label="团队" required><el-select v-model="form.teamId" clearable :disabled="!form.departmentId"><el-option v-for="t in availableTeams" :key="t.id" :label="t.name" :value="t.id" /></el-select></el-form-item>
        <el-form-item label="直接上级（自动确定）"><div class="automatic-superior" role="status" aria-live="polite">{{ superiorPreview }}</div></el-form-item>
      </el-form>
      <el-alert title="部门负责人对应公司创始人；团队长对应本部门负责人；员工对应本团队团队长。多个同级负责人将一并显示；岗位暂缺时请先配置负责人。" type="info" :closable="false" />
      <template #footer><el-button :disabled="saving" @click="editVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="saveEmployment">保存调整</el-button></template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, computed, nextTick, onMounted, onActivated, onDeactivated, onUnmounted } from 'vue'
import { businessRoles, hasDepartment, hasTeam, normalizeOrganization, compareOrganizationMembers, organizationPayload, automaticSuperiors, organizationError } from '@/utils/organization'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/userStore'
import request from '@/utils/request'
import { roleMap } from '@/utils/roleConstants'
import { updateAccountProfile } from '@/api/user'
import { accountProfileForm, profileChanges, profileFieldError } from '@/utils/accountProfile'
import { isFutureBirthday } from '@/utils/accountCreation'
import { setUser } from '@/utils/auth'
import CrmView from '@/views/crm/CrmView.vue'
import { expiringContractsByEmployee } from '@/utils/contractExpiry'

const userStore = useUserStore()
const isAdmin = computed(() => userStore.role === 'ADMIN')
const users = ref([]), departments = ref([]), teams = ref([])
const contracts=ref([]),contractError=ref('')
const contractWarnings=computed(()=>expiringContractsByEmployee(contracts.value))
const contractWarning=row=>contractWarnings.value.get(String(row.id))
const archivedUsers = ref([]), restoring = ref(false)
const archivedDetail = ref(null)
const loading = ref(false), saving = ref(false), loadError = ref('')
const activeTab = ref('directory'), keyword = ref(''), filterRole = ref('')
const detail = ref(null), selected = ref(null), editVisible = ref(false)
const profileSelected = ref(null), profileVisible = ref(false), profileSaving = ref(false), profileError = ref('')
const profileFormRef = ref(), profileForm = ref(accountProfileForm({})), profileOriginal = ref({})
const profileRules = Object.fromEntries(Object.keys(profileForm.value).map(field => [field, [{
  validator: (_rule, _value, done) => {
    const changes = profileChanges(profileOriginal.value, profileForm.value)
    const error = Object.hasOwn(changes, field) ? profileFieldError(field, changes[field]) : ''
    done(error ? new Error(error) : undefined)
  }, trigger: field === 'birthday' ? 'change' : 'blur'
}]]))
const form = ref({ role: '', departmentId: null, teamId: null })
const departing = ref(false)
const departureVisible = ref(false), departureLoading = ref(false), departurePreview = ref(null), departurePerson = ref(null), departureError = ref('')
const departureForm = ref({ positionSuccessorId: null, taskSuccessorId: null })
const handoverLabel = person => `${person.real_name || person.username} · ${person.username} · ${roleMap[person.role] || person.role}${person.department_name ? ' · ' + person.department_name : ''}${person.team_name ? ' · ' + person.team_name : ''}`
const positionChangeNote = computed(() => {
  const person = departurePreview.value?.positioncandidates?.find(person => person.id === departureForm.value.positionSuccessorId)
  return person ? `${person.real_name || person.username}将接任${roleMap[departurePerson.value?.role]}岗位，部门、团队及上下级关系将同步调整；工号、密码及原有任务日志保留。` : ''
})
const departureTaskRole = task => {
  const id = departurePerson.value?.id
  return String(task.assignee_id) === String(id) && String(task.dispatcher_id) === String(id) ? '执行及派发' : String(task.dispatcher_id) === String(id) ? '派发' : '执行/协作'
}
const depart = async row => {
  if (departing.value || departureLoading.value) return
  departurePerson.value=row; departureVisible.value=true; departureLoading.value=true; departurePreview.value=null; departureError.value=''
  departureForm.value={ positionSuccessorId:null, taskSuccessorId:null }
  try { departurePreview.value=(await request.get(`/user/${row.id}/departure-preview`)).data }
  catch(error) { departureError.value=error.response?.data?.message || '交接资料加载失败，请关闭后重试。' }
  finally { departureLoading.value=false }
}
const confirmDeparture = async () => {
  if(departing.value || !departurePreview.value) return
  if(departurePreview.value.positionrequired && !departureForm.value.positionSuccessorId) return ElMessage.warning('请选择岗位交接人')
  if(departurePreview.value.tasks?.length && !departureForm.value.taskSuccessorId) return ElMessage.warning('请选择未完成任务交接人')
  departing.value = true
  departureError.value=''
  try {
    const person=departurePreview.value.person
    await request.post(`/user/${departurePerson.value.id}/departure`, { ...departureForm.value, expectedRole:person.role, expectedDepartmentId:person.department_id, expectedTeamId:person.team_id })
    detail.value=null; departureVisible.value=false; ElMessage.success('交接已完成，原账号已停用'); await loadUsers()
  } catch(error) { departureError.value=error.response?.data?.message || '交接失败，原账号未停用，请刷新后重试。' }
  finally { departing.value = false }
}
const statusNames = { APPROVED: '已批准', PENDING: '待审批', REJECTED: '已拒绝' }
const fieldLabels = { id: '人员 ID', username: '工号', real_name: '真实姓名', role: '职级', department_name: '部门', team_name: '团队', email: '邮箱', phone: '手机号', id_card: '身份证号', birthday: '生日', avatar: '头像地址', approval_status: '账号状态', created_at: '创建时间', updated_at: '更新时间' }
const displayField = (key, value) => value == null || value === '' ? '—' : key === 'role' ? roleMap[value] || value : key === 'approval_status' ? statusNames[value] || value : value
const relationNames = (rows, key, person) => person?.role === 'ADMIN' ? '不参与组织'
  : rows?.map(r => r[key]).filter(Boolean).join('、') || (key === 'superior_name' ? person?.role === 'FOUNDER' ? '无上级' : '暂无匹配上级' : '无下属')
const relationSummary = user => `上级：${relationNames(user.superiors, 'superior_name', user)}`
const memberInitial = user => (user.real_name || user.username || '?').slice(0, 1).toUpperCase()
const filteredUsers = computed(() => users.value.filter(u => (!filterRole.value || u.role === filterRole.value) && [u.real_name, u.username, u.email, u.phone].some(v => String(v || '').toLowerCase().includes(keyword.value.trim().toLowerCase()))))
const availableTeams = computed(() => teams.value.filter(t => String(t.department_id) === String(form.value.departmentId)))
const availableSuperiors = computed(() => automaticSuperiors(form.value, users.value, selected.value?.id))
const superiorPreview = computed(() => form.value.role === 'FOUNDER' ? '公司最高岗位，无直接上级'
  : availableSuperiors.value.map(person => `${person.real_name || person.username} · ${roleMap[person.role]}`).join('、') || '暂未匹配到负责人，请检查部门、团队及负责人岗位配置')
const organizationDepartments = computed(() => departments.value.map(department => ({
  ...department,
  teams: teams.value.filter(team => String(team.department_id) === String(department.id)).map(team => ({
    ...team,
    members: users.value.filter(user => String(user.department_id) === String(department.id) && String(user.team_id) === String(team.id)).sort(compareOrganizationMembers)
  })),
  heads: users.value.filter(user => user.role === 'DEPT_HEAD' && String(user.department_id) === String(department.id)),
  members: users.value.filter(user => user.role !== 'DEPT_HEAD' && String(user.department_id) === String(department.id) && (user.team_id == null || user.team_id === ''))
})).filter(department => department.teams.length || department.members.length || users.value.some(user => String(user.department_id) === String(department.id))))
const founders = computed(() => users.value.filter(user => user.role === 'FOUNDER'))
const unassignedUsers = computed(() => users.value.filter(user => businessRoles.includes(user.role) && hasDepartment(user.role) && (user.department_id == null || user.department_id === '')))
const departmentMemberCount = department => department.teams.reduce((total, team) => total + team.members.length, 0) + department.members.length + department.heads.length
const onRoleChange = () => { form.value = organizationPayload(form.value) }

let loadingRequest = null
const loadUsers = async (background = false) => {
  background = background === true
  if (loadingRequest) {
    await loadingRequest
    // A save must fetch again after an older in-flight read has finished.
    if (!background) return loadUsers()
    return
  }
  if (!background) loading.value = true
  loadError.value = ''
  loadingRequest = (async () => {
    try {
        const [directory, options, archived, contractList] = await Promise.all([request.get('/user/directory'), request.get('/user/directory/options'), isAdmin.value ? request.get('/user/archived') : Promise.resolve({ data: [] }), isAdmin.value ? request.get('/crm/contracts').catch(()=>({data:[],failed:true})) : Promise.resolve({data:[]})])
        contracts.value=contractList.data || []
        contractError.value=contractList.failed?'合同到期状态加载失败，请刷新重试。':contracts.value.some(r=>r.ends_on&&!r.expiry_state)?'合同提醒服务尚未就绪，已登记日期保留，请检查服务更新。':''
      archivedUsers.value = archived.data || []
      users.value = (directory.data || []).map(normalizeOrganization); departments.value = options.data?.departments || []; teams.value = options.data?.teams || []
      if (detail.value) detail.value = users.value.find(user => String(user.id) === String(detail.value.id)) || null
    } catch (e) { loadError.value = '人员资料加载失败，请点击刷新重试。' }
  })()
  try { await loadingRequest }
  finally { loadingRequest = null; loading.value = false }
}
const startEdit = row => {
  if (!isAdmin.value || !businessRoles.includes(row.role)) return
  selected.value = row
  restoring.value = false
  form.value = organizationPayload({ role: row.role, departmentId: row.department_id, teamId: row.team_id })
  editVisible.value = true
}
const startRestore = row => {
  selected.value = row; restoring.value = true
  form.value = organizationPayload({ role: row.role, departmentId: row.department_id, teamId: row.team_id })
  editVisible.value = true
}
const startProfileEdit = row => {
  if (!isAdmin.value || profileSaving.value) return
  profileSelected.value = row
  profileOriginal.value = accountProfileForm(row)
  profileForm.value = { ...profileOriginal.value }
  profileError.value = ''; profileVisible.value = true
  nextTick(() => profileFormRef.value?.clearValidate())
}
const editDetailProfile = () => {
  const row = detail.value
  detail.value = null
  if (row) startProfileEdit(row)
}
const saveProfile = async () => {
  if (!isAdmin.value || profileSaving.value || !profileSelected.value || !profileFormRef.value) return
  profileSaving.value = true; profileError.value = ''
  try {
    try { await profileFormRef.value.validate() } catch { return }
    const changes = profileChanges(profileOriginal.value, profileForm.value)
    if (!Object.keys(changes).length) { ElMessage.info('资料未修改'); return }
    const response = await updateAccountProfile(profileSelected.value.id, changes)
    const updated = { ...profileSelected.value, ...response.data }
    users.value = users.value.map(user => String(user.id) === String(updated.id) ? updated : user)
    if (String(detail.value?.id) === String(updated.id)) detail.value = updated
    if (String(userStore.user.id) === String(updated.id)) {
      userStore.user = { ...userStore.user, username: updated.username, realname: updated.real_name }
      setUser(userStore.user)
    }
    ElMessage.success('账号资料已更新'); profileVisible.value = false
    await loadUsers()
  } catch (error) {
    profileError.value = error.response?.data?.message || error.message || '保存失败，请重试。'
  } finally { profileSaving.value = false }
}
const saveEmployment = async () => {
  if (!isAdmin.value || saving.value) return
  const error = organizationError(form.value)
  if (error) return ElMessage.warning(error)
  saving.value = true
  try {
    if (restoring.value) await request.post(`/user/${selected.value.id}/restore`, organizationPayload(form.value))
    else await request.put(`/user/${selected.value.id}/employment`, organizationPayload(form.value))
    ElMessage.success('人员关系已更新'); editVisible.value = false; await loadUsers()
  } catch (e) { /* request interceptor displays the server validation message */ }
  finally { saving.value = false }
}

let refreshTimer = null
const refreshVisible = () => {
  if (document.visibilityState === 'visible' && !saving.value && !profileSaving.value) loadUsers(true)
}
const startRefreshing = () => {
  if (refreshTimer != null) return
  window.addEventListener('focus', refreshVisible)
  document.addEventListener('visibilitychange', refreshVisible)
  refreshTimer = window.setInterval(refreshVisible, 15000)
}
const stopRefreshing = () => {
  window.clearInterval(refreshTimer); refreshTimer = null
  window.removeEventListener('focus', refreshVisible)
  document.removeEventListener('visibilitychange', refreshVisible)
}
onMounted(() => { startRefreshing(); loadUsers() })
onActivated(() => { startRefreshing(); loadUsers() })
onDeactivated(stopRefreshing)
onUnmounted(stopRefreshing)
</script>

<style scoped>
.contract-expiring-name{color:var(--el-color-danger);font-weight:700}.contract-expiry-badge{margin-left:8px;vertical-align:middle;white-space:nowrap}
.automatic-superior { width: 100%; min-height: 40px; padding: 10px 12px; box-sizing: border-box; border-radius: 8px; background: var(--el-fill-color-light); color: var(--el-text-color-regular); line-height: 1.6; }
.directory-card { border: 1px solid var(--el-border-color-lighter); border-radius: 14px; }
.directory-header, .organization-intro, .department-heading, .team-heading, .header-actions { display: flex; align-items: center; justify-content: space-between; gap: 16px; }
.directory-header { align-items: flex-start; }
.header-actions { flex-shrink: 0; }
.eyebrow, .card-kicker { color: var(--el-color-primary); font-size: 11px; font-weight: 700; letter-spacing: .12em; }
h2, h3, p { margin: 0; }
h2 { margin-top: 4px; font-size: 20px; line-height: 1.4; }
h3 { font-size: 16px; }
p { color: var(--el-text-color-secondary); line-height: 1.6; }
.load-alert { margin-bottom: 16px; }
.filters { display: flex; flex-wrap: wrap; gap: 12px; align-items: center; margin-bottom: 20px; }
.filters .el-input { width: min(360px, 100%); }
.filters .el-select { width: 180px; }
.result-count { color: var(--el-text-color-secondary); font-size: 13px; }
.organization-intro { margin-bottom: 18px; }
.organization-intro p { margin-top: 4px; }
.organization-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(300px, 1fr)); gap: 16px; }
.department-card, .team-card { border: 1px solid var(--el-border-color-lighter); border-radius: 12px; background: var(--el-fill-color-blank); }
.department-card { padding: 18px; box-shadow: 0 8px 22px rgba(60, 44, 28, .06); }
.department-heading { align-items: flex-start; padding-bottom: 14px; border-bottom: 1px solid var(--el-border-color-lighter); }
.team-list { display: grid; gap: 12px; padding-top: 14px; }
.team-card { padding: 12px; background: var(--el-fill-color-light); }
.team-heading { font-size: 13px; }
.team-heading span { color: var(--el-text-color-secondary); font-size: 12px; }
.member-list { display: grid; gap: 8px; margin-top: 10px; }
.member-row { display: flex; align-items: center; gap: 10px; min-width: 0; padding: 8px; border-radius: 8px; background: var(--el-bg-color); }
.member-avatar { display: inline-flex; align-items: center; justify-content: center; flex: 0 0 30px; width: 30px; height: 30px; border-radius: 50%; color: var(--el-color-primary); background: var(--el-color-primary-light-9); font-size: 13px; font-weight: 700; }
.member-copy { display: grid; min-width: 0; flex: 1; gap: 2px; }
.member-copy strong, .member-copy span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.member-copy span, .empty-team { color: var(--el-text-color-secondary); font-size: 12px; }
.empty-team { display: block; padding: 10px 0 2px; }
.unassigned-card { background: var(--el-fill-color-extra-light); }
.el-form .el-select { width: 100%; }
.profile-intro { margin-bottom: 20px; }
.profile-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); column-gap: 20px; }
.profile-grid :deep(.el-date-editor) { width: 100%; }
@media (max-width: 600px) { .profile-grid { grid-template-columns: minmax(0, 1fr); } }
@media (max-width: 720px) { .directory-header, .organization-intro { align-items: flex-start; flex-direction: column; } .header-actions { width: 100%; justify-content: flex-end; } }
</style>
