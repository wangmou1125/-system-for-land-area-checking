/**
 * Axios 封装：统一 /api 前缀，自动携带 JWT，集中处理 401 与业务错误提示。
 */
import axios from 'axios'
import {ElMessage} from 'element-plus'
import {auth, clearAuth} from '../store/auth'

const http = axios.create({ baseURL: '/api', timeout: 60000 })

http.interceptors.request.use((config) => {
  if (auth.token) config.headers.Authorization = 'Bearer ' + auth.token
  return config
})

http.interceptors.response.use(
  (res) => {
    const body = res.data
    if (body && body.code === 200) return body.data
    if (body && body.code === 401) {
      clearAuth()
      ElMessage.error(body.msg || '登录已失效')
      if (!location.hash.startsWith('#/login')) location.hash = '#/login'
      return Promise.reject(new Error(body.msg))
    }
    ElMessage.error(body?.msg || '操作失败')
    return Promise.reject(new Error(body?.msg || '操作失败'))
  },
  (err) => {
    if (err.response?.status === 401) {
      clearAuth()
      location.hash = '#/login'
    }
    ElMessage.error(err.response?.data?.msg || err.message || '网络异常')
    return Promise.reject(err)
  }
)

export const api = {
  login: (data) => http.post('/auth/login', data),
  info: () => http.get('/auth/info'),
  updateProfile: (data) => http.put('/auth/profile', data),
  changePassword: (data) => http.put('/auth/password', data),
  logout: () => http.post('/auth/logout'),

  dashboard: () => http.get('/dashboard'),

  plotPage: (params) => http.get('/plots', { params }),
  plotMap: (params) => http.get('/plots/map', { params }),
  plotDetail: (id) => http.get(`/plots/${id}`),
  plotSave: (data) => http.post('/plots', data),
  plotUpdate: (id, data) => http.put(`/plots/${id}`, data),
  plotDelete: (id) => http.delete(`/plots/${id}`),
  plotRecalc: (id) => http.post(`/plots/${id}/recalc`),
  plotCalcArea: (coords) => http.post('/plots/calc-area', { coords }),
  plotImport: (file) => {
    const fd = new FormData()
    fd.append('file', file)
    return http.post('/plots/import', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  plotImportAsync: (file) => {
    const fd = new FormData()
    fd.append('file', file)
    return http.post('/plots/import/async', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  plotImportTask: (taskId) => http.get(`/plots/import/tasks/${taskId}`),
  plotAttachments: (id) => http.get(`/plots/${id}/attachments`),
  uploadPlotAttachment: (id, file, type, remark) => {
    const fd = new FormData()
    fd.append('file', file)
    if (type) fd.append('type', type)
    if (remark) fd.append('remark', remark)
    return http.post(`/plots/${id}/attachments`, fd, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  deletePlotAttachment: (id) => http.delete(`/plots/attachments/${id}`),
  overlaps: () => http.get('/plots/overlaps'),
  detectOverlaps: () => http.post('/plots/detect-overlaps'),
  villages: () => http.get('/plots/villages'),

  taskPage: (params) => http.get('/tasks', { params }),
  taskDetail: (id) => http.get(`/tasks/${id}`),
  taskCreate: (data) => http.post('/tasks', data),
  taskStatus: (id, status) => http.put(`/tasks/${id}/status`, null, { params: { status } }),
  taskDelete: (id) => http.delete(`/tasks/${id}`),

  verifyPage: (params) => http.get('/verify-records', { params }),
  verifyCreate: (data) => http.post('/verify-records', data),

  feedbackPage: (params) => http.get('/feedback', { params }),
  feedbackDetail: (id) => http.get(`/feedback/${id}`),
  feedbackCreate: (data) => http.post('/feedback', data),
  feedbackReply: (id, content) => http.post(`/feedback/${id}/reply`, { content }),
  feedbackHandle: (id, data) => http.put(`/feedback/${id}/handle`, data),

  changePage: (params) => http.get('/changes', { params }),

  userPage: (params) => http.get('/users', { params }),
  userDetail: (id) => http.get(`/users/${id}`),
  userCreate: (data) => http.post('/users', data),
  userUpdate: (id, data) => http.put(`/users/${id}`, data),
  userDelete: (id) => http.delete(`/users/${id}`),
  userResetPassword: (id) => http.put(`/users/${id}/password/reset`),
  userToggleStatus: (id, status) => http.put(`/users/${id}/status`, null, { params: { status } }),
  farmers: () => http.get('/farmers'),
  inspectors: () => http.get('/inspectors'),

  regionTree: () => http.get('/regions'),
  regionFlat: () => http.get('/regions/flat'),
  regionVillages: () => http.get('/regions/villages'),
  regionSave: (data) => http.post('/regions', data),
  regionUpdate: (id, data) => http.put(`/regions/${id}`, data),
  regionDelete: (id) => http.delete(`/regions/${id}`),

  configs: () => http.get('/configs'),
  configUpdate: (id, data) => http.put(`/configs/${id}`, data),

  notices: (params) => http.get('/notices', { params }),
  noticePage: (params) => http.get('/notices/page', { params }),
  noticeCreate: (data) => http.post('/notices', data),
  noticeUpdate: (id, data) => http.put(`/notices/${id}`, data),
  noticeDelete: (id) => http.delete(`/notices/${id}`),

  logs: (params) => http.get('/logs', { params }),

  dictTypes: () => http.get('/dicts/types'),
  dictTypeSave: (data) => http.post('/dicts/types', data),
  dictTypeUpdate: (id, data) => http.put(`/dicts/types/${id}`, data),
  dictTypeDelete: (id) => http.delete(`/dicts/types/${id}`),
  dictItems: (typeId) => http.get('/dicts/items', { params: { typeId } }),
  dictItemSave: (data) => http.post('/dicts/items', data),
  dictItemUpdate: (id, data) => http.put(`/dicts/items/${id}`, data),
  dictItemDelete: (id) => http.delete(`/dicts/items/${id}`),

  batches: (params) => http.get('/batches', { params }),
  exportLedger: (params) => http.get('/export/ledger', { params }),
  villageReport: (params) => http.get('/export/village-report', { params }),

  landTypes: () => http.get('/common/land-types'),
  commonConfigs: () => http.get('/common/configs'),
  commonNotices: () => http.get('/common/notices'),
  commonDict: (code) => http.get(`/common/dicts/${code}`),

  publicConfigs: () => axios.get('/api/public/configs').then((r) => r.data.data),
  publicNotices: () => axios.get('/api/public/notices').then((r) => r.data.data),
  uploadFile: (file, bizType = 'COMMON', bizId) => {
    const fd = new FormData()
    fd.append('file', file)
    if (bizType) fd.append('bizType', bizType)
    if (bizId) fd.append('bizId', bizId)
    return http.post('/files/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
  }
}
