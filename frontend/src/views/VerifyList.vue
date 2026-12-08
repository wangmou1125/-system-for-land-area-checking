<!-- 核查记录：按异常标记筛选，查看实测与确权差异。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">核查记录</div>
        <div class="page-sub">实测面积与确权面积比对结果、异常判定与核查结论留档</div>
      </div>
      <div class="page-actions">
        <el-button :icon="Download" :loading="exporting" @click="exportLedger">导出台账</el-button>
        <el-button type="primary" :icon="Plus" @click="openPicker">新增核查记录</el-button>
      </div>
    </div>

    <div class="stat-grid verify-stats">
      <div class="stat-card">
        <div class="stat-icon green"><el-icon><DocumentChecked /></el-icon></div>
        <div>
          <div class="stat-label">核查记录总数</div>
          <div class="stat-value">{{ total }}</div>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-icon red"><el-icon><WarningFilled /></el-icon></div>
        <div>
          <div class="stat-label">异常记录</div>
          <div class="stat-value danger-text">{{ abnormalTotal }}</div>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-icon blue"><el-icon><DataAnalysis /></el-icon></div>
        <div>
          <div class="stat-label">阈值判定</div>
          <div class="stat-value">{{ threshold }} <span class="unit">%</span></div>
        </div>
      </div>
    </div>

    <div class="card filter-card">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" style="width: 220px" clearable placeholder="地块编号 / 权属人" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="核查结论">
          <el-select v-model="query.abnormal" style="width: 150px" clearable placeholder="全部记录">
            <el-option label="仅面积异常" :value="1" />
            <el-option label="仅面积一致" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="card">
      <el-table :data="rows" v-loading="loading" stripe border empty-text="暂无核查记录">
        <el-table-column label="地块编号" width="118">
          <template #default="{ row }">
            <span class="clickable" @click="openPlot(row.record.plotId)">{{ row.plotCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="ownerName" label="权属人" width="100" />
        <el-table-column prop="villageGroup" label="村组" min-width="130" show-overflow-tooltip />
        <el-table-column label="确权面积(亩)" width="118" align="right">
          <template #default="{ row }">{{ num(row.record.confirmArea) }}</template>
        </el-table-column>
        <el-table-column label="实测面积(亩)" width="118" align="right">
          <template #default="{ row }">{{ num(row.record.measuredArea) }}</template>
        </el-table-column>
        <el-table-column label="面积差(亩)" width="106" align="right">
          <template #default="{ row }">{{ num(row.record.diffArea) }}</template>
        </el-table-column>
        <el-table-column label="差异率" width="96" align="right">
          <template #default="{ row }">
            <span :class="rateClass(row.record.diffRate)">{{ rate(row.record.diffRate) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="结论" width="96" align="center">
          <template #default="{ row }">
            <el-tag :type="row.record.isAbnormal === 1 ? 'danger' : 'success'" size="small">
              {{ row.record.isAbnormal === 1 ? '面积异常' : '面积一致' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="inspectorName" label="核查人" width="96" />
        <el-table-column label="核查日期" width="112">
          <template #default="{ row }">{{ dateOnly(row.record.verifyDate) }}</template>
        </el-table-column>
        <el-table-column prop="record.conclusion" label="核查结论" min-width="190" show-overflow-tooltip />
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

    <el-dialog v-model="pickerOpen" title="选择需要核查的地块" width="760px" :destroy-on-close="true">
      <el-input v-model="pickerKeyword" clearable placeholder="搜索地块编号 / 权属人" :prefix-icon="Search" class="mb12" @input="filterPicker" />
      <el-table :data="pickerRows" border size="small" max-height="400" highlight-current-row @row-dblclick="pickPlot">
        <el-table-column prop="plotCode" label="地块编号" width="120" />
        <el-table-column prop="ownerName" label="权属人" width="100" />
        <el-table-column prop="villageGroup" label="村组" min-width="130" show-overflow-tooltip />
        <el-table-column label="确权面积" width="110" align="right">
          <template #default="{ row }">{{ num(row.confirmArea) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="statusMeta(row.areaStatus).type" size="small">{{ statusMeta(row.areaStatus).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="pickPlot(row)">填写结果</el-button>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="pickerOpen = false">关闭</el-button>
      </template>
    </el-dialog>

    <VerifyDialog v-model="verifyOpen" :plot="verifyPlot" @saved="onVerified" />
    <PlotDetailDrawer v-model="drawerOpen" :plot-id="drawerPlotId" @changed="load" />
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { DataAnalysis, DocumentChecked, Download, Plus, RefreshLeft, Search, WarningFilled } from '@element-plus/icons-vue'
import { api } from '../api'
import { areaStatus, dateOnly, num, rate, rateClass } from '../utils/format'
import VerifyDialog from '../components/VerifyDialog.vue'
import PlotDetailDrawer from '../components/PlotDetailDrawer.vue'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const abnormalTotal = ref(0)
const threshold = ref(3)
const exporting = ref(false)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', abnormal: null })

const pickerOpen = ref(false)
const pickerKeyword = ref('')
const allPlots = ref([])
const pickerRows = ref([])
const verifyOpen = ref(false)
const verifyPlot = ref(null)
const drawerOpen = ref(false)
const drawerPlotId = ref(null)

function statusMeta(s) {
  return areaStatus[s] || areaStatus.UNMEASURED
}

async function exportLedger() {
  exporting.value = true
  try {
    const data = await api.exportLedger({
      keyword: query.keyword || undefined,
      abnormal: query.abnormal ?? undefined
    })
    const rows = data?.rows || []
    if (!rows.length) {
      ElMessage.warning('没有可导出的核查记录')
      return
    }
    const mod = await import('xlsx')
    const XLSX = mod.default || mod
    const detail = rows.map((r) => ({
      '地块编号': r.plotCode,
      '权属人': r.ownerName,
      '村组': r.villageGroup,
      '地类': r.landType,
      '确权面积(亩)': r.confirmArea,
      '实测面积(亩)': r.measuredArea,
      '面积差(亩)': r.diffArea,
      '差异率(%)': r.diffRate,
      '核查结论': r.isAbnormal,
      '核查人': r.inspectorName,
      '核查日期': r.verifyDate,
      '结论说明': r.conclusion
    }))
    const ws = XLSX.utils.json_to_sheet(detail)
    ws['!cols'] = [
      { wch: 14 }, { wch: 12 }, { wch: 18 }, { wch: 10 }, { wch: 14 }, { wch: 14 },
      { wch: 13 }, { wch: 12 }, { wch: 12 }, { wch: 12 }, { wch: 13 }, { wch: 36 }
    ]
    const wb = XLSX.utils.book_new()
    XLSX.utils.book_append_sheet(wb, ws, '核查台账')
    const s = data.summary || {}
    const summary = XLSX.utils.aoa_to_sheet([
      ['项目', '值'],
      ['导出时间', data.generatedAt || new Date().toLocaleString()],
      ['筛选条件', data.filters || '全部'],
      ['核查记录数', s.recordCount ?? 0],
      ['异常记录数', s.abnormalCount ?? 0],
      ['涉及地块数', s.plotCount ?? 0],
      ['确权面积合计(亩)', s.totalConfirmArea ?? 0],
      ['实测面积合计(亩)', s.totalMeasuredArea ?? 0],
      ['平均差异率(%)', s.avgDiffRate ?? 0]
    ])
    summary['!cols'] = [{ wch: 22 }, { wch: 48 }]
    XLSX.utils.book_append_sheet(wb, summary, '汇总')
    const stamp = new Date().toISOString().slice(0, 10).replace(/-/g, '')
    XLSX.writeFile(wb, `耕地核查台账_${stamp}.xlsx`)
    ElMessage.success(`已导出 ${rows.length} 条核查记录`)
  } catch (e) {
    ElMessage.error(e.message || '导出失败')
  } finally {
    exporting.value = false
  }
}

async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (params.abnormal === '' || params.abnormal === null) delete params.abnormal
    const page = await api.verifyPage(params)
    rows.value = page?.records || []
    total.value = Number(page?.total || 0)
    const ab = await api.verifyPage({ pageNum: 1, pageSize: 1, abnormal: 1 })
    abnormalTotal.value = Number(ab?.total || 0)
  } finally {
    loading.value = false
  }
}

function search() {
  query.pageNum = 1
  load()
}

function reset() {
  Object.assign(query, { pageNum: 1, keyword: '', abnormal: null })
  load()
}

async function openPicker() {
  pickerOpen.value = true
  pickerKeyword.value = ''
  if (!allPlots.value.length) {
    const page = await api.plotPage({ pageNum: 1, pageSize: 500 })
    allPlots.value = page?.records || []
  }
  pickerRows.value = allPlots.value
}

function filterPicker() {
  const kw = pickerKeyword.value.trim().toLowerCase()
  pickerRows.value = kw
    ? allPlots.value.filter((p) => `${p.plotCode} ${p.ownerName || ''} ${p.villageGroup || ''}`.toLowerCase().includes(kw))
    : allPlots.value
}

async function pickPlot(row) {
  const data = await api.plotDetail(row.id)
  verifyPlot.value = data?.plot
  pickerOpen.value = false
  verifyOpen.value = true
}

function onVerified() {
  ElMessage.success('核查结果已保存，地块面积状态已更新')
  load()
}

function openPlot(id) {
  drawerPlotId.value = id
  drawerOpen.value = true
}

onMounted(async () => {
  load()
  const cfg = await api.commonConfigs()
  threshold.value = cfg?.area_diff_threshold || 3
})
</script>

<style scoped>
.filter-card { padding: 16px 18px 2px; margin-bottom: 16px; }
.filter-card :deep(.el-form-item) { margin-bottom: 14px; }
.verify-stats { margin-bottom: 16px; }
.pager { display: flex; justify-content: flex-end; padding: 16px 4px 4px; }
.mb12 { margin-bottom: 12px; }
.unit { font-size: 13px; font-weight: 500; color: #8a988e; }
</style>
