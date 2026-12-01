<!-- 系统配置：面积容差、地图中心等参数维护。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">系统配置</div>
        <div class="page-sub">维护面积差异阈值、系统名称、核查参数等基础配置</div>
      </div>
      <div class="page-actions">
        <el-button :icon="Refresh" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="config-hero">
      <div class="ch-icon"><el-icon><Setting /></el-icon></div>
      <div>
        <div class="ch-title">面积差异阈值当前为 {{ threshold }}%</div>
        <div class="ch-sub">实测面积与确权面积差异率超过该阈值时，系统自动将地块标记为「面积异常」</div>
      </div>
    </div>

    <div class="card">
      <el-table :data="rows" v-loading="loading" border empty-text="暂无配置项">
        <el-table-column prop="configKey" label="配置键" width="210">
          <template #default="{ row }"><code class="cfg-key">{{ row.configKey }}</code></template>
        </el-table-column>
        <el-table-column prop="configName" label="配置名称" width="170" />
        <el-table-column label="配置值" min-width="240">
          <template #default="{ row }">
            <el-input v-model="row.configValue" size="small" maxlength="200" />
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="说明" min-width="230" show-overflow-tooltip />
        <el-table-column label="更新时间" width="165">
          <template #default="{ row }">{{ dateTime(row.updateTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center" fixed="right">
          <template #default="{ row }">
            <el-button type="primary" size="small" :loading="savingId === row.id" @click="save(row)">保存</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Setting } from '@element-plus/icons-vue'
import { api } from '../../api'
import { dateTime } from '../../utils/format'

const loading = ref(false)
const rows = ref([])
const savingId = ref(null)

const threshold = computed(() => {
  const c = rows.value.find((r) => r.configKey === 'area_diff_threshold')
  return c?.configValue ?? '3'
})

async function load() {
  loading.value = true
  try {
    rows.value = (await api.configs()) || []
  } finally {
    loading.value = false
  }
}

async function save(row) {
  if (row.configKey === 'area_diff_threshold') {
    const n = Number(row.configValue)
    if (!Number.isFinite(n) || n <= 0) return ElMessage.warning('面积差异阈值必须为大于 0 的数字')
  }
  savingId.value = row.id
  try {
    await api.configUpdate(row.id, { ...row })
    ElMessage.success(`配置「${row.configName}」已保存`)
    load()
  } finally {
    savingId.value = null
  }
}

onMounted(load)
</script>

<style scoped>
.config-hero {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 18px 22px;
  margin-bottom: 16px;
  border-radius: 14px;
  background: linear-gradient(120deg, #1c4a30, #2f7a4d 62%, #3f9261);
  color: #fff;
  box-shadow: 0 12px 28px rgba(26, 70, 45, .18);
}
.ch-icon {
  width: 46px;
  height: 46px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  font-size: 23px;
  background: rgba(255, 255, 255, .16);
}
.ch-title { font-size: 16px; font-weight: 800; letter-spacing: .4px; }
.ch-sub { margin-top: 5px; font-size: 12px; color: rgba(255, 255, 255, .72); }
.cfg-key {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  padding: 2px 8px;
  border-radius: 5px;
  background: #f0f6f2;
  color: #2f7a4d;
}
</style>
