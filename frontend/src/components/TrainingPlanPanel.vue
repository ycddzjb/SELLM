<template>
  <div>
    <!-- 训练方案录入(微技能密集干预:面向单个学生) -->
    <el-card style="max-width:920px;margin-bottom:16px">
      <el-form label-width="96px">
        <el-form-item label="儿童ID">
          <el-input v-model="form.studentId" placeholder="可选可输;输入已建档的儿童ID将自动带出残障类型/等级/基线" @change="onStudentIdChange" @blur="onStudentIdChange">
            <template #append>
              <el-button :loading="fillLoading" @click="onStudentIdChange">带出档案</el-button>
            </template>
          </el-input>
        </el-form-item>
        <el-form-item label="残障类型">
          <el-select v-model="form.disorderTypes" multiple filterable placeholder="可多选" style="width:100%" @change="onDisorderChange">
            <el-option v-for="d in DISORDER_TYPES" :key="d.code" :label="d.label" :value="d.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="残障等级">
          <el-select v-model="form.disorderLevels" multiple filterable allow-create default-first-option
            placeholder="按所选残障类型自动适配,可手写" style="width:100%">
            <el-option v-for="lv in levelOptions" :key="lv" :label="lv" :value="lv" />
          </el-select>
        </el-form-item>
        <el-form-item label="训练主题">
          <el-input v-model="form.title" placeholder="如:主动用手指指认目标物(共同注意微技能)" />
        </el-form-item>
        <el-form-item label="基线数据">
          <el-input v-model="form.baseline" type="textarea" :rows="3"
            placeholder="手动输入学生基本基线情况:如目标行为当前发生频率/正确率、辅助水平、评估观察结果等(作为双轨迹线起点);输入儿童ID可自动带出" />
        </el-form-item>
        <el-form-item label="训练周期">
          <el-select v-model="form.cycle" clearable placeholder="选择" style="width:220px">
            <el-option v-for="c in TRAINING_CYCLES" :key="c.label" :label="c.label" :value="c.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="训练次数">
          <el-input-number v-model="form.count" :min="1" :max="999" :precision="0" controls-position="right" style="width:140px" />
          <span style="margin-left:8px;color:#999;font-size:12px">本周期内每周训练的次数</span>
        </el-form-item>
        <el-form-item label="训练场景">
          <el-select v-model="form.scene" clearable placeholder="选择" style="width:260px">
            <el-option v-for="s in TRAINING_SCENES" :key="s.label" :label="s.label" :value="s.label" />
          </el-select>
        </el-form-item>
        <el-form-item label="训练维度">
          <el-select v-model="form.dimensions" multiple filterable placeholder="可多选" style="width:100%">
            <el-option v-for="d in TRAINING_DIMENSIONS" :key="d.label" :label="d.label" :value="d.label" />
          </el-select>
        </el-form-item>
        <el-button type="primary" :loading="genLoading" @click="onGen">IEP生成</el-button>
      </el-form>

      <!-- 草稿(可编辑,定稿保存后归档) -->
      <template v-if="draft !== null">
        <el-divider>训练方案草稿(可编辑;定稿保存后归档)</el-divider>
        <el-input v-model="draft" type="textarea" :rows="10" />
        <div style="margin-top:10px">
          <el-button type="success" :loading="finLoading" @click="onFinalize">定稿保存</el-button>
        </div>
      </template>

      <!-- 上传初稿 → AI 优化 → 直接落库归档 -->
      <el-divider>或:上传初稿,AI 优化</el-divider>
      <el-upload :auto-upload="false" :show-file-list="true" :limit="1" accept=".txt,.docx"
        :on-change="onPickFile" :on-exceed="onExceedFile">
        <el-button>选择本地文件(.txt/.docx)</el-button>
        <template #tip><span style="color:#999;font-size:12px;margin-left:8px">或直接在下方粘贴初稿</span></template>
      </el-upload>
      <el-input v-model="uploadTitle" placeholder="训练方案标题(归档用)" style="max-width:360px;margin-top:10px" />
      <el-input v-model="uploadDraft" type="textarea" :rows="6" style="margin-top:10px" placeholder="粘贴或上传你的训练方案初稿" />
      <el-input v-model="advice" type="textarea" :rows="3" style="margin-top:10px"
        placeholder="修改意见(可选):如『提高试次密度、细化数据记录表、强化提示渐褪梯度』" />
      <div style="margin-top:10px">
        <el-button type="primary" :loading="optLoading" @click="onOptimize">优化初稿并归档</el-button>
        <span style="color:#999;font-size:12px;margin-left:8px">优化后直接落库,可在「教学档案」查看/编辑</span>
      </div>
    </el-card>

    <!-- 已归档列表(FINALIZED) -->
    <el-table :data="list" size="small" style="max-width:920px;margin-bottom:16px">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="title" label="标题" />
      <el-table-column label="操作" width="240">
        <template #default="{ row }">
          <el-button link type="primary" @click="openItem(row)">查看</el-button>
          <el-button link type="success" @click="exportItemWord(row)">导出 Word</el-button>
          <el-button link type="danger" @click="onDelete(row)">{{ auth.isSuperAdmin ? '彻底删除' : '删除' }}</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-card v-if="item" style="max-width:920px;margin-bottom:16px">
      <div style="display:flex;justify-content:space-between;align-items:center">
        <span>{{ item.title || '训练方案' }} #{{ item.id }}</span>
        <el-tag type="success">已归档</el-tag>
      </div>
      <pre class="box">{{ item.content }}</pre>
      <el-button type="success" plain @click="exportItemWord(item)">导出 Word</el-button>
    </el-card>
  </div>
</template>
<!-- SCRIPT_PLACEHOLDER -->
<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { TRAINING_SCENES, TRAINING_CYCLES, TRAINING_DIMENSIONS, DISORDER_LEVELS } from '../api/teachingMeta'
import { DISORDER_TYPES, disorderLabel } from '../api/meta'
import { draftContentGen, finalizeNew, listContents, deleteContent, optimizeAndSave } from '../api/teaching'
import { getChild } from '../api/children'
import mammoth from 'mammoth'
import { exportWord } from '../utils/exporter'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const TYPE = 'PLAN'

const form = reactive({
  studentId: '', title: '', baseline: '', cycle: '', count: null,
  disorderTypes: [], disorderLevels: [], scene: '', dimensions: []
})
const draft = ref(null)
const uploadDraft = ref(''), uploadTitle = ref(''), advice = ref('')
const list = ref([]), item = ref(null)
const genLoading = ref(false), finLoading = ref(false), optLoading = ref(false), fillLoading = ref(false)

// 输入已存在儿童ID → 自动带出档案的残障类型/等级/基线(前端直调评估服务;失败不阻断,可手填)
let lastFilledId = null
async function onStudentIdChange() {
  const id = String(form.studentId || '').trim()
  if (!id || id === lastFilledId) return
  if (!/^\d+$/.test(id)) return   // 非数字ID不触发
  fillLoading.value = true
  try {
    const c = await getChild(id, { silent: true })   // silent:不弹全局错误,由本函数友好处理
    if (c && c.disorderType) form.disorderTypes = c.disorderType.split(/[,，、]/).map(s => s.trim()).filter(Boolean)
    if (c && c.disorderLevel) form.disorderLevels = c.disorderLevel.split(/[、,，]/).map(s => s.trim()).filter(Boolean)
    // 训练方案的基线自动取「当前基线数据」(每训练周期评估后更新);无则回退初始基线数据
    const bl = (c && (c.lastAssessmentBaseline || c.baselineSummary)) || ''
    if (bl) form.baseline = bl
    lastFilledId = id
    ElMessage.success('已带出该儿童档案的残障类型/等级/当前基线,可再调整')
  } catch (e) {
    ElMessage.warning('该儿童ID未建档,请先到「儿童档案」页建档后再使用本功能')
  } finally { fillLoading.value = false }
}

// 残障等级候选:按已选残障类型合并去重(需求4:自动适配)
const levelOptions = computed(() => {
  const set = []
  for (const code of form.disorderTypes) {
    for (const lv of (DISORDER_LEVELS[code] || [])) if (!set.includes(lv)) set.push(lv)
  }
  return set
})
// 类型变更时:剔除已选但不再适配的等级(手写的保留)
function onDisorderChange() {
  const valid = levelOptions.value
  form.disorderLevels = form.disorderLevels.filter(lv => valid.includes(lv) || true) // 保留手写,仅提示
}

onMounted(loadList)
async function loadList() {
  try { list.value = (await listContents(TYPE)).filter(c => c.status === 'FINALIZED') } catch (e) {}
}

// 训练方案选项(全部进 options 透传 Python)
function buildOptions() {
  return {
    disorderTypes: form.disorderTypes.map(disorderLabel),   // 传中文标签
    disorderLevels: form.disorderLevels,
    trainingScene: form.scene,
    trainingCycle: form.cycle,
    trainingCount: form.count,
    dimensions: form.dimensions,
    baseline: form.baseline,
    studentId: form.studentId
  }
}
function backgroundText() {
  const p = []
  if (form.studentId) p.push(`儿童ID:${form.studentId}`)
  if (form.title) p.push(`训练主题:${form.title}`)
  if (form.baseline) p.push(`基线数据:${form.baseline}`)
  if (form.disorderTypes.length) p.push(`残障类型:${form.disorderTypes.map(disorderLabel).join('、')}`)
  if (form.disorderLevels.length) p.push(`残障等级:${form.disorderLevels.join('、')}`)
  if (form.scene) p.push(`训练场景:${form.scene}`)
  if (form.cycle) p.push(`训练周期:${form.cycle}`)
  if (form.count) p.push(`训练次数:${form.count}`)
  if (form.dimensions.length) p.push(`训练维度:${form.dimensions.join('、')}`)
  return p.join(';')
}

async function onGen() {
  if (!form.title.trim()) { ElMessage.warning('请填写训练主题'); return }
  genLoading.value = true
  try {
    const r = await draftContentGen({
      contentType: TYPE, title: form.title, requirement: backgroundText(),
      options: buildOptions(), subjectNames: []
    })
    draft.value = r.content || ''
    ElMessage.success('已生成训练方案草稿,编辑后可定稿保存')
  } catch (e) {} finally { genLoading.value = false }
}

async function onFinalize() {
  if (!draft.value || !draft.value.trim()) { ElMessage.warning('草稿不能为空'); return }
  finLoading.value = true
  try {
    await finalizeNew({ contentType: TYPE, title: form.title, options: buildOptions(), content: draft.value })
    ElMessage.success('已定稿归档')
    draft.value = null
    loadList()
  } catch (e) {} finally { finLoading.value = false }
}

async function onPickFile(file) {
  const raw = file.raw; if (!raw) return
  const name = (raw.name || '').toLowerCase()
  try {
    if (name.endsWith('.txt')) uploadDraft.value = await raw.text()
    else if (name.endsWith('.docx')) {
      const buf = await raw.arrayBuffer()
      uploadDraft.value = (await mammoth.extractRawText({ arrayBuffer: buf })).value || ''
    } else { ElMessage.warning('仅支持 .txt / .docx'); return }
    if (!uploadTitle.value) uploadTitle.value = (raw.name || '').replace(/\.(txt|docx)$/i, '')
    ElMessage.success('已读取初稿文本(仅提取文字)')
  } catch (e) { ElMessage.error('文件读取失败') }
}
function onExceedFile() { ElMessage.warning('一次仅上传一个文件') }

async function onOptimize() {
  if (!uploadDraft.value.trim()) { ElMessage.warning('请上传或粘贴训练方案初稿'); return }
  optLoading.value = true
  try {
    const r = await optimizeAndSave({
      contentType: TYPE, title: uploadTitle.value || '优化训练方案',
      requirement: uploadDraft.value, advice: advice.value, options: buildOptions(), subjectNames: []
    })
    ElMessage.success(`已优化并归档(#${r.id}),可在「教学档案」查看`)
    uploadDraft.value = ''; advice.value = ''; uploadTitle.value = ''
    loadList()
  } catch (e) {} finally { optLoading.value = false }
}

async function onDelete(row) {
  const tip = auth.isSuperAdmin ? `超管将从平台彻底删除「${row.title} #${row.id}」,不可恢复。确认?`
                                : `确认删除「${row.title} #${row.id}」?`
  try { await ElMessageBox.confirm(tip, '删除确认', { type: 'warning' }) } catch (e) { return }
  try {
    await deleteContent(row.id)
    ElMessage.success('已删除')
    if (item.value && item.value.id === row.id) item.value = null
    loadList()
  } catch (e) {}
}

function openItem(row) { item.value = row }
function exportItemWord(row) {
  try { exportWord(row.title || '训练方案', row.content) } catch (e) { ElMessage.error('导出失败') }
}
</script>

<style scoped>
.box { white-space:pre-wrap; background:#f7f7f7; padding:12px; border-radius:4px; max-height:320px; overflow:auto; }
</style>
