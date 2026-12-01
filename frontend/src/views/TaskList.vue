<!-- 核查任务：任务分页、状态流转与流转日志。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">核查任务</div>
        <div class="page-sub">登记核查任务、跟踪任务进度并填写核查结果</div>
      </div>
      <div class="page-actions">
        <el-button type="primary" :icon="Plus" @click="openCreate">新建核查任务</el-button>
      </div>
    </div>

    <div class="card filter-card">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" style="width: 220px" clearable placeholder="任务编号 / 名称 / 地块" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" style="width: 140px" clearable placeholder="全部状态">
            <el-option label="待核查" value="PENDING" />
            <el-option label="核查中" value="PROCESSING" />
            <el-option label="已完成" value="DONE" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="card">
      <el-table :data="rows" v-loading="loading" stripe border empty-text="暂无核查任务">
        <el-table-column prop="task.taskCode" label="任务编号" width="160" />
        <el-table-column prop="task.taskName" label="任务名称" min-width="190" show-overflow-tooltip />
        <el-table-column label="地块 / 权属人" min-width="150">
          <template #default="{ row }">
            <div class="two-line">
              <b>{{ row.plotCode }}</b>
              <span>{{ row.ownerName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="核查类型" width="106" align="center">
          <template #default="{ row }">{{ taskType[row.task.taskType] || row.task.taskType || '-' }}</template>
        </el-table-column>
        <el-table-column prop="inspectorName" label="核查人员" width="104" />
        <el-table-column label="计划日期" width="112">
          <template #default="{ row }">{{ dateOnly(row.task.planDate) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="96" align="center">
          <template #default="{ row }">
            <el-tag :type="statusMeta(row.task.status).type" size="small">{{ statusMeta(row.task.status).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
            <el-button
              v-if="row.task.status === 'PENDING'"
              link type="success" size="small"
              @click="changeStatus(row, 'PROCESSING')"
            >开始核查</el-button>
            <el-button
              v-if="row.task.status !== 'DONE'"
              link type="success" size="small"
              @click="openVerify(row)"
            >填写结果</el-button>
            <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
          @size-change="load"
          @current-change="load"
        />
      </div>
    </div>

    <el-dialog v-model="createOpen" title="新建核查任务" width="620px" :destroy-on-close="true">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-form-item label="核查地块" prop="plotId">
          <el-select v-model="form.plotId" filterable clearable style="width: 100%" placeholder="请选择地块">
            <el-option v-for="p in plotOptions" :key="p.id" :label="`${p.plotCode} · ${p.ownerName || '无主'}`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="任务名称">
          <el-input v-model="form.taskName" maxlength="80" placeholder="不填写将按地块编号自动生成" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="核查人员">
              <el-select v-model="form.inspectorId" clearable style="width: 100%" placeholder="请选择">
                <el-option v-for="i in inspectors" :key="i.id" :label="i.inspectorName" :value="i.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="核查类型">
              <el-select v-model="form.taskType" style="width: 100%">
                <el-option label="例行核查" value="ROUTINE" />
                <el-option label="异议核查" value="FEEDBACK" />
                <el-option label="变更核查" value="CHANGE" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="计划日期">
          <el-date-picker v-model="form.planDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" placeholder="选择计划核查日期" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="任务说明" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">下达任务</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailOpen" title="任务详情" width="720px" :destroy-on-close="true">
      <template v-if="detail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="任务编号">{{ detail.task.taskCode }}</el-descriptions-item>
          <el-descriptions-item label="任务状态">
            <el-tag :type="statusMeta(detail.task.status).type" size="small">{{ statusMeta(detail.task.status).label }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="任务名称" :span="2">{{ detail.task.taskName }}</el-descriptions-item>
          <el-descriptions-item label="核查地块">{{ detail.plot?.plotCode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="权属人">{{ detail.plot?.ownerName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="核查人员">{{ detail.inspector?.inspectorName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="计划日期">{{ dateOnly(detail.task.planDate) }}</el-descriptions-item>
          <el-descriptions-item label="确权面积">{{ area(detail.plot?.confirmArea) }}</el-descriptions-item>
          <el-descriptions-item label="实测面积">{{ area(detail.plot?.measuredArea) }}</el-descriptions-item>
          <el-descriptions-item label="备注" :span="2">{{ detail.task.remark || '-' }}</el-descriptions-item>
        </el-descriptions>
        <div class="sub-title">任务流转记录</div>
        <el-timeline class="task-timeline">
          <el-timeline-item
            v-for="l in detail.logs"
            :key="l.log.id"
            :timestamp="dateTime(l.log.createTime)"
            placement="top"
            :type="l.log.action?.includes('完成') ? 'success' : 'primary'"
          >
            <div class="log-line"><b>{{ l.log.action }}</b><span>{{ l.operatorName }}</span></div>
            <div class="log-content">{{ l.log.content }}</div>
          </el-timeline-item>
          <el-timeline-item v-if="!detail.logs?.length" timestamp="-" placement="top">暂无流转记录</el-timeline-item>
        </el-timeline>
      </template>
      <template #footer>
        <el-button @click="detailOpen = false">关闭</el-button>
        <el-button v-if="detail && detail.task.status !== 'DONE'" type="primary" @click="detailPlotVerify">填写核查结果</el-button>
      </template>
    </el-dialog>

    <VerifyDialog v-model="verifyOpen" :plot="verifyPlot" :task-id="verifyTaskId" @saved="load" />
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, RefreshLeft, Search } from '@element-plus/icons-vue'
import { api } from '../api'
import { dateOnly, dateTime, area, taskStatus, taskType } from '../utils/format'
import VerifyDialog from '../components/VerifyDialog.vue'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: '' })
const inspectors = ref([])
const plotOptions = ref([])

const createOpen = ref(false)
const formRef = ref()
const saving = ref(false)
const form = reactive({ plotId: null, taskName: '', inspectorId: null, taskType: 'ROUTINE', planDate: '', remark: '' })
const rules = { plotId: [{ required: true, message: '请选择核查地块', trigger: 'change' }] }

const detailOpen = ref(false)
const detail = ref(null)
const verifyOpen = ref(false)
const verifyPlot = ref(null)
const verifyTaskId = ref(null)

function statusMeta(s) {
  return taskStatus[s] || { label: s || '-', type: 'info' }
}

async function load() {
  loading.value = true
  try {
    const page = await api.taskPage({ ...query })
    rows.value = page?.records || []
    total.value = page?.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  load()
}

function reset() {
  Object.assign(query, { pageNum: 1, keyword: '', status: '' })
  load()
}

async function openCreate() {
  Object.assign(form, { plotId: null, taskName: '', inspectorId: null, taskType: 'ROUTINE', planDate: '', remark: '' })
  createOpen.value = true
  if (!plotOptions.value.length) {
    const page = await api.plotPage({ pageNum: 1, pageSize: 500 })
    plotOptions.value = page?.records || []
  }
  if (!inspectors.value.length) inspectors.value = (await api.inspectors()) || []
}

async function submitCreate() {
  await formRef.value.validate()
  saving.value = true
  try {
    await api.taskCreate({ ...form })
    ElMessage.success('核查任务已下达')
    createOpen.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function openDetail(row) {
  detail.value = await api.taskDetail(row.task.id)
  detailOpen.value = true
}

async function changeStatus(row, status) {
  await api.taskStatus(row.task.id, status)
  ElMessage.success(status === 'DONE' ? '任务已完成' : '任务状态已更新')
  load()
}

async function openVerify(row) {
  const data = await api.plotDetail(row.task.plotId)
  verifyPlot.value = data?.plot
  verifyTaskId.value = row.task.id
  verifyOpen.value = true
}

function detailPlotVerify() {
  const plot = detail.value?.plot
  verifyPlot.value = plot
  verifyTaskId.value = detail.value?.task?.id
  detailOpen.value = false
  verifyOpen.value = true
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除任务「${row.task.taskName || row.task.taskCode}」吗？`, '删除确认', { type: 'warning' })
  } catch (e) { return }
  await api.taskDelete(row.task.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<style scoped>
.filter-card { padding: 16px 18px 2px; margin-bottom: 16px; }
.filter-card :deep(.el-form-item) { margin-bottom: 14px; }
.two-line b { display: block; font-size: 13px; color: #22362a; }
.two-line span { display: block; font-size: 11.5px; color: #8a988e; margin-top: 2px; }
.pager { display: flex; justify-content: flex-end; padding: 16px 4px 4px; }
.sub-title { margin: 18px 0 14px; font-size: 13.5px; font-weight: 700; color: #22362a; }
.task-timeline { padding-left: 4px; max-height: 280px; overflow-y: auto; }
.log-line { display: flex; gap: 10px; align-items: center; font-size: 13px; }
.log-line b { color: #22362a; }
.log-line span { font-size: 11.5px; color: #8a988e; }
.log-content { margin-top: 4px; font-size: 12.5px; color: #5d6f63; }
</style>
