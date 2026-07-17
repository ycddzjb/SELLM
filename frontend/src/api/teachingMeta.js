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

// 特教类型 → 适配学科(按培智/聋校/盲校课标 + 常识;key 为 SPECIAL_EDU_TYPES 的中文 label)。
// 选特教类型后学科下拉切为该类型候选;下拉 allow-create,老师仍可手输其它学科。
export const SUBJECT_BY_SPECIAL_EDU = {
  // 盲校(教育部2016《盲校义务教育课程标准》):一般课程 + 定向行走/社会适应等特殊课程
  '视力障碍教育': ['语文', '数学', '英语', '品德与生活', '品德与社会', '科学', '信息技术', '音乐', '体育与健康', '综合实践活动', '定向行走', '社会适应'],
  // 聋校(教育部2016《聋校义务教育课程标准》):一般课程 + 沟通与交往/律动等特殊课程
  '听力障碍教育': ['语文', '数学', '英语', '品德与生活', '品德与社会', '科学', '信息技术', '美术', '体育与健康', '综合实践活动', '沟通与交往', '律动'],
  // 培智(教育部2016《培智学校义务教育课程设置实验方案》):一般性课程 + 选择性课程
  '智力障碍教育': ['生活语文', '生活数学', '生活适应', '劳动技能', '唱游与律动', '绘画与手工', '运动与保健', '信息技术', '康复训练'],
  '孤独症教育': ['生活语文', '生活数学', '社交沟通', '生活适应', '感觉统合', '绘画与手工'],
  '脑瘫与肢体障碍教育': ['生活语文', '生活数学', '生活适应', '精细动作', '运动康复', '信息技术'],
  '言语语言障碍教育': ['生活语文', '社交沟通', '语言训练', '认知理解', '绘本阅读'],
  '情绪与行为障碍教育': ['生活语文', '生活数学', '社会适应', '情绪管理', '社交技能'],
  '学习障碍教育': ['语文', '数学', '学习策略', '注意力训练', '社会适应'],
  '超常教育': ['语文', '数学', '科学探究', '思维训练', '艺术素养'],
  '双重特殊儿童教育': ['生活语文', '生活数学', '生活适应', '社交沟通', '个别化综合训练']
}

// 特教类型(10 类)
export const SPECIAL_EDU_TYPES = [
  { label: '视力障碍教育' },
  { label: '听力障碍教育' },
  { label: '智力障碍教育' },
  { label: '孤独症教育' },
  { label: '脑瘫与肢体障碍教育' },
  { label: '言语语言障碍教育' },
  { label: '情绪与行为障碍教育' },
  { label: '学习障碍教育' },
  { label: '超常教育' },
  { label: '双重特殊儿童教育' }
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
