<template>
  <div>
    <el-card>
      <template #header>
        <div style="display:flex;align-items:center;justify-content:space-between">
          <span>内置模型管理</span>
          <el-button type="primary" size="small" @click="openCreate">新增模型</el-button>
        </div>
      </template>
      <el-alert type="info" :closable="false" style="margin-bottom:12px"
        title="模型清单运行时动态路由,启用后按「模态+档位」自动适配。密钥不在此填写,仅填密钥别名(api_key_ref),真实 key 经环境变量 SELLM_MODELKEY_<别名> 注入。" />
      <el-table :data="models" size="small">
        <el-table-column prop="name" label="名称" />
        <el-table-column label="模态" width="150">
          <template #default="{ row }">{{ modalityLabel(row.modality) }}</template>
        </el-table-column>
        <el-table-column label="档位" width="80">
          <template #default="{ row }">{{ tierLabel(row.tier) }}</template>
        </el-table-column>
        <el-table-column prop="provider" label="provider" width="140" />
        <el-table-column prop="modelId" label="模型ID" width="130" />
        <el-table-column prop="priority" label="优先级" width="80" />
        <el-table-column label="启用" width="80">
          <template #default="{ row }">
            <el-switch :model-value="row.enabled" @change="(v) => onToggle(row, v)" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button size="small" @click="openEdit(row)">编辑</el-button>
            <el-button size="small" type="danger" @click="onDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!models.length" description="暂无模型,点击右上角新增" :image-size="60" />
    </el-card>
    <!-- DIALOG_PLACEHOLDER -->
    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑模型' : '新增模型'" width="560px">
      <el-form :model="form" label-width="110px" size="small">
        <el-form-item label="名称" required>
          <el-input v-model="form.name" placeholder="如 通义千问-Max" />
        </el-form-item>
        <el-form-item label="模态" required>
          <el-select v-model="form.modality" style="width:100%">
            <el-option v-for="m in MODALITIES" :key="m.code" :label="m.label" :value="m.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="档位" required>
          <el-select v-model="form.tier" style="width:100%">
            <el-option v-for="t in TIERS" :key="t.code" :label="t.label" :value="t.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="provider">
          <el-input v-model="form.provider" placeholder="openai-compatible | wanx | ..." />
        </el-form-item>
        <el-form-item label="base_url">
          <el-input v-model="form.baseUrl" placeholder="出网地址(非密钥)" />
        </el-form-item>
        <el-form-item label="模型ID">
          <el-input v-model="form.modelId" placeholder="厂商模型标识,如 qwen-max" />
        </el-form-item>
        <el-form-item label="密钥别名">
          <el-input v-model="form.apiKeyRef" placeholder="如 QWEN → 真实key在env SELLM_MODELKEY_QWEN" />
        </el-form-item>
        <el-form-item label="优先级">
          <el-input-number v-model="form.priority" :min="0" :max="9999" />
          <span style="margin-left:8px;color:#999;font-size:12px">同模态+档位多候选时,小者优先</span>
        </el-form-item>
        <el-form-item label="成本/千tokens">
          <el-input-number v-model="form.costPer1k" :min="0" :precision="4" :step="0.001" />
        </el-form-item>
        <el-form-item label="平均延迟ms">
          <el-input-number v-model="form.avgLatencyMs" :min="0" :step="100" />
        </el-form-item>
        <el-form-item label="能力(JSON)">
          <el-input v-model="form.capabilityJson" type="textarea" :rows="2"
            placeholder='{"max_tokens":8192,"stream":true}' />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="onSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listModels, createModel, updateModel, setModelEnabled, deleteModel } from '../api/models'

const MODALITIES = [
  { code: 'TEXT', label: '文本(文生文)' },
  { code: 'IMAGE', label: '图像(文生图,含绘本)' },
  { code: 'VIDEO', label: '视频(文生视频)' },
  { code: 'AUDIO', label: '音频(语音合成)' },
  { code: 'MULTIMODAL', label: '多模态(图文等多输入理解)' },
  { code: 'VISION', label: '视觉(图像识别)' },
  { code: 'ASR', label: '自动语音识别' },
  { code: 'EMBEDDING', label: '向量嵌入(RAG)' },
]
const MODALITY_LABEL = Object.fromEntries(MODALITIES.map(m => [m.code, m.label]))
const modalityLabel = (code) => MODALITY_LABEL[code] || code
const TIERS = [
  { code: 'FAST', label: '快速(简单任务,低成本)' },
  { code: 'STANDARD', label: '标准(生成类)' },
  { code: 'POWERFUL', label: '强力(长文/复杂推理)' },
]
const tierLabel = (code) => ({ FAST: '快速', STANDARD: '标准', POWERFUL: '强力' }[code] || code)
const models = ref([])
const dialogVisible = ref(false)
const editingId = ref(null)
const form = ref({})

const blank = () => ({
  name: '', modality: 'TEXT', tier: 'STANDARD', provider: 'openai-compatible',
  baseUrl: '', modelId: '', apiKeyRef: '', enabled: false, priority: 100,
  costPer1k: null, avgLatencyMs: null, capabilityJson: ''
})

async function load() {
  models.value = await listModels() || []
}
onMounted(load)

function openCreate() {
  editingId.value = null
  form.value = blank()
  dialogVisible.value = true
}
function openEdit(row) {
  editingId.value = row.id
  form.value = { ...row }
  dialogVisible.value = true
}
async function onToggle(row, value) {
  await setModelEnabled(row.id, value)
  ElMessage.success(value ? '已启用' : '已停用')
  load()
}
async function onDelete(row) {
  await ElMessageBox.confirm(`确认删除模型「${row.name}」?`, '提示', { type: 'warning' })
  await deleteModel(row.id)
  ElMessage.success('已删除')
  load()
}
async function onSubmit() {
  if (!form.value.name || !form.value.modality || !form.value.tier) {
    ElMessage.warning('名称/模态/档位必填')
    return
  }
  if (editingId.value) {
    await updateModel(editingId.value, form.value)
  } else {
    await createModel(form.value)
  }
  ElMessage.success('已保存')
  dialogVisible.value = false
  load()
}
</script>
