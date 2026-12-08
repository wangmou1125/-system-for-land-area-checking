<!-- 批量导入与核算：上传 GeoJSON、展示导入结果与批次记录。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">批量导入与面积核算</div>
        <div class="page-sub">上传 GeoJSON 地块文件，系统自动解析拐点、核算面积并检测重叠冲突</div>
      </div>
      <div class="page-actions">
        <el-button :icon="Refresh" @click="loadBatches">刷新导入批次</el-button>
      </div>
    </div>

    <div class="import-grid">
      <div class="card upload-card">
        <div class="card-title">导入 GeoJSON</div>
        <el-upload
          drag
          action="#"
          :auto-upload="false"
          :show-file-list="false"
          accept=".geojson,.json,application/geo+json,application/json"
          :on-change="onFileChange"
        >
          <el-icon class="upload-icon"><UploadFilled /></el-icon>
          <div class="up-text">将 <b>.geojson</b> 文件拖到此处，或<em>点击选择文件</em></div>
          <div class="up-hint">支持 FeatureCollection，需包含 plot_id、owner_name、village_group、land_type 等属性</div>
        </el-upload>

        <div v-if="file" class="picked">
          <el-icon><Document /></el-icon>
          <div class="picked-name">{{ file.name }}</div>
          <div class="picked-size">{{ fileSize(file.size) }}</div>
          <el-button link type="danger" @click="file = null">移除</el-button>
        </div>

        <div class="up-actions">
          <el-button type="primary" size="large" :loading="importing" :disabled="!file" @click="doImport">
            {{ importing ? '正在后台导入…' : '开始导入并核算' }}
          </el-button>
          <el-progress v-if="importing" :percentage="100" :indeterminate="true" :duration="2" :show-text="false" style="margin-top:12px" />
          <div v-if="importing" class="up-hint" style="margin-top:6px">{{ taskMessage }}</div>
          <el-alert v-if="taskError" type="error" :closable="true" show-icon :title="taskError" style="margin-top:12px" />
        </div>

        <div class="up-note">
          <div class="note-title">处理规则</div>
          <ul>
            <li>同一地块编号重复导入时自动更新，不重复创建</li>
            <li>面积按球面多边形公式计算，单位换算为亩（1 亩 = 666.67 ㎡）</li>
            <li>权属人不存在时自动建立农户档案并关联地块</li>
            <li>导入完成后自动执行 JTS 空间重叠检测并标记冲突地块</li>
          </ul>
        </div>
      </div>

      <div class="card result-card">
        <div class="card-title">本次导入结果</div>
        <div v-if="result && result.skipped" style="display:flex;justify-content:flex-end;margin-bottom:8px">
          <el-button size="small" type="warning" plain @click="downloadFailures">
            下载失败明细（{{ result.skipped }}）
          </el-button>
        </div>
        <div v-if="!result" class="result-empty">
          <el-empty description="尚未执行导入" :image-size="96" />
        </div>
        <template v-else>
          <div class="res-stats">
            <div class="rs-item"><span>解析要素</span><b>{{ result.total }}</b></div>
            <div class="rs-item success"><span>新增</span><b>{{ result.inserted }}</b></div>
            <div class="rs-item primary"><span>更新</span><b>{{ result.updated }}</b></div>
            <div class="rs-item danger"><span>面积异常</span><b>{{ result.abnormal }}</b></div>
            <div class="rs-item warning"><span>跳过</span><b>{{ result.skipped }}</b></div>
          </div>
          <el-alert
            v-if="result.batch?.remark"
            :type="result.skipped ? 'warning' : 'success'"
            :closable="false"
            show-icon
            :title="result.batch.remark"
            class="mb12"
          />
          <el-table :data="result.details" size="small" border max-height="330">
            <el-table-column prop="code" label="地块编号" width="120" />
            <el-table-column prop="ownerName" label="权属人" min-width="100" />
            <el-table-column label="核算面积(亩)" width="125" align="right">
              <template #default="{ row }">{{ row.area == null ? '-' : num(row.area) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="105" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.status" :type="statusMeta(row.status).type" size="small">{{ statusMeta(row.status).label }}</el-tag>
                <span v-else class="danger-text">解析失败</span>
              </template>
            </el-table-column>
            <el-table-column label="说明" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ row.error || '解析成功' }}</template>
            </el-table-column>
          </el-table>
        </template>
      </div>
    </div>

    <div class="card batch-card">
      <div class="card-title">历史导入批次</div>
      <el-table :data="batches" v-loading="batchLoading" size="small" border empty-text="暂无导入批次">
        <el-table-column prop="batch.batchCode" label="批次号" width="150" />
        <el-table-column prop="batch.batchName" label="文件名称" min-width="180" show-overflow-tooltip />
        <el-table-column prop="batch.plotCount" label="地块数" width="82" align="center" />
        <el-table-column prop="batch.abnormalCount" label="异常数" width="82" align="center" />
        <el-table-column prop="importerName" label="导入人" width="100" />
        <el-table-column prop="batch.importTime" label="导入时间" width="165">
          <template #default="{ row }">{{ dateTime(row.batch.importTime) }}</template>
        </el-table-column>
        <el-table-column prop="batch.remark" label="处理说明" min-width="260" show-overflow-tooltip />
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="batchQuery.pageNum"
          :page-size="batchQuery.pageSize"
          :total="batchTotal"
          layout="total, prev, pager, next"
          background
          @current-change="loadBatches"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Document, Refresh, UploadFilled } from '@element-plus/icons-vue'
import { api } from '../api'
import { areaStatus, dateTime, fileSize, num } from '../utils/format'

const file = ref(null)
const importing = ref(false)
const result = ref(null)
const batches = ref([])
const batchTotal = ref(0)
const batchLoading = ref(false)
const batchQuery = reactive({ pageNum: 1, pageSize: 8 })
const taskMessage = ref('')
const taskError = ref('')
let pollTimer = null

function statusMeta(s) {
  return areaStatus[s] || areaStatus.UNMEASURED
}

function onFileChange(uploadFile) {
  const raw = uploadFile.raw
  if (!raw) return
  if (!/\.(geojson|json)$/i.test(raw.name)) {
    ElMessage.warning('请选择 .geojson 或 .json 格式文件')
    return
  }
  file.value = raw
}

async function doImport() {
  if (!file.value || importing.value) return
  importing.value = true
  result.value = null
  taskError.value = ''
  taskMessage.value = '正在提交导入任务…'
  try {
    const task = await api.plotImportAsync(file.value)
    await pollTask(task.taskId)
  } catch (e) {
    importing.value = false
    taskMessage.value = ''
  }
}

async function pollTask(taskId) {
  try {
    const task = await api.plotImportTask(taskId)
    taskMessage.value = task.message || '正在解析并核算面积…'
    if (task.status === 'SUCCESS') {
      result.value = task.result
      importing.value = false
      taskMessage.value = ''
      ElMessage.success(`导入完成：新增 ${task.result?.inserted ?? 0} 个，更新 ${task.result?.updated ?? 0} 个`)
      loadBatches()
    } else if (task.status === 'FAILED') {
      importing.value = false
      taskMessage.value = ''
      taskError.value = task.error || '导入失败'
      ElMessage.error(taskError.value)
    } else {
      pollTimer = setTimeout(() => pollTask(taskId), 1000)
    }
  } catch (e) {
    importing.value = false
    taskMessage.value = ''
  }
}

function downloadFailures() {
  const rows = (result.value?.details || []).filter((d) => d.error)
  if (!rows.length) return
  const escape = (v) => '"' + String(v ?? '').replace(/"/g, '""') + '"'
  const csv = '\uFEFF地块编号,错误信息\n' + rows.map((d) => escape(d.code) + ',' + escape(d.error)).join('\n')
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = 'import-failures.csv'
  a.click()
  URL.revokeObjectURL(url)
}

async function loadBatches() {
  batchLoading.value = true
  try {
    const page = await api.batches({ ...batchQuery })
    batches.value = page?.records || []
    batchTotal.value = page?.total || 0
  } finally {
    batchLoading.value = false
  }
}

onMounted(loadBatches)
onBeforeUnmount(() => clearTimeout(pollTimer))
</script>

<style scoped>
.import-grid {
  display: grid;
  grid-template-columns: 1fr 1.12fr;
  gap: 16px;
  margin-bottom: 16px;
}
@media (max-width: 1180px) {
  .import-grid { grid-template-columns: 1fr; }
}
.upload-card { padding: 18px 20px 20px; }
.upload-icon { font-size: 52px; color: var(--lc-primary); margin-top: 8px; }
.up-text { font-size: 14px; color: #3c4f43; margin-top: 8px; }
.up-text b { color: var(--lc-primary); }
.up-text em { font-style: normal; color: var(--lc-primary); }
.up-hint { font-size: 11.5px; color: #93a197; margin-top: 6px; }
.picked {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
  padding: 10px 14px;
  border-radius: 10px;
  background: #f2f8f4;
  border: 1px dashed #bcd8c7;
  font-size: 13px;
  color: #2b3a31;
}
.picked-name { font-weight: 600; flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.picked-size { color: #8a988e; font-size: 12px; }
.up-actions { margin-top: 16px; }
.up-actions .el-button { width: 100%; }
.up-note {
  margin-top: 18px;
  padding: 12px 16px;
  border-radius: 10px;
  background: #fafcfb;
  border: 1px solid #eef4f0;
  font-size: 12px;
  color: #6c7d72;
}
.note-title { font-weight: 700; color: #3c4f43; margin-bottom: 6px; font-size: 12.5px; }
.up-note ul { margin: 0; padding-left: 18px; line-height: 1.9; }
.result-card { padding: 18px 20px 20px; }
.result-empty { padding: 30px 0 20px; }
.res-stats {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 10px;
  margin-bottom: 14px;
}
.rs-item {
  padding: 12px 10px;
  border-radius: 10px;
  background: #f5f8f5;
  text-align: center;
}
.rs-item span { display: block; font-size: 11px; color: #7d8b81; }
.rs-item b { font-size: 22px; font-weight: 800; color: #33473a; }
.rs-item.success b { color: #2f9e5d; }
.rs-item.primary b { color: #2f7a4d; }
.rs-item.danger b { color: #d9534f; }
.rs-item.warning b { color: #d99b2b; }
.batch-card { padding: 18px 20px 20px; }
.pager { display: flex; justify-content: flex-end; padding: 14px 4px 0; }
.mb12 { margin-bottom: 12px; }
.danger-text { color: #d9534f; }
</style>
