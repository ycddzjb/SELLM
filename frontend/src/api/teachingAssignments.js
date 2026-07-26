import http from './http'

// 当前教师本学期教某学科的任课安排(subject/schoolYear/semester 可选过滤)
export const myAssignments = (params = {}) =>
  http.get('/teaching-assignments/mine', { params })

// ── 任课安排维护(仅管理员)──
export const assignmentsByClass = (classId) =>
  http.get(`/teaching-assignments/by-class/${classId}`)
export const createAssignment = (payload) =>
  http.post('/teaching-assignments', payload)
export const deleteAssignment = (id) =>
  http.delete(`/teaching-assignments/${id}`)
