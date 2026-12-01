import request from '@/utils/request'
export const crmGet = (path, params) => request.get(`/crm/${path}`, { params })
export const crmSave = (path, data, update = false) => request({ url: `/crm/${path}`, method: update ? 'put' : 'post', data })
export const crmRevoke = id => request.delete(`/crm/grants/${id}`)
export const crmUpload = (id, file) => { const data = new FormData(); data.append('file', file); return request.post(`/crm/contracts/${id}/attachments`, data) }
export const crmDownload = id => request.get(`/crm/attachments/${id}`, { responseType: 'blob' })
