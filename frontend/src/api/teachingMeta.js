// 教学模块选项常量(教案/课件/案例/习题)。
export const TEACHING_FIELDS = [
  { code: 'MOTOR', label: '运动能力' },
  { code: 'LANGUAGE', label: '语言沟通' },
  { code: 'COGNITION', label: '认知理解' },
  { code: 'SOCIAL', label: '社会交往' },
  { code: 'SELF_CARE', label: '生活自理' },
  { code: 'BEHAVIOR', label: '行为管理' }
]

export const TEACHING_FORMS = [
  { code: 'ONE_ON_ONE', label: '一对一教学' },
  { code: 'GROUP', label: '集体课堂教学' }
]

// 案例:教学学科
export const TEACHING_SUBJECTS = [
  { code: 'LIFE_CHINESE', label: '生活语文' },
  { code: 'LIFE_MATH', label: '生活数学' },
  { code: 'LIFE_ADAPT', label: '生活适应' },
  { code: 'SOCIAL_COMM', label: '社交沟通' },
  { code: 'FINE_MOTOR', label: '精细动作' }
]

// 习题:题型/难度/学段/方向
export const QUESTION_TYPES = [
  { code: 'CHOICE', label: '选择题' },
  { code: 'BLANK', label: '填空题' },
  { code: 'QA', label: '问答题' },
  { code: 'PICTURE', label: '看图题' },
  { code: 'MATCH', label: '连线题' }
]
export const DIFFICULTIES = [
  { code: 'EASY', label: '易' },
  { code: 'MEDIUM', label: '中' },
  { code: 'HARD', label: '难' }
]
export const STAGES = [
  { code: 'PRESCHOOL', label: '学前' },
  { code: 'PRIMARY', label: '小学' },
  { code: 'JUNIOR', label: '初中' }
]
export const QUESTION_DIRECTIONS = [
  { code: 'VOCAB', label: '词汇拓展' },
  { code: 'COMPREHENSION', label: '语言理解' },
  { code: 'NARRATIVE', label: '叙事表达' },
  { code: 'LOGIC', label: '逻辑推理' },
  { code: 'LIFE_SKILL', label: '生活技能' }
]

// 三子功能(训练方案/教案/课件)用:学段细化(学前 + 小学1-6 + 初中7-9);label 直接作选项值
export const TEACHING_STAGES = [
  { label: '学前' },
  { label: '小学一年级' }, { label: '小学二年级' }, { label: '小学三年级' },
  { label: '小学四年级' }, { label: '小学五年级' }, { label: '小学六年级' },
  { label: '初中七年级' }, { label: '初中八年级' }, { label: '初中九年级' }
]

// 教学场景
export const TEACHING_SCENES = [
  { label: '康复机构' }, { label: '特教班' }, { label: '融合班' }
]

// 特教类型 → 适配学科(key 为 SPECIAL_EDU_TYPES 的中文 label)。
// 选特教类型后学科下拉切为该类型候选;下拉 allow-create,老师仍可手输其它学科。
// 融合教育=普校学科全集;职业教育不预置学科(手输)。
export const SUBJECT_BY_SPECIAL_EDU = {
  '视障教育': ['语文', '数学', '品德与生活', '品德与社会', '思想品德', '历史', '地理', '生物', '物理', '化学', '体育与健康', '信息技术', '综合康复', '美工', '定向行走', '音乐', '道德与法治', '社会适应', '英语'],
  '听障教育': ['语文', '数学', '品德与生活', '沟通与交往', '品德与社会', '思想品德', '历史', '地理', '生物', '物理', '化学', '体育与健康', '律动', '美术', '语言', '道德与法治', '手语'],
  '培智教育': ['生活语文', '生活数学', '生活适应', '劳动技能', '唱游与律动', '绘画与手工', '运动与保健', '信息技术', '康复训练', '艺术休闲'],
  '孤独症教育': ['音乐律动', '主题实践活动', '感觉统合康复训练', '评估', '生活语文', '生活数学', '生活适应', '情绪行为', '绘画与手工', '运动与保健', '信息技术'],
  '学前教育': ['认知', '言语语言', '社交沟通', '运动游戏', '生活自理', '音乐律动', '美术手工', '精细动作', '粗大动作', '科学活动', '区域活动', '主题实践活动', '个训', '感觉统合', '康复训练', '评估', '其它'],
  // 融合教育=普校义务教育学科全集
  '融合教育': ['语文', '数学', '英语', '道德与法治', '历史', '地理', '生物', '物理', '化学', '科学', '信息技术', '音乐', '美术', '体育与健康', '综合实践活动'],
  // 职业教育:不预置学科,老师手输
  '职业教育': []
}

// 特教类型(7 类)
export const SPECIAL_EDU_TYPES = [
  { label: '视障教育' },
  { label: '听障教育' },
  { label: '培智教育' },
  { label: '孤独症教育' },
  { label: '学前教育' },
  { label: '融合教育' },
  { label: '职业教育' }
]

// 特教类型 → 适配学段。听障/视障/培智/孤独症/融合=一~九年级;学前=学前;职业=职高一~三年级。
const _GRADES_1_9 = ['一年级', '二年级', '三年级', '四年级', '五年级', '六年级', '七年级', '八年级', '九年级']
export const STAGE_BY_SPECIAL_EDU = {
  '视障教育': _GRADES_1_9,
  '听障教育': _GRADES_1_9,
  '培智教育': _GRADES_1_9,
  '孤独症教育': _GRADES_1_9,
  '融合教育': _GRADES_1_9,
  '学前教育': ['学前'],
  '职业教育': ['职高一年级', '职高二年级', '职高三年级']
}

// 学期(所有特教类型均显示)
export const SEMESTERS = [
  { label: '春学期' },
  { label: '秋学期' }
]

// ── 训练方案专属(微技能密集干预)──
// 训练场景
export const TRAINING_SCENES = [
  { label: '资源教室' },
  { label: '个训室(一对一)' },
  { label: '康复机构' },
  { label: '康复医院' },
  { label: '泛化场景' }
]

// 训练周期
// 训练周期:学年/学期→IEP教育计划(宏观);季度/月份→IEP训练计划(专项密集干预)
export const TRAINING_CYCLES = [
  { label: '学年' },
  { label: '学期' },
  { label: '季度' },
  { label: '月份' }
]

// 训练维度(11 项,多选)
export const TRAINING_DIMENSIONS = [
  { label: '认知' }, { label: '语言与沟通' }, { label: '社会交往' }, { label: '社会适应' },
  { label: '情绪与行为' }, { label: '生活自理' }, { label: '粗大动作' }, { label: '精细动作' },
  { label: '感官知觉' }, { label: '学业与职业' }, { label: '休闲娱乐' }
]

// 残障等级:按残障类型(DISORDER_TYPES.code)映射常见分级;选类型后合并候选,支持手写
export const DISORDER_LEVELS = {
  ASD: ['需支持(一级)', '需大量支持(二级)', '需非常大量支持(三级)'],
  INTELLECTUAL: ['轻度', '中度', '重度', '极重度'],
  DEVELOPMENTAL_DELAY: ['轻度', '中度', '重度'],
  LANGUAGE: ['轻度', '中度', '重度'],
  SENSORY_INTEGRATION: ['轻度失调', '中度失调', '重度失调'],
  CEREBRAL_PALSY: ['GMFCS Ⅰ级', 'GMFCS Ⅱ级', 'GMFCS Ⅲ级', 'GMFCS Ⅳ级', 'GMFCS Ⅴ级'],
  ADHD: ['轻度', '中度', '重度'],
  HEARING_VISION: ['一级', '二级', '三级', '四级']
}
