import http from './http'

export const submitAssessment = (payload) => http.post('/assessments', payload)
export const listAssessmentsByChild = (childId) => http.get('/assessments', { params: { childId } })
// 据评测答案自动分析各功能域表现,返回可填入训练表现的结构化文本
export const analyzeAssessment = (payload) => http.post('/assessments/analyze', payload, { timeout: 120000 })
