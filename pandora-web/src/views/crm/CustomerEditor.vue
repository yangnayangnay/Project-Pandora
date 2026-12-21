<template>
  <el-dialog v-model="visible" append-to-body width="min(680px,96vw)" :close-on-click-modal="false"
    :close-on-press-escape="!saving" :show-close="!saving" destroy-on-close>
    <template #header>
      <div class="heading"><strong>{{ title }}</strong><el-button type="primary" :loading="saving" :disabled="loading" @click="save">保存</el-button></div>
    </template>
    <el-alert v-if="error" :title="error" type="error" :closable="false"/>
    <el-form ref="editor" :model="form" :disabled="saving || loading" label-position="top" class="fields">
      <template v-for="[key,label,type,required] in fields" :key="key">
      <el-form-item :label="label" :prop="key"
        :class="{wide:type==='textarea'||type==='tasks'||type==='mall'||type==='customerPeopleMulti'}"
        :rules="required?[{required:true,message:'请填写'+label,trigger:'change'}]:[]">
        <el-date-picker v-if="type==='date'||type==='datetime'" v-model="form[key]" :type="type"
          :value-format="type==='date'?'YYYY-MM-DD':'YYYY-MM-DDTHH:mm'" :format="type==='date'?'YYYY-MM-DD':'YYYY-MM-DD HH:mm'" />
        <el-input-number v-else-if="type==='quantity'" v-model="form[key]" :min="0.01" :precision="2"/>
        <el-input-number v-else-if="type==='guests'" v-model="form[key]" :min="1" :max="10" :precision="0"/>
        <el-select v-else-if="type==='mall'" v-model="form[key]" filterable remote :remote-method="searchMall"
          :loading="searching" placeholder="输入会员号、昵称或姓名查找未关联会员">
          <el-option v-for="m in candidates" :key="m.id" :value="m.id" :label="[m.nickname,m.real_name,m.member_no].filter(Boolean).join(' · ')"/>
        </el-select>
        <el-select v-else-if="type && !['text','textarea'].includes(type)" v-model="form[key]" filterable
          :multiple="type==='customerPeopleMulti'||type==='tasks'" :clearable="!required" @change="changed(key)">
          <el-option v-for="item in choices(type)" :key="item.value" v-bind="item"/>
        </el-select>
        <el-input v-else v-model="form[key]" :type="type||'text'" :rows="3" :maxlength="fieldLimit(kind,key)" />
      </el-form-item>
      <section v-if="key==='kind' && kind==='customers' && !customer.id && form.kind==='ENTERPRISE'" class="wide contact-drafts">
        <strong>企业联系人（选填）</strong>
        <article v-for="(contact,index) in drafts" :key="contact.key">
          <div class="wide contact-heading">
            <span>联系人 {{ index+1 }}</span>
            <el-button v-if="drafts.length>1" text type="danger" @click="drafts.splice(index,1)">移除此项</el-button>
          </div>
          <el-form-item v-for="[field,caption] in schemas.contacts" :key="field" :label="caption">
            <el-input v-model="contact[field]" :maxlength="fieldLimit('contacts',field)" :placeholder="field==='name'?'录入联系人时必填':''"/>
          </el-form-item>
        </article>
        <el-button plain type="primary" @click="addDraft">再添加一位联系人</el-button>
      </section>
      </template>
      <el-form-item v-if="kind==='followups'" label="附件（合计不超过 5 MB）" class="wide">
        <input type="file" multiple @change="files=Array.from($event.target.files)">
      </el-form-item>
      <p class="wide" v-if="kind==='memberships'">{{ entitlementHint }}</p>
      <p class="wide" v-if="kind==='banquet'">{{ form.used?'填写宴请日期可同步登记服务履行记录。':'确认改为未使用？已有宴请记录将保留并标为已取消。' }}</p>
    </el-form>
  </el-dialog>
</template>
<script setup>
import {computed,ref} from 'vue'
import {ElMessage,ElMessageBox} from 'element-plus'
import {crmGet,crmSave,crmFollowWithFiles} from '@/api/crm'
import {schemas,formPayload,customerTypes,fieldLimit,statuses,validDates} from '@/utils/crmForms'
import {nowInShanghai,followDraft,followPayload} from '@/utils/customerArchive'
const props=defineProps({meta:Object})
const emit=defineEmits(['saved'])
const visible=ref(false), saving=ref(false), loading=ref(false), error=ref(''), editor=ref()
const kind=ref(''), customer=ref({}), original=ref(), completing=ref(false), form=ref({}), files=ref([])
const rights=ref([]),catalog=ref([]), tasks=ref([]), candidates=ref([]), searching=ref(false)
const drafts=ref([])
let draftKey=0
function addDraft() { drafts.value.push({key:++draftKey}) }
const title=computed(()=>({
  customers:customer.value.id?'编辑资料与对接人员':'新增客户',contacts:original.value?'修改企业联系人':'新增企业联系人',services:'记录服务履行',
  memberships:original.value?'修改会员资格':'新增会员资格',mall:'关联商城会员',tasks:'关联已有任务',
  banquet:'更新宴请使用状态',followups:completing.value?'完成回访并记录':original.value?'修改跟进':'写跟进'
})[kind.value])
const fields=computed(()=>{
  if(kind.value==='memberships' && original.value && !original.value.option_id) return schemas.memberships.slice(1)
  if(schemas[kind.value]) return schemas[kind.value]
  if(kind.value==='tasks') return [['task_ids','可管理的任务','tasks']]
  if(kind.value==='mall') return [['member_id','商城会员','mall',true]]
  if(kind.value==='banquet') return form.value.used ? [['occurred_on','宴请日期','date'],['venue','地点'],['guests','人数','guests'],['notes','备注','textarea']] : []
  return [
    ['occurred_at','跟进时间','datetime',true],['channel','跟进方式','channels',true],
    ...(customer.value.contacts?.length?[['contact_id','企业联系人','contacts']]:[]),
    ['outcome','跟进结果','outcomes'],['content','跟进内容','textarea',true],
    ...(original.value?.done_at?[]:[['next_at','回访日期（选填）','date'],['next_action','下次跟进事项（选填）','textarea']])
  ]
})
const entitlementHint=computed(()=>{
  const names=rights.value.filter(r=>Number(r.enabled)&&r.membership_option_id===form.value.option_id).map(r=>r.name)
  return names.length?'自动包含权益 · '+names.join('、'):'资格自动包含对应的全部启用权益。'
})
function choices(type) {
  const c=customer.value
  const named=rows=>(rows||[]).map(r=>({value:r.id,label:r.name}))
  switch(type) {
    case 'customerTypes': return customerTypes
    case 'birthdayCalendar': return [{value:'GREGORIAN',label:'阳历'},{value:'LUNAR',label:'农历'}]
    case 'people':
    case 'customerPeopleMulti': return (props.meta.people||[]).filter(p=>type==='people'||p.id!==form.value.owner_id)
      .map(p=>({value:p.id,label:[p.real_name,p.employee_no||p.username,p.department_name].filter(Boolean).join(' · ')}))
    case 'serviceStatus': return statuses.filter(s=>s.value!=='IN_PROGRESS')
    case 'tasks': return named(tasks.value)
    case 'memberships': return named(c.memberships)
    case 'contacts': return named(c.contacts)
    case 'entitlements': return named(c.entitlements.filter(e=>e.membership_id===form.value.membership_id))
    case 'catalogMemberships': return catalog.value.filter(o=>Number(o.enabled)||o.id===original.value?.option_id)
      .map(o=>({value:o.id,label:o.system_name+' · '+o.name}))
    case 'channels':
    case 'outcomes': return (props.meta['follow_'+type]||[]).map(value=>({value,label:value}))
    default: return []
  }
}
function changed(key) {
  const f=form.value
  if(key==='owner_id') {
    f.owner_id??=null
    f.collaborator_ids=(f.collaborator_ids||[]).filter(id=>id!==f.owner_id)
  }
  if(key==='membership_id') f.entitlement_id=null
}
let sequence=0, searchId=0
async function searchMall(q) {
  const id=++searchId
  searching.value=true
  try {
    const {data}=await crmGet('customers/'+customer.value.id+'/mall-candidates',{q})
    if(id===searchId) candidates.value=data
  } catch(e) { if(id===searchId) error.value=e.message }
  finally { if(id===searchId) searching.value=false }
}
async function open(type,detail={},row,complete=false) {
  const seq=++sequence
  searchId++
  searching.value=false
  customer.value=detail
  drafts.value=[]
  if(type==='customers' && !detail.id) addDraft()
  original.value=row
  completing.value=complete
  kind.value=type
  error.value=''
  files.value=[]
  candidates.value=[]
  tasks.value=[]
  catalog.value=[]
  rights.value=[]
  const now=nowInShanghai()
  const f={
    customers:detail.id?formPayload('customers',detail):{kind:'PERSON',birthday_calendar:'GREGORIAN',collaborator_ids:[]},
    contacts:row?formPayload('contacts',row):{},
    services:{status:'COMPLETED',quantity:1,occurred_on:now.slice(0,10)},
    memberships:row?formPayload('memberships',row):{},
    followups:followDraft(row,complete,now),
    tasks:{task_ids:(detail.direct_tasks||[]).map(t=>t.id)},
    banquet:{member_id:detail.mall_member?.id,revision:detail.mall_member?.revision,used:!detail.mall_member?.banquet_used}
  }
  form.value=f[type]||{}
  visible.value=true
  loading.value=true
  try {
    if(type==='memberships'||type==='tasks') {
      const {data}=await crmGet(type==='tasks'?'tasks':'membership-options')
      if(seq!==sequence) return
      if(type==='tasks') tasks.value=data
      else { catalog.value=data.memberships; rights.value=data.entitlements }
    }
  } catch(e) {
    if(seq===sequence) { visible.value=false; ElMessage.error(e.message) }
  } finally { if(seq===sequence) loading.value=false }
}
defineExpose({open})

async function submit() {
  const c=customer.value, f=form.value, row=original.value
  const base='customers/'+c.id+'/'
  if(kind.value==='customers') {
    const data=formPayload('customers',f)
    delete data.task_ids
    if(!c.id && f.kind==='ENTERPRISE') {
      data.contacts=drafts.value.flatMap((draft,index)=>{
        const contact=formPayload('contacts',draft)
        if(!Object.values(contact).some(value=>value?.trim())) return []
        if(!contact.name?.trim()) throw new Error('请填写第'+(index+1)+'位联系人姓名')
        return [contact]
      })
    }
    try { return await crmSave(c.id?'customers/'+c.id:'customers',data,!!c.id) }
    catch(e) {
      if(!(e.response?.data?.message||e.message).includes('联系方式可能重复')) throw e
      await ElMessageBox.confirm('联系方式可能重复，已核对并确认独立建档？','核对客户')
      return crmSave(c.id?'customers/'+c.id:'customers',{...data,acknowledge_duplicate:true},!!c.id)
    }
  }
  if(kind.value==='contacts' && row) {
    return crmSave(base+'contacts/'+row.id,{...formPayload('contacts',f),revision:c.revision},true)
  }
  if(kind.value==='followups') {
    const data=followPayload(f,completing.value?{revision:row.revision}:row)
    if(files.value.length) return crmFollowWithFiles(c.id,data,files.value,completing.value?{planId:row.id}:{editId:row?.id})
    const suffix=row?'/'+row.id+(completing.value?'/complete':''):''
    return crmSave(base+'followups'+suffix,data,!!row)
  }
  if(kind.value==='memberships') {
    const selection=formPayload('memberships',f)
    if(row) selection.id=row.id
    return crmSave(base+'membership-selections',{membership_selections:[selection]},true)
  }
  if(kind.value==='mall') {
    const member=candidates.value.find(m=>m.id===f.member_id)
    if(!member) throw new Error('请重新选择要关联的商城会员')
    await ElMessageBox.confirm('确认将 '+member.nickname+' 及其订单关联至 '+c.name+'？','核对会员')
    return crmSave(base+'mall-member',{member_id:member.id,member_revision:member.revision,revision:c.revision},true)
  }
  if(kind.value==='tasks') return crmSave(base+'tasks',{task_ids:f.task_ids,revision:c.revision},true)
  if(kind.value==='banquet') return crmSave(base+'banquet',f,true)
  return crmSave(base+kind.value,formPayload(kind.value,f))
}
async function save() {
  if(saving.value || !await editor.value.validate().catch(()=>false)) return
  if(!validDates(form.value)) return ElMessage.warning('结束日期不能早于开始日期')
  if(files.value.reduce((sum,f)=>sum+f.size,0)>5*1024*1024) return ElMessage.warning('附件合计不能超过 5 MB')
  saving.value=true
  error.value=''
  try {
    const {data}=await submit()
    visible.value=false
    ElMessage.success('保存成功')
    emit('saved',customer.value.id||data.id)
  } catch(e) {
    if(e!=='cancel'&&e!=='close') error.value=e.response?.data?.message||e.message
  } finally { saving.value=false }
}
</script>
<style scoped>
.fields{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(245px,100%),1fr));gap:0 16px;margin-top:14px}
.wide{grid-column:1/-1}.fields :deep(.el-date-editor),input{width:100%}
.heading{display:flex;align-items:center;justify-content:space-between;padding-right:30px;gap:8px}
.contact-drafts{border:1px solid var(--el-border-color-light);padding:14px;border-radius:12px;margin-bottom:18px}
.contact-drafts article{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(230px,100%),1fr));gap:0 14px}
.contact-heading{display:flex;align-items:center;justify-content:space-between;min-height:38px;color:var(--el-text-color-regular)}
</style>
