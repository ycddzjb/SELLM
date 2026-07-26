<template>
  <div class="vr-panel">
    <el-alert type="info" :closable="false" show-icon
      title="VR 交互训练:AI 生成处方草案 → 教师定稿 → VR 终端执行并回传数据。单次≤10-15分钟,需成人监督。" />

    <el-card class="box" header="1. 生成训练处方(AI 草案)">
      <el-form :model="form" inline>
        <el-form-item label="儿童ID"><el-input v-model.number="form.childId" style="width:110px" /></el-form-item>
        <el-form-item label="障碍类型">
          <el-select v-model="form.disorderType" style="width:140px">
            <el-option label="孤独症(ASD)" value="ASD" />
            <el-option label="智力障碍" value="INTELLECTUAL" />
          </el-select>
        </el-form-item>
        <el-form-item label="训练目标">
          <el-select v-model="form.trainGoal" style="width:140px">
            <el-option label="社交沟通" value="社交沟通" />
            <el-option label="生活技能" value="生活技能" />
          </el-select>
        </el-form-item>
        <el-form-item label="场景"><el-input v-model="form.sceneId" style="width:130px" placeholder="如 greeting" /></el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="gening" @click="onGenerate">生成草案</el-button>
        </el-form-item>
      </el-form>
      <el-input v-if="draft" v-model="draft.aiDraft" type="textarea" :rows="8" placeholder="AI 草案(可编辑)" />
      <div v-if="draft" style="margin-top:8px">
        <el-button type="success" :loading="saving" @click="onSave">定稿保存</el-button>
        <span style="margin-left:8px;color:#e6a23c">状态:草案(定稿后才落库)</span>
      </div>
    </el-card>

    <el-card class="box" header="2. 处方列表">
      <el-form inline>
        <el-form-item label="按儿童ID筛选"><el-input v-model.number="qChildId" style="width:110px" /></el-form-item>
        <el-form-item><el-button @click="loadList">刷新</el-button></el-form-item>
      </el-form>
      <el-table :data="list" size="small" @row-click="onPick">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="childId" label="儿童" width="70" />
        <el-table-column prop="disorderType" label="障碍" width="120" />
        <el-table-column prop="trainGoal" label="目标" width="110" />
        <el-table-column prop="sceneId" label="场景" width="110" />
        <el-table-column prop="status" label="状态" width="90" />
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button link type="danger" @click.stop="onDelete(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card v-if="picked" class="box" :header="`3. 训练记录看板 — 处方 #${picked.id}`">
      <el-table :data="sessions" size="small">
        <el-table-column prop="durationSec" label="时长(秒)" width="100" />
        <el-table-column prop="completion" label="完成度" />
        <el-table-column prop="discomfortFlag" label="不适" width="70">
          <template #default="{ row }">{{ row.discomfortFlag ? '⚠是' : '否' }}</template>
        </el-table-column>
        <el-table-column prop="observation" label="观测(解密)" />
        <el-table-column label="解读" width="90">
          <template #default="{ row }">
            <el-button link type="primary" @click="onAnalyze(row.id)">建议草案</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-input v-if="advice" v-model="advice" type="textarea" :rows="5" readonly style="margin-top:8px" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import {
  generateVrPrescription, saveVrPrescription, listVrPrescriptions,
  deleteVrPrescription, listVrSessions, analyzeVrSession
} from '../api/vrTraining'

const form = ref({ childId: null, disorderType: 'ASD', trainGoal: '社交沟通', sceneId: '' })
const draft = ref(null)
const gening = ref(false)
const saving = ref(false)
const list = ref([])
const qChildId = ref(null)
const picked = ref(null)
const sessions = ref([])
const advice = ref('')

async function onGenerate() {
  gening.value = true
  try {
    draft.value = await generateVrPrescription(form.value)
  } catch (e) { ElMessage.error('生成失败:' + (e?.message || e)) }
  finally { gening.value = false }
}

async function onSave() {
  saving.value = true
  try {
    await saveVrPrescription({
      childId: form.value.childId, disorderType: form.value.disorderType,
      trainGoal: form.value.trainGoal, sceneId: form.value.sceneId,
      aiDraft: draft.value.aiDraft, status: 'FINAL'
    })
    ElMessage.success('已定稿保存')
    draft.value = null
    await loadList()
  } catch (e) { ElMessage.error('保存失败:' + (e?.message || e)) }
  finally { saving.value = false }
}

async function loadList() {
  list.value = await listVrPrescriptions(qChildId.value || undefined)
}

async function onDelete(id) {
  await deleteVrPrescription(id)
  ElMessage.success('已删除')
  if (picked.value?.id === id) picked.value = null
  await loadList()
}

async function onPick(row) {
  picked.value = row
  advice.value = ''
  sessions.value = await listVrSessions(row.id)
}

async function onAnalyze(sessionId) {
  advice.value = await analyzeVrSession(sessionId, picked.value.id)
}

onMounted(loadList)
</script>

<style scoped>
.vr-panel { padding: 4px; }
.box { margin-top: 12px; }
</style>
