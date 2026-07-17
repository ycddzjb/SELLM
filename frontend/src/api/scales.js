import http from './http'

export const listScales = (disorderType) =>
  http.get('/scales', disorderType ? { params: { disorderType } } : {})
export const getScale = (scaleId) => http.get(`/scales/${scaleId}`)
export const createScale = (payload) => http.post('/scales', payload)
export const updateScale = (scaleId, payload) => http.put(`/scales/${scaleId}`, payload)
export const deleteScale = (scaleId) => http.delete(`/scales/${scaleId}`)
// AI 生成题目草案(不落库),返回 {items,bands};超管编辑后追加为新批次
export const generateScaleItems = (scaleId, payload) =>
  http.post(`/scales/${scaleId}/generate-items`, payload, { timeout: 120000 })
// 追加为新批次(超管定稿落库,不删旧批),返回新批次号
export const appendScaleBatch = (scaleId, payload) => http.post(`/scales/${scaleId}/batches`, payload)
// 列出该量表已有批次号
export const listScaleBatches = (scaleId) => http.get(`/scales/${scaleId}/batches`)
