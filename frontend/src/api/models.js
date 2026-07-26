import http from './http'

// 模型注册表后台管理(超管)。/api/admin/models/** 端点级 RBAC 限 SUPER_ADMIN。
export const listModels = () => http.get('/admin/models')
export const createModel = (payload) => http.post('/admin/models', payload)
export const updateModel = (id, payload) => http.put(`/admin/models/${id}`, payload)
export const setModelEnabled = (id, value) =>
  http.put(`/admin/models/${id}/enabled`, null, { params: { value } })
export const deleteModel = (id) => http.delete(`/admin/models/${id}`)
