<template>
  <div>
    <el-card style="margin-bottom:24px">
      <template #header>
        <div style="display:flex;align-items:center;justify-content:space-between">
          <span>量表库管理</span>
          <div style="display:flex;gap:12px;align-items:center">
            <el-select v-model="filterType" placeholder="按品类筛选" clearable style="width:180px" @change="load">
              <el-option v-for="d in DISORDER_TYPES" :key="d.code" :label="d.label" :value="d.code" />
            </el-select>
            <el-button type="primary" size="small" @click="openCreate">新建量表</el-button>
          </div>
        </div>
      </template>
      <el-table :data="scales" size="small">
        <el-table-column prop="scaleId" label="量表ID" width="140" />
        <el-table-column prop="name" label="名称" />
        <el-table-column prop="version" label="版本" width="80" />
        <el-table-column label="品类">
          <template #default="{ row }">{{ disorderLabel(row.disorderType) }}</template>
        </el-table-column>
        <el-table-column label="评估目的" width="150">
          <template #default="{ row }">{{ purposeCsvToLabels(row.purpose) || '—' }}</template>
        </el-table-column>
        <el-table-column label="适用月龄" width="110">
          <template #default="{ row }">{{ ageRangeLabel(row.ageMinMonths, row.ageMaxMonths) }}</template>
        </el-table-column>
        <el-table-column label="成本" width="70">
          <template #default="{ row }">{{ row.adminCost ? adminCostLabel(row.adminCost) : '—' }}</template>
        </el-table-column>
        <el-table-column label="本土常模" width="90">
          <template #default="{ row }">
            <span v-if="row.hasLocalNorm === true">有</span>
            <span v-else-if="row.hasLocalNorm === false">无</span>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="简介" show-overflow-tooltip />
        <el-table-column label="操作" width="180">
          <template #default="{ row }">
            <el-button size="small" @click="openEdit(row.scaleId)">编辑</el-button>
            <el-button size="small" type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!scales.length" description="暂无量表,点击右上角新建" :image-size="60" />
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑量表' : '新建量表'" width="760px" top="5vh">
      <el-form label-width="90px">
        <el-divider content-position="left">基本信息</el-divider>
        <el-form-item label="量表ID">
          <el-input v-model="form.scaleId" :disabled="!!editingId" placeholder="英文/数字,如 sensory_v1" />
        </el-form-item>
        <el-form-item label="名称">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="版本">
          <el-input v-model="form.version" placeholder="如 v1" />
        </el-form-item>
        <el-form-item label="品类">
          <el-select v-model="form.disorderType" placeholder="选择障碍品类" style="width:100%">
            <el-option v-for="d in DISORDER_TYPES" :key="d.code" :label="d.label" :value="d.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="评估目的">
          <el-select v-model="form.purpose" multiple placeholder="筛查/诊断/功能评估/疗效(可多选)" style="width:100%">
            <el-option v-for="p in ASSESSMENT_PURPOSES" :key="p.code" :label="p.label" :value="p.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="适用月龄">
          <div style="display:flex;gap:8px;align-items:center">
            <el-input-number v-model="form.ageMinMonths" :min="0" controls-position="right" style="width:150px" placeholder="最小月龄" />
            <span>至</span>
            <el-input-number v-model="form.ageMaxMonths" :min="0" controls-position="right" style="width:150px" placeholder="最大月龄" />
            <span style="color:#909399;font-size:12px">留空表示不限</span>
          </div>
        </el-form-item>
        <el-form-item label="施测成本">
          <el-select v-model="form.adminCost" clearable placeholder="低/中/高" style="width:200px">
            <el-option v-for="c in ADMIN_COSTS" :key="c.code" :label="c.label" :value="c.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="本土常模">
          <el-radio-group v-model="form.hasLocalNorm">
            <el-radio :value="true">有</el-radio>
            <el-radio :value="false">无</el-radio>
            <el-radio :value="null">未知</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="信效度说明">
          <el-input v-model="form.psychometricNotes" type="textarea" :rows="2" placeholder="信度/效度/常模来源等" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>

        <el-divider content-position="left">
          题目
          <el-button size="small" link type="primary" @click="addItem">+ 添加题目</el-button>
          <template v-if="editingId">
            <el-divider direction="vertical" />
            <span style="font-size:12px;color:#909399">数量</span>
            <el-input-number v-model="genCount" :min="1" :max="50" size="small" controls-position="right" style="width:100px;margin:0 6px" />
            <el-button size="small" type="warning" :loading="genLoading" @click="onGenerateItems">AI 生成题目</el-button>
            <el-button size="small" type="success" :loading="appendLoading" :disabled="!form.items.length" @click="onAppendBatch">追加为新批次</el-button>
          </template>
        </el-divider>
        <div v-if="editingId" style="margin:-6px 0 8px;color:#c0c4cc;font-size:12px">
          已有批次:{{ batches.length ? batches.map(b => '第'+b+'批').join('、') : '暂无' }}。
          「AI 生成题目」产一批原创题草案(可编辑),「追加为新批次」把当前题目作为新一批入库(不删旧批),供诊断评估分次施测。
        </div>
        <div v-for="(it, idx) in form.items" :key="idx" style="display:flex;gap:8px;margin-bottom:8px;align-items:center">
          <el-input v-model="it.itemId" placeholder="题目ID" style="width:110px" />
          <el-input v-model="it.stem" placeholder="题干" style="flex:1" />
          <el-input v-model="it.dimension" placeholder="维度" style="width:110px" />
          <el-input-number v-model="it.sortOrder" :min="0" controls-position="right" style="width:110px" placeholder="排序" />
          <el-input-number v-model="it.maxScore" :min="1" controls-position="right" style="width:120px" placeholder="满分" />
          <el-button size="small" type="danger" link @click="form.items.splice(idx, 1)">删除</el-button>
        </div>

        <el-divider content-position="left">
          分段(计分规则)
          <el-button size="small" link type="primary" @click="addBand">+ 添加分段</el-button>
        </el-divider>
        <div v-for="(b, idx) in form.bands" :key="idx" style="display:flex;gap:8px;margin-bottom:8px;align-items:center">
          <el-input-number v-model="b.lowerBound" controls-position="right" style="width:120px" placeholder="下限" />
          <el-input-number v-model="b.upperBound" controls-position="right" style="width:120px" placeholder="上限" />
          <el-input v-model="b.label" placeholder="分段标签" style="width:140px" />
          <el-input v-model="b.interpretation" placeholder="解读" style="flex:1" />
          <el-button size="small" type="danger" link @click="form.bands.splice(idx, 1)">删除</el-button>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listScales, getScale, createScale, updateScale, deleteScale, generateScaleItems, appendScaleBatch, listScaleBatches } from '../api/scales'
import {
  DISORDER_TYPES, disorderLabel,
  ASSESSMENT_PURPOSES, purposeCsvToLabels,
  ADMIN_COSTS, adminCostLabel
} from '../api/meta'

const scales = ref([])
const filterType = ref('')
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref(null)
const genCount = ref(10)
const genLoading = ref(false)
const appendLoading = ref(false)
const batches = ref([])
const form = reactive({
  scaleId: '', name: '', version: 'v1', disorderType: '', description: '',
  purpose: [], ageMinMonths: null, ageMaxMonths: null,
  adminCost: '', hasLocalNorm: null, psychometricNotes: '',
  items: [], bands: []
})

// 月龄区间显示为「X-Y月」;端点为空显示 ≤/≥;全空显示 —
function ageRangeLabel(min, max) {
  if (min == null && max == null) return '—'
  if (min != null && max != null) return `${min}-${max}月`
  if (min != null) return `≥${min}月`
  return `≤${max}月`
}

async function load() {
  try { scales.value = await listScales(filterType.value || undefined) } catch (e) {}
}

function resetForm() {
  form.scaleId = ''
  form.name = ''
  form.version = 'v1'
  form.disorderType = ''
  form.description = ''
  form.purpose = []
  form.ageMinMonths = null
  form.ageMaxMonths = null
  form.adminCost = ''
  form.hasLocalNorm = null
  form.psychometricNotes = ''
  form.items = []
  form.bands = []
}

function openCreate() {
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

async function openEdit(scaleId) {
  try {
    const d = await getScale(scaleId)
    editingId.value = scaleId
    form.scaleId = d.scaleId
    form.name = d.name
    form.version = d.version
    form.disorderType = d.disorderType || ''
    form.description = d.description || ''
    form.purpose = d.purpose ? d.purpose.split(',').map((s) => s.trim()).filter(Boolean) : []
    form.ageMinMonths = d.ageMinMonths ?? null
    form.ageMaxMonths = d.ageMaxMonths ?? null
    form.adminCost = d.adminCost || ''
    form.hasLocalNorm = d.hasLocalNorm ?? null
    form.psychometricNotes = d.psychometricNotes || ''
    form.items = (d.items || []).map((it) => ({ ...it }))
    form.bands = (d.bands || []).map((b) => ({ ...b }))
    dialogVisible.value = true
    try { batches.value = await listScaleBatches(scaleId) || [] } catch (e) { batches.value = [] }
  } catch (e) {}
}

// 追加为新批次:把当前 form.items+bands 作为新一批入库(不删旧批)
async function onAppendBatch() {
  if (!editingId.value || !form.items.length) { ElMessage.warning('请先生成或填写题目'); return }
  appendLoading.value = true
  try {
    const batch = await appendScaleBatch(editingId.value, { items: form.items, bands: form.bands })
    ElMessage.success(`已追加为第 ${batch} 批题目`)
    batches.value = await listScaleBatches(editingId.value) || []
  } catch (e) { /* 拦截器已提示 */ } finally { appendLoading.value = false }
}

function addItem() {
  form.items.push({ itemId: '', stem: '', dimension: '', sortOrder: form.items.length + 1, maxScore: 4 })
}

// AI 生成题目草案 → 替换当前题目列表(不落库,保存才写入)
async function onGenerateItems() {
  if (!editingId.value) return
  if (form.items.length) {
    try {
      await ElMessageBox.confirm(`将用 AI 生成的 ${genCount.value} 道题目替换当前 ${form.items.length} 道题目(仅草案,保存才生效)。继续?`, 'AI 生成题目', { type: 'warning' })
    } catch { return }
  }
  genLoading.value = true
  try {
    // 端点返回 {items, bands}(可打分题目+默认分段);题目替换列表,分段无则一并带入
    const r = await generateScaleItems(editingId.value, { count: genCount.value })
    const items = (r && r.items) || []
    form.items = items.map(it => ({ ...it }))
    if ((!form.bands || !form.bands.length) && r && r.bands && r.bands.length) {
      form.bands = r.bands.map(b => ({ ...b }))
    }
    ElMessage.success(`已生成 ${form.items.length} 道题目草案,可编辑后保存`)
  } catch (e) { /* 拦截器已提示 */ } finally { genLoading.value = false }
}
function addBand() {
  form.bands.push({ lowerBound: 0, upperBound: 0, label: '', interpretation: '' })
}

async function onSave() {
  if (!form.scaleId || !form.name) { ElMessage.warning('请填写量表ID和名称'); return }
  if (!form.disorderType) { ElMessage.warning('请选择品类'); return }
  saving.value = true
  const payload = {
    scaleId: form.scaleId, name: form.name, version: form.version,
    disorderType: form.disorderType, description: form.description,
    purpose: (form.purpose || []).join(','),
    ageMinMonths: form.ageMinMonths, ageMaxMonths: form.ageMaxMonths,
    adminCost: form.adminCost || null,
    hasLocalNorm: form.hasLocalNorm,
    psychometricNotes: form.psychometricNotes,
    items: form.items, bands: form.bands
  }
  try {
    if (editingId.value) {
      await updateScale(editingId.value, payload)
      ElMessage.success('量表已更新')
    } else {
      await createScale(payload)
      ElMessage.success('量表已创建')
    }
    dialogVisible.value = false
    await load()
  } catch (e) {} finally { saving.value = false }
}

async function onDelete(row) {
  try {
    await ElMessageBox.confirm(`确认删除量表「${row.name}」?其题目与分段将一并删除。`, '提示', { type: 'warning' })
  } catch { return }
  try {
    await deleteScale(row.scaleId)
    ElMessage.success('量表已删除')
    await load()
  } catch (e) {}
}

onMounted(load)
</script>
