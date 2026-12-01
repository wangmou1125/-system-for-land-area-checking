<!-- 通知公告：公告列表与详情。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">通知公告</div>
        <div class="page-sub">确权核查工作通知、政策文件与系统公告</div>
      </div>
      <div class="page-actions">
        <el-input v-model="keyword" style="width: 240px" clearable placeholder="搜索公告标题" :prefix-icon="Search" @keyup.enter="load" @clear="load" />
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>
    </div>

    <div v-loading="loading">
      <div v-if="!list.length && !loading" class="card">
        <el-empty description="暂无通知公告" />
      </div>
      <div class="notice-list">
        <div v-for="n in list" :key="n.id" class="notice-card" @click="open(n)">
          <div class="nc-left" :class="typeMeta(n.type).cls">
            <el-icon><Bell /></el-icon>
          </div>
          <div class="nc-main">
            <div class="nc-title">
              {{ n.title }}
              <el-tag :type="typeMeta(n.type).type" size="small" effect="plain">{{ typeMeta(n.type).label }}</el-tag>
              <el-tag v-if="n.status !== 1" type="info" size="small" effect="plain">草稿</el-tag>
            </div>
            <div class="nc-content">{{ plain(n.content) }}</div>
            <div class="nc-meta">
              <span>发布时间：{{ dateTime(n.publishTime || n.createTime) }}</span>
              <span class="read-more">查看全文</span>
            </div>
          </div>
        </div>
      </div>
    </div>

    <el-dialog v-model="openFlag" :title="current?.title" width="680px" :destroy-on-close="true">
      <template v-if="current">
        <div class="dialog-meta">
          <el-tag :type="typeMeta(current.type).type" size="small">{{ typeMeta(current.type).label }}</el-tag>
          <span>{{ dateTime(current.publishTime || current.createTime) }}</span>
        </div>
        <div class="dialog-content">{{ current.content }}</div>
      </template>
      <template #footer>
        <el-button type="primary" @click="openFlag = false">我知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { Bell, Refresh, Search } from '@element-plus/icons-vue'
import { api } from '../api'
import { dateTime, noticeType } from '../utils/format'

const loading = ref(false)
const keyword = ref('')
const list = ref([])
const openFlag = ref(false)
const current = ref(null)

function typeMeta(t) {
  const meta = noticeType[t] || { label: t || '通知', type: 'info' }
  return { ...meta, cls: meta.type }
}

function plain(html) {
  return String(html || '')
    .replace(/<[^>]+>/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 120)
}

async function load() {
  loading.value = true
  try {
    list.value = (await api.notices({ keyword: keyword.value })) || []
  } finally {
    loading.value = false
  }
}

function open(n) {
  current.value = n
  openFlag.value = true
}

onMounted(load)
</script>

<style scoped>
.notice-list { display: flex; flex-direction: column; gap: 12px; }
.notice-card {
  display: flex;
  gap: 16px;
  padding: 16px 20px;
  background: #fff;
  border: 1px solid #e7eee9;
  border-radius: 14px;
  cursor: pointer;
  transition: transform .16s, box-shadow .16s;
}
.notice-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 12px 26px rgba(26, 70, 45, .1);
}
.nc-left {
  width: 46px;
  height: 46px;
  flex: 0 0 46px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  font-size: 21px;
}
.nc-left.primary { background: #e8f3ec; color: #2f7a4d; }
.nc-left.warning { background: #fdf4e3; color: #d99b2b; }
.nc-left.success { background: #e9f6ee; color: #2f9e5d; }
.nc-left.info { background: #eef2f0; color: #6c7d72; }
.nc-main { flex: 1; min-width: 0; }
.nc-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
  font-weight: 700;
  color: #22362a;
}
.nc-content {
  margin-top: 6px;
  font-size: 12.5px;
  color: #6c7d72;
  line-height: 1.7;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.nc-meta {
  margin-top: 8px;
  display: flex;
  justify-content: space-between;
  font-size: 11.5px;
  color: #9aa89f;
}
.read-more { color: var(--lc-primary); font-weight: 600; }
.dialog-meta { display: flex; align-items: center; gap: 14px; font-size: 12px; color: #8a988e; margin-bottom: 12px; }
.dialog-content {
  white-space: pre-wrap;
  line-height: 2;
  color: #33473a;
  font-size: 13.5px;
  max-height: 52vh;
  overflow-y: auto;
  padding: 4px 2px;
}
</style>
