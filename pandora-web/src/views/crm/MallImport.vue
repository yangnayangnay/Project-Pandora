<template>
  <el-button :loading="busy" @click="input.click()">导入商城 Excel</el-button>
  <input ref="input" type="file" accept=".xlsx" hidden @change="upload">
  <el-button text :disabled="busy" @click="history">导入记录</el-button>
  <el-dialog v-model="visible" title="商城导入记录" width="min(1000px,96vw)" append-to-body>
    <el-alert v-if="error" :title="error" type="error" :closable="false"/>
    <div v-loading="loading">
      <template v-if="batch">
        <el-button link type="primary" @click="history">返回批次列表</el-button>
        <h3>{{ batch.source_name }}</h3>
        <p>共 {{ batch.total_rows }} 行　已关联 {{ batch.linked_rows }} 行　待核对 {{ batch.review_rows }} 行
          <span v-if="batch.orders!=null">　订单 {{ batch.orders }} 笔</span>
        </p>
        <el-checkbox v-model="review">只看待核对</el-checkbox>
        <el-table :data="review ? rows.filter(r=>r.outcome==='REVIEW') : rows" max-height="440" empty-text="暂无明细">
          <el-table-column prop="row_number" label="行号" width="66"/>
          <el-table-column prop="nickname" label="商城昵称" min-width="110"/>
          <el-table-column prop="real_name" label="姓名" min-width="100"/>
          <el-table-column prop="external_order_id" label="订单编号" min-width="150"/>
          <el-table-column label="客户档案" width="105">
            <template #default="{row}">
              <el-button v-if="row.customer_id" link type="primary" @click="open(row.customer_id)">查看 #{{ row.customer_id }}</el-button>
              <span v-else>待核对</span>
            </template>
          </el-table-column>
          <el-table-column prop="reason" label="处理说明" min-width="215"/>
        </el-table>
      </template>
      <el-table v-else :data="batches" max-height="500" empty-text="暂无导入记录">
        <el-table-column prop="source_name" label="文件" min-width="200"/>
        <el-table-column prop="imported_at" label="导入时间" min-width="180"/>
        <el-table-column prop="total_rows" label="总行数"/>
        <el-table-column prop="linked_rows" label="已关联"/>
        <el-table-column prop="review_rows" label="待核对"/>
        <el-table-column label="操作"><template #default="{row}"><el-button link type="primary" @click="show(row)">查看明细</el-button></template></el-table-column>
      </el-table>
    </div>
  </el-dialog>
</template>

<script setup>
import {ref} from 'vue'
import {ElMessage} from 'element-plus'
import {crmGet,crmMallImport} from '@/api/crm'
const emit=defineEmits(['imported','open'])
const input=ref(), busy=ref(false), loading=ref(false), visible=ref(false), error=ref('')
const batches=ref([]), batch=ref(), rows=ref([]), review=ref(false)
let requestId=0
function open(id) {
  visible.value=false
  emit('open',id)
}
async function load(selected) {
  const seq=++requestId
  visible.value=true
  batch.value=selected
  batches.value=[]
  rows.value=[]
  review.value=false
  error.value=''
  loading.value=true
  try {
    const path=selected ? 'mall-imports/'+selected.id+'/rows' : 'mall-imports'
    const {data}=await crmGet(path)
    if(seq===requestId) {
      if(selected) rows.value=data
      else batches.value=data
    }
  } catch(e) {
    if(seq===requestId) error.value=e.message
  } finally {
    if(seq===requestId) loading.value=false
  }
}
const history=()=>load()
const show=row=>load(row)
async function upload(event) {
  const file=event.target.files[0]
  event.target.value=''
  if(!file || busy.value) return
  if(!/\.xlsx$/i.test(file.name) || !file.size || file.size>25*1024*1024)
    return ElMessage.warning('请选择不超过 25 MB 的非空 .xlsx 文件')
  busy.value=true
  try {
    const {data}=await crmMallImport(file)
    emit('imported')
    ElMessage.success('商城导入完成')
    await show({...data,id:data.batch_id,source_name:file.name})
  } catch(e) {
    ElMessage.error(e.response?.data?.message || e.message)
  } finally { busy.value=false }
}
</script>
<style scoped>h3{overflow-wrap:anywhere}</style>
