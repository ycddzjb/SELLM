<template>
  <div>
    <h3>教学档案</h3>
    <p style="color:#888;margin-top:-6px">{{ auth.isSuperAdmin ? '全平台已定稿归档的教案与课件(超管视角),含教师已删除(软删)的档案,可查看、导出与永久删除。' : '已定稿归档的教案与课件,可查看、导出与删除(删除后从你的列表移除)。' }}</p>
    <el-table :data="rows" size="small" style="max-width:920px">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column v-if="auth.isSuperAdmin" label="作者" width="110">
        <template #default="{ row }">{{ authorName(row.ownerId) }}</template>
      </el-table-column>
      <el-table-column v-if="auth.isSuperAdmin" label="所属机构" width="140">
        <template #default="{ row }">{{ authorOrg(row.ownerId) }}</template>
      </el-table-column>
      <el-table-column label="类型" width="100">
        <template #default="{ row }">{{ typeLabel(row.contentType) }}</template>
      </el-table-column>
      <el-table-column prop="title" label="标题" />
      <el-table-column v-if="auth.isSuperAdmin" label="状态" width="100">
        <template #default="{ row }">
          <el-tag v-if="row.deleted === 1" type="danger" size="small">已删除</el-tag>
          <el-tag v-else type="success" size="small">已归档</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="280">
        <template #default="{ row }">
          <el-button link type="primary" @click="view = row">查看</el-button>
          <el-button v-if="row.contentType === 'COURSEWARE'" link type="warning" @click="exportPptRow(row)">导出 PPT</el-button>
          <el-button v-else link type="success" @click="exportWordRow(row)">导出 Word</el-button>
          <el-button link type="danger" @click="onDelete(row)">{{ auth.isSuperAdmin ? '永久删除' : '删除' }}</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!rows.length" description="暂无归档内容" :image-size="60" />

    <el-card v-if="view" style="max-width:920px;margin-top:16px">
      <div style="display:flex;justify-content:space-between;align-items:center">
        <span>{{ view.title }} · {{ typeLabel(view.contentType) }}</span>
        <el-tag type="success">已归档</el-tag>
      </div>

      <!-- 教材来源(如果有) -->
      <template v-if="view.textbookSources && view.textbookSources.length">
        <el-divider>参考教材</el-divider>
        <div style="background:#fef9f5;border:1px solid #e7e1d7;border-radius:4px;padding:12px;margin-bottom:16px">
          <div v-for="(src, idx) in view.textbookSources" :key="idx" style="margin-bottom:8px;padding-bottom:8px;border-bottom:1px dashed #e7e1d7">
            <div style="display:flex;align-items:center;gap:8px;margin-bottom:4px">
              <el-tag size="small" type="warning" effect="plain">教材</el-tag>
              <span style="font-weight:500;color:#1f2421">{{ src.source }}</span>
              <span style="color:#999;font-size:12px">相关度: {{ (src.score * 100).toFixed(0) }}%</span>
            </div>
            <div style="color:#5c635d;font-size:13px;line-height:1.6;padding-left:8px">{{ src.content }}</div>
          </div>
        </div>
      </template>

      <pre class="box">{{ viewText(view) }}</pre>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listContents, listAllContents, deleteContent } from '../api/teaching'
import { listUsers } from '../api/users'
import { listOrgs } from '../api/orgs'
import { exportWord, exportCoursewarePptx } from '../utils/exporter'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const rows = ref([])
const userMap = ref({})   // userId → {username, orgId}
const orgMap = ref({})    // orgId → orgName
const authorName = (uid) => userMap.value[uid]?.username || ('#' + uid)
const authorOrg = (uid) => {
  const orgId = userMap.value[uid]?.orgId
  return orgId ? (orgMap.value[orgId] || ('机构#' + orgId)) : '—'
}
const view = ref(null)
const TYPE_LABELS = { PLAN: '训练方案', LESSON: '教学方案', COURSEWARE: '课件', EXERCISE: '专项训练' }
const typeLabel = (t) => TYPE_LABELS[t] || t

// 课件存的是 PPT 结构 JSON,查看时展示页标题概览;教案等展示正文
function viewText(row) {
  if (row.contentType === 'COURSEWARE') {
    try {
      const d = JSON.parse(row.content)
      if (d && Array.isArray(d.slides)) {
        return d.slides.map((s, i) => `${i + 1}. ${s.type === 'cover' ? '封面:' + (s.title || '') : (s.heading || '')}`).join('\n')
          + '\n\n(PPT 课件,点"导出 PPT"下载完整暖色课件)'
      }
    } catch (e) {}
  }
  return row.content
}

onMounted(load)
async function load() {
  try {
    const fetch = auth.isSuperAdmin ? listAllContents : listContents
    const [lessons, cw] = await Promise.all([fetch('LESSON'), fetch('COURSEWARE')])
    rows.value = [...lessons, ...cw].filter(c => c.status === 'FINALIZED').sort((a, b) => b.id - a.id)
  } catch (e) {}
  // 超管:拉用户/机构建映射,用于显示作者用户名+机构名(失败容错,不阻断列表)
  if (auth.isSuperAdmin) {
    try {
      const [users, orgs] = await Promise.all([listUsers(), listOrgs()])
      const um = {}; (users || []).forEach(u => { um[u.id] = { username: u.username, orgId: u.orgId } })
      const om = {}; (orgs || []).forEach(o => { om[o.id] = o.name })
      userMap.value = um; orgMap.value = om
    } catch (e) {}
  }
}
function exportWordRow(row) {
  try { exportWord(row.title, row.content) } catch (e) { ElMessage.error('导出失败') }
}
function exportPptRow(row) {
  try { exportCoursewarePptx(row.title, row.content) } catch (e) { ElMessage.error('导出失败') }
}
async function onDelete(row) {
  // 超管=永久硬删(不可恢复);教师/康复师=软删(从本人列表移除,超管仍可见)
  const msg = auth.isSuperAdmin
    ? `确认永久删除「${row.title}」?物理删除后不可恢复。`
    : `确认删除「${row.title}」?删除后将从你的列表移除。`
  try {
    await ElMessageBox.confirm(msg, '确认删除', { type: 'warning' })
  } catch { return }
  try {
    await deleteContent(row.id)
    ElMessage.success(auth.isSuperAdmin ? '已永久删除' : '已删除')
    if (view.value && view.value.id === row.id) view.value = null
    load()
  } catch (e) {}
}
</script>

<style scoped>
.box { white-space:pre-wrap; background:#f7f7f7; padding:12px; border-radius:4px; max-height:360px; overflow:auto; }
</style>
