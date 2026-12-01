<!-- 行政区划：五级区划树维护。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">行政区划</div>
        <div class="page-sub">维护县、镇、村三级行政区划，村组用于地块归属与统计</div>
      </div>
      <div class="page-actions">
        <el-button type="primary" :icon="Plus" @click="openCreate(null)">新增区划</el-button>
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="card">
      <el-table
        :data="tree"
        v-loading="loading"
        row-key="id"
        border
        default-expand-all
        :tree-props="{ children: 'children' }"
        empty-text="暂无区划数据"
      >
        <el-table-column prop="label" label="区划名称" min-width="230" />
        <el-table-column prop="regionCode" label="区划代码" width="150" />
        <el-table-column label="层级" width="100" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.level === 1 ? 'danger' : row.level === 2 ? 'warning' : 'success'">
              {{ levelText(row.level) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="80" align="center" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="196" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openCreate(row)">新增下级</el-button>
            <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="formOpen" :title="editing ? '编辑区划' : '新增区划'" width="520px" :destroy-on-close="true">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="上级区划">
          <el-select v-model="form.parentId" clearable style="width: 100%" placeholder="不选则为顶级区划">
            <el-option v-for="r in parentOptions" :key="r.id" :label="`${'　'.repeat(Math.max(0, (r.level || 1) - 1))}${r.regionName}`" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="区划名称" prop="regionName">
          <el-input v-model="form.regionName" maxlength="40" placeholder="如：太平镇 / 三家子村" />
        </el-form-item>
        <el-form-item label="区划代码">
          <el-input v-model="form.regionCode" maxlength="20" placeholder="选填，如 210921100" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" :max="999" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">启用</el-radio>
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
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import { api } from '../../api'

const loading = ref(false)
const tree = ref([])
const flatList = ref([])
const formOpen = ref(false)
const editing = ref(false)
const formRef = ref()
const saving = ref(false)
const form = reactive({ id: null, parentId: null, regionName: '', regionCode: '', sort: 0, status: 1, level: null })
const rules = { regionName: [{ required: true, message: '请填写区划名称', trigger: 'blur' }] }

const parentOptions = computed(() => {
  if (!editing.value) return flatList.value
  return flatList.value.filter((r) => r.id !== form.id)
})

function levelText(l) {
  return l === 1 ? '县级' : l === 2 ? '镇级' : '村级'
}

async function load() {
  loading.value = true
  try {
    tree.value = (await api.regionTree()) || []
    flatList.value = (await api.regionFlat()) || []
  } finally {
    loading.value = false
  }
}

function openCreate(parent) {
  editing.value = false
  Object.assign(form, {
    id: null,
    parentId: parent?.id || null,
    regionName: '',
    regionCode: '',
    sort: 0,
    status: 1,
    level: parent ? (parent.level || 0) + 1 : 1
  })
  formOpen.value = true
}

function openEdit(row) {
  editing.value = true
  Object.assign(form, {
    id: row.id,
    parentId: row.parentId || null,
    regionName: row.regionName,
    regionCode: row.regionCode || '',
    sort: row.sort || 0,
    status: row.status ?? 1,
    level: row.level
  })
  formOpen.value = true
}

async function submit() {
  await formRef.value.validate()
  saving.value = true
  try {
    const payload = { ...form, parentId: form.parentId || 0 }
    if (editing.value) {
      await api.regionUpdate(form.id, payload)
      ElMessage.success('区划已更新')
    } else {
      await api.regionSave(payload)
      ElMessage.success('区划已创建')
    }
    formOpen.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除区划「${row.regionName}」吗？存在下级区划或关联地块时无法删除。`, '删除确认', { type: 'warning' })
  } catch (e) { return }
  await api.regionDelete(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>
