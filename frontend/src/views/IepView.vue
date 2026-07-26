<template>
  <div>
    <h3>个别化教育计划(IEP)</h3>
    <el-form label-width="120px" style="max-width:760px">
      <el-form-item label="诊断ID">
        <el-input v-model="diagnosisId" placeholder="从诊断评估页带入,或手填(优先)">
          <template #append>
            <el-button :loading="genLoading" @click="onGenerateFromDiagnosis">据诊断生成 IEP</el-button>
          </template>
        </el-input>
      </el-form-item>
      <el-form-item label="报告ID">
        <el-input v-model="reportId" placeholder="从报告页带入,或手填(旧链路)">
          <template #append>
            <el-button :loading="genLoading" @click="onGenerate">据报告生成 IEP</el-button>
          </template>
        </el-input>
      </el-form-item>
    </el-form>

    <el-card v-if="iep" style="margin-top:16px;max-width:760px">
      <div style="display:flex;justify-content:space-between;align-items:center">
        <span>IEP #{{ iep.id }}</span>
        <el-tag :type="iep.status === 'FINALIZED' ? 'success' : 'info'">{{ iep.status }}</el-tag>
      </div>
      <el-divider>AI 草案(仅供参考,需人工把关)</el-divider>
      <pre style="white-space:pre-wrap;background:#f7f7f7;padding:12px;border-radius:4px">{{ iep.draft }}</pre>
      <el-divider>定稿内容</el-divider>
      <el-input v-model="finalContent" type="textarea" :rows="6"
                placeholder="在 AI 草案基础上修改为最终 IEP" />
      <div style="margin-top:12px">
        <el-button type="primary" :loading="finLoading" @click="onFinalize">定稿</el-button>
        <el-button v-if="iep.status === 'FINALIZED'" @click="onDownload">下载 PDF</el-button>
        <el-button v-if="iep.status === 'FINALIZED'" type="success" @click="goTraining">建立训练周期 →</el-button>
      </div>
      <p v-if="iep.finalizedContent" style="margin-top:12px;color:#666">
        已定稿内容:{{ iep.finalizedContent }}
      </p>
    </el-card>

    <!-- 该儿童历史 IEP -->
    <el-card v-if="history.length" style="margin-top:16px;max-width:760px">
      <div style="font-weight:600;margin-bottom:8px">该儿童历史 IEP</div>
      <el-table :data="history" size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'FINALIZED' ? 'success' : 'info'" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="来源" width="140">
          <template #default="{ row }">
            {{ row.cycleId ? '训练周期#' + row.cycleId : (row.diagnosisId ? '诊断#' + row.diagnosisId : (row.reportId ? '报告#' + row.reportId : '—')) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }"><el-button link type="primary" @click="loadIep(row.id)">查看</el-button></template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { generateIep, generateIepFromDiagnosis, getIep, finalizeIep, downloadIepPdf, listIepsByChild } from '../api/ieps'
import { saveBlob } from '../api/familyIeps'

const route = useRoute()
const router = useRouter()
const reportId = ref(route.query.reportId || '')
const diagnosisId = ref(route.query.diagnosisId || '')
const iep = ref(null)
const history = ref([])
const finalContent = ref('')
const genLoading = ref(false)
const finLoading = ref(false)

onMounted(() => {
  if (route.query.iepId) {
    loadIep(Number(route.query.iepId))
  } else if (route.query.diagnosisId) {
    onGenerateFromDiagnosis()
  }
})

async function loadIep(iepId) {
  genLoading.value = true
  try {
    iep.value = await getIep(iepId)
    finalContent.value = iep.value.finalizedContent || iep.value.draft
    refreshHistory()
  } catch (e) {} finally { genLoading.value = false }
}

// 据当前 IEP 的 childId 拉该儿童历史 IEP
async function refreshHistory() {
  const cid = iep.value && iep.value.childId
  if (!cid) return
  try { history.value = await listIepsByChild(Number(cid)) } catch (e) {}
}

async function onGenerateFromDiagnosis() {
  if (!diagnosisId.value) { ElMessage.warning('请填写诊断ID'); return }
  genLoading.value = true
  try {
    iep.value = await generateIepFromDiagnosis(Number(diagnosisId.value))
    finalContent.value = iep.value.draft
    refreshHistory()
    ElMessage.success('已据诊断生成 IEP 草案')
  } catch (e) {} finally { genLoading.value = false }
}

async function onGenerate() {
  if (!reportId.value) { ElMessage.warning('请填写报告ID'); return }
  genLoading.value = true
  try {
    iep.value = await generateIep(Number(reportId.value))
    finalContent.value = iep.value.draft
    ElMessage.success('已生成草案')
  } catch (e) {} finally { genLoading.value = false }
}
async function onFinalize() {
  if (!iep.value) return
  if (!finalContent.value) { ElMessage.warning('定稿内容不能为空'); return }
  finLoading.value = true
  try {
    iep.value = await finalizeIep(iep.value.id, finalContent.value)
    ElMessage.success('已定稿')
  } catch (e) {} finally { finLoading.value = false }
}
async function onDownload() {
  try {
    const blob = await downloadIepPdf(iep.value.id)
    saveBlob(blob, `iep-${iep.value.id}.pdf`)
  } catch (e) {}
}
// IEP 定稿 → 进入训练追踪,自动带入建周期参数(childId + iepId + diagnosisId)
function goTraining() {
  router.push({ path: '/training', query: {
    childId: iep.value.childId, iepId: iep.value.id,
    diagnosisId: iep.value.diagnosisId || diagnosisId.value || undefined
  }})
}
</script>
