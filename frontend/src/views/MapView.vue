<!-- 地块一张图：离线卫星底图、按状态着色、悬停提示与详情抽屉。 -->
<template>
  <div class="map-page">
    <div ref="mapEl" class="map-canvas"></div>

    <div class="map-toolbar">
      <div class="tb-title">
        <span class="tb-dot"></span>
        <div>
          <div class="tb-name">耕地确权一张图</div>
          <div class="tb-sub">离线卫星影像 · 当前结果统计 · 悬停地块查看权属信息</div>
        </div>
      </div>
      <div class="tb-filters">
        <el-select v-model="filters.status" size="small" style="width: 118px" @change="render">
          <el-option label="全部状态" value="ALL" />
          <el-option label="面积一致" value="NORMAL" />
          <el-option label="面积异常" value="ABNORMAL" />
          <el-option label="待实测" value="UNMEASURED" />
        </el-select>
        <el-select v-model="filters.village" size="small" style="width: 150px" clearable placeholder="全部村组" @change="render">
          <el-option v-for="v in villages" :key="v" :label="v" :value="v" />
        </el-select>
        <el-input v-model="filters.keyword" size="small" style="width: 178px" clearable placeholder="编号 / 权属人 / 电话" :prefix-icon="Search" @input="onKeywordInput" />
        <el-checkbox v-model="filters.onlyOverlap" size="small" @change="render">仅看重叠</el-checkbox>
      </div>
      <div class="tb-actions">
        <el-button v-if="isStaff" size="small" :icon="Document" :loading="reporting" @click="printReport">核查报告</el-button>
        <el-button v-if="isStaff" size="small" :loading="detecting" @click="doDetect">重叠检测</el-button>
        <el-button size="small" :icon="Refresh" circle @click="load" />
      </div>
    </div>

    <div class="map-stats">
      <div class="ms-item"><span class="dot normal"></span>一致 <b>{{ counts.NORMAL }}</b></div>
      <div class="ms-item"><span class="dot abnormal"></span>异常 <b>{{ counts.ABNORMAL }}</b></div>
      <div class="ms-item"><span class="dot unmeasured"></span>待实测 <b>{{ counts.UNMEASURED }}</b></div>
      <div class="ms-item"><span class="dot overlap"></span>重叠 <b>{{ counts.overlap }}</b></div>
    </div>

    <div class="map-legend">
      <div class="lg-title">图例</div>
      <div class="lg-row"><span class="lg-swatch s-normal"></span>面积一致</div>
      <div class="lg-row"><span class="lg-swatch s-abnormal"></span>面积异常</div>
      <div class="lg-row"><span class="lg-swatch s-unmeasured"></span>待实测</div>
      <div class="lg-row"><span class="lg-swatch s-overlap"></span>重叠冲突地块</div>
      <div class="lg-tip">单击地块打开详情，悬停显示权属信息</div>
    </div>

    <div v-if="loading" class="map-loading" v-loading="true" element-loading-text="正在加载地块数据"></div>
    <div v-if="!loading && !allPlots.length" class="map-empty">
      <el-empty description="暂无可展示的地块" />
    </div>

    <PlotDetailDrawer
      v-model="drawerOpen"
      :plot-id="activePlotId"
      @edit="openEdit"
      @verify="openVerify"
      @feedback="openFeedback"
      @changed="load"
    />
    <PlotFormDialog v-model="formOpen" :plot-id="editId" @saved="onSaved" />
    <VerifyDialog v-model="verifyOpen" :plot="verifyPlot" @saved="onSaved" />
    <FeedbackDialog v-model="feedbackOpen" :plots="allPlots" :plot-id="activePlotId" @saved="onSaved" />
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Document, Refresh, Search } from '@element-plus/icons-vue'
import L from 'leaflet'
import { api } from '../api'
import { isAdmin, isFarmer, isInspector } from '../store/auth'
import { areaStatus, num, rate } from '../utils/format'
import { bboxOfPlots, geometryToPolygons, simplifyRing } from '../utils/geo'
import PlotDetailDrawer from '../components/PlotDetailDrawer.vue'
import PlotFormDialog from '../components/PlotFormDialog.vue'
import VerifyDialog from '../components/VerifyDialog.vue'
import FeedbackDialog from '../components/FeedbackDialog.vue'

const isStaff = computed(() => isAdmin() || isInspector())
const mapEl = ref(null)
const loading = ref(false)
const detecting = ref(false)
const reporting = ref(false)
const allPlots = ref([])
const villages = ref([])
const filters = reactive({ status: 'ALL', village: '', keyword: '', onlyOverlap: false })
const drawerOpen = ref(false)
const activePlotId = ref(null)
const formOpen = ref(false)
const editId = ref(null)
const verifyOpen = ref(false)
const verifyPlot = ref(null)
const feedbackOpen = ref(false)

let map = null
let layerGroup = null
let selectedLayer = null
const layerById = new Map()

const counts = computed(() => {
  const c = { NORMAL: 0, ABNORMAL: 0, UNMEASURED: 0, overlap: 0 }
  for (const p of filteredPlots.value) {
    if (c[p.areaStatus] !== undefined) c[p.areaStatus]++
    if (p.overlapFlag === 1) c.overlap++
  }
  return c
})

const filteredPlots = computed(() => {
  const kw = filters.keyword.trim().toLowerCase()
  return allPlots.value.filter((p) => {
    if (filters.status !== 'ALL' && p.areaStatus !== filters.status) return false
    if (filters.village && p.villageGroup !== filters.village) return false
    if (filters.onlyOverlap && p.overlapFlag !== 1) return false
    if (kw) {
      const hay = `${p.plotCode || ''} ${p.ownerName || ''} ${p.ownerPhone || ''} ${p.villageGroup || ''}`.toLowerCase()
      if (!hay.includes(kw)) return false
    }
    return true
  })
})

function baseStyle(plot) {
  const color = areaStatus[plot.areaStatus]?.color || '#d99b2b'
  return {
    color: plot.overlapFlag === 1 ? '#a52a2a' : '#ffffff',
    weight: plot.overlapFlag === 1 ? 2.2 : 1.2,
    dashArray: plot.overlapFlag === 1 ? '6 4' : null,
    fillColor: color,
    fillOpacity: plot.overlapFlag === 1 ? 0.5 : 0.36,
    opacity: 0.95
  }
}

function esc(v) {
  return String(v ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

function tipHtml(p) {
  const meta = areaStatus[p.areaStatus] || areaStatus.UNMEASURED
  const phone = p.ownerPhone || '未登记'
  const rateText = p.diffRate === null || p.diffRate === undefined ? '-' : rate(p.diffRate)
  const alert = p.overlapFlag === 1
    ? `<div class="plot-tip-alert">重叠冲突：${esc(p.overlapInfo || '该地块与其他地块存在空间重叠')}</div>`
    : ''
  return `<div class="plot-tip-card">
    <div class="plot-tip-head" style="background:${meta.color}">
      <span class="code">${esc(p.plotCode)}</span>
      <span class="badge">${esc(meta.label)}</span>
    </div>
    <div class="plot-tip-body">
      <div class="plot-tip-row"><span class="k">权属人</span><span class="v">${esc(p.ownerName || '-')}</span></div>
      <div class="plot-tip-row"><span class="k">联系电话</span><span class="v">${esc(phone)}</span></div>
      <div class="plot-tip-row"><span class="k">村组</span><span class="v">${esc(p.villageGroup || '-')}</span></div>
      <div class="plot-tip-row"><span class="k">地类</span><span class="v">${esc(p.landType || '-')}</span></div>
      <div class="plot-tip-row"><span class="k">确权面积</span><span class="v">${num(p.confirmArea)} 亩</span></div>
      <div class="plot-tip-row"><span class="k">实测面积</span><span class="v">${p.measuredArea == null ? '待实测' : num(p.measuredArea) + ' 亩'}</span></div>
      <div class="plot-tip-row"><span class="k">差异率</span><span class="v" style="color:${meta.color}">${rateText}</span></div>
    </div>
    ${alert}
    <div class="plot-tip-foot">单击查看详情 · 面积单位：亩</div>
  </div>`
}

function eachLayer(plot, layer) {
  layer.on({
    mouseover: () => {
      if (layer === selectedLayer) return
      layer.setStyle({ weight: 3.5, color: '#f5e6b8', fillOpacity: 0.62 })
      layer.bringToFront()
    },
    mouseout: () => {
      if (layer === selectedLayer) return
      layer.setStyle(baseStyle(plot))
    },
    click: () => {
      if (selectedLayer && selectedLayer !== layer) {
        const prev = selectedLayer.__plot
        if (prev) selectedLayer.setStyle(baseStyle(prev))
      }
      selectedLayer = layer
      layer.setStyle({ weight: 4, color: '#f0c35a', fillOpacity: 0.66 })
      layer.bringToFront()
      activePlotId.value = plot.id
      drawerOpen.value = true
    }
  })
  layer.bindTooltip(tipHtml(plot), {
    sticky: true,
    direction: 'top',
    offset: [0, -10],
    opacity: 1,
    className: 'plot-tip'
  })
  layer.on('tooltipopen', () => {
    if (layer === selectedLayer) layer.setStyle({ weight: 4, color: '#f0c35a', fillOpacity: 0.66 })
  })
}

function render() {
  if (!map || !layerGroup) return
  layerGroup.clearLayers()
  layerById.clear()
  selectedLayer = null
  const zoom = map.getZoom()
  // 缩放级别较低时适当抽稀，减少 Canvas 绘制顶点
  const tolerance = zoom >= 17 ? 0 : zoom >= 16 ? 0.000015 : zoom >= 15 ? 0.00004 : 0.00008
  for (const plot of filteredPlots.value) {
    for (const polygon of geometryToPolygons(plot.geometry)) {
      const latlngs = polygon
        .map((ring) => {
          const displayRing = tolerance > 0 ? simplifyRing(ring, tolerance) : ring
          const safeRing = displayRing && displayRing.length >= 3 ? displayRing : ring
          return safeRing.map(([lng, lat]) => [lat, lng])
        })
        .filter((ring) => ring.length >= 3)
      if (!latlngs.length) continue
      const layer = L.polygon(latlngs, baseStyle(plot))
      layer.__plot = plot
      eachLayer(plot, layer)
      layerGroup.addLayer(layer)
      if (!layerById.has(plot.id)) layerById.set(plot.id, layer)
    }
  }
}

async function load() {
  if (!map) return
  loading.value = true
  try {
    const keyword = filters.keyword.trim()
    let params
    if (!keyword && map.__fitted) {
      // 首次加载全量并 fitBounds；之后无关键字时按当前视口加载
      const bounds = map.getBounds().pad(0.25)
      params = {
        minLng: bounds.getWest(),
        minLat: bounds.getSouth(),
        maxLng: bounds.getEast(),
        maxLat: bounds.getNorth()
      }
    }
    const [plots, vs] = await Promise.all([
      api.plotMap(params),
      villages.value.length ? Promise.resolve(villages.value) : api.villages()
    ])
    allPlots.value = plots || []
    villages.value = vs || []
    render()
    if (!map.__fitted) {
      map.__fitted = true
      const bbox = bboxOfPlots(allPlots.value)
      if (bbox) map.fitBounds(bbox, { padding: [30, 30] })
    }
  } finally {
    loading.value = false
  }
}

/**
 * 生成村级核查报告：抓取当前地图视口，拼装 A4 打印页，浏览器可直接另存为 PDF。
 */
function escapeHtml(v) {
  return String(v ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

function reportHtml(data, image) {
  const d = data || {}
  const overview = [
    ['地块总数', d.plotCount ?? 0],
    ['确权面积合计(亩)', d.totalConfirmArea ?? 0],
    ['实测面积合计(亩)', d.totalMeasuredArea ?? 0],
    ['面积一致 / 异常 / 待实测', `${d.normalCount ?? 0} / ${d.abnormalCount ?? 0} / ${d.unmeasuredCount ?? 0}`],
    ['重叠冲突地块', d.overlapCount ?? 0],
    ['核查记录 / 异常记录', `${d.recordCount ?? 0} / ${d.abnormalRecordCount ?? 0}`]
  ].map(([k, v]) => '<tr><th>' + escapeHtml(k) + '</th><td>' + escapeHtml(v) + '</td></tr>').join('')
  const top = (d.topAbnormal || []).map((p) => '<tr><td>' + escapeHtml(p.plotCode) + '</td><td>'
    + escapeHtml(p.ownerName) + '</td><td>' + escapeHtml(p.villageGroup) + '</td><td>'
    + escapeHtml(p.confirmArea) + '</td><td>' + escapeHtml(p.measuredArea) + '</td><td>'
    + escapeHtml(p.diffRate) + '%</td></tr>').join('')
  return [
    '<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8"><title>耕地确权核查报告</title>',
    '<style>',
    '@page{size:A4;margin:12mm}',
    'body{font-family:"SimSun","Microsoft YaHei",serif;color:#1f2d24;margin:0}',
    'h1{font-size:22px;text-align:center;margin:0 0 6px}',
    '.sub{text-align:center;color:#666;font-size:12px;margin-bottom:18px}',
    'h2{font-size:15px;border-left:4px solid #2f7a4d;padding-left:8px;margin:18px 0 8px}',
    'table{width:100%;border-collapse:collapse;font-size:12px}',
    'th,td{border:1px solid #999;padding:5px 8px;text-align:left}',
    'th{background:#eef5f0;width:34%}',
    'img{width:100%;border:1px solid #999;margin-top:6px}',
    '.note{color:#888;font-size:11px;margin-top:4px}',
    '.sign{margin-top:28px;text-align:right;font-size:12px;line-height:2}',
    '</style></head><body>',
    '<h1>耕地确权核查报告</h1>',
    '<div class="sub">' + escapeHtml(d.village || '全部村组') + ' · 生成时间 ' + escapeHtml(d.generatedAt || '') + '</div>',
    '<h2>一、核查概况</h2><table>' + overview + '</table>',
    '<h2>二、重点异常地块</h2>',
    top
      ? '<table><tr><th>地块编号</th><th>权属人</th><th>村组</th><th>确权(亩)</th><th>实测(亩)</th><th>差异率</th></tr>' + top + '</table>'
      : '<p class="note">本村组暂无面积异常地块。</p>',
    '<h2>三、核查地图</h2>',
    '<img src="' + image + '" alt="核查地图">',
    '<div class="note">注：地图为当前视口截图，仅用于报告示意。</div>',
    '<div class="sign">核查单位：____________________<br>核查人：____________________<br>日期：______年____月____日</div>',
    '</body></html>'
  ].join('')
}

async function printReport() {
  if (!map || !mapEl.value) return
  // 先打开窗口，避免 await 之后被浏览器拦截
  const win = window.open('', '_blank')
  if (!win) {
    ElMessage.warning('浏览器拦截了报告窗口，请允许弹窗后重试')
    return
  }
  win.document.write('<p style="font-family:sans-serif;padding:24px">正在生成核查报告，请稍候…</p>')
  reporting.value = true
  try {
    const [data, mod] = await Promise.all([
      api.villageReport({ village: filters.village || undefined }),
      import('html2canvas')
    ])
    const html2canvas = mod.default || mod
    const canvas = await html2canvas(mapEl.value, {
      useCORS: true,
      backgroundColor: '#ffffff',
      scale: 1,
      logging: false
    })
    const image = canvas.toDataURL('image/png')
    win.document.open()
    win.document.write(reportHtml(data, image))
    win.document.close()
    setTimeout(() => { win.focus(); win.print() }, 700)
  } catch (e) {
    win.close()
    ElMessage.error(e.message || '生成报告失败')
  } finally {
    reporting.value = false
  }
}

async function doDetect() {
  detecting.value = true
  try {
    const pairs = await api.detectOverlaps()
    const list = pairs || []
    if (list.length) {
      ElMessage.warning(`检测到 ${list.length} 组地块重叠，已在地图中以红色虚线标记`)
    } else {
      ElMessage.success('未检测到地块重叠')
    }
    map && (map.__fitted = false)
    await load()
  } finally {
    detecting.value = false
  }
}

function openEdit(plot) {
  editId.value = plot?.id || activePlotId.value
  formOpen.value = true
}

function openVerify(plot) {
  verifyPlot.value = plot || allPlots.value.find((p) => p.id === activePlotId.value) || null
  verifyOpen.value = true
}

function openFeedback() {
  feedbackOpen.value = true
}

function onSaved() {
  load()
}

function initMap() {
  map = L.map(mapEl.value, {
    zoomControl: false,
    minZoom: 13,
    maxZoom: 18,
    attributionControl: false,
    preferCanvas: true,
    maxBounds: L.latLngBounds([42.2545, 121.164], [42.2915, 121.216]),
    maxBoundsViscosity: 1.0
  }).setView([42.273, 121.19], 14)

  L.tileLayer('/tiles/{z}/{x}/{y}.jpg?v=amap2', {
    minZoom: 13,
    maxZoom: 18,
    noWrap: true
  }).addTo(map)

  L.control.zoom({ position: 'topright' }).addTo(map)
  L.control.attribution({ position: 'bottomright', prefix: false })
    .addAttribution('离线缓存影像底图 · 耕地确权核查系统')
    .addTo(map)
  layerGroup = L.layerGroup().addTo(map)
  map.on('moveend', onMapMove)
  map.on('zoomend', () => {
    if (filters.keyword.trim()) render()
  })
  map.on('click', () => {
    if (selectedLayer && selectedLayer.__plot) {
      selectedLayer.setStyle(baseStyle(selectedLayer.__plot))
      selectedLayer = null
    }
  })
}

let resizeHandler = null
let keywordTimer = null
let moveTimer = null

function onMapMove() {
  if (filters.keyword.trim()) return
  clearTimeout(moveTimer)
  moveTimer = setTimeout(() => {
    if (!loading.value) load()
  }, 300)
}

// 关键字输入防抖，避免每次按键都重绘整张地图
function onKeywordInput() {
  clearTimeout(keywordTimer)
  keywordTimer = setTimeout(() => load(), 250)
}

onMounted(async () => {
  await nextTick()
  initMap()
  resizeHandler = () => map && map.invalidateSize()
  window.addEventListener('resize', resizeHandler)
  await load()
})

onBeforeUnmount(() => {
  clearTimeout(keywordTimer)
  clearTimeout(moveTimer)
  window.removeEventListener('resize', resizeHandler)
  if (map) {
    map.remove()
    map = null
  }
})
</script>

<style scoped>
.map-page {
  position: relative;
  height: calc(100vh - 64px);
  overflow: hidden;
  background: #dbe5dc;
}
.map-canvas {
  position: absolute;
  inset: 0;
}
.map-toolbar {
  position: absolute;
  z-index: 620;
  top: 16px;
  left: 18px;
  right: 18px;
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 10px 14px;
  border-radius: 14px;
  background: rgba(255, 255, 255, .94);
  border: 1px solid rgba(31, 84, 55, .1);
  box-shadow: 0 10px 30px rgba(17, 48, 31, .16);
  backdrop-filter: blur(8px);
  flex-wrap: wrap;
}
.tb-title {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-right: auto;
}
.tb-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--lc-primary);
  box-shadow: 0 0 0 4px rgba(47, 122, 77, .16);
}
.tb-name {
  font-size: 15px;
  font-weight: 800;
  color: #1c3527;
  letter-spacing: .5px;
}
.tb-sub {
  font-size: 11px;
  color: #7d8b81;
  margin-top: 2px;
}
.tb-filters {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.tb-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}
.map-stats {
  position: absolute;
  z-index: 600;
  top: 92px;
  left: 18px;
  display: flex;
  gap: 8px;
  padding: 8px 12px;
  border-radius: 12px;
  background: rgba(255, 255, 255, .9);
  box-shadow: 0 6px 18px rgba(17, 48, 31, .12);
  font-size: 12px;
  color: #52655a;
  backdrop-filter: blur(6px);
}
.ms-item {
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 0 6px;
  border-right: 1px solid #e9efea;
}
.ms-item:last-child { border-right: none; }
.ms-item b { color: #1c3527; font-size: 13px; }
.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}
.dot.normal { background: #2f9e5d; }
.dot.abnormal { background: #d9534f; }
.dot.unmeasured { background: #d99b2b; }
.dot.overlap {
  background: transparent;
  border: 2px dashed #a52a2a;
  width: 9px;
  height: 9px;
}
.map-legend {
  position: absolute;
  z-index: 600;
  left: 18px;
  bottom: 22px;
  width: 178px;
  padding: 12px 14px;
  border-radius: 12px;
  background: rgba(255, 255, 255, .94);
  box-shadow: 0 10px 26px rgba(17, 48, 31, .16);
  font-size: 12px;
  color: #3c4f43;
  backdrop-filter: blur(6px);
}
.lg-title {
  font-weight: 800;
  color: #1c3527;
  margin-bottom: 8px;
  font-size: 12.5px;
}
.lg-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 3px 0;
}
.lg-swatch {
  width: 18px;
  height: 10px;
  border-radius: 3px;
  display: inline-block;
}
.s-normal { background: rgba(47, 158, 93, .5); border: 1px solid #fff; }
.s-abnormal { background: rgba(217, 83, 79, .5); border: 1px solid #fff; }
.s-unmeasured { background: rgba(217, 155, 43, .5); border: 1px solid #fff; }
.s-overlap { background: rgba(165, 42, 42, .35); border: 2px dashed #a52a2a; }
.lg-tip {
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px dashed #e2ebe4;
  color: #8a988e;
  font-size: 10.5px;
  line-height: 1.6;
}
.map-loading {
  position: absolute;
  inset: 0;
  z-index: 500;
}
.map-empty {
  position: absolute;
  z-index: 610;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  background: rgba(255, 255, 255, .9);
  border-radius: 14px;
  padding: 4px 30px;
}
:deep(.leaflet-control-attribution) {
  background: rgba(255, 255, 255, .7);
  font-size: 10px;
  color: #6c7d72;
}
</style>
