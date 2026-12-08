<!-- 工作台：统计卡片、面积分布、村组对比、月度趋势与待办。 -->
<template>
  <div class="page dashboard">
    <div class="page-header">
      <div>
        <div class="page-title">{{ greeting }}，{{ user.realName || user.username }}</div>
        <div class="page-sub">{{ roleLabel }}工作台 · 阜新蒙古族自治县太平镇耕地确权核查数据总览</div>
      </div>
      <div class="page-actions">
        <el-button type="primary" @click="$router.push('/map')"><el-icon><MapLocation /></el-icon> 打开地块一张图</el-button>
        <el-button v-if="isFarmer" @click="$router.push('/feedback')">提交异议反馈</el-button>
        <el-button v-else @click="$router.push('/import')">批量导入地块</el-button>
      </div>
    </div>

    <div class="hero card">
      <div class="hero-left">
        <div class="hero-tag">确权面积核查总览</div>
        <div class="hero-title">
          <span class="big">{{ num(overview.totalConfirmArea, 1) }}</span>
          <span class="unit">亩 确权登记面积</span>
        </div>
        <div class="hero-sub">实测面积 {{ num(overview.totalMeasuredArea, 1) }} 亩 · 平均差异率 <b :class="rateClass(overview.avgDiffRate)">{{ num(overview.avgDiffRate, 2) }}%</b></div>
        <div class="hero-divider"></div>
        <div class="hero-stats">
          <div><b>{{ overview.plotCount }}</b><span>地块总数</span></div>
          <div><b>{{ overview.doneTaskCount }}</b><span>{{ isFarmer ? '历史核查记录' : '已完成核查' }}</span></div>
          <div><b>{{ overview.pendingFeedbackCount }}</b><span>待处理反馈</span></div>
        </div>
      </div>
      <div class="hero-right">
        <div class="ring" :style="{ background: ringGradient }">
          <div class="ring-inner">
            <div class="ring-num">{{ normalRate }}%</div>
            <div class="ring-label">面积一致率</div>
          </div>
        </div>
        <div class="ring-legend">
          <div><i style="background:#2f9e5d"></i>一致 {{ overview.normalCount }}</div>
          <div><i style="background:#d9534f"></i>异常 {{ overview.abnormalCount }}</div>
          <div><i style="background:#d99b2b"></i>待测 {{ overview.unmeasuredCount }}</div>
          <div><i style="background:#7b5bd6"></i>重叠 {{ overview.overlapCount }}</div>
        </div>
      </div>
    </div>

    <div class="stat-grid" style="margin-top:16px">
      <div class="stat-card green">
        <div class="label">确权地块总数</div>
        <div class="value">{{ overview.plotCount }}<span class="unit">块</span></div>
        <div class="icon"><el-icon><Files /></el-icon></div>
      </div>
      <div class="stat-card red">
        <div class="label">面积异常地块</div>
        <div class="value">{{ overview.abnormalCount }}<span class="unit">块</span></div>
        <div class="icon"><el-icon><WarningFilled /></el-icon></div>
      </div>
      <div class="stat-card amber">
        <div class="label">{{ isFarmer ? '待实测地块' : '重叠冲突地块' }}</div>
        <div class="value">{{ isFarmer ? overview.unmeasuredCount : overview.overlapCount }}<span class="unit">块</span></div>
        <div class="icon"><el-icon><Aim /></el-icon></div>
      </div>
      <div class="stat-card blue">
        <div class="label">{{ isFarmer ? '待处理反馈' : '待办核查任务' }}</div>
        <div class="value">{{ isFarmer ? overview.pendingFeedbackCount : overview.pendingTaskCount }}<span class="unit">项</span></div>
        <div class="icon"><el-icon><Bell /></el-icon></div>
      </div>
    </div>

    <div class="chart-grid">
      <div class="card card-pad">
        <div class="card-title">各村地块数量与确权面积</div>
        <div ref="barRef" class="chart-box"></div>
      </div>
      <div class="card card-pad">
        <div class="card-title">地块面积核查状态</div>
        <div ref="pieRef" class="chart-box"></div>
      </div>
    </div>

    <div class="chart-grid">
      <div class="card card-pad">
        <div class="card-title">近 6 个月核查记录趋势</div>
        <div ref="lineRef" class="chart-box"></div>
      </div>
      <div class="card card-pad">
        <div class="card-title">地类构成</div>
        <div ref="landRef" class="chart-box"></div>
      </div>
    </div>

    <div class="two-col" style="margin-top:16px">
      <div class="card card-pad">
        <div class="card-title">最近核查记录 <span class="card-more" style="margin-left:auto"><span class="clickable" @click="$router.push(isFarmer ? '/my-plots' : '/verify')">查看全部</span></span></div>
        <el-table :data="recentRecords" size="small" style="margin-top:12px" empty-text="暂无核查记录">
          <el-table-column prop="plotCode" label="地块编号" width="100" />
          <el-table-column prop="ownerName" label="权属人" width="90" />
          <el-table-column label="实测面积" width="100">
            <template #default="{ row }">{{ num(row.measuredArea) }} 亩</template>
          </el-table-column>
          <el-table-column label="差异率" width="90">
            <template #default="{ row }"><span :class="rateClass(row.diffRate)">{{ rate(row.diffRate) }}</span></template>
          </el-table-column>
          <el-table-column label="结果" width="82">
            <template #default="{ row }">
              <el-tag :type="row.isAbnormal ? 'danger' : 'success'" size="small" effect="light">{{ row.isAbnormal ? '异常' : '一致' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="verifyDate" label="核查日期" min-width="105" />
        </el-table>
      </div>

      <div class="card card-pad">
        <div class="card-title">最新异议反馈 <span class="card-more" style="margin-left:auto"><span class="clickable" @click="$router.push('/feedback')">查看全部</span></span></div>
        <div class="ticket-list">
          <div class="ticket-item" v-for="t in recentTickets" :key="t.id" @click="$router.push('/feedback')">
            <div class="ticket-main">
              <div class="ticket-title">{{ t.title }}</div>
              <div class="ticket-meta">{{ t.ticketCode }} · {{ t.plotCode }} · {{ dateTime(t.createTime) }}</div>
            </div>
            <el-tag :type="ticketStatus[t.status]?.type" size="small" effect="light">{{ ticketStatus[t.status]?.label }}</el-tag>
          </div>
          <div v-if="!recentTickets.length" class="empty-tip">暂无反馈工单</div>
        </div>
      </div>
    </div>

    <div class="card card-pad" style="margin-top:16px">
      <div class="card-title">通知公告 <span class="card-more" style="margin-left:auto"><span class="clickable" @click="$router.push('/notices')">更多</span></span></div>
      <div class="notice-row" v-for="n in notices" :key="n.id" @click="$router.push('/notices')">
        <el-icon><Bell /></el-icon>
        <span class="notice-title">{{ n.title }}</span>
        <span class="notice-time">{{ dateOnly(n.publishTime) }}</span>
      </div>
      <div v-if="!notices.length" class="empty-tip">暂无公告</div>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'

echarts.use([BarChart, LineChart, PieChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])
import { api } from '../api'
import { auth, isFarmer as isFarmerRole } from '../store/auth'
import { areaStatus, dateOnly, dateTime, num, rate, rateClass, roleMap, ticketStatus } from '../utils/format'
import { Files, WarningFilled, Aim, Bell, MapLocation } from '@element-plus/icons-vue'

const isFarmer = computed(() => isFarmerRole())
const user = computed(() => auth.user || {})
const roleLabel = computed(() => (roleMap[user.value.role] || {}).label || '')
const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '上午好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const overview = reactive({
  plotCount: 0, normalCount: 0, abnormalCount: 0, unmeasuredCount: 0, overlapCount: 0,
  totalConfirmArea: 0, totalMeasuredArea: 0, avgDiffRate: 0, pendingTaskCount: 0, doneTaskCount: 0, pendingFeedbackCount: 0
})
const villageStats = ref([])
const statusStats = ref([])
const landTypeStats = ref([])
const monthStats = ref([])
const recentRecords = ref([])
const recentTickets = ref([])
const notices = ref([])

const barRef = ref()
const pieRef = ref()
const lineRef = ref()
const landRef = ref()
let charts = []

const normalRate = computed(() => {
  const total = overview.normalCount + overview.abnormalCount + overview.unmeasuredCount
  return total ? ((overview.normalCount / total) * 100).toFixed(1) : '0.0'
})
const ringGradient = computed(() => {
  const total = overview.normalCount + overview.abnormalCount + overview.unmeasuredCount || 1
  const n = (overview.normalCount / total) * 100
  const a = ((overview.normalCount + overview.abnormalCount) / total) * 100
  return `conic-gradient(#2f9e5d 0 ${n}%, #d9534f ${n}% ${a}%, #d99b2b ${a}% 100%)`
})

onMounted(async () => {
  try {
    const data = await api.dashboard()
    Object.assign(overview, data.overview || {})
    villageStats.value = data.villageStats || []
    statusStats.value = data.statusStats || []
    landTypeStats.value = data.landTypeStats || []
    monthStats.value = data.monthStats || []
    recentRecords.value = data.recentRecords || []
    recentTickets.value = data.recentTickets || []
    notices.value = (await api.commonNotices()) || []
    await nextTick()
    renderCharts()
    window.addEventListener('resize', resize)
  } catch (e) {
    /* handled by axios */
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  charts.forEach((c) => c.dispose())
})

function resize() {
  charts.forEach((c) => c.resize())
}

function init(el) {
  if (!el) return null
  const c = echarts.init(el)
  charts.push(c)
  return c
}

function renderCharts() {
  const baseText = { color: '#5b6a60', fontSize: 12 }
  const barChart = init(barRef.value)
  if (barChart) {
    barChart.setOption({
      color: ['#2f7a4d', '#caa25a'],
      tooltip: { trigger: 'axis' },
      legend: { top: 4, textStyle: baseText, data: ['地块数量', '确权面积(亩)'] },
      grid: { left: 42, right: 54, top: 42, bottom: 34 },
      xAxis: { type: 'category', data: villageStats.value.map((v) => v.name), axisLabel: { ...baseText, interval: 0, rotate: villageStats.value.length > 7 ? 24 : 0 }, axisLine: { lineStyle: { color: '#dfe7e1' } } },
      yAxis: [
        { type: 'value', name: '块', nameTextStyle: baseText, axisLabel: baseText, splitLine: { lineStyle: { color: '#eef3ee' } } },
        { type: 'value', name: '亩', nameTextStyle: baseText, axisLabel: baseText, splitLine: { show: false } }
      ],
      series: [
        { name: '地块数量', type: 'bar', barWidth: 18, itemStyle: { borderRadius: [5, 5, 0, 0] }, data: villageStats.value.map((v) => v.count) },
        { name: '确权面积(亩)', type: 'line', yAxisIndex: 1, smooth: true, symbolSize: 7, lineStyle: { width: 3 }, data: villageStats.value.map((v) => Number(v.confirmArea)) }
      ]
    })
  }

  const pieChart = init(pieRef.value)
  if (pieChart) {
    pieChart.setOption({
      color: ['#2f9e5d', '#d9534f', '#d99b2b', '#7b5bd6'],
      tooltip: { trigger: 'item', formatter: '{b}: {c} 块 ({d}%)' },
      legend: { bottom: 0, textStyle: baseText },
      series: [{
        type: 'pie', radius: ['45%', '68%'], center: ['50%', '44%'], avoidLabelOverlap: true,
        itemStyle: { borderColor: '#fff', borderWidth: 3, borderRadius: 6 },
        label: { show: true, formatter: '{b}\n{c}块', color: '#4c5d52', fontSize: 11 },
        data: statusStats.value
      }]
    })
  }

  const lineChart = init(lineRef.value)
  if (lineChart) {
    lineChart.setOption({
      color: ['#2f7a4d', '#d9534f'],
      tooltip: { trigger: 'axis' },
      legend: { top: 4, textStyle: baseText },
      grid: { left: 42, right: 24, top: 42, bottom: 30 },
      xAxis: { type: 'category', boundaryGap: false, data: monthStats.value.map((m) => m.month), axisLabel: baseText, axisLine: { lineStyle: { color: '#dfe7e1' } } },
      yAxis: { type: 'value', name: '条', nameTextStyle: baseText, axisLabel: baseText, splitLine: { lineStyle: { color: '#eef3ee' } } },
      series: [
        { name: '核查记录', type: 'line', smooth: true, symbolSize: 7, lineStyle: { width: 3 }, areaStyle: { color: 'rgba(47,122,77,.12)' }, data: monthStats.value.map((m) => m.count) },
        { name: '异常记录', type: 'line', smooth: true, symbolSize: 6, data: monthStats.value.map((m) => m.abnormal) }
      ]
    })
  }

  const landChart = init(landRef.value)
  if (landChart) {
    landChart.setOption({
      color: ['#2f7a4d', '#7ac7a1', '#caa25a', '#5b8ff9'],
      tooltip: { trigger: 'item', formatter: '{b}: {c} 块 ({d}%)' },
      legend: { bottom: 0, textStyle: baseText },
      series: [{
        type: 'pie', radius: ['0%', '64%'], center: ['50%', '44%'],
        label: { formatter: '{b}\n{c}块', color: '#4c5d52', fontSize: 11 },
        itemStyle: { borderColor: '#fff', borderWidth: 3 },
        data: landTypeStats.value
      }]
    })
  }
}
</script>

<style scoped>
.hero { display: flex; justify-content: space-between; gap: 24px; padding: 24px 28px; background: linear-gradient(120deg, #1b4d33 0%, #24613f 55%, #2f7a4d 100%); color: #eaf4ec; border: none; position: relative; overflow: hidden; }
.hero::after { content: ""; position: absolute; right: -60px; top: -90px; width: 320px; height: 320px; border-radius: 50%; background: rgba(255,255,255,.05); }
.hero::before { content: ""; position: absolute; right: 120px; bottom: -110px; width: 240px; height: 240px; border-radius: 50%; background: rgba(202,162,90,.07); }
.hero-left { position: relative; z-index: 1; }
.hero-tag { display: inline-block; font-size: 11px; letter-spacing: 2px; color: #a9c9b4; padding: 3px 10px; border: 1px solid rgba(255,255,255,.16); border-radius: 20px; }
.hero-title { margin-top: 15px; display: flex; align-items: baseline; gap: 8px; }
.hero-title .big { font-size: 40px; font-weight: 800; letter-spacing: 1px; color: #f3e6c8; }
.hero-title .unit { font-size: 13px; color: #b7d0c0; }
.hero-sub { font-size: 13px; color: #b7d0c0; margin-top: 8px; }
.hero-sub b { color: #f0d9a6; }
.hero-divider { height: 1px; background: rgba(255,255,255,.12); margin: 18px 0 14px; }
.hero-stats { display: flex; gap: 36px; }
.hero-stats b { display: block; font-size: 21px; color: #fff; }
.hero-stats span { font-size: 11.5px; color: #a9c9b4; }
.hero-right { display: flex; align-items: center; gap: 22px; position: relative; z-index: 1; }
.ring { width: 132px; height: 132px; border-radius: 50%; display: grid; place-items: center; box-shadow: inset 0 0 0 1px rgba(255,255,255,.08); }
.ring-inner { width: 100px; height: 100px; border-radius: 50%; background: #1e5336; display: grid; place-items: center; text-align: center; }
.ring-num { font-size: 25px; font-weight: 800; color: #f3e6c8; }
.ring-label { font-size: 10.5px; color: #9fc0ac; margin-top: 2px; }
.ring-legend { display: flex; flex-direction: column; gap: 8px; font-size: 12px; color: #c7dccd; }
.ring-legend i { display: inline-block; width: 8px; height: 8px; border-radius: 3px; margin-right: 6px; }
.ticket-list { margin-top: 10px; display: flex; flex-direction: column; }
.ticket-item { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 11px 4px; border-bottom: 1px dashed #eef2ee; cursor: pointer; }
.ticket-item:last-child { border-bottom: none; }
.ticket-item:hover .ticket-title { color: var(--lc-primary); }
.ticket-title { font-size: 13px; font-weight: 600; color: #2b3d31; }
.ticket-meta { font-size: 11px; color: #93a198; margin-top: 4px; }
.notice-row { display: flex; align-items: center; gap: 9px; padding: 9px 2px; border-bottom: 1px dashed #eef2ee; font-size: 13px; color: #3a4b40; cursor: pointer; }
.notice-row:last-child { border-bottom: none; }
.notice-row:hover .notice-title { color: var(--lc-primary); }
.notice-title { flex: 1; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.notice-time { font-size: 11.5px; color: #98a59c; }
@media (max-width: 1100px) {
  .stat-grid { grid-template-columns: repeat(2, 1fr); }
  .chart-grid { grid-template-columns: 1fr; }
  .two-col { grid-template-columns: 1fr; }
  .hero-right { display: none; }
}
</style>
