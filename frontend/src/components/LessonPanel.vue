<template>
  <div>
    <!-- 录入 + 两步生成 -->
    <el-card style="max-width:920px;margin-bottom:16px">
      <el-form label-width="96px">
        <el-form-item label="教学主题">
          <el-input v-model="form.title" placeholder="如:认识情绪——高兴与难过" />
        </el-form-item>
        <el-form-item label="特教类型">
          <el-select v-model="form.specialEduType" filterable clearable placeholder="选择特教类型" style="width:260px"
                     @change="onSpecialEduTypeChange">
            <el-option v-for="t in SPECIAL_EDU_TYPES" :key="t.label" :label="t.label" :value="t.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="教学学段">
          <el-select v-model="form.stage" filterable allow-create clearable
                     :placeholder="form.specialEduType ? '按特教类型推荐,可选可输入' : '可选可输入'" style="width:220px">
            <el-option v-for="s in stageOptions" :key="s" :label="s" :value="s" />
          </el-select>
        </el-form-item>
        <el-form-item label="学期">
          <el-select v-model="form.semester" clearable placeholder="选择学期" style="width:220px">
            <el-option v-for="s in SEMESTERS" :key="s.label" :label="s.label" :value="s.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="教学学科">
          <el-select v-model="form.subject" filterable allow-create clearable @change="resolveClass"
                     :placeholder="form.specialEduType ? '按特教类型推荐,可选可输入' : '可选可输入'" style="width:220px">
            <el-option v-for="s in subjectOptions" :key="s" :label="s" :value="s" />
          </el-select>
        </el-form-item>
        <!-- 自动解析到多个任课班级时,让教师选定;单班自动选中,0 班回退手填 -->
        <el-form-item v-if="classOptions.length > 1" label="教学班级">
          <el-select v-model="form.classId" placeholder="选择班级" style="width:220px" @change="loadClassProfile">
            <el-option v-for="c in classOptions" :key="c.classId" :label="c.className || ('班级'+c.classId)" :value="c.classId" />
          </el-select>
        </el-form-item>
        <el-form-item label="全部课时">
          <el-input-number v-model="form.totalLessons" :min="1" :max="6" controls-position="right" style="width:120px" />
          <span style="color:#999;font-size:12px;margin-left:8px">生成覆盖全部 {{ form.totalLessons }} 个课时的完整教案</span>
        </el-form-item>
        <el-form-item label="教学场景">
          <el-select v-model="form.scene" clearable placeholder="选择" style="width:220px">
            <el-option v-for="s in TEACHING_SCENES" :key="s.label" :label="s.label" :value="s.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="班级人数">
          <div style="display:flex;gap:10px;flex-wrap:wrap;align-items:center">
            <span v-if="profileHint" style="width:100%;color:#67c23a;font-size:12px">{{ profileHint }}</span>
            <span>总人数 <el-input-number v-model="form.total" :min="0" :max="100" size="small" controls-position="right" style="width:96px" /></span>
            <span>重度 <el-input-number v-model="form.severe" :min="0" :max="100" size="small" controls-position="right" style="width:90px" /></span>
            <span>中度 <el-input-number v-model="form.moderate" :min="0" :max="100" size="small" controls-position="right" style="width:90px" /></span>
            <span>轻度 <el-input-number v-model="form.mild" :min="0" :max="100" size="small" controls-position="right" style="width:90px" /></span>
            <span>正常 <el-input-number v-model="form.normal" :min="0" :max="100" size="small" controls-position="right" style="width:90px" /></span>
          </div>
        </el-form-item>
        <el-button type="primary" :loading="genLoading" @click="onGenContent">生成{{ typeLabel }}</el-button>
      </el-form>

      <!-- 功能2:上传本地初稿(txt/docx)+修改意见 → AI 优化润色排版 → 直接落库归档 -->
      <el-divider>或:上传初稿,AI 优化</el-divider>
      <el-upload :auto-upload="false" :show-file-list="true" :limit="1" accept=".txt,.docx"
        :on-change="onPickFile" :on-exceed="onExceedFile">
        <el-button>选择本地文件(.txt/.docx)</el-button>
        <template #tip><span style="color:#999;font-size:12px;margin-left:8px">或直接在下方粘贴初稿</span></template>
      </el-upload>
      <el-input v-model="uploadTitle" :placeholder="`${typeLabel}标题(归档用)`" style="max-width:360px;margin-top:10px" />
      <el-input v-model="uploadDraft" type="textarea" :rows="6" style="margin-top:10px"
        :placeholder="`粘贴或上传你的${typeLabel}初稿`" />
      <el-input v-model="advice" type="textarea" :rows="3" style="margin-top:10px"
        placeholder="修改意见(可选):如『增加感统训练目标、精简导入环节、按SMART细化目标』" />
      <div style="margin-top:10px">
        <el-button type="primary" :loading="optLoading" @click="onOptimize">优化初稿并归档</el-button>
        <span style="color:#999;font-size:12px;margin-left:8px">优化后直接定稿落库,可在「教学档案」查看/编辑</span>
      </div>

      <!-- 草稿(可编辑,不可导出/不落库) -->
      <template v-if="draft !== null">
        <el-divider>{{ typeLabel }}草稿(可编辑;定稿保存后方可导出/归档)</el-divider>
        <el-input v-model="draft" type="textarea" :rows="8" />
        <div style="margin-top:10px">
          <el-button type="success" :loading="finLoading" @click="onFinalize">定稿保存</el-button>
        </div>
      </template>
    </el-card>

    <!-- 已归档列表(FINALIZED) -->
    <el-table :data="list" size="small" style="max-width:920px;margin-bottom:16px">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="title" label="标题" />
      <el-table-column label="操作" width="320">
        <template #default="{ row }">
          <el-button link type="primary" @click="openItem(row)">查看</el-button>
          <el-button link type="success" @click="exportItemWord(row)">导出 Word</el-button>
          <el-button v-if="type === 'LESSON'" link type="warning" :loading="cwBusyId === row.id" @click="onGenCourseware(row)">生成课件</el-button>
          <el-button link type="danger" @click="onDelete(row)">{{ auth.isSuperAdmin ? '彻底删除' : '删除' }}</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 查看已归档项 -->
    <el-card v-if="item" style="max-width:920px;margin-bottom:16px">
      <div style="display:flex;justify-content:space-between;align-items:center">
        <span>{{ item.title || typeLabel }} #{{ item.id }}</span>
        <el-tag type="success">已归档</el-tag>
      </div>
      <pre class="box">{{ item.content }}</pre>
      <el-button type="success" plain @click="exportItemWord(item)">导出 Word</el-button>
    </el-card>

    <p v-if="type === 'LESSON'" style="color:#999;font-size:12px;max-width:920px">
      提示:点教学方案行的「生成课件」将直接生成 PPT 课件并归档到教学档案,可在那里下载。
    </p>
  </div>
</template>
<!-- SCRIPT_PLACEHOLDER -->

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { TEACHING_SUBJECTS, TEACHING_SCENES, SPECIAL_EDU_TYPES, SUBJECT_BY_SPECIAL_EDU, STAGE_BY_SPECIAL_EDU, SEMESTERS } from '../api/teachingMeta'
import { draftContentGen, draftCourseware, finalizeNew, listContents, deleteContent, optimizeAndSave } from '../api/teaching'
import { myAssignments } from '../api/teachingAssignments'
import { classProfile } from '../api/classes'
import mammoth from 'mammoth'
import { exportWord } from '../utils/exporter'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const props = defineProps({ type: { type: String, required: true } })  // PLAN | LESSON
const TYPE_LABELS = { PLAN: '训练方案', LESSON: '教学方案' }
const typeLabel = computed(() => TYPE_LABELS[props.type] || '内容')

const form = reactive({
  title: '', specialEduType: '', stage: '', semester: '', subject: '', scene: '',
  totalLessons: 3, classId: null,
  total: null, severe: null, moderate: null, mild: null, normal: null
})
// 自动解析到的任课班级候选 + 拉取的脱敏班级学情快照
const classOptions = ref([])
const classProfileSnapshot = ref(null)
const profileHint = ref('')
// 教学学科候选:选了特教类型则取该类型适配学科,否则用通用学科全集(下拉 allow-create 仍可手输)
const subjectOptions = computed(() => {
  const mapped = SUBJECT_BY_SPECIAL_EDU[form.specialEduType]
  return (mapped && mapped.length) ? mapped : TEACHING_SUBJECTS.map(s => s.label)
})
// 教学学段候选:按特教类型联动(学前=学前;职业=职高一~三;其余=一~九年级);未选类型时空,下拉 allow-create 仍可手输
const stageOptions = computed(() => STAGE_BY_SPECIAL_EDU[form.specialEduType] || [])
// 切换特教类型:若当前学科/学段不在新类型的适配清单里则清空,避免残留不匹配项
function onSpecialEduTypeChange() {
  if (form.subject && !subjectOptions.value.includes(form.subject)) form.subject = ''
  if (form.stage && !stageOptions.value.includes(form.stage)) form.stage = ''
  resetClassResolution()
  resolveClass()
}

// 当前学年/学期(按日期推断:9月起~次年1月=上学期,2~8月=下学期;学年取秋季所在年)
function currentYearSemester() {
  const d = new Date()
  const m = d.getMonth() + 1
  const semester = (m >= 9 || m === 1) ? '上' : '下'
  const schoolYear = String(m >= 9 ? d.getFullYear() : d.getFullYear() - 1)
  return { schoolYear, semester }
}

function resetClassResolution() {
  classOptions.value = []
  classProfileSnapshot.value = null
  profileHint.value = ''
  form.classId = null
}

// 选定学科后:据「教师+学科+当前学期」解析所教班级。1 个自动选中并拉学情;多个待教师选;0 个回退手填。
async function resolveClass() {
  resetClassResolution()
  if (!form.subject) return
  const { schoolYear, semester } = currentYearSemester()
  // 学期表单值(上/下)优先于日期推断
  const sem = form.semester || semester
  try {
    const list = await myAssignments({ subject: form.subject, schoolYear, semester: sem })
    classOptions.value = list || []
    if (classOptions.value.length === 1) {
      form.classId = classOptions.value[0].classId
      await loadClassProfile()
    }
  } catch (e) { /* 无任课安排则静默回退手填 */ }
}

// 拉取班级脱敏学情快照,自动回填人数框(教师仍可覆盖)
async function loadClassProfile() {
  if (!form.classId) return
  const { schoolYear, semester } = currentYearSemester()
  const sem = form.semester || semester
  try {
    const snap = await classProfile(form.classId, { schoolYear, semester: sem })
    classProfileSnapshot.value = snap
    const c = snap && snap.composition
    if (c) {
      form.total = c.total
      form.severe = c.severe
      form.moderate = c.moderate
      form.mild = c.mild
      form.normal = c.other   // other=未分级,归入"正常"框
      profileHint.value = `已按班级花名册自动带入学情(共${c.total}人),可手动调整`
    }
  } catch (e) { /* 无学情快照则保持手填 */ }
}

const draft = ref(null)        // 正文草稿(可编辑,不落库)
const uploadDraft = ref('')    // 功能2:教师上传的初稿
const uploadTitle = ref('')    // 优化教案标题(归档用)
const advice = ref('')         // 修改意见
const list = ref([])
const item = ref(null)
const genLoading = ref(false), finLoading = ref(false), optLoading = ref(false)

// 课件(仅 LESSON)
// 课件(仅 LESSON):一键生成 PPT JSON 并直接归档(去草稿)
const cwBusyId = ref(null)

onMounted(loadList)

async function loadList() {
  try { list.value = (await listContents(props.type)).filter(c => c.status === 'FINALIZED') } catch (e) {}
}

async function onDelete(row) {
  const hard = auth.isSuperAdmin
  const tip = hard ? `超管将从平台彻底删除「${row.title || typeLabel.value} #${row.id}」,不可恢复。确认?`
                   : `确认删除「${row.title || typeLabel.value} #${row.id}」?`
  try {
    await ElMessageBox.confirm(tip, '删除确认', { type: 'warning' })
  } catch (e) { return }   // 取消
  try {
    await deleteContent(row.id)
    ElMessage.success('已删除')
    if (item.value && item.value.id === row.id) item.value = null
    loadList()
  } catch (e) {}
}

function classComposition() {
  const n = (v) => (v == null ? 0 : v)
  return `总人数${n(form.total)}人(重度${n(form.severe)}/中度${n(form.moderate)}/轻度${n(form.mild)}/正常${n(form.normal)})`
}

function buildOptions() {
  return {
    specialEduType: form.specialEduType, stage: form.stage, semester: form.semester,
    subject: form.subject, scene: form.scene,
    totalLessons: form.totalLessons || 1,
    classComposition: classComposition(),
    // 脱敏班级学情快照(有则透传给 Python,供学情分析用真实数据;无则不带)
    ...(classProfileSnapshot.value ? { classProfile: classProfileSnapshot.value } : {})
  }
}

// 据背景信息汇总成一段要求文本(供生成提示词)
function backgroundText() {
  const parts = []
  if (form.title) parts.push(`教学主题:${form.title}`)
  if (form.specialEduType) parts.push(`特教类型:${form.specialEduType}`)
  if (form.stage) parts.push(`教学学段:${form.stage}`)
  if (form.semester) parts.push(`学期:${form.semester}`)
  if (form.subject) parts.push(`教学学科:${form.subject}`)
  parts.push(`全部课时:${form.totalLessons || 1}课时`)
  if (form.scene) parts.push(`教学场景:${form.scene}`)
  parts.push(`班级构成:${classComposition()}`)
  return parts.join(';')
}

// 教案基本信息表头(据表单+用户账户自动补,缺的留空)
function basicInfoHeader() {
  const n = (v) => (v == null ? 0 : v)
  const deg = []
  if (n(form.severe)) deg.push(`重度${form.severe}`)
  if (n(form.moderate)) deg.push(`中度${form.moderate}`)
  if (n(form.mild)) deg.push(`轻度${form.mild}`)
  if (n(form.normal)) deg.push(`正常${form.normal}`)
  return [
    `【课题名称】${form.title || ''}  【学科】${form.subject || ''}  【年级】${form.stage || ''}  【学期】${form.semester || ''}  【全部课时】${form.totalLessons || 1}课时`,
    `【授课对象】障碍类型 ${form.specialEduType || ''}  程度 ${deg.join('、') || ''}  人数 ${n(form.total) || ''}`,
    `【授课教师】${auth.username || ''}`,
    ''
  ].join('\n')
}

async function onGenContent() {
  if (!form.title.trim()) { ElMessage.warning('请填写教学主题'); return }
  genLoading.value = true
  try {
    // 据背景信息 + options,结合特教通用模板与分层理念,一步生成正文(后端 prompt 内置模板)
    const r = await draftContentGen({
      contentType: props.type, title: form.title, requirement: backgroundText(),
      options: buildOptions(), subjectNames: []
    })
    const body = r.content || ''
    // 教案在正文最前面加基本信息表头(训练方案 PLAN 不加)
    draft.value = props.type === 'LESSON' ? (basicInfoHeader() + body) : body
    ElMessage.success('已生成草稿,编辑后可定稿保存')
  } catch (e) {} finally { genLoading.value = false }
}

async function onPickFile(file) {
  const raw = file.raw
  if (!raw) return
  const name = (raw.name || '').toLowerCase()
  try {
    if (name.endsWith('.txt')) {
      uploadDraft.value = await raw.text()
    } else if (name.endsWith('.docx')) {
      const buf = await raw.arrayBuffer()
      const { value } = await mammoth.extractRawText({ arrayBuffer: buf })
      uploadDraft.value = value || ''
    } else {
      ElMessage.warning('仅支持 .txt / .docx')
      return
    }
    if (!uploadTitle.value) uploadTitle.value = (raw.name || '').replace(/\.(txt|docx)$/i, '')
    ElMessage.success('已读取初稿文本(仅提取文字,不含图表格式)')
  } catch (e) { ElMessage.error('文件读取失败') }
}
function onExceedFile() { ElMessage.warning('一次仅上传一个文件,请先移除已选文件') }

async function onOptimize() {
  if (!uploadDraft.value.trim()) { ElMessage.warning('请上传或粘贴教案初稿'); return }
  optLoading.value = true
  try {
    const r = await optimizeAndSave({
      contentType: props.type, title: uploadTitle.value || '优化教案',
      requirement: uploadDraft.value, advice: advice.value,
      options: buildOptions(), subjectNames: []
    })
    ElMessage.success(`已优化并归档(#${r.id}),可在「教学档案」查看`)
    uploadDraft.value = ''; advice.value = ''; uploadTitle.value = ''
    loadList()
  } catch (e) {} finally { optLoading.value = false }
}

async function onFinalize() {
  if (!draft.value || !draft.value.trim()) { ElMessage.warning('草稿不能为空'); return }
  finLoading.value = true
  try {
    await finalizeNew({
      contentType: props.type, title: form.title, options: buildOptions(), content: draft.value
    })
    ElMessage.success('已定稿归档')
    draft.value = null
    loadList()
  } catch (e) {} finally { finLoading.value = false }
}

function openItem(row) { item.value = row }
function exportItemWord(row) {
  try { exportWord(row.title || typeLabel.value, row.content) } catch (e) { ElMessage.error('导出失败') }
}

// ── 课件:基于选定已定稿教案,一键生成 PPT 内容并直接归档(去草稿)──
async function onGenCourseware(lesson) {
  cwBusyId.value = lesson.id
  try {
    const r = await draftCourseware({ lessonId: lesson.id, subjectNames: [] })
    await finalizeNew({
      contentType: 'COURSEWARE', title: lesson.title + ' · 课件',
      options: {}, content: r.content || '', sourceId: lesson.id
    })
    ElMessage.success('课件已生成并归档,可在教学档案下载 PPT')
  } catch (e) {} finally { cwBusyId.value = null }
}
</script>

<style scoped>
.box { white-space:pre-wrap; background:#f7f7f7; padding:12px; border-radius:4px; max-height:320px; overflow:auto; }
</style>
