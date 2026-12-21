<template>
  <section class="directory">
    <div class="bar">
      <strong>客户档案 <span class="muted">共 {{ rows.length }} 位</span></strong>
      <MallImport @imported="load" @open="open"/>
      <el-button type="primary" @click="editor.open('customers')">新增客户</el-button>
    </div>
    <div class="filters">
      <el-input v-model="query" clearable placeholder="客户名称、手机号、邮箱或商城昵称" aria-label="搜索客户" @keyup.enter="load"/>
      <el-select v-model="kind" clearable placeholder="全部类型" aria-label="客户类型" @change="load">
        <el-option v-for="o in customerTypes" :key="o.value" v-bind="o"/>
      </el-select>
      <el-select v-model="owner" filterable clearable placeholder="全部对接人员" aria-label="对接人员" @change="load">
        <el-option v-for="p in meta.people" :key="p.id" :value="p.id" :label="[p.real_name,p.employee_no||p.username].filter(Boolean).join(' · ')"/>
      </el-select>
      <el-button @click="load">刷新</el-button>
    </div>
    <el-alert v-if="error" :title="error" type="error" :closable="false"/>
    <el-table v-loading="loading" :data="pageRows" row-key="id" empty-text="暂无符合条件的客户" @row-click="row=>open(row.id)">
      <el-table-column label="客户" min-width="180">
        <template #default="{row}">
          <el-button link type="primary" @click.stop="open(row.id)">{{ row.name }}</el-button>
          <div class="muted">{{ labels(row.kind) }} {{ row.mall_nickname }}</div>
        </template>
      </el-table-column>
      <el-table-column label="联系方式" min-width="155">
        <template #default="{row}">{{ row.phone || row.wechat || row.email || '—' }}</template>
      </el-table-column>
      <el-table-column label="对接人员" min-width="130"><template #default="{row}">{{ customerPeople(row) }}</template></el-table-column>
      <el-table-column label="最近跟进" min-width="145">
        <template #default="{row}">{{ dateLabel(row.last_follow) }} {{ row.last_channel }}
          <div class="muted">已省金额 {{ money(row.saved_amount) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="回访日期" min-width="112"><template #default="{row}">{{ dateLabel(row.next_follow) }}</template></el-table-column>
      <el-table-column label="生日提醒" min-width="165"><template #default="{row}">{{ reminder(row) || '—' }}</template></el-table-column>
      <el-table-column label="操作" width="95" fixed="right"><template #default="{row}"><el-button link type="primary" @click.stop="open(row.id)">查看档案</el-button></template></el-table-column>
    </el-table>
    <el-pagination v-model:current-page="page" layout="prev,pager,next" :total="rows.length" :page-size="20" hide-on-single-page/>
    <el-drawer v-model="visible" size="min(960px,96vw)" :title="detail?.name||'客户档案'" destroy-on-close @close="detailSeq++">
      <div v-loading="reading" class="profile">
        <el-alert v-if="detailError" :title="detailError" type="error" :closable="false"/>
        <template v-if="detail">
          <div class="bar">
            <strong>{{ labels(detail.kind) }} · #{{ detail.id }}</strong>
            <el-button v-if="detail.can_edit" @click="edit('customers')">编辑资料与对接人员</el-button>
            <el-button v-if="detail.can_delete" type="danger" plain :loading="removing" @click="remove">删除客户</el-button>
          </div>
          <el-tabs v-model="tab" class="profile-tabs">
            <el-tab-pane label="客户资料" name="info">
              <el-descriptions border :column="2">
                <el-descriptions-item label="负责人">{{ detail.owner_name || '未分配' }}</el-descriptions-item>
                <el-descriptions-item label="对接人员">{{ customerPeople(detail) }}</el-descriptions-item>
                <el-descriptions-item label="生日">{{ reminder(detail)||birthday(detail) }}</el-descriptions-item>
                <el-descriptions-item label="已省金额">{{ money(detail.saved_amount) }}</el-descriptions-item>
                <el-descriptions-item v-for="[key,label] in profileFields" :key="key" :label="label">{{ detail[key]||'—' }}</el-descriptions-item>
              </el-descriptions>
              <CustomerRecordGroup v-if="detail.kind==='ENTERPRISE'||detail.contacts.length" kind="contacts" label="企业联系人"
                :records="detail.contacts" :editable="detail.can_edit&&detail.kind==='ENTERPRISE'" @add="edit('contacts')" @edit="row=>edit('contacts',row)"/>
            </el-tab-pane>
            <el-tab-pane :label="'订单（'+detail.orders.length+'）'" name="orders">
              <el-table :data="detail.orders" empty-text="暂无关联订单">
                <el-table-column type="expand">
                  <template #default="{row}">
                    <el-descriptions border :column="2">
                      <el-descriptions-item v-for="[key,label] in orderFields" :key="key" :label="label">{{ row[key]??'—' }}</el-descriptions-item>
                      <el-descriptions-item label="退款金额">{{ money(row.refund_amount) }}</el-descriptions-item>
                    </el-descriptions>
                  </template>
                </el-table-column>
                <el-table-column prop="external_id" label="订单编号" min-width="170"/>
                <el-table-column prop="product_info" label="商品信息" min-width="160"/>
                <el-table-column label="订单金额" min-width="110"><template #default="{row}">{{ money(row.order_amount) }}</template></el-table-column>
                <el-table-column label="实付" min-width="110"><template #default="{row}">{{ money(row.paid_amount) }}</template></el-table-column>
                <el-table-column prop="status" label="订单状态" min-width="105"/>
                <el-table-column prop="payment_status" label="支付状态" min-width="105"/>
              </el-table>
            </el-tab-pane>
            <el-tab-pane label="跟进记录" name="followups">
              <div class="bar"><strong>共 {{ detail.followups.length }} 条</strong><el-button v-if="detail.can_follow" type="primary" @click="edit('followups')">写跟进</el-button></div>
              <article v-for="r in detail.followups" :key="r.id">
                <strong>{{ r.occurred_at.replace('T',' ') }} · {{ r.author_name }} · {{ r.channel }}</strong>
                <el-tag type="info">{{ r.is_callback||r.plan_id?'回访记录':'跟进记录' }}</el-tag>
                <p v-if="r.contact_name||r.outcome">{{ r.contact_name }} {{ r.outcome }}</p><p>{{ r.content }}</p>
                <div v-if="r.next_at||r.next_action" class="reminder">
                  <span>{{ r.done_at?'已完成回访':r.next_at?'待回访':'下次跟进' }} {{ r.next_at?.slice(0,10) }} {{ r.next_action }}</span>
                  <el-button v-if="r.can_edit&&r.next_at&&!r.done_at" link type="primary" @click="edit('followups',r,true)">完成回访</el-button>
                </div>
                <el-button v-for="file in r.attachments" :key="file.id" link type="primary" @click="download(file)">{{ file.name }}</el-button>
                <div v-if="r.can_edit||r.can_delete" class="record-actions">
                  <el-button v-if="r.can_edit" text @click="edit('followups',r)">修改跟进</el-button>
                  <el-button v-if="r.can_delete" text type="danger" :loading="deletingFollow===r.id" @click="removeFollow(r)">删除</el-button>
                </div>
              </article>
            </el-tab-pane>
            <el-tab-pane label="会员资格" name="memberships">
              <div class="bar"><strong>商城会员</strong>
                <el-button v-if="!detail.mall_member.id" @click="edit('mall')">关联商城会员</el-button>
                <el-button v-else @click="edit('banquet')">{{ detail.banquet_used?'更正为未使用':'登记宴请使用' }}</el-button>
              </div>
              <el-descriptions v-if="detail.mall_member.id" :column="2" border>
                <el-descriptions-item v-for="[key,label] in mallFields" :key="key" :label="label">{{ detail.mall_member[key]||'—' }}</el-descriptions-item>
                <el-descriptions-item label="已省金额">{{ money(detail.saved_amount) }}</el-descriptions-item>
                <el-descriptions-item label="宴请">{{ detail.banquet_used?'已使用':'未使用' }}</el-descriptions-item>
              </el-descriptions>
              <div class="bar"><strong>会员资格</strong><el-button type="primary" @click="edit('memberships')">新增资格</el-button></div>
              <el-table :data="detail.memberships" empty-text="暂无会员资格">
                <el-table-column prop="system_name" label="体系"/>
                <el-table-column prop="name" label="资格"/>
                <el-table-column prop="starts_on" label="生效日期"/>
                <el-table-column prop="ends_on" label="到期日期"/>
                <el-table-column label="操作"><template #default="{row}"><el-button link type="primary" @click="edit('memberships',row)">修改</el-button></template></el-table-column>
              </el-table>
              <CustomerRecordGroup kind="entitlements" label="包含权益" :records="detail.entitlements" :memberships="detail.memberships"/>
            </el-tab-pane>
            <el-tab-pane label="服务履行记录" name="services">
              <div class="bar"><strong>共 {{ detail.services.length }} 条</strong><el-button type="primary" @click="edit('services')">记录服务履行</el-button></div>
              <article v-for="r in detail.services" :key="r.id">
                <strong>{{ r.occurred_on }} · {{ r.name }} × {{ r.quantity }} · {{ labels(r.status) }}</strong>
                <p>{{ [r.membership_name,r.entitlement_name,r.venue,r.guests && r.guests+' 人',r.notes].filter(Boolean).join(' · ') }}</p>
              </article>
            </el-tab-pane>
            <el-tab-pane label="关联任务" name="tasks">
              <div class="bar"><strong>当前可见任务</strong><el-button @click="edit('tasks')">关联已有任务</el-button></div>
              <el-table :data="detail.direct_tasks" empty-text="暂无可见关联任务">
                <el-table-column prop="name" label="任务名称"/>
                <el-table-column prop="assignee_names" label="执行人"/>
                <el-table-column prop="end_time" label="截止时间"/>
                <el-table-column label="状态"><template #default="{row}">{{ labels(row.status) }}</template></el-table-column>
              </el-table>
            </el-tab-pane>
          </el-tabs>
        </template>
      </div>
    </el-drawer>
    <CustomerEditor ref="editor" :meta="meta" @saved="saved"/>
  </section>
</template>
<script setup>
import {ref,computed,onMounted,onBeforeUnmount,watch,shallowRef} from 'vue'
import {ElMessage,ElMessageBox} from 'element-plus'
import {crmGet,crmDeleteCustomer,crmDeleteFollow,crmFollowFile} from '@/api/crm'
import {schemas,labels,customerTypes} from '@/utils/crmForms'
import {dateLabel,customerPeople,money,birthday,birthdayWindow} from '@/utils/customerArchive'
import CustomerRecordGroup from './CustomerRecordGroup.vue'
import CustomerEditor from './CustomerEditor.vue'
import MallImport from './MallImport.vue'

const profileFields=schemas.customers.filter(([key])=>!['name','kind','owner_id','collaborator_ids','birthday','birthday_calendar'].includes(key))
const orderFields=[['ordered_at','下单时间'],['transaction_no','交易单号'],['recipient','收货人'],['recipient_phone','手机号'],
  ['recipient_address','收货地址'],['carrier','快递公司'],['tracking_no','快递单号'],['source','来源']]
const mallFields=[['nickname','昵称'],['real_name','姓名'],['member_no','会员编号'],['ends_on','到期日期'],['notes','备注']]
const meta=ref({people:[]}), rows=ref([]), loading=ref(false), error=ref(''), page=ref(1)
const query=ref(''), owner=ref(), kind=ref(), editor=ref()
const visible=ref(false), detail=ref(), reading=ref(false), detailError=ref(''), removing=ref(false), tab=ref('info')
const reminder=shallowRef(birthdayWindow())
const pageRows=computed(()=>rows.value.slice((page.value-1)*20,page.value*20))
let listSeq=0, detailSeq=0, timer
watch(query,()=>{ clearTimeout(timer); listSeq++; timer=setTimeout(load,300) })
async function load() {
  clearTimeout(timer)
  const seq=++listSeq
  loading.value=true
  error.value=''
  try {
    const params={q:query.value.trim(),kind:kind.value||undefined,owner:owner.value||undefined}
    const [directory,list]=await Promise.all([crmGet('meta'),crmGet('customers',params)])
    if(seq!==listSeq) return
    meta.value=directory.data
    rows.value=list.data
    page.value=1
    reminder.value=birthdayWindow()
  } catch(e) {
    if(seq===listSeq) { rows.value=[]; error.value=e.response?.data?.message||e.message }
  } finally { if(seq===listSeq) loading.value=false }
}
async function open(id,keepTab=false) {
  const seq=++detailSeq
  if(!keepTab) tab.value='info'
  visible.value=true
  detail.value=null
  detailError.value=''
  reading.value=true
  try {
    const {data}=await crmGet('customers/'+id)
    if(seq===detailSeq) detail.value=data
  } catch(e) {
    if(seq===detailSeq) detailError.value=e.response?.data?.message||e.message
  } finally { if(seq===detailSeq) reading.value=false }
}
function edit(kind,row,complete) { editor.value.open(kind,detail.value,row,complete) }
function saved(id) { load(); open(id,visible.value) }
const deletingFollow=ref(null)
async function removeFollow(record) {
  if(deletingFollow.value!==null) return
  const customer=detail.value.id
  const warning=record.next_at&&!record.done_at?'该条待回访提醒也会移除。':'其他跟进和回访记录会保留。'
  try {
    await ElMessageBox.confirm('确定删除 '+record.occurred_at.replace('T',' ')+' 的记录？'+warning,'删除记录',
      {type:'warning',confirmButtonText:'确认删除',cancelButtonText:'取消'})
  } catch { return }
  deletingFollow.value=record.id
  try {
    await crmDeleteFollow(customer,record.id,record.revision)
    ElMessage.success('记录已删除')
    load()
    if(visible.value&&detail.value?.id===customer) open(customer,true)
  } catch(e) { ElMessage.error(e.response?.data?.message||e.message) }
  finally { deletingFollow.value=null }
}
async function remove() {
  const c=detail.value
  try {
    await ElMessageBox.confirm('确定删除客户「'+c.name+'」？档案将从列表移除，历史订单、跟进和服务记录保留。','删除客户档案',
      {type:'warning',confirmButtonText:'确认删除',cancelButtonText:'取消'})
  } catch { return }
  removing.value=true
  try {
    await crmDeleteCustomer(c.id,c.revision)
    if(detail.value?.id===c.id) visible.value=false
    ElMessage.success('客户档案已删除')
    await load()
  } catch(e) { ElMessage.error(e.response?.data?.message||e.message) }
  finally { removing.value=false }
}
function downloadBlob(data,name) {
  const a=document.createElement('a')
  a.href=URL.createObjectURL(data)
  a.download=name
  a.click()
  setTimeout(()=>URL.revokeObjectURL(a.href),1000)
}
async function download(file) {
  try {
    const {data}=await crmFollowFile(file.id)
    downloadBlob(data,file.name)
  } catch { ElMessage.error('无法下载附件') }
}
onMounted(load)
onBeforeUnmount(()=>{listSeq++;detailSeq++;clearTimeout(timer)})
</script>
<style scoped>
.directory{max-width:1440px;margin:auto;color:var(--el-text-color-primary)}
.bar,.filters{display:flex;gap:12px;align-items:center;flex-wrap:wrap;margin:12px 0 18px}
.bar strong{margin-right:auto;font-size:16px}.bar :deep(.el-button+.el-button){margin-left:0}
.muted{font-size:13px;color:var(--el-text-color-regular);font-weight:400}
.filters,article{background:var(--el-bg-color);border:1px solid var(--el-border-color-light);padding:16px;border-radius:16px}
.filters .el-input{flex:2 1 270px}.filters .el-select{flex:1 1 145px}
.el-pagination{justify-content:center;margin-top:16px}
.profile{min-height:180px}.profile :deep(.el-descriptions__content),article,p{overflow-wrap:anywhere;white-space:pre-wrap}
.reminder,.record-actions{display:flex;align-items:center;gap:12px;flex-wrap:wrap;margin-top:10px}
.record-actions{justify-content:flex-end;gap:0}
article{margin-bottom:12px}article p:empty{display:none}
.directory :deep(.el-button.is-link){white-space:normal;overflow-wrap:anywhere;text-align:left}
.profile-tabs :deep(.el-tabs__nav){display:flex;flex-wrap:wrap;width:100%;transform:none!important}
.profile-tabs :deep(.el-tabs__nav-scroll),.profile-tabs :deep(.el-tabs__nav-wrap){overflow:visible;padding:0!important}
.profile-tabs :deep(.el-tabs__nav-prev),.profile-tabs :deep(.el-tabs__nav-next),.profile-tabs :deep(.el-tabs__active-bar){display:none}
.profile-tabs :deep(.el-tabs__item){flex:1 0 auto;padding:0 10px}
.profile-tabs :deep(.el-tabs__item.is-active){box-shadow:inset 0 -2px currentColor}
</style>
