// 障碍类型枚举(与后端 com.sellm.common.DisorderType 对齐)
export const DISORDER_TYPES = [
  { code: 'ASD', label: '孤独症' },
  { code: 'DEVELOPMENTAL_DELAY', label: '发育迟缓' },
  { code: 'INTELLECTUAL', label: '智力障碍' },
  { code: 'LANGUAGE', label: '语言障碍' },
  { code: 'SENSORY_INTEGRATION', label: '感统失调' },
  { code: 'CEREBRAL_PALSY', label: '脑瘫' },
  { code: 'ADHD', label: '注意缺陷多动障碍' },
  { code: 'HEARING_VISION', label: '听视障' },
  { code: 'ADAPTIVE_BEHAVIOR', label: '适应行为' }
]

export const disorderLabel = (code) =>
  (DISORDER_TYPES.find((d) => d.code === code) || {}).label || code

export const disorderCsvToLabels = (csv) =>
  !csv ? '' : csv.split(',').map((c) => disorderLabel(c.trim())).join('、')

// 评估目的(与后端 com.sellm.common.AssessmentPurpose 对齐):筛查→诊断→功能评估→疗效
export const ASSESSMENT_PURPOSES = [
  { code: 'SCREENING', label: '筛查' },
  { code: 'DIAGNOSIS', label: '诊断' },
  { code: 'FUNCTIONAL', label: '功能评估' },
  { code: 'EFFICACY', label: '疗效' }
]

export const purposeLabel = (code) =>
  (ASSESSMENT_PURPOSES.find((p) => p.code === code) || {}).label || code

export const purposeCsvToLabels = (csv) =>
  !csv ? '' : csv.split(',').map((c) => purposeLabel(c.trim())).join('、')

// 施测成本(与后端 scale.admin_cost 对齐)
export const ADMIN_COSTS = [
  { code: 'LOW', label: '低' },
  { code: 'MEDIUM', label: '中' },
  { code: 'HIGH', label: '高' }
]

export const adminCostLabel = (code) =>
  (ADMIN_COSTS.find((c) => c.code === code) || {}).label || code

// 亲戚关系(与后端 com.sellm.common.Relationship 对齐)
export const RELATIONSHIPS = [
  { code: 'MOTHER_SON', label: '母子' },
  { code: 'MOTHER_DAUGHTER', label: '母女' },
  { code: 'FATHER_SON', label: '父子' },
  { code: 'FATHER_DAUGHTER', label: '父女' }
]

export const relationshipLabel = (code) =>
  (RELATIONSHIPS.find((r) => r.code === code) || {}).label || code

// 成长记录类型(与后端 com.sellm.common.LogType 对齐)
export const LOG_TYPES = [
  { code: 'CLASSROOM_TRACK', label: '课堂追踪' },
  { code: 'HOME_COMMUNICATION', label: '家校沟通' },
  { code: 'STAGE_REVIEW', label: '阶段复盘' }
]
