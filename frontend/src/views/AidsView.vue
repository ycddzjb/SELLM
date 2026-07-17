<template>
  <div>
    <h3>智能教具 · 推荐与教具生成</h3>
    <el-tabs v-model="tab">
      <!-- 教具推荐 -->
      <el-tab-pane label="教具推荐" name="recommend">
        <el-card style="max-width:1080px">
          <el-select v-model="disorderType" placeholder="按障碍类型(空=全部)" clearable style="width:240px">
            <el-option v-for="d in disorderOptions" :key="d.code" :label="d.label" :value="d.code" />
          </el-select>
          <el-button type="primary" :loading="recLoading" style="margin-left:12px" @click="onRecommend">查询推荐</el-button>
          <el-table :data="aids" style="margin-top:16px" size="small">
            <el-table-column prop="name" label="教具名称" width="150" />
            <el-table-column label="适合残障类型" width="150">
              <template #default="{ row }">{{ (row.disorderTypes || []).map(disorderLabel).join('、') }}</template>
            </el-table-column>
            <el-table-column prop="scenario" label="适用场景" min-width="180" show-overflow-tooltip />
            <el-table-column prop="usageGuide" label="使用方法与建议" min-width="220" show-overflow-tooltip />
            <el-table-column label="成本" width="70">
              <template #default="{ row }">{{ row.costLevel ? adminCostLabel(row.costLevel) : '—' }}</template>
            </el-table-column>
          </el-table>
          <el-empty v-if="recLoaded && !aids.length" description="该类型暂无匹配教具" />
        </el-card>
      </el-tab-pane>

      <!-- 教具生成 -->
      <el-tab-pane label="教具生成" name="asset">
        <el-card style="max-width:860px;margin-bottom:16px">
          <el-select v-model="assetType" style="width:200px">
            <el-option label="教学插图" value="IMAGE" />
            <el-option label="社交故事绘本" value="PICTUREBOOK" />
            <el-option label="听觉训练音频" value="AUDIO" />
            <el-option label="教学短视频" value="VIDEO" />
          </el-select>
          <el-input v-model="assetSubject" placeholder="教具主题内容,如:认识红绿灯 / 情绪认知——高兴" style="margin-top:8px" />
          <el-input v-model="prompt" type="textarea" :rows="3" placeholder="脚本描述要求(结合主题生成素材)" style="margin-top:8px" />
          <el-input v-model="assetSubjects" placeholder="脱敏屏蔽名(逗号分隔,可空)" style="margin-top:8px" />
          <div style="margin-top:12px">
            <el-button type="primary" :loading="submitting" @click="onSubmit">提交生成</el-button>
            <el-button @click="loadAssets">刷新列表</el-button>
          </div>
          <div v-if="task" style="margin-top:16px">
            <el-tag :type="taskTagType">{{ task.status }}</el-tag>
            <span v-if="task.status==='RUNNING'||task.status==='PENDING'" style="margin-left:8px;color:#888">生成中…</span>
            <span v-if="task.status==='FAILED'" style="margin-left:8px;color:#f56c6c">{{ task.error }}</span>
            <el-button v-if="task.status==='SUCCESS'" link type="primary" style="margin-left:8px" @click="previewVisible = true">查看预览</el-button>
          </div>
        </el-card>
        <el-table :data="assets" style="max-width:860px" size="small">
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="type" label="类型" width="110" />
          <el-table-column prop="subject" label="主题内容" min-width="160" show-overflow-tooltip />
          <el-table-column prop="status" label="状态" width="90">
            <template #default="{ row }"><el-tag :type="row.status==='SUCCESS'?'success':(row.status==='FAILED'?'danger':'info')">{{ row.status }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" width="200">
            <template #default="{ row }">
              <el-button v-if="row.status==='SUCCESS'" link type="primary" @click="preview(row)">预览</el-button>
              <el-button v-if="row.status==='SUCCESS'" link type="success" @click="saveAsset(row)">保存</el-button>
              <el-button link type="danger" @click="delAsset(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 素材预览弹窗:按类型渲染(图片/音频/视频) -->
    <el-dialog v-model="previewVisible" title="素材预览" width="560px">
      <div v-if="!previewUrl" style="color:#909399">加载中或无产物…</div>
      <template v-else>
        <el-image v-if="previewType==='IMAGE' || previewType==='PICTUREBOOK'"
                  :src="previewUrl" style="max-width:100%" fit="contain" />
        <audio v-else-if="previewType==='AUDIO'" :src="previewUrl" controls style="width:100%" />
        <video v-else-if="previewType==='VIDEO'" :src="previewUrl" controls style="max-width:100%" />
        <div v-else><a :href="previewUrl" target="_blank">下载查看</a></div>
        <p style="margin-top:10px;color:#909399;font-size:12px">
          若为占位/空白内容,是当前 mock 模型未接真实图像/音视频生成所致;接真模型后即为真实素材。
        </p>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { ElMessage } from 'element-plus'
import { DISORDER_TYPES, disorderLabel, adminCostLabel } from '../api/meta'
import { recommendAids, submitAsset, pollAssetTask, listAssets, fetchAssetBlobUrl, deleteAsset } from '../api/aidsAgent'
import { ElMessageBox } from 'element-plus'

const tab = ref('recommend')
const disorderOptions = DISORDER_TYPES
const disorderType = ref('')
const aids = ref([])
const recLoading = ref(false), recLoaded = ref(false)

const assetType = ref('IMAGE')
const assetSubject = ref('')         // 教具主题内容
const prompt = ref('')
const assetSubjects = ref('')
const submitting = ref(false)
const task = ref(null)
const assets = ref([])
const previewUrl = ref('')
const previewType = ref('IMAGE')     // 当前预览产物类型,决定用 image/audio/video 渲染
const previewVisible = ref(false)
let timer = null

onMounted(loadAssets)
onUnmounted(() => { if (timer) clearInterval(timer) })

function splitNames(raw) { return (raw || '').split(/[,，]/).map(s => s.trim()).filter(Boolean) }

const taskTagType = computed(() => task.value?.status === 'SUCCESS' ? 'success' : (task.value?.status === 'FAILED' ? 'danger' : 'info'))

async function onRecommend() {
  recLoading.value = true
  try { aids.value = await recommendAids(disorderType.value); recLoaded.value = true } catch (e) {} finally { recLoading.value = false }
}

async function loadAssets() { try { assets.value = await listAssets() } catch (e) {} }

async function onSubmit() {
  if (!prompt.value.trim()) { ElMessage.warning('请填描述'); return }
  submitting.value = true
  previewUrl.value = ''
  try {
    const r = await submitAsset({ type: assetType.value, subject: assetSubject.value, prompt: prompt.value, subjectNames: splitNames(assetSubjects.value) })
    task.value = { taskId: r.taskId, status: 'PENDING' }
    startPoll(r.taskId)
  } catch (e) {} finally { submitting.value = false }
}

function startPoll(taskId) {
  if (timer) clearInterval(timer)
  timer = setInterval(async () => {
    try {
      const s = await pollAssetTask(taskId)
      task.value = { taskId, ...s }
      if (s.status === 'SUCCESS' || s.status === 'FAILED') {
        clearInterval(timer); timer = null; loadAssets()
        if (s.status === 'SUCCESS') {
          try {
            previewUrl.value = await fetchAssetBlobUrl(taskId)
            previewType.value = assetType.value
            previewVisible.value = true
          } catch (e) { ElMessage.error('取预览产物失败') }
        } else {
          ElMessage.error('生成失败:' + (s.error || '未知原因'))
        }
      }
    } catch (e) { clearInterval(timer); timer = null; ElMessage.error('轮询任务状态失败') }
  }, 1500)
}

async function preview(row) {
  try {
    previewUrl.value = await fetchAssetBlobUrl(row.id)
    previewType.value = row.type || 'IMAGE'
    previewVisible.value = true
  } catch (e) { ElMessage.error('取预览产物失败') }
}

// 保存=下载产物到本地
const EXT = { IMAGE: 'png', PICTUREBOOK: 'png', AUDIO: 'wav', VIDEO: 'mp4' }
async function saveAsset(row) {
  try {
    const url = await fetchAssetBlobUrl(row.id)
    const a = document.createElement('a')
    a.href = url
    a.download = `教具_${row.subject || row.type}_${row.id}.${EXT[row.type] || 'dat'}`
    document.body.appendChild(a); a.click(); a.remove()
    setTimeout(() => URL.revokeObjectURL(url), 2000)
  } catch (e) { ElMessage.error('保存失败') }
}

async function delAsset(row) {
  try {
    await ElMessageBox.confirm(`确认删除该教具素材(#${row.id})?`, '删除', { type: 'warning' })
  } catch { return }
  try {
    await deleteAsset(row.id)
    ElMessage.success('已删除')
    loadAssets()
  } catch (e) { ElMessage.error('删除失败') }
}
</script>
