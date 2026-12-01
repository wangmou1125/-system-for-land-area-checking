<!-- 数据字典：字典类型与字典项维护。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">数据字典</div>
        <div class="page-sub">维护地类、核查结论、变更类型等业务字典项</div>
      </div>
      <div class="page-actions">
        <el-button type="primary" :icon="Plus" @click="openTypeForm()">新增字典</el-button>
      </div>
    </div>

    <div class="dict-grid">
      <div class="card type-card">
        <div class="card-title">字典类型</div>
        <div v-loading="typeLoading" class="type-list">
          <div
            v-for="t in types"
            :key="t.id"
            class="type-item"
            :class="{ active: currentType?.id === t.id }"
            @click="selectType(t)"
          >
            <div class="ti-main">
              <div class="ti-name">{{ t.dictName }}</div>
              <div class="ti-code">{{ t.dictCode }}</div>
            </div>
            <div class="ti-actions" @click.stop>
              <el-button link type="primary" size="small" @click="openTypeForm(t)">编辑</el-button>
              <el-button link type="danger" size="small" @click="removeType(t)">删除</el-button>
            </div>
          </div>
          <el-empty v-if="!types.length && !typeLoading" description="暂无字典类型" :image-size="72" />
        </div>
      </div>

      <div class="card item-card">
        <div class="item-head">
          <div class="card-title">字典项{{ currentType ? ' · ' + currentType.dictName : '' }}</div>
          <el-button type="primary" size="small" :icon="Plus" :disabled="!currentType" @click="openItemForm()">新增字典项</el-button>
        </div>
        <el-table :data="items" v-loading="itemLoading" border empty-text="请选择字典类型" size="default">
          <el-table-column prop="itemLabel" label="显示名称" min-width="150" />
          <el-table-column prop="itemValue" label="字典值" min-width="130" />
          <el-table-column prop="sort" label="排序" width="80" align="center" />
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="130" align="center">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openItemForm(row)">编辑</el-button>
              <el-button link type="danger" size="small" @click="removeItem(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <el-dialog v-model="typeOpen" :title="editingType ? '编辑字典类型' : '新增字典类型'" width="500px" :destroy-on-close="true">
      <el-form ref="typeRef" :model="typeForm" :rules="typeRules" label-width="90px">
        <el-form-item label="字典名称" prop="dictName">
          <el-input v-model="typeForm.dictName" maxlength="30" placeholder="如：地类" />
        </el-form-item>
        <el-form-item label="字典编码" prop="dictCode">
          <el-input v-model="typeForm.dictCode" maxlength="30" :disabled="editingType" placeholder="如：land_type" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="typeForm.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="typeForm.remark" maxlength="100" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeOpen = false">取消</el-button>
        <el-button type="primary" :loading="typeSaving" @click="submitType">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="itemOpen" :title="editingItem ? '编辑字典项' : '新增字典项'" width="500px" :destroy-on-close="true">
      <el-form ref="itemRef" :model="itemForm" :rules="itemRules" label-width="90px">
        <el-form-item label="显示名称" prop="itemLabel">
          <el-input v-model="itemForm.itemLabel" maxlength="30" />
        </el-form-item>
        <el-form-item label="字典值" prop="itemValue">
          <el-input v-model="itemForm.itemValue" maxlength="30" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="itemForm.sort" :min="0" :max="999" />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="itemForm.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemOpen = false">取消</el-button>
        <el-button type="primary" :loading="itemSaving" @click="submitItem">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { api } from '../../api'

const types = ref([])
const items = ref([])
const currentType = ref(null)
const typeLoading = ref(false)
const itemLoading = ref(false)

const typeOpen = ref(false)
const editingType = ref(false)
const typeRef = ref()
const typeSaving = ref(false)
const typeForm = reactive({ id: null, dictName: '', dictCode: '', status: 1, remark: '' })
const typeRules = {
  dictName: [{ required: true, message: '请填写字典名称', trigger: 'blur' }],
  dictCode: [{ required: true, message: '请填写字典编码', trigger: 'blur' }]
}

const itemOpen = ref(false)
const editingItem = ref(false)
const itemRef = ref()
const itemSaving = ref(false)
const itemForm = reactive({ id: null, dictTypeId: null, itemLabel: '', itemValue: '', sort: 0, status: 1 })
const itemRules = {
  itemLabel: [{ required: true, message: '请填写显示名称', trigger: 'blur' }],
  itemValue: [{ required: true, message: '请填写字典值', trigger: 'blur' }]
}

async function loadTypes() {
  typeLoading.value = true
  try {
    types.value = (await api.dictTypes()) || []
    if (types.value.length && !currentType.value) selectType(types.value[0])
    else if (currentType.value) {
      const found = types.value.find((t) => t.id === currentType.value.id)
      currentType.value = found || null
      if (found) loadItems()
    }
  } finally {
    typeLoading.value = false
  }
}

async function loadItems() {
  if (!currentType.value) {
    items.value = []
    return
  }
  itemLoading.value = true
  try {
    items.value = (await api.dictItems(currentType.value.id)) || []
  } finally {
    itemLoading.value = false
  }
}

function selectType(t) {
  currentType.value = t
  loadItems()
}

function openTypeForm(row) {
  editingType.value = !!row
  Object.assign(typeForm, row
    ? { id: row.id, dictName: row.dictName, dictCode: row.dictCode, status: row.status ?? 1, remark: row.remark || '' }
    : { id: null, dictName: '', dictCode: '', status: 1, remark: '' })
  typeOpen.value = true
}

async function submitType() {
  await typeRef.value.validate()
  typeSaving.value = true
  try {
    if (editingType.value) {
      await api.dictTypeUpdate(typeForm.id, { ...typeForm })
      ElMessage.success('字典类型已更新')
    } else {
      await api.dictTypeSave({ ...typeForm })
      ElMessage.success('字典类型已创建')
    }
    typeOpen.value = false
    await loadTypes()
  } finally {
    typeSaving.value = false
  }
}

async function removeType(t) {
  try {
    await ElMessageBox.confirm(`确定删除字典「${t.dictName}」及其字典项吗？`, '删除确认', { type: 'warning' })
  } catch (e) { return }
  await api.dictTypeDelete(t.id)
  ElMessage.success('已删除')
  if (currentType.value?.id === t.id) currentType.value = null
  loadTypes()
}

function openItemForm(row) {
  editingItem.value = !!row
  Object.assign(itemForm, row
    ? { id: row.id, dictTypeId: row.dictTypeId, itemLabel: row.itemLabel, itemValue: row.itemValue, sort: row.sort || 0, status: row.status ?? 1 }
    : { id: null, dictTypeId: currentType.value.id, itemLabel: '', itemValue: '', sort: 0, status: 1 })
  itemOpen.value = true
}

async function submitItem() {
  await itemRef.value.validate()
  itemSaving.value = true
  try {
    if (editingItem.value) {
      await api.dictItemUpdate(itemForm.id, { ...itemForm })
      ElMessage.success('字典项已更新')
    } else {
      await api.dictItemSave({ ...itemForm })
      ElMessage.success('字典项已创建')
    }
    itemOpen.value = false
    loadItems()
  } finally {
    itemSaving.value = false
  }
}

async function removeItem(row) {
  try {
    await ElMessageBox.confirm(`确定删除字典项「${row.itemLabel}」吗？`, '删除确认', { type: 'warning' })
  } catch (e) { return }
  await api.dictItemDelete(row.id)
  ElMessage.success('已删除')
  loadItems()
}

onMounted(loadTypes)
</script>

<style scoped>
.dict-grid {
  display: grid;
  grid-template-columns: 340px 1fr;
  gap: 16px;
  align-items: start;
}
@media (max-width: 1100px) {
  .dict-grid { grid-template-columns: 1fr; }
}
.type-card { padding: 18px 18px 14px; }
.type-list { margin-top: 10px; max-height: 560px; overflow-y: auto; }
.type-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid transparent;
  cursor: pointer;
  transition: background .15s;
}
.type-item:hover { background: #f5faf7; }
.type-item.active {
  background: #eef7f1;
  border-color: #bfdccb;
}
.ti-name { font-size: 13.5px; font-weight: 700; color: #22362a; }
.ti-code {
  font-size: 11px;
  color: #2f7a4d;
  margin-top: 3px;
  font-family: Consolas, Monaco, monospace;
}
.ti-actions { display: flex; }
.item-card { padding: 18px 20px 18px; }
.item-head { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
</style>
