import http from './http'

export const listChildren = () => http.get('/children')
export const getChild = (id, opts = {}) => http.get(`/children/${id}`, opts)
export const createChild = (payload) => http.post('/children', payload)
export const updateChild = (id, payload) => http.put(`/children/${id}`, payload)
export const deleteChild = (id) => http.delete(`/children/${id}`)
export const listReminders = () => http.get('/children/reminders')
export const recommendedScales = (childId, purpose) =>
  http.get(`/children/${childId}/recommended-scales`, purpose ? { params: { purpose } } : {})

// 儿童成长记录
export const listChildLogs = (childId, type) =>
  http.get(`/children/${childId}/logs`, type ? { params: { type } } : {})
export const createChildLog = (childId, payload) => http.post(`/children/${childId}/logs`, payload)
export const deleteChildLog = (childId, logId) => http.delete(`/children/${childId}/logs/${logId}`)
