<!-- 异议工单：列表、详情、回复与办结。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">异议反馈</div>
        <div class="page-sub">{{ isFarmerRole ? '对本人地块确权信息、面积等存在异议时提交反馈工单' : '受理农户提出的地块信息、面积异议工单并跟踪办结' }}</div>
      </div>
      <div class="page-actions">
        <el-button v-if="isFarmerRole" type="primary" :icon="Plus" @click="openCreate">提交异议反馈</el-button>
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="card filter-card">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" style="width: 230px" clearable placeholder="工单编号 / 标题" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" style="width: 140px" clearable placeholder="全部状态">
            <el-option label="待受理" value="PENDING" />
            <el-option label="处理中" value="PROCESSING" />
            <el-option label="已办结" value="DONE" />
            <el-option label="已驳回" value="REJECTED" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="card">
      <el-table :data="rows" v-loading="loading" stripe border empty-text="暂无反馈工单">
        <el-table-column prop="ticket.ticketCode" label="工单编号" width="168" />
        <el-table-column prop="ticket.title" label="反馈标题" min-width="190" show-overflow-tooltip />
        <el-table-column label="地块 / 权属人" min-width="140">
          <template #default="{ row }">
            <div class="two-line">
              <b>{{ row.plotCode || '-' }}</b>
              <span>{{ row.ownerName || row.farmerName || '-' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="ticket.contactPhone" label="联系电话" width="124" />
        <el-table-column label="状态" width="96" align="center">
          <template #default="{ row }">
            <el-tag :type="statusMeta(row.ticket.status).type" size="small">{{ statusMeta(row.ticket.status).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="handlerName" label="处理人" width="96">
          <template #default="{ row }">{{ row.handlerName || '-' }}</template>
        </el-table-column>
        <el-table-column label="回复数" width="80" align="center">
          <template #default="{ row }">{{ row.replyCount }}</template>
        </el-table-column>
        <el-table-column label="提交时间" width="165">
          <template #default="{ row }">{{ dateTime(row.ticket.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="112" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row.ticket.id)">
              {{ isFarmerRole || row.ticket.status === 'DONE' || row.ticket.status === 'REJECTED' ? '查看' : '受理' }}
            </el-button>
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

    <el-dialog v-model="detailOpen" title="反馈工单详情" width="720px" :destroy-on-close="true">
      <template v-if="detail">
        <div class="ticket-head">
          <div>
            <div class="ticket-title">{{ detail.ticket.title }}</div>
            <div class="ticket-code">{{ detail.ticket.ticketCode }} · {{ dateTime(detail.ticket.createTime) }}</div>
          </div>
          <el-tag :type="statusMeta(detail.ticket.status).type" effect="dark">{{ statusMeta(detail.ticket.status).label }}</el-tag>
        </div>
        <div class="ticket-meta">
          <span>地块：{{ detail.plot?.plotCode || '-' }}（{{ detail.plot?.ownerName || '-' }}）</span>
          <span>村组：{{ detail.plot?.villageGroup || '-' }}</span>
          <span>联系电话：{{ detail.ticket.contactPhone || '-' }}</span>
          <span>确权面积：{{ area(detail.plot?.confirmArea) }}</span>
        </div>
        <div class="ticket-content">{{ detail.ticket.content }}</div>
        <div v-if="imageList.length" class="ticket-images">
          <el-image
            v-for="(img, idx) in imageList"
            :key="idx"
            :src="img"
            :preview-src-list="imageList"
            :initial-index="idx"
            fit="cover"
            class="ticket-img"
          />
        </div>
        <div v-if="detail.ticket.handleResult" class="handle-result">
          <b>处理结果：</b>{{ detail.ticket.handleResult }}
          <span class="handle-time">{{ dateTime(detail.ticket.handleTime) }}</span>
        </div>

        <div class="sub-title">沟通记录</div>
        <div v-if="!detail.replies?.length" class="no-reply">暂无回复记录</div>
        <div v-for="r in detail.replies" :key="r.id" class="reply-item">
          <div class="reply-head">
            <span class="reply-user">{{ r.userName }}</span>
            <span class="reply-time">{{ dateTime(r.createTime) }}</span>
          </div>
          <div class="reply-content">{{ r.content }}</div>
        </div>

        <template v-if="!isFarmerRole && detail.ticket.status !== 'DONE' && detail.ticket.status !== 'REJECTED'">
          <div class="sub-title">回复农户</div>
          <el-input v-model="replyContent" type="textarea" :rows="3" maxlength="300" show-word-limit placeholder="填写回复内容，回复后工单进入处理中状态" />
          <div class="reply-actions">
            <el-button type="primary" :loading="replying" @click="doReply">发送回复</el-button>
          </div>
          <div class="sub-title">办结工单</div>
          <el-input v-model="handleResult" type="textarea" :rows="3" maxlength="300" show-word-limit placeholder="填写处理结果说明（办结或驳回必填）" />
          <div class="reply-actions">
            <el-button type="success" :loading="handling" @click="doHandle('DONE')">办结工单</el-button>
            <el-button type="danger" plain :loading="handling" @click="doHandle('REJECTED')">驳回工单</el-button>
          </div>
        </template>
      </template>
      <template #footer>
        <el-button @click="detailOpen = false">关闭</el-button>
      </template>
    </el-dialog>

    <FeedbackDialog v-model="createOpen" :plots="myPlots" @saved="load" />
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, RefreshLeft, Search } from '@element-plus/icons-vue'
import { api } from '../api'
import { isFarmer } from '../store/auth'
import { area, dateTime, ticketStatus } from '../utils/format'
import FeedbackDialog from '../components/FeedbackDialog.vue'

const isFarmerRole = computed(() => isFarmer())
const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: '' })

const createOpen = ref(false)
const myPlots = ref([])
const detailOpen = ref(false)
const detail = ref(null)
const replyContent = ref('')
const handleResult = ref('')
const replying = ref(false)
const handling = ref(false)

const imageList = computed(() => {
  const imgs = detail.value?.ticket?.images
  if (!imgs) return []
  return String(imgs).split(',').filter(Boolean).map((s) => (s.startsWith('http') || s.startsWith('/') ? s : '/' + s))
})

function statusMeta(s) {
  return ticketStatus[s] || { label: s || '-', type: 'info' }
}

async function load() {
  loading.value = true
  try {
    const page = await api.feedbackPage({ ...query })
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
  if (!myPlots.value.length) {
    const page = await api.plotPage({ pageNum: 1, pageSize: 200 })
    myPlots.value = page?.records || []
  }
  createOpen.value = true
}

async function openDetail(id) {
  detail.value = await api.feedbackDetail(id)
  replyContent.value = ''
  handleResult.value = ''
  detailOpen.value = true
}

async function doReply() {
  if (!replyContent.value.trim()) return ElMessage.warning('请填写回复内容')
  replying.value = true
  try {
    await api.feedbackReply(detail.value.ticket.id, replyContent.value.trim())
    ElMessage.success('回复已发送')
    await openDetail(detail.value.ticket.id)
    load()
  } finally {
    replying.value = false
  }
}

async function doHandle(status) {
  if (!handleResult.value.trim()) return ElMessage.warning('请填写处理结果')
  const label = status === 'DONE' ? '办结' : '驳回'
  try {
    await ElMessageBox.confirm(`确定${label}该工单吗？`, `${label}确认`, { type: 'warning' })
  } catch (e) { return }
  handling.value = true
  try {
    await api.feedbackHandle(detail.value.ticket.id, { status, result: handleResult.value.trim() })
    ElMessage.success(`工单已${label}`)
    detailOpen.value = false
    load()
  } finally {
    handling.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.filter-card { padding: 16px 18px 2px; margin-bottom: 16px; }
.filter-card :deep(.el-form-item) { margin-bottom: 14px; }
.two-line b { display: block; font-size: 13px; color: #22362a; }
.two-line span { display: block; font-size: 11.5px; color: #8a988e; margin-top: 2px; }
.pager { display: flex; justify-content: flex-end; padding: 16px 4px 4px; }
.ticket-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid #eef4f0;
}
.ticket-title { font-size: 16px; font-weight: 800; color: #1c3527; }
.ticket-code { font-size: 12px; color: #8a988e; margin-top: 5px; }
.ticket-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 22px;
  padding: 12px 0;
  font-size: 12.5px;
  color: #5d6f63;
}
.ticket-content {
  padding: 12px 14px;
  border-radius: 10px;
  background: #f7faf8;
  color: #33473a;
  font-size: 13px;
  line-height: 1.75;
  white-space: pre-wrap;
}
.ticket-images { display: flex; gap: 8px; margin-top: 10px; flex-wrap: wrap; }
.ticket-img { width: 88px; height: 88px; border-radius: 8px; border: 1px solid #e6eee8; }
.handle-result {
  margin-top: 12px;
  padding: 10px 14px;
  border-radius: 8px;
  background: #eef7f1;
  color: #2f7a4d;
  font-size: 12.5px;
}
.handle-time { margin-left: 10px; color: #8a988e; font-size: 11.5px; }
.sub-title { margin: 18px 0 10px; font-size: 13.5px; font-weight: 700; color: #22362a; }
.no-reply { font-size: 12.5px; color: #9aa89f; padding: 6px 0 10px; }
.reply-item {
  padding: 10px 14px;
  border-left: 3px solid #cfe3d7;
  background: #fafcfb;
  border-radius: 0 8px 8px 0;
  margin-bottom: 8px;
}
.reply-head { display: flex; justify-content: space-between; font-size: 12px; }
.reply-user { font-weight: 700; color: #2f7a4d; }
.reply-time { color: #93a197; }
.reply-content { margin-top: 5px; font-size: 12.5px; color: #3c4f43; line-height: 1.7; white-space: pre-wrap; }
.reply-actions { display: flex; gap: 10px; margin-top: 10px; }
</style>
