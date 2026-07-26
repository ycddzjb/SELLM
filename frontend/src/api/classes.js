import http from './http'

export const listClasses = (orgId) =>
  http.get('/classes', orgId ? { params: { orgId } } : {})
export const createClass = (payload) => http.post('/classes', payload)
export const updateClass = (id, payload) => http.put(`/classes/${id}`, payload)
export const deleteClass = (id) => http.delete(`/classes/${id}`)
export const publicClassTeachers = (classId) => http.get(`/classes/public/${classId}/teachers`)
// 班级学情快照(脱敏聚合):人数构成 + 各生脱敏画像
export const classProfile = (classId, params = {}) =>
  http.get(`/classes/${classId}/class-profile`, { params })

// ── 班级名册维护(仅管理员)──
export const listRoster = (classId, params = {}) =>
  http.get(`/classes/${classId}/roster`, { params })
export const addRosterStudent = (classId, childId, params = {}) =>
  http.post(`/classes/${classId}/roster/${childId}`, null, { params })
export const removeRosterStudent = (classId, childId, params = {}) =>
  http.delete(`/classes/${classId}/roster/${childId}`, { params })
export const backfillRoster = (classId, params = {}) =>
  http.post(`/classes/${classId}/roster/backfill`, null, { params })
