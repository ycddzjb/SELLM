import http from './http'

// VR 处方生成走 AIGC,超时放宽到 180s
const GEN = { timeout: 180000 }

// ── VR 交互训练处方 ──
export const generateVrPrescription = (payload) =>
  http.post('/teaching/vr/prescriptions/generate', payload, GEN)   // {childId,disorderType,trainGoal,sceneId} → 草案(不落库)
export const saveVrPrescription = (payload) =>
  http.post('/teaching/vr/prescriptions', payload)                 // 定稿保存 → {id,...}
export const listVrPrescriptions = (childId) =>
  http.get('/teaching/vr/prescriptions', { params: { childId } })
export const deleteVrPrescription = (id) =>
  http.delete(`/teaching/vr/prescriptions/${id}`)

// ── VR 训练记录 ──
export const recordVrSession = (payload) =>
  http.post('/teaching/vr/sessions', payload)                      // VR 端回传
export const listVrSessions = (prescriptionId) =>
  http.get('/teaching/vr/sessions', { params: { prescriptionId } })
export const analyzeVrSession = (id, prescriptionId) =>
  http.post(`/teaching/vr/sessions/${id}/analyze`, null, { params: { prescriptionId } })
