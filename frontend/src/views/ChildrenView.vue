<template>
  <div>
    <el-card v-if="reminders.length" style="margin-bottom:16px">
      <template #header>
        <span>到期提醒(30 天内 / 已逾期)</span>
      </template>
      <el-table :data="reminders" border size="small" @row-click="goDetailById">
        <el-table-column prop="name" label="姓名" />
        <el-table-column label="类型" width="120">
          <template #default="{ row }">{{ reminderTypeLabel(row.reminderType) }}</template>
        </el-table-column>
        <el-table-column prop="dueDate" label="到期日" width="140" />
        <el-table-column label="剩余" width="140">
          <template #default="{ row }">
            <el-tag size="small" :type="row.overdue ? 'danger' : 'warning'">
              {{ row.overdue ? `已逾期${-row.daysLeft}天` : `${row.daysLeft}天后` }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <div style="margin-bottom:16px;display:flex;justify-content:space-between;align-items:center">
      <h3>儿童档案</h3>
      <el-button type="primary" @click="openCreate">新建档案</el-button>
    </div>
    <el-table :data="rows" v-loading="loading" border>
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="name" label="姓名" />
      <el-table-column label="障碍类型">
        <template #default="{ row }">{{ disorderTypesLabel(row.disorderType) }}</template>
      </el-table-column>
      <el-table-column prop="disorderLevel" label="残障等级" />
      <el-table-column prop="guardianUserId" label="监护人(家长ID)" />
      <el-table-column label="操作" width="340">
        <template #default="{ row }">
          <el-button size="small" @click="goDetail(row)">详情</el-button>
          <el-button size="small" @click="goAssessment(row)">评估</el-button>
          <el-button size="small" @click="openEdit(row)">编辑</el-button>
          <el-button size="small" type="danger" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑档案' : '新建档案'" width="420px">
      <el-form label-width="90px">
        <el-form-item label="姓名">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="残障类型">
          <el-select v-model="form.disorderTypes" multiple filterable clearable placeholder="可多选残障类型" style="width:100%" @change="onTypeChange">
            <el-option v-for="d in DISORDER_TYPES" :key="d.code" :label="d.label" :value="d.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="残障等级">
          <el-select v-model="form.disorderLevel" filterable allow-create default-first-option clearable
            placeholder="按所选残障类型自动适配,可手写" style="width:100%">
            <el-option v-for="lv in levelOptions" :key="lv" :label="lv" :value="lv" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="!editing" label="家长账号ID">
          <el-input v-model="form.guardianUserId" placeholder="可空;家长用户的 id" />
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
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listChildren, createChild, updateChild, deleteChild, listReminders } from '../api/children'
import { DISORDER_TYPES, disorderLabel } from '../api/meta'
import { DISORDER_LEVELS } from '../api/teachingMeta'

const rows = ref([])
const reminders = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const editing = ref(false)
const editId = ref(null)
const form = reactive({ name: '', disorderTypes: [], disorderLevel: '', guardianUserId: '' })
const router = useRouter()

// 残障类型(可多选,逗号拼接)→ 中文标签串
const disorderTypesLabel = (s) => (s || '').split(/[,，、]/).map(x => x.trim()).filter(Boolean).map(disorderLabel).join('、') || '—'

// 残障等级候选:按所选残障类型(可多选)合并去重
const levelOptions = computed(() => {
  const set = []
  for (const code of form.disorderTypes) {
    for (const lv of (DISORDER_LEVELS[code] || [])) if (!set.includes(lv)) set.push(lv)
  }
  return set
})
// 切换类型时:清掉不适配的已选等级(手写值保留)
function onTypeChange() {
  const valid = levelOptions.value
  if (form.disorderLevel && valid.length && !valid.includes(form.disorderLevel)) {
    form.disorderLevel = ''
  }
}

const REMINDER_TYPE_LABELS = { REASSESS: '复评提醒', IEP_DUE: 'IEP到期' }
const reminderTypeLabel = (t) => REMINDER_TYPE_LABELS[t] || t

async function load() {
  loading.value = true
  try {
    rows.value = await listChildren()
    try { reminders.value = await listReminders() } catch (e) { reminders.value = [] }
  } finally {
    loading.value = false
  }
}
onMounted(load)

function goDetailById(row) {
  router.push(`/children/${row.childId}`)
}

function openCreate() {
  editing.value = false
  editId.value = null
  form.name = ''
  form.disorderTypes = []
  form.disorderLevel = ''
  form.guardianUserId = ''
  dialogVisible.value = true
}
function openEdit(row) {
  editing.value = true
  editId.value = row.id
  form.name = row.name
  // disorderType 存逗号拼接串,拆成数组回填多选
  form.disorderTypes = (row.disorderType || '').split(/[,，、]/).map(s => s.trim()).filter(Boolean)
  form.disorderLevel = row.disorderLevel || ''
  dialogVisible.value = true
}
async function onSubmit() {
  if (!form.name || !form.disorderTypes.length) {
    ElMessage.warning('请填写姓名和残障类型')
    return
  }
  const disorderType = form.disorderTypes.join(',')   // 多选以逗号拼接存单字段
  try {
    if (editing.value) {
      await updateChild(editId.value, { name: form.name, disorderType, disorderLevel: form.disorderLevel })
    } else {
      const payload = { name: form.name, disorderType, disorderLevel: form.disorderLevel }
      if (form.guardianUserId) payload.guardianUserId = Number(form.guardianUserId)
      await createChild(payload)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    await load()
  } catch (e) { /* 拦截器已提示 */ }
}
async function onDelete(row) {
  try {
    await ElMessageBox.confirm(`确认删除 ${row.name} 的档案?`, '提示', { type: 'warning' })
  } catch { return }
  try {
    await deleteChild(row.id)
    ElMessage.success('已删除')
    await load()
  } catch (e) { /* 拦截器已提示 */ }
}
function goAssessment(row) {
  router.push({ path: '/diagnosis', query: { childId: row.id, childName: row.name } })
}
function goDetail(row) {
  router.push(`/children/${row.id}`)
}
</script>
