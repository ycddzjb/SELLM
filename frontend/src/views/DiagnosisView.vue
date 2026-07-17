<template>
  <div>
    <h3>诊断评估</h3>
    <el-alert type="info" :closable="false" show-icon style="max-width:900px;margin-bottom:12px"
      title="支持量表评估 + 文本/图片/视频/语音多模态输入,结合量表知识库分析各维度能力等级、现存障碍、能力缺陷。选量表可现场答题,分数并入诊断。AI 仅产草案,需教师定稿。上传含儿童影像/语音请确保已获监护人同意。" />

    <!-- 1. 建诊断 -->
    <el-card style="max-width:900px;margin-bottom:16px">
      <el-form label-width="110px">
        <el-form-item label="儿童ID">
          <el-input v-model="childId" placeholder="儿童档案 ID" style="width:220px" @change="onChildChange" />
          <span v-if="lastHint" style="margin-left:8px;color:#67c23a;font-size:12px">{{ lastHint }}</span>
        </el-form-item>
        <el-form-item label="评估目的">
          <el-select v-model="purpose" placeholder="筛查/诊断/功能评估/疗效(可空)" clearable style="width:260px" @change="reloadScaleOptions">
            <el-option v-for="p in ASSESSMENT_PURPOSES" :key="p.code" :label="p.label" :value="p.code" />
          </el-select>
          <span style="margin-left:8px;color:#909399;font-size:12px">结合儿童残障类型,自动筛选适配量表</span>
        </el-form-item>
        <el-form-item label="关联量表">
          <el-select v-model="scaleId" placeholder="按残障类型+目的推荐,可选可输" clearable filterable allow-create
                     default-first-option style="width:260px" @change="onScaleChange">
            <el-option v-for="s in scales" :key="s.scaleId" :label="scaleOptLabel(s)" :value="s.scaleId" />
          </el-select>
          <el-button size="small" type="warning" plain :loading="planLoading" style="margin-left:8px"
                     :disabled="!scaleId" @click="onGeneratePlan">生成指标</el-button>
          <span style="margin-left:8px;color:#909399;font-size:12px">选量表后「生成指标」出可打分题目,存入量表即可现场逐项打分</span>
        </el-form-item>

        <!-- 量表答题(选量表后出现,可选;按功能域分组,逐项打分) -->
        <el-form-item v-if="scaleItems.length" label="量表评估">
          <div style="width:100%">
            <div v-for="grp in itemsByDomain" :key="grp.dimension" style="margin-bottom:10px">
              <div style="font-weight:600;color:#409eff;margin-bottom:4px">功能域:{{ grp.dimension }}</div>
              <div v-for="item in grp.items" :key="item.itemId"
                   style="display:flex;align-items:center;gap:12px;margin-bottom:4px;padding-left:8px">
                <span style="width:300px;color:#606266">{{ item.stem }}</span>
                <el-rate v-model="answers[item.itemId]" :max="item.maxScore || 4" show-score />
              </div>
            </div>
            <div style="margin-top:8px">
              <el-button size="small" type="primary" plain :loading="analyzeLoading" @click="onAnalyze">
                AI 分析各功能域表现 → 填入评测表现
              </el-button>
              <el-tag v-if="assessResult" type="success" style="margin-left:8px">
                评估:总分 {{ assessResult.totalScore }} · {{ assessResult.bandLabel }}
              </el-tag>
            </div>
          </div>
        </el-form-item>

        <el-form-item label="评测表现">
          <el-input v-model="structuredInput" type="textarea" :rows="3"
            placeholder='评测表现,如:{"剥珠正确率":"40%","眼神互动":"偶尔"};可由上方「AI 分析」自动生成' />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="createLoading || genLoading" @click="onCreate" :disabled="!!diagId">
            {{ diagId ? '报告已生成 #' + diagId : '建立诊断并生成报告' }}
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 2. 挂多模态素材 -->
    <el-card v-if="diagId" style="max-width:900px;margin-bottom:16px">
      <div style="font-weight:600;margin-bottom:10px">多模态素材(挂一条识别一条)</div>
      <el-form label-width="110px">
        <el-form-item label="素材类型">
          <el-select v-model="mediaType" style="width:200px">
            <el-option label="文本笔记" value="TEXT" />
            <el-option label="图片" value="IMAGE" />
            <el-option label="视频" value="VIDEO" />
            <el-option label="语音" value="AUDIO" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="mediaType !== 'TEXT'" label="上传文件">
          <input ref="fileInput" type="file" :accept="acceptOf" />
        </el-form-item>
        <el-form-item label="文字描述">
          <el-input v-model="noteText" type="textarea" :rows="2" placeholder="训练表现文字描述(文本类型必填)" />
        </el-form-item>
        <el-form-item>
          <el-button :loading="mediaLoading" @click="onAddMedia">挂素材并识别</el-button>
        </el-form-item>
      </el-form>
      <el-table v-if="mediaList.length" :data="mediaList" size="small" style="margin-top:8px">
        <el-table-column prop="mediaType" label="类型" width="80" />
        <el-table-column prop="transcript" label="识别结果" show-overflow-tooltip />
      </el-table>
      <div style="margin-top:12px">
        <el-button type="primary" :loading="genLoading" @click="onGenerate">生成结构化诊断</el-button>
      </div>
    </el-card>

    <!-- 3. 诊断结果 -->
    <el-card v-if="diagnosis" style="max-width:900px">
      <div style="display:flex;justify-content:space-between;align-items:center">
        <span>诊断 #{{ diagnosis.id }}</span>
        <el-tag :type="diagnosis.status === 'FINALIZED' ? 'success' : 'info'">{{ diagnosis.status }}</el-tag>
      </div>
      <el-divider>能力维度(等级 / 现存障碍 / 能力缺陷)</el-divider>
      <pre class="box">{{ diagnosis.dimensions || '(无结构化维度)' }}</pre>
      <el-divider>诊断报告草案</el-divider>
      <el-input v-model="reportContent" type="textarea" :rows="6"
        :disabled="diagnosis.status === 'FINALIZED'" placeholder="在 AI 草案基础上编辑" />
      <div style="margin-top:12px">
        <el-button v-if="diagnosis.status !== 'FINALIZED'" :loading="editLoading" @click="onEdit">保存编辑</el-button>
        <el-button v-if="diagnosis.status !== 'FINALIZED'" type="primary" :loading="finLoading" @click="onFinalize">定稿</el-button>
        <el-button v-if="diagnosis.status === 'FINALIZED'" @click="onDownload">下载 PDF</el-button>
        <el-button v-if="diagnosis.status === 'FINALIZED'" type="success" @click="goIep">据此生成 IEP →</el-button>
      </div>
    </el-card>

    <!-- 生成可打分题目:编辑后存入量表 -->
    <el-dialog v-model="planVisible" title="生成评估题目(可编辑,确认后存入量表供打分)" width="820px" top="5vh">
      <el-alert type="info" :closable="false" show-icon style="margin-bottom:10px"
        title="AI 据量表维度生成的可打分题目草案,请编辑确认后存入该量表;存入后即可在下方现场逐项打分计分。" />
      <div v-for="(it, idx) in genItems" :key="idx" style="display:flex;gap:8px;margin-bottom:8px;align-items:center">
        <el-input v-model="it.stem" placeholder="题干" style="flex:1" />
        <el-input v-model="it.dimension" placeholder="维度" style="width:120px" />
        <el-input-number v-model="it.maxScore" :min="1" controls-position="right" style="width:110px" />
        <el-button size="small" type="danger" link @click="genItems.splice(idx,1)">删除</el-button>
      </div>
      <el-divider content-position="left">分段(计分规则,可改)</el-divider>
      <div v-for="(b, idx) in genBands" :key="'b'+idx" style="display:flex;gap:8px;margin-bottom:6px;align-items:center">
        <el-input-number v-model="b.lowerBound" controls-position="right" style="width:110px" />
        <el-input-number v-model="b.upperBound" controls-position="right" style="width:110px" />
        <el-input v-model="b.label" placeholder="分段标签" style="width:130px" />
        <el-input v-model="b.interpretation" placeholder="解读" style="flex:1" />
      </div>
      <template #footer>
        <el-button @click="planVisible = false">取消</el-button>
        <el-button type="primary" :loading="saveItemsLoading" @click="onSaveGenItems">存入量表并用于答题</el-button>
      </template>
    </el-dialog>
  </div>
</template>
<!-- SCRIPT_PLACEHOLDER -->

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listScales, getScale, updateScale, generateScaleItems } from '../api/scales'
import { submitAssessment, analyzeAssessment } from '../api/assessments'
import { recommendedScales } from '../api/children'
import { ASSESSMENT_PURPOSES, purposeCsvToLabels } from '../api/meta'
import {
  createDiagnosis, addDiagnosisMedia, generateDiagnosis,
  editDiagnosis, finalizeDiagnosis, downloadDiagnosisPdf,
  listDiagnosesByChild
} from '../api/diagnosis'
import { saveBlob } from '../api/familyIeps'

const route = useRoute()
const router = useRouter()

const childId = ref(route.query.childId || '')
const purpose = ref('')
const scaleId = ref('')
const structuredInput = ref('')
const scales = ref([])
const lastHint = ref('')            // 回填上次诊断量表的提示
const planVisible = ref(false)
const planLoading = ref(false)
const genItems = ref([])            // AI 生成的可打分题目草案(可编辑)
const genBands = ref([])            // 默认分段草案(可编辑)
const saveItemsLoading = ref(false)
const scaleItems = ref([])          // 选中量表的题目
const answers = reactive({})        // itemId → 分数
const assessResult = ref(null)      // 建诊断时提交量表的计分结果
const analyzeLoading = ref(false)

// 题目按功能域(dimension)分组渲染;无 dimension 归"综合"
const itemsByDomain = computed(() => {
  const map = new Map()
  for (const it of scaleItems.value) {
    const dim = (it.dimension && it.dimension.trim()) || '综合'
    if (!map.has(dim)) map.set(dim, [])
    map.get(dim).push(it)
  }
  return Array.from(map, ([dimension, items]) => ({ dimension, items }))
})

const diagId = ref(null)
const mediaType = ref('TEXT')
const noteText = ref('')
const fileInput = ref(null)
const mediaList = ref([])

const diagnosis = ref(null)
const reportContent = ref('')

const createLoading = ref(false)
const mediaLoading = ref(false)
const genLoading = ref(false)
const editLoading = ref(false)
const finLoading = ref(false)

const acceptOf = computed(() => {
  if (mediaType.value === 'IMAGE') return 'image/*'
  if (mediaType.value === 'VIDEO') return 'video/*'
  if (mediaType.value === 'AUDIO') return 'audio/*'
  return '*/*'
})

onMounted(async () => {
  await reloadScaleOptions()
  if (childId.value) onChildChange()
})

// 量表选项标签:名称 + 目的
function scaleOptLabel(s) {
  const p = purposeCsvToLabels(s.purpose)
  return s.name + (p ? ` · ${p}` : '')
}

// 按 儿童残障类型 + 评估目的 联动筛选关联量表下拉;无儿童/无推荐则回退全部量表
async function reloadScaleOptions() {
  try {
    if (childId.value) {
      const rec = await recommendedScales(Number(childId.value), purpose.value || undefined)
      if (rec && rec.length) { scales.value = rec; return }
    }
    scales.value = await listScales()
  } catch (e) { try { scales.value = await listScales() } catch (_) { scales.value = [] } }
}

// 输入儿童ID:联动筛选量表 + 回填上次诊断用的量表
async function onChildChange() {
  lastHint.value = ''
  await reloadScaleOptions()
  if (!childId.value) return
  try {
    const list = await listDiagnosesByChild(Number(childId.value))
    const last = (list || []).find(d => d.scaleId)
    if (last && last.scaleId) {
      scaleId.value = last.scaleId
      lastHint.value = `已带出上次评估量表:${last.scaleId}`
      await onScaleChange(last.scaleId)
    }
  } catch (e) {}
}

// 生成可打分题目:调 generate-items 得题目+默认分段草案,弹窗编辑
async function onGeneratePlan() {
  if (!scaleId.value) { ElMessage.warning('请先选择量表'); return }
  planLoading.value = true
  try {
    const r = await generateScaleItems(scaleId.value, { count: 10 })
    genItems.value = (r.items || []).map(it => ({ ...it }))
    genBands.value = (r.bands || []).map(b => ({ ...b }))
    if (!genItems.value.length) { ElMessage.warning('未生成题目,请重试'); return }
    planVisible.value = true
  } catch (e) { /* 拦截器已提示 */ } finally { planLoading.value = false }
}

// 存入量表:题目+分段整体保存到当前量表,再刷新现场答题
async function onSaveGenItems() {
  if (!genItems.value.length) { ElMessage.warning('题目为空'); return }
  saveItemsLoading.value = true
  try {
    const detail = await getScale(scaleId.value)   // 取量表头信息,整表 PUT(题目/分段替换)
    const items = genItems.value.map((it, i) => ({
      itemId: it.itemId || ('q' + (i + 1)), stem: it.stem, dimension: it.dimension,
      sortOrder: i + 1, maxScore: it.maxScore || 4
    }))
    await updateScale(scaleId.value, {
      scaleId: scaleId.value, name: detail.name, version: detail.version,
      disorderType: detail.disorderType, description: detail.description,
      purpose: detail.purpose, ageMinMonths: detail.ageMinMonths, ageMaxMonths: detail.ageMaxMonths,
      adminCost: detail.adminCost, hasLocalNorm: detail.hasLocalNorm, psychometricNotes: detail.psychometricNotes,
      items, bands: genBands.value
    })
    ElMessage.success('题目已存入量表,可在下方现场逐项打分')
    planVisible.value = false
    await onScaleChange(scaleId.value)   // 重新拉题目刷新现场答题区
  } catch (e) { /* 拦截器已提示 */ } finally { saveItemsLoading.value = false }
}

// 选量表 → 拉题目供现场答题(切换/清空则重置)
async function onScaleChange(id) {
  scaleItems.value = []
  Object.keys(answers).forEach(k => delete answers[k])
  assessResult.value = null
  if (!id) return
  try {
    const detail = await getScale(id)
    scaleItems.value = (detail.items || []).slice().sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0))
    scaleItems.value.forEach(it => { answers[it.itemId] = 0 })
  } catch (e) {}
}

// 据逐项打分,AI 分析各功能域表现 → 填入训练表现框(可编辑)
async function onAnalyze() {
  if (!childId.value) { ElMessage.warning('请先填写儿童ID'); return }
  if (!scaleId.value || !scaleItems.value.length) { ElMessage.warning('请先选量表并答题'); return }
  const answered = scaleItems.value.some(it => (answers[it.itemId] || 0) > 0)
  if (!answered) { ElMessage.warning('请先对题目逐项打分'); return }
  analyzeLoading.value = true
  try {
    // 先提交计分(拿到分维度总分),再取 AI 分析文本
    try {
      assessResult.value = await submitAssessment({
        childId: Number(childId.value), scaleId: scaleId.value,
        answers: scaleItems.value.map(it => ({ itemId: it.itemId, score: answers[it.itemId] || 0 }))
      })
    } catch (e) { /* 计分失败不阻断分析,拦截器已提示 */ }
    const r = await analyzeAssessment({
      childId: Number(childId.value), scaleId: scaleId.value,
      answers: scaleItems.value.map(it => ({ itemId: it.itemId, score: answers[it.itemId] || 0 }))
    })
    structuredInput.value = r.content || structuredInput.value
    ElMessage.success('已生成功能域分析并填入评测表现,可编辑')
  } catch (e) { /* 拦截器已提示 */ } finally { analyzeLoading.value = false }
}

async function onCreate() {
  if (!childId.value) { ElMessage.warning('请填写儿童ID'); return }
  createLoading.value = true
  try {
    // 若选了量表且有答题,先提交量表评估计分(结果会被诊断生成自动消费)
    if (scaleId.value && scaleItems.value.length) {
      const answered = scaleItems.value.some(it => (answers[it.itemId] || 0) > 0)
      if (answered) {
        try {
          assessResult.value = await submitAssessment({
            childId: Number(childId.value),
            scaleId: scaleId.value,
            answers: scaleItems.value.map(it => ({ itemId: it.itemId, score: answers[it.itemId] || 0 }))
          })
          ElMessage.success(`量表已计分:总分 ${assessResult.value.totalScore} · ${assessResult.value.bandLabel}`)
        } catch (e) { /* 计分失败不阻断建诊断,拦截器已提示 */ }
      }
    }
    const d = await createDiagnosis({
      childId: Number(childId.value),
      scaleId: scaleId.value || null,
      structuredInput: structuredInput.value || null
    })
    diagId.value = d.id
    // 一键:建诊断后直接生成结构化诊断/评估报告(已挂素材/评测表现/量表分自动聚合)
    await onGenerate()
  } catch (e) {} finally { createLoading.value = false }
}

async function onAddMedia() {
  if (mediaType.value === 'TEXT' && !noteText.value.trim()) {
    ElMessage.warning('文本类型请填写文字描述'); return
  }
  const fd = new FormData()
  fd.append('mediaType', mediaType.value)
  if (noteText.value) fd.append('noteText', noteText.value)
  const f = fileInput.value && fileInput.value.files && fileInput.value.files[0]
  if (mediaType.value !== 'TEXT') {
    if (!f) { ElMessage.warning('请选择文件'); return }
    fd.append('file', f)
  }
  mediaLoading.value = true
  try {
    await addDiagnosisMedia(diagId.value, fd)
    ElMessage.success('已挂素材并识别')
    noteText.value = ''
    if (fileInput.value) fileInput.value.value = ''
    // 本地追加一条占位(识别结果以生成时聚合为准;此处仅提示已挂)
    mediaList.value.push({ mediaType: mediaType.value, transcript: '已上传,生成时聚合识别' })
  } catch (e) {} finally { mediaLoading.value = false }
}

async function onGenerate() {
  genLoading.value = true
  try {
    diagnosis.value = await generateDiagnosis(diagId.value, [])
    reportContent.value = diagnosis.value.draft || ''
    ElMessage.success('已生成结构化诊断')
  } catch (e) {} finally { genLoading.value = false }
}

async function onEdit() {
  if (!reportContent.value.trim()) { ElMessage.warning('报告不能为空'); return }
  editLoading.value = true
  try {
    diagnosis.value = await editDiagnosis(diagnosis.value.id, reportContent.value)
    ElMessage.success('已保存')
  } catch (e) {} finally { editLoading.value = false }
}

async function onFinalize() {
  finLoading.value = true
  try {
    diagnosis.value = await finalizeDiagnosis(diagnosis.value.id, reportContent.value)
    ElMessage.success('已定稿')
  } catch (e) {} finally { finLoading.value = false }
}

async function onDownload() {
  try {
    const blob = await downloadDiagnosisPdf(diagnosis.value.id)
    saveBlob(blob, `diagnosis-${diagnosis.value.id}.pdf`)
  } catch (e) {}
}

function goIep() {
  router.push({ path: '/iep', query: { diagnosisId: diagnosis.value.id } })
}
</script>

<style scoped>
.box { white-space:pre-wrap; background:#f7f7f7; padding:12px; border-radius:4px; max-height:280px; overflow:auto; }
</style>
