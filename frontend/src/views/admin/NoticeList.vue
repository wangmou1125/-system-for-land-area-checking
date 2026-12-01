<!-- 公告管理：公告发布、编辑与删除。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">公告管理</div>
        <div class="page-sub">发布确权核查工作通知、政策文件与系统公告</div>
      </div>
      <div class="page-actions">
        <el-button type="primary" :icon="Plus" @click="openCreate">发布公告</el-button>
      </div>
    </div>

    <div class="card filter-card">
      <el-form inline @submit.prevent>
        <el-form-item label="标题">
          <el-input v-model="query.keyword" style="width: 240px" clearable placeholder="搜索公告标题" @keyup.enter="search" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="card">
      <el-table :data="rows" v-loading="loading" stripe border empty-text="暂无公告">
        <el-table-column prop="title" label="公告标题" min-width="230" show-overflow-tooltip />
        <el-table-column label="类型" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="typeMeta(row.type).type" size="small">{{ typeMeta(row.type).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="94" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '已发布' : '草稿' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="发布时间" width="168">
          <template #default="{ row }">{{ dateTime(row.publishTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" size="small" @click="toggle(row)">{{ row.status === 1 ? '下架' : '发布' }}</el-button>
            <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          layout="total, prev, pager, next"
          background
          @current-change="load"
        />
      </div>
    </div>

    <el-dialog v-model="formOpen" :title="editing ? '编辑公告' : '发布公告'" width="680px" :destroy-on-close="true">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="80" show-word-limit />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="类型">
              <el-select v-model="form.type" style="width: 100%">
                <el-option label="通知" value="NOTICE" />
                <el-option label="政策" value="POLICY" />
                <el-option label="工作" value="WORK" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-radio-group v-model="form.status">
                <el-radio :value="1">立即发布</el-radio>
                <el-radio :value="0">保存草稿</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="正文" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="8" maxlength="2000" show-word-limit placeholder="填写公告正文" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, RefreshLeft, Search } from '@element-plus/icons-vue'
import { api } from '../../api'
import { dateTime, noticeType } from '../../utils/format'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '' })
const formOpen = ref(false)
const editing = ref(false)
const formRef = ref()
const saving = ref(false)
const form = reactive({ id: null, title: '', type: 'NOTICE', content: '', status: 1 })
const rules = {
  title: [{ required: true, message: '请填写公告标题', trigger: 'blur' }],
  content: [{ required: true, message: '请填写公告正文', trigger: 'blur' }]
}

function typeMeta(t) {
  return noticeType[t] || { label: t || '通知', type: 'info' }
}

async function load() {
  loading.value = true
  try {
    const page = await api.noticePage({ ...query })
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
  Object.assign(query, { pageNum: 1, keyword: '' })
  load()
}

function openCreate() {
  editing.value = false
  Object.assign(form, { id: null, title: '', type: 'NOTICE', content: '', status: 1 })
  formOpen.value = true
}

function openEdit(row) {
  editing.value = true
  Object.assign(form, { id: row.id, title: row.title, type: row.type, content: row.content, status: row.status })
  formOpen.value = true
}

async function submit() {
  await formRef.value.validate()
  saving.value = true
  try {
    if (editing.value) {
      await api.noticeUpdate(form.id, { ...form })
      ElMessage.success('公告已更新')
    } else {
      await api.noticeCreate({ ...form })
      ElMessage.success(form.status === 1 ? '公告已发布' : '公告已保存为草稿')
    }
    formOpen.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggle(row) {
  const status = row.status === 1 ? 0 : 1
  await api.noticeUpdate(row.id, { status })
  ElMessage.success(status === 1 ? '公告已发布' : '公告已下架')
  load()
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除公告「${row.title}」吗？`, '删除确认', { type: 'warning' })
  } catch (e) { return }
  await api.noticeDelete(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<style scoped>
.filter-card { padding: 16px 18px 2px; margin-bottom: 16px; }
.filter-card :deep(.el-form-item) { margin-bottom: 14px; }
.pager { display: flex; justify-content: flex-end; padding: 16px 4px 4px; }
</style>
