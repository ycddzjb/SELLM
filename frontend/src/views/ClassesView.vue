<template>
  <div>
    <el-card style="margin-bottom:24px">
      <template #header>
        <div style="display:flex;align-items:center;justify-content:space-between">
          <span>班级管理(本机构)</span>
          <el-button type="primary" size="small" @click="openCreate">新建班级</el-button>
        </div>
      </template>
      <el-table :data="classes" size="small">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="name" label="班级名称" />
        <el-table-column label="学生障碍类型">
          <template #default="{ row }">{{ disorderCsvToLabels(row.disorderTypes) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="320">
          <template #default="{ row }">
            <el-button size="small" @click="openEdit(row)">编辑</el-button>
            <el-button size="small" type="danger" @click="onDelete(row)">删除</el-button>
            <el-button v-if="canManage" size="small" type="primary" plain @click="openRoster(row)">名册</el-button>
            <el-button v-if="canManage" size="small" type="warning" plain @click="openAssign(row)">任课</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!classes.length" description="暂无班级,点击右上角新建" :image-size="60" />
    </el-card>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑班级' : '新建班级'" width="480px">
      <el-form label-width="100px">
        <el-form-item label="班级名称">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item label="障碍类型">
          <el-select v-model="form.disorderCodes" multiple placeholder="可多选" style="width:100%">
            <el-option v-for="d in DISORDER_TYPES" :key="d.code" :label="d.label" :value="d.code" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- 班级名册维护 -->
    <el-dialog v-model="rosterVisible" :title="`名册维护 · ${curClass.name || ''}`" width="640px">
      <div style="margin-bottom:12px;display:flex;gap:8px;align-items:center;flex-wrap:wrap">
        <el-button type="primary" size="small" :loading="rosterBusy" @click="onBackfill">一键回填(按家长档案班级导入)</el-button>
        <el-select v-model="addChildId" filterable clearable placeholder="从学生档案选择加入" style="width:240px">
          <el-option v-for="c in addableChildren" :key="c.id" :label="`${c.name || ('学生'+c.id)}(${c.id})`" :value="c.id" />
        </el-select>
        <el-button size="small" :disabled="!addChildId" @click="onAddStudent">加入</el-button>
      </div>
      <el-table :data="roster" size="small">
        <el-table-column prop="childId" label="ID" width="70" />
        <el-table-column prop="name" label="姓名" />
        <el-table-column prop="disorderType" label="障碍类型" />
        <el-table-column prop="disorderLevel" label="障碍等级" />
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button size="small" type="danger" plain @click="onRemoveStudent(row)">移除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!roster.length" description="名册为空,可一键回填或手动加入" :image-size="50" />
    </el-dialog>

    <!-- 任课安排维护 -->
    <el-dialog v-model="assignVisible" :title="`任课安排 · ${curClass.name || ''}`" width="680px">
      <div style="margin-bottom:12px;display:flex;gap:8px;align-items:center;flex-wrap:wrap">
        <el-select v-model="assignForm.teacherUserId" filterable placeholder="选择教师" style="width:160px">
          <el-option v-for="t in teachers" :key="t.id" :label="t.username" :value="t.id" />
        </el-select>
        <el-select v-model="assignForm.subject" filterable allow-create placeholder="学科" style="width:150px">
          <el-option v-for="s in subjectOptions" :key="s" :label="s" :value="s" />
        </el-select>
        <el-input v-model="assignForm.schoolYear" placeholder="学年(如2026)" style="width:120px" />
        <el-select v-model="assignForm.semester" clearable placeholder="学期" style="width:90px">
          <el-option label="上" value="上" /><el-option label="下" value="下" />
        </el-select>
        <el-button size="small" type="primary" :loading="assignBusy" @click="onAddAssignment">添加</el-button>
      </div>
      <el-table :data="assignments" size="small">
        <el-table-column prop="teacherName" label="教师" />
        <el-table-column prop="subject" label="学科" />
        <el-table-column prop="schoolYear" label="学年" width="90" />
        <el-table-column prop="semester" label="学期" width="70" />
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button size="small" type="danger" plain @click="onRemoveAssignment(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!assignments.length" description="暂无任课安排" :image-size="50" />
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listClasses, createClass, updateClass, deleteClass,
  listRoster, addRosterStudent, removeRosterStudent, backfillRoster } from '../api/classes'
import { assignmentsByClass, createAssignment, deleteAssignment } from '../api/teachingAssignments'
import { listChildren } from '../api/children'
import { listUsers } from '../api/users'
import { DISORDER_TYPES, disorderCsvToLabels } from '../api/meta'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const canManage = computed(() => auth.isManager || auth.isSuperAdmin)
import { TEACHING_SUBJECTS, SUBJECT_BY_SPECIAL_EDU } from '../api/teachingMeta'

const classes = ref([])
const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref(null)
const form = reactive({ name: '', disorderCodes: [] })

// 名册维护
const rosterVisible = ref(false)
const rosterBusy = ref(false)
const curClass = reactive({ id: null, name: '' })
const roster = ref([])
const allChildren = ref([])
const addChildId = ref(null)
const addableChildren = computed(() => {
  const inRoster = new Set(roster.value.map(r => r.childId))
  return allChildren.value.filter(c => !inRoster.has(c.id))
})

// 任课维护
const assignVisible = ref(false)
const assignBusy = ref(false)
const assignments = ref([])
const teachers = ref([])
const assignForm = reactive({ teacherUserId: null, subject: '', schoolYear: '', semester: '' })
// 学科候选:全部特教类型学科并集 + 通用学科
const subjectOptions = computed(() => {
  const set = new Set(TEACHING_SUBJECTS.map(s => s.label))
  Object.values(SUBJECT_BY_SPECIAL_EDU).forEach(arr => arr.forEach(s => set.add(s)))
  return [...set]
})

async function load() {
  try { classes.value = await listClasses() } catch (e) {}
}

function openCreate() {
  editingId.value = null
  form.name = ''
  form.disorderCodes = []
  dialogVisible.value = true
}

function openEdit(row) {
  editingId.value = row.id
  form.name = row.name
  form.disorderCodes = row.disorderTypes ? row.disorderTypes.split(',').map((c) => c.trim()) : []
  dialogVisible.value = true
}

async function onSave() {
  if (!form.name) { ElMessage.warning('请填写班级名称'); return }
  saving.value = true
  const payload = { name: form.name, disorderTypes: form.disorderCodes.join(',') }
  try {
    if (editingId.value) {
      await updateClass(editingId.value, payload)
      ElMessage.success('班级已更新')
    } else {
      await createClass(payload)
      ElMessage.success('班级已创建')
    }
    dialogVisible.value = false
    await load()
  } catch (e) {} finally { saving.value = false }
}

async function onDelete(row) {
  try {
    await ElMessageBox.confirm(`确认删除班级「${row.name}」?`, '提示', { type: 'warning' })
  } catch { return }
  try {
    await deleteClass(row.id)
    ElMessage.success('班级已删除')
    await load()
  } catch (e) {}
}

// ── 名册维护 ──
async function openRoster(row) {
  curClass.id = row.id
  curClass.name = row.name
  addChildId.value = null
  rosterVisible.value = true
  await loadRoster()
  try { allChildren.value = await listChildren() } catch (e) {}
}
async function loadRoster() {
  try { roster.value = await listRoster(curClass.id) } catch (e) { roster.value = [] }
}
async function onBackfill() {
  rosterBusy.value = true
  try {
    const added = await backfillRoster(curClass.id)
    ElMessage.success(`已回填 ${added} 名学生`)
    await loadRoster()
  } catch (e) {} finally { rosterBusy.value = false }
}
async function onAddStudent() {
  if (!addChildId.value) return
  try {
    await addRosterStudent(curClass.id, addChildId.value)
    addChildId.value = null
    await loadRoster()
  } catch (e) {}
}
async function onRemoveStudent(row) {
  try {
    await removeRosterStudent(curClass.id, row.childId)
    await loadRoster()
  } catch (e) {}
}

// ── 任课维护 ──
async function openAssign(row) {
  curClass.id = row.id
  curClass.name = row.name
  assignForm.teacherUserId = null
  assignForm.subject = ''
  assignForm.schoolYear = ''
  assignForm.semester = ''
  assignVisible.value = true
  await loadAssignments()
  try { teachers.value = (await listUsers()).filter(u => u.role === 'TEACHER') } catch (e) {}
}
async function loadAssignments() {
  try { assignments.value = await assignmentsByClass(curClass.id) } catch (e) { assignments.value = [] }
}
async function onAddAssignment() {
  if (!assignForm.teacherUserId || !assignForm.subject) {
    ElMessage.warning('请选择教师和学科'); return
  }
  assignBusy.value = true
  try {
    await createAssignment({ classId: curClass.id, ...assignForm })
    assignForm.teacherUserId = null; assignForm.subject = ''
    await loadAssignments()
  } catch (e) {} finally { assignBusy.value = false }
}
async function onRemoveAssignment(row) {
  try {
    await deleteAssignment(row.id)
    await loadAssignments()
  } catch (e) {}
}

onMounted(load)
</script>
