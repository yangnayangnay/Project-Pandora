<template>
  <el-dialog v-model="visible" title="会员资格与权益选项" width="min(920px,95vw)" destroy-on-close>
    <el-alert v-if="error" :title="error" type="error" :closable="false"/>
    <el-tabs v-model="kind" @tab-change="reset"><el-tab-pane label="会员资格" name="memberships"/><el-tab-pane label="权益定义" name="entitlements"/></el-tabs>
    <div class="catalog-tools"><el-input v-model="query" clearable placeholder="搜索名称或会员体系" aria-label="搜索会员选项"/><el-select v-model="state" clearable placeholder="全部状态" aria-label="选项状态"><el-option label="启用" :value="1"/><el-option label="停用" :value="0"/></el-select><el-select v-if="kind==='entitlements'" v-model="parent" clearable filterable placeholder="所属会员资格" aria-label="所属资格筛选"><el-option v-for="item in catalog.memberships" :key="item.id" :value="item.id" :label="qualification(item)"/></el-select><el-button aria-label="刷新" title="刷新" :loading="loading" @click="load"><el-icon><Refresh/></el-icon></el-button><el-button type="primary" @click="edit()">新增选项</el-button></div>
    <el-table :data="filtered" v-loading="loading" empty-text="暂无选项，可先新增会员资格，再新增其权益"><el-table-column prop="name" label="名称" min-width="150"/><el-table-column :label="kind==='memberships'?'会员体系':'所属会员资格'" min-width="170"><template #default="{row}">{{ kind==='memberships'?row.system_name:parentName(row.membership_option_id) }}</template></el-table-column><el-table-column prop="sort_order" label="排序" width="85"/><el-table-column label="状态" width="85"><template #default="{row}">{{ row.enabled?'启用':'停用' }}</template></el-table-column><el-table-column label="操作" width="85"><template #default="{row}"><el-button text type="primary" @click="edit(row)">修改</el-button></template></el-table-column></el-table>
    <p class="catalog-note">停用后不再提供新选择，已有客户资格、权益和服务记录保留。目录修改不会自动改写客户档案。</p>
    <el-dialog v-model="editing" :title="form.id?'修改选项':'新增选项'" width="min(560px,93vw)" append-to-body :close-on-click-modal="false" :before-close="closeEdit">
      <el-alert v-if="formError" :title="formError" type="error" :closable="false"/>
      <el-form ref="formRef" :model="form" label-position="top" :disabled="saving">
        <el-form-item v-if="kind==='memberships'" label="会员体系" prop="system_name" :rules="[{required:true,message:'请填写会员体系',trigger:'blur'}]"><el-input v-model="form.system_name" maxlength="80"/></el-form-item>
        <el-form-item v-else label="所属会员资格" prop="membership_option_id" :rules="[{required:true,message:'请选择所属会员资格',trigger:'change'}]"><el-select v-model="form.membership_option_id" filterable :disabled="!!form.id"><el-option v-for="item in catalog.memberships" :key="item.id" :value="item.id" :label="qualification(item)"/></el-select></el-form-item>
        <el-form-item label="名称" prop="name" :rules="[{required:true,message:'请填写名称',trigger:'blur'}]"><el-input v-model="form.name" maxlength="120"/></el-form-item>
        <el-form-item label="说明"><el-input v-if="kind==='memberships'" v-model="form.notes" type="textarea" :rows="3" maxlength="1000"/><el-input v-else v-model="form.description" type="textarea" :rows="3" maxlength="1000"/></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="form.sort_order" :min="0" :max="99999"/></el-form-item><el-form-item label="启用"><el-switch v-model="form.enabled" :active-value="1" :inactive-value="0"/></el-form-item>
      </el-form><template #footer><el-button text :disabled="saving" @click="editing=false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
    </el-dialog>
  </el-dialog>
</template>
<script setup>
import {ref,computed,watch} from 'vue'
import {Refresh} from '@element-plus/icons-vue'
import {ElMessageBox,ElMessage} from 'element-plus'
import {crmGet,crmSave} from '@/api/crm'
const visible=defineModel({type:Boolean}),catalog=ref({memberships:[],entitlements:[]}),kind=ref('memberships'),query=ref(''),state=ref(),parent=ref(),loading=ref(false),error=ref(''),editing=ref(false),saving=ref(false),form=ref({}),formError=ref(''),formRef=ref()
const qualification=item=>`${item.system_name} · ${item.name}`,parentName=id=>qualification(catalog.value.memberships.find(item=>item.id===id)||{system_name:'',name:'资格未配置'})
const filtered=computed(()=>catalog.value[kind.value].filter(item=>(state.value==null||item.enabled===state.value)&&(!parent.value||kind.value!=='entitlements'||item.membership_option_id===parent.value)&&`${item.name} ${item.system_name||parentName(item.membership_option_id)}`.toLowerCase().includes(query.value.trim().toLowerCase())))
function reset(){query.value='';state.value=undefined;parent.value=undefined}
async function load(){loading.value=true;error.value='';try{catalog.value=(await crmGet('membership-options')).data}catch(e){error.value=e.response?.data?.message||e.message}finally{loading.value=false}}
function edit(row){formError.value='';form.value=row?{...row}:{name:'',system_name:'',notes:'',description:'',enabled:1,sort_order:0};editing.value=true}
async function save(){if(saving.value)return;try{await formRef.value.validate()}catch{return}saving.value=true;formError.value='';try{const row=form.value,payload={name:row.name.trim(),enabled:row.enabled,sort_order:row.sort_order,...(row.id?{revision:row.revision}:{}),...(kind.value==='memberships'?{system_name:row.system_name.trim(),notes:row.notes||''}:{membership_option_id:row.membership_option_id,description:row.description||''})};await crmSave(`membership-options/${kind.value}${row.id?'/'+row.id:''}`,payload,!!row.id);editing.value=false;await load();ElMessage.success('选项已保存')}catch(e){formError.value=e.response?.data?.message||e.message}finally{saving.value=false}}
async function closeEdit(done){if(saving.value)return;try{await ElMessageBox.confirm('放弃本次未保存的修改？','提示',{confirmButtonText:'放弃',cancelButtonText:'继续编辑'});done()}catch{}}
watch(visible,value=>{if(value){reset();load()}})
</script>
<style scoped>.catalog-tools{display:flex;flex-wrap:wrap;gap:12px;margin:12px 0}.catalog-tools .el-input{width:240px}.catalog-tools .el-select{width:170px}.catalog-note{font-size:14px;color:var(--el-text-color-regular);line-height:1.6}.catalog-tools .el-button+.el-button{margin-left:0}</style>
