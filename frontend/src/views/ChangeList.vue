<!-- 变更留痕：面积/权属/图形变更的前后快照。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">变更留痕</div>
        <div class="page-sub">记录地块面积、权属、图形等信息变更前后的完整快照</div>
      </div>
    </div>

    <div class="card filter-card">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" style="width: 220px" clearable placeholder="地块编号 / 权属人" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="变更类型">
          <el-select v-model="query.changeType" style="width: 140px" clearable placeholder="全部类型">
            <el-option label="面积变更" value="AREA" />
            <el-option label="权属变更" value="OWNER" />
            <el-option label="图形变更" value="GEOM" />
            <el-option label="其他" value="OTHER" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="card">
      <el-table :data="rows" v-loading="loading" stripe border empty-text="暂无变更记录">
        <el-table-column label="变更时间" width="168">
          <template #default="{ row }">{{ dateTime(row.change.changeTime) }}</template>
        </el-table-column>
        <el-table-column prop="plotCode" label="地块编号" width="124" />
        <el-table-column prop="ownerName" label="权属人" width="100" />
        <el-table-column prop="villageGroup" label="村组" min-width="130" show-overflow-tooltip />
        <el-table-column label="变更类型" width="106" align="center">
          <template #default="{ row }">
            <el-tag :type="typeMeta(row.change.changeType).type" size="small">{{ typeMeta(row.change.changeType).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="change.reason" label="变更原因" min-width="220" show-overflow-tooltip />
        <el-table-column prop="operatorName" label="操作人" width="100" />
        <el-table-column label="操作" width="92" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDiff(row)">变更对比</el-button>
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

    <el-dialog v-model="diffOpen" title="变更前后对比" width="880px" :destroy-on-close="true">
      <template v-if="current">
        <div class="diff-meta">
          <span>地块：<b>{{ current.plotCode }}</b></span>
          <span>类型：{{ typeMeta(current.change.changeType).label }}</span>
          <span>时间：{{ dateTime(current.change.changeTime) }}</span>
          <span>操作人：{{ current.operatorName || '-' }}</span>
        </div>
        <div class="diff-grid">
          <div class="diff-pane before">
            <div class="pane-title">变更前</div>
            <pre>{{ pretty(current.change.beforeData) }}</pre>
          </div>
          <div class="diff-pane after">
            <div class="pane-title">变更后</div>
            <pre>{{ pretty(current.change.afterData) }}</pre>
          </div>
        </div>
        <div class="diff-reason">变更原因：{{ current.change.reason || '-' }}</div>
      </template>
      <template #footer>
        <el-button @click="diffOpen = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { RefreshLeft, Search } from '@element-plus/icons-vue'
import { api } from '../api'
import { changeType, dateTime } from '../utils/format'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', changeType: '' })
const diffOpen = ref(false)
const current = ref(null)

function typeMeta(t) {
  return changeType[t] || { label: t || '变更', type: 'info' }
}

function pretty(json) {
  if (!json) return '（无数据）'
  try {
    const obj = JSON.parse(json)
    if (obj.geom) obj.geom = '（几何坐标数据）'
    return JSON.stringify(obj, null, 2)
  } catch (e) {
    return String(json)
  }
}

async function load() {
  loading.value = true
  try {
    const page = await api.changePage({ ...query })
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
  Object.assign(query, { pageNum: 1, keyword: '', changeType: '' })
  load()
}

function openDiff(row) {
  current.value = row
  diffOpen.value = true
}

onMounted(load)
</script>

<style scoped>
.filter-card { padding: 16px 18px 2px; margin-bottom: 16px; }
.filter-card :deep(.el-form-item) { margin-bottom: 14px; }
.pager { display: flex; justify-content: flex-end; padding: 16px 4px 4px; }
.diff-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 26px;
  padding: 10px 14px;
  border-radius: 8px;
  background: #f5f8f5;
  font-size: 12.5px;
  color: #5d6f63;
}
.diff-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-top: 12px; }
.diff-pane {
  border: 1px solid #e6eee8;
  border-radius: 10px;
  overflow: hidden;
}
.diff-pane.before .pane-title { background: #fdf1f0; color: #b63a34; }
.diff-pane.after .pane-title { background: #eef7f1; color: #2f7a4d; }
.pane-title { padding: 8px 12px; font-size: 12.5px; font-weight: 700; }
.diff-pane pre {
  margin: 0;
  padding: 12px;
  max-height: 320px;
  overflow: auto;
  font-size: 11.5px;
  line-height: 1.7;
  color: #3c4f43;
  background: #fff;
  font-family: Consolas, Monaco, monospace;
}
.diff-reason {
  margin-top: 12px;
  padding: 10px 14px;
  border-radius: 8px;
  background: #fafcfb;
  border-left: 3px solid var(--lc-primary);
  font-size: 12.5px;
  color: #3c4f43;
}
</style>
