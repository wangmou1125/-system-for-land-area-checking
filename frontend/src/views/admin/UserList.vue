<!-- 用户管理：账号、角色、状态与档案维护。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">用户管理</div>
        <div class="page-sub">维护管理员、核查人员与农户账号及登录状态</div>
      </div>
      <div class="page-actions">
        <el-button type="primary" :icon="Plus" @click="openCreate">新增用户</el-button>
      </div>
    </div>

    <div class="card filter-card">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" style="width: 220px" clearable placeholder="账号 / 姓名 / 电话" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="query.role" style="width: 140px" clearable placeholder="全部角色">
            <el-option label="管理员" value="ADMIN" />
            <el-option label="核查人员" value="INSPECTOR" />
            <el-option label="农户" value="FARMER" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" style="width: 120px" clearable placeholder="全部">
            <el-option label="正常" :value="1" />
            <el-option label="停用" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="card">
      <el-table :data="rows" v-loading="loading" stripe border empty-text="暂无用户数据">
        <el-table-column prop="username" label="登录账号" width="134" />
        <el-table-column prop="realName" label="姓名" width="110" />
        <el-table-column label="角色" width="106" align="center">
          <template #default="{ row }">
            <el-tag :type="roleMeta(row.role).type" size="small">{{ roleMeta(row.role).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="phone" label="联系电话" width="128">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column prop="email" label="邮箱" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">{{ row.email || '-' }}</template>
        </el-table-column>
        <el-table-column label="最近登录" width="165">
          <template #default="{ row }">{{ dateTime(row.lastLoginTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === 1"
              :disabled="row.id === auth.user?.id"
              @change="(v) => toggleStatus(row, v)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="196" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" size="small" @click="resetPwd(row)">重置密码</el-button>
            <el-button link type="danger" size="small" :disabled="row.id === auth.user?.id" @click="remove(row)">删除</el-button>
          </template>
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

    <el-dialog v-model="formOpen" :title="editing ? '编辑用户' : '新增用户'" width="620px" :destroy-on-close="true">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="登录账号" prop="username">
              <el-input v-model="form.username" :disabled="editing" maxlength="30" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="真实姓名" prop="realName">
              <el-input v-model="form.realName" maxlength="20" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="角色" prop="role">
              <el-select v-model="form.role" style="width: 100%" :disabled="editing">
                <el-option label="管理员" value="ADMIN" />
                <el-option label="核查人员" value="INSPECTOR" />
                <el-option label="农户" value="FARMER" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="phone">
              <el-input v-model="form.phone" maxlength="11" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="电子邮箱" prop="email">
          <el-input v-model="form.email" maxlength="60" />
        </el-form-item>
        <el-form-item v-if="!editing" label="初始密码" prop="password">
          <el-input v-model="form.password" type="password" show-password placeholder="默认 123456" />
        </el-form-item>
        <el-form-item v-if="form.role === 'FARMER'" label="所属村组">
          <el-select v-model="form.villageGroup" filterable allow-create clearable style="width: 100%" placeholder="选择或输入村组">
            <el-option v-for="v in villages" :key="v" :label="v" :value="v" />
          </el-select>
        </el-form-item>
        <el-row v-if="form.role === 'FARMER'" :gutter="12">
          <el-col :span="12">
            <el-form-item label="身份证号" prop="idCard">
              <el-input v-model="form.idCard" maxlength="18" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="性别">
              <el-radio-group v-model="form.gender">
                <el-radio value="男">男</el-radio>
                <el-radio value="女">女</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item v-if="form.role === 'FARMER'" label="联系地址">
          <el-input v-model="form.address" maxlength="120" placeholder="选填，如：太平村五组 12 号" />
        </el-form-item>
        <el-form-item v-if="form.role === 'INSPECTOR'" label="所属机构">
          <el-input v-model="form.orgName" maxlength="60" placeholder="如：太平镇自然资源所" />
        </el-form-item>
        <el-form-item v-if="form.role === 'INSPECTOR'" label="职务">
          <el-input v-model="form.jobTitle" maxlength="30" placeholder="如：核查员" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">正常</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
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
import { auth } from '../../store/auth'
import { dateTime, roleMap } from '../../utils/format'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const villages = ref([])
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', role: '', status: null })

const formOpen = ref(false)
const editing = ref(false)
const formRef = ref()
const saving = ref(false)
const form = reactive({
  id: null, username: '', password: '123456', realName: '', phone: '', email: '',
  role: 'FARMER', status: 1, villageGroup: '', orgName: '', jobTitle: '',
  idCard: '', gender: '', address: ''
})
const rules = {
  username: [
    { required: true, message: '请填写登录账号', trigger: 'blur' },
    { pattern: /^[\u4e00-\u9fa5A-Za-z][\u4e00-\u9fa5A-Za-z0-9_]{1,29}$/, message: '2-30 位，中文/字母开头，可含数字下划线', trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请填写真实姓名', trigger: 'blur' }],
  role: [{ required: true, message: '请选择角色', trigger: 'change' }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '请输入有效手机号', trigger: 'blur' }],
  email: [{ type: 'email', message: '请输入有效邮箱', trigger: 'blur' }],
  idCard: [{ pattern: /^\d{17}[\dXx]$/, message: '请输入 18 位身份证号', trigger: 'blur' }]
}

function roleMeta(r) {
  return roleMap[r] || { label: r || '-', type: 'info' }
}

async function load() {
  loading.value = true
  try {
    const params = { ...query }
    if (params.status === null || params.status === '') delete params.status
    const page = await api.userPage(params)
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
  Object.assign(query, { pageNum: 1, keyword: '', role: '', status: null })
  load()
}

function openCreate() {
  editing.value = false
  Object.assign(form, {
    id: null, username: '', password: '123456', realName: '', phone: '', email: '',
    role: 'FARMER', status: 1, villageGroup: '', orgName: '', jobTitle: '',
    idCard: '', gender: '', address: ''
  })
  formOpen.value = true
}

async function openEdit(row) {
  const detail = await api.userDetail(row.id)
  const u = detail?.user || row
  const f = detail?.farmer || {}
  const i = detail?.inspector || {}
  editing.value = true
  Object.assign(form, {
    id: u.id, username: u.username, password: '', realName: u.realName || '', phone: u.phone || '',
    email: u.email || '', role: u.role, status: u.status ?? 1,
    villageGroup: f.villageGroup || '', orgName: i.orgName || '', jobTitle: i.jobTitle || '',
    idCard: f.idCard || '', gender: f.gender || '', address: f.address || ''
  })
  formOpen.value = true
}

async function submit() {
  await formRef.value.validate()
  saving.value = true
  try {
    if (editing.value) {
      await api.userUpdate(form.id, { ...form })
      ElMessage.success('用户信息已更新')
    } else {
      await api.userCreate({ ...form })
      ElMessage.success('用户创建成功')
    }
    formOpen.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row, enabled) {
  const status = enabled ? 1 : 0
  try {
    await api.userToggleStatus(row.id, status)
    ElMessage.success(enabled ? '账号已启用' : '账号已停用')
    load()
  } catch (e) { load() }
}

async function resetPwd(row) {
  try {
    await ElMessageBox.confirm(`确定将「${row.realName}」的密码重置为 123456 吗？重置后可由本人登录，在头像「个人中心」里修改为自己的密码。`, '重置密码', { type: 'warning' })
  } catch (e) { return }
  await api.userResetPassword(row.id)
  ElMessage.success('密码已重置为 123456')
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除用户「${row.realName}（${row.username}）」吗？`, '删除确认', { type: 'warning' })
  } catch (e) { return }
  await api.userDelete(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  load()
  villages.value = (await api.villages()) || []
})
</script>

<style scoped>
.filter-card { padding: 16px 18px 2px; margin-bottom: 16px; }
.filter-card :deep(.el-form-item) { margin-bottom: 14px; }
.pager { display: flex; justify-content: flex-end; padding: 16px 4px 4px; }
</style>
