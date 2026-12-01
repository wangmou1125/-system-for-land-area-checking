<!-- 我的地块：农户查看本人名下地块并发起异议。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">我的地块</div>
        <div class="page-sub">查看本人承包耕地的确权信息、实测面积与历史核查记录</div>
      </div>
      <div class="page-actions">
        <el-button :icon="MapLocation" @click="$router.push('/map')">地图查看</el-button>
        <el-button type="primary" :icon="ChatDotRound" @click="openFeedback()">提交异议反馈</el-button>
      </div>
    </div>

    <div class="own-summary" v-loading="loading">
      <div class="os-block">
        <div class="os-label">承包地块</div>
        <div class="os-value">{{ list.length }} <span>块</span></div>
      </div>
      <div class="os-block">
        <div class="os-label">确权面积合计</div>
        <div class="os-value">{{ num(totalConfirm) }} <span>亩</span></div>
      </div>
      <div class="os-block">
        <div class="os-label">实测面积合计</div>
        <div class="os-value">{{ num(totalMeasured) }} <span>亩</span></div>
      </div>
      <div class="os-block">
        <div class="os-label">面积异常</div>
        <div class="os-value danger-text">{{ abnormalCount }} <span>块</span></div>
      </div>
      <div class="os-owner">
        <div class="avatar-lg">{{ (auth.user?.realName || '农').slice(0, 1) }}</div>
        <div>
          <div class="os-name">{{ auth.user?.realName }}</div>
          <div class="os-meta">{{ auth.user?.phone || '未登记电话' }} · {{ auth.user?.username }}</div>
        </div>
      </div>
    </div>

    <div v-loading="loading">
      <div v-if="!list.length && !loading" class="card">
        <el-empty description="暂无承包地块数据" />
      </div>
      <div class="plot-grid">
        <div v-for="p in list" :key="p.id" class="plot-card" :class="{ abnormal: p.areaStatus === 'ABNORMAL', overlap: p.overlapFlag === 1 }">
          <div class="pc-head">
            <div class="pc-code">{{ p.plotCode }}</div>
            <el-tag :type="statusMeta(p.areaStatus).type" size="small" effect="dark">{{ statusMeta(p.areaStatus).label }}</el-tag>
          </div>
          <div class="pc-body">
            <div class="pc-row"><span>村组</span><b>{{ p.villageGroup || '-' }}</b></div>
            <div class="pc-row"><span>地类</span><b>{{ p.landType || '-' }}</b></div>
            <div class="pc-row"><span>权属人</span><b>{{ p.ownerName || '-' }}</b></div>
            <div class="pc-row"><span>联系电话</span><b>{{ p.ownerPhone || '未登记' }}</b></div>
            <div class="pc-areas">
              <div class="pa-item">
                <span>确权面积</span>
                <b>{{ num(p.confirmArea) }}</b>
                <em>亩</em>
              </div>
              <div class="pa-item">
                <span>实测面积</span>
                <b>{{ p.measuredArea == null ? '待测' : num(p.measuredArea) }}</b>
                <em v-if="p.measuredArea != null">亩</em>
              </div>
              <div class="pa-item">
                <span>差异率</span>
                <b :class="rateClass(p.diffRate)">{{ p.diffRate == null ? '-' : rate(p.diffRate) }}</b>
              </div>
            </div>
            <div v-if="p.overlapFlag === 1" class="pc-overlap">
              重叠冲突：{{ p.overlapInfo || '该地块与其他地块存在空间重叠' }}
            </div>
            <div v-else-if="p.address" class="pc-address">位置：{{ p.address }}</div>
          </div>
          <div class="pc-foot">
            <el-button size="small" text type="primary" @click="openDetail(p)">查看确权档案</el-button>
            <el-button size="small" text @click="openFeedback(p)">反馈问题</el-button>
          </div>
        </div>
      </div>
    </div>

    <PlotDetailDrawer v-model="drawerOpen" :plot-id="activeId" @feedback="onDrawerFeedback" @changed="load" />
    <FeedbackDialog v-model="feedbackOpen" :plots="list" :plot-id="activeId" @saved="load" />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ChatDotRound, MapLocation } from '@element-plus/icons-vue'
import { api } from '../api'
import { auth } from '../store/auth'
import { areaStatus, num, rate, rateClass } from '../utils/format'
import PlotDetailDrawer from '../components/PlotDetailDrawer.vue'
import FeedbackDialog from '../components/FeedbackDialog.vue'

const loading = ref(false)
const list = ref([])
const drawerOpen = ref(false)
const feedbackOpen = ref(false)
const activeId = ref(null)

const totalConfirm = computed(() => list.value.reduce((s, p) => s + Number(p.confirmArea || 0), 0))
const totalMeasured = computed(() => list.value.reduce((s, p) => s + Number(p.measuredArea || 0), 0))
const abnormalCount = computed(() => list.value.filter((p) => p.areaStatus === 'ABNORMAL').length)

function statusMeta(s) {
  return areaStatus[s] || areaStatus.UNMEASURED
}

function openDetail(p) {
  activeId.value = p.id
  drawerOpen.value = true
}

function openFeedback(p) {
  activeId.value = p?.id || null
  feedbackOpen.value = true
}

function onDrawerFeedback(plot) {
  activeId.value = plot?.id || activeId.value
  drawerOpen.value = false
  feedbackOpen.value = true
}

async function load() {
  loading.value = true
  try {
    const page = await api.plotPage({ pageNum: 1, pageSize: 200 })
    list.value = page?.records || []
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.own-summary {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 16px 22px;
  margin-bottom: 18px;
  border-radius: 14px;
  background: linear-gradient(120deg, #1c4a30, #2f7a4d 58%, #3c8f5e);
  color: #fff;
  box-shadow: 0 12px 28px rgba(26, 70, 45, .18);
  flex-wrap: wrap;
}
.os-block {
  padding: 0 26px 0 0;
  margin-right: 18px;
  border-right: 1px solid rgba(255, 255, 255, .18);
  min-width: 118px;
}
.os-label { font-size: 12px; color: rgba(255, 255, 255, .68); }
.os-value { font-size: 24px; font-weight: 800; margin-top: 4px; letter-spacing: .5px; }
.os-value span { font-size: 12px; font-weight: 400; color: rgba(255, 255, 255, .7); }
.os-owner {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 12px;
}
.avatar-lg {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  font-size: 18px;
  font-weight: 800;
  color: #1c4a30;
  background: linear-gradient(135deg, #f2e4bd, #d8b66a);
}
.os-name { font-size: 15px; font-weight: 700; }
.os-meta { font-size: 11.5px; color: rgba(255, 255, 255, .68); margin-top: 3px; }
.plot-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(332px, 1fr));
  gap: 16px;
}
.plot-card {
  background: #fff;
  border-radius: 14px;
  border: 1px solid #e7eee9;
  overflow: hidden;
  transition: transform .18s, box-shadow .18s;
  box-shadow: 0 2px 8px rgba(26, 70, 45, .04);
}
.plot-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 14px 30px rgba(26, 70, 45, .12);
}
.plot-card.abnormal { border-color: #f0c7c4; }
.plot-card.overlap { border-color: #d9a3a0; }
.pc-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  background: linear-gradient(120deg, #f4f9f5, #eef6f0);
  border-bottom: 1px solid #eaf1ec;
}
.pc-code { font-size: 16px; font-weight: 800; color: #1c3527; letter-spacing: .6px; }
.pc-body { padding: 12px 16px 6px; }
.pc-row {
  display: flex;
  justify-content: space-between;
  font-size: 12.5px;
  padding: 4px 0;
}
.pc-row span { color: #7d8b81; }
.pc-row b { color: #2b3a31; font-weight: 600; }
.pc-areas {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  margin: 10px 0 8px;
  padding: 10px;
  background: #f7faf8;
  border-radius: 10px;
}
.pa-item { text-align: center; }
.pa-item span { display: block; font-size: 10.5px; color: #8a988e; }
.pa-item b { font-size: 16px; color: #1c3527; font-weight: 800; }
.pa-item em { font-style: normal; font-size: 10px; color: #8a988e; margin-left: 2px; }
.pc-overlap {
  margin-bottom: 8px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #fdecea;
  color: #b63a34;
  font-size: 11.5px;
  line-height: 1.5;
}
.pc-address {
  margin-bottom: 8px;
  font-size: 11.5px;
  color: #8a988e;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.pc-foot {
  display: flex;
  justify-content: space-between;
  padding: 6px 10px;
  border-top: 1px solid #f0f5f1;
  background: #fcfefd;
}
.danger-text { color: #d9534f !important; }
</style>
