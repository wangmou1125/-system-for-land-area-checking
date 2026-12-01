<!-- 操作日志：按模块与操作人查询审计记录。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">操作日志</div>
        <div class="page-sub">系统关键业务操作留痕，便于追溯核查过程</div>
      </div>
      <div class="page-actions">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="card filter-card">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" style="width: 230px" clearable placeholder="操作内容 / 操作人" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="模块">
          <el-select v-model="query.module" style="width: 160px" clearable filterable allow-create placeholder="全部模块">
            <el-option v-for="m in modules" :key="m" :label="m" :value="m" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="card">
      <el-table :data="rows" v-loading="loading" stripe border empty-text="暂无操作日志">
        <el-table-column label="时间" width="168">
          <template #default="{ row }">{{ dateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column prop="username" label="操作人" width="110" />
        <el-table-column label="模块" width="120">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.module || '-' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="action" label="操作内容" min-width="260" show-overflow-tooltip />
        <el-table-column prop="method" label="请求方式" width="96" align="center" />
        <el-table-column prop="ip" label="IP 地址" width="132" />
        <el-table-column label="耗时" width="88" align="right">
          <template #default="{ row }">{{ row.costTime == null ? '-' : row.costTime + ' ms' }}</template>
        </el-table-column>
        <el-table-column prop="params" label="备注" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.params || '-' }}</template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          background
          @size-change="load"
          @current-change="load"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { Refresh, RefreshLeft, Search } from '@element-plus/icons-vue'
import { api } from '../../api'
import { dateTime } from '../../utils/format'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 20, keyword: '', module: '' })
const modules = ['登录认证', '地块管理', '面积核查', '核查任务', '异议反馈', '用户管理', '系统配置', '通知公告', '个人中心', '行政区划', '数据字典']

async function load() {
  loading.value = true
  try {
    const page = await api.logs({ ...query })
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
  Object.assign(query, { pageNum: 1, keyword: '', module: '' })
  load()
}

onMounted(load)
</script>

<style scoped>
.filter-card { padding: 16px 18px 2px; margin-bottom: 16px; }
.filter-card :deep(.el-form-item) { margin-bottom: 14px; }
.pager { display: flex; justify-content: flex-end; padding: 16px 4px 4px; }
</style>
