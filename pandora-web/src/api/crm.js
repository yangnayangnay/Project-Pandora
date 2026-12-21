import request from '@/utils/request'
export const crmGet = (path, params) => request.get(`/crm/${path}`, { params })
export const crmSave = (path, data, update = false) => request({ url: `/crm/${path}`, method: update ? 'put' : 'post', data })
export const crmRevoke = id => request.delete(`/crm/grants/${id}`)
export const crmUpload = (id, file) => { const data = new FormData(); data.append('file', file); return request.post(`/crm/contracts/${id}/attachments`, data) }
export const crmDownload = id => request.get(`/crm/attachments/${id}`, { responseType: 'blob' })
export const crmMallImport = file => { const data = new FormData(); data.append('file', file); return request.post('/crm/mall-imports', data, {timeout:120000}) }

export const crmDeleteCustomer = (id,revision) => request.delete('/crm/customers/'+id, {params:{revision}})
export const crmDeleteFollow = (customer,id,revision) => request.delete('/crm/customers/'+customer+'/followups/'+id, {params:{revision}})
export const crmFollowFile = id => request.get('/crm/followup-attachments/'+id, {responseType:'blob'})
export function crmFollowWithFiles(id, record, files, params) {
  const body = new FormData()
  body.append('record', new Blob([JSON.stringify(record)], {type:'application/json'}))
  files.forEach(file => body.append('file',file))
  return request.post('/crm/customers/'+id+'/followups/with-files',body,{params})
}
