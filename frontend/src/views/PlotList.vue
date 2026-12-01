<!-- 地块管理：条件筛选、分页表格、新增编辑与删除。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">地块管理</div>
        <div class="page-sub">维护耕地地块基础信息、拐点坐标、确权面积与实测面积</div>
      </div>
      <div class="page-actions">
        <el-button type="primary" :icon="Plus" @click="openCreate">新增地块</el-button>
        <el-button :icon="Upload" @click="$router.push('/import')">批量导入</el-button>
        <el-button :icon="Warning" :loading="detecting" @click="doDetect">重叠检测</el-button>
      </div>
    </div>

    <div class="card filter-card">
      <el-form inline @submit.prevent>
        <el-form-item label="关键字">
          <el-input v-model="query.keyword" style="width: 200px" clearable placeholder="编号 / 权属人 / 电话" @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="村组">
          <el-select v-model="query.village" style="width: 170px" clearable placeholder="全部村组">
            <el-option v-for="v in villages" :key="v" :label="v" :value="v" />
          </el-select>
        </el-form-item>
        <el-form-item label="地类">
          <el-select v-model="query.landType" style="width: 120px" clearable placeholder="全部">
            <el-option v-for="t in landTypes" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.areaStatus" style="width: 130px" clearable placeholder="全部状态">
            <el-option label="面积一致" value="NORMAL" />
            <el-option label="面积异常" value="ABNORMAL" />
            <el-option label="待实测" value="UNMEASURED" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="RefreshLeft" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="card">
      <el-table :data="rows" v-loading="loading" stripe border size="default" empty-text="暂无地块数据">
        <el-table-column prop="plotCode" label="地块编号" min-width="132">
          <template #default="{ row }">
            <div class="code-cell">
              <span class="clickable" @click="openDetail(row)">{{ row.plotCode }}</span>
              <el-tag v-if="row.overlapFlag === 1" type="danger" size="small" effect="plain" class="mini-tag">重叠</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="权属人" min-width="130">
          <template #default="{ row }">
            <div class="owner-cell">
              <b>{{ row.ownerName || '-' }}</b>
              <span>{{ row.ownerPhone || '未登记' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="villageGroup" label="村组" min-width="130" show-overflow-tooltip />
        <el-table-column prop="landType" label="地类" width="88" />
        <el-table-column label="确权面积(亩)" width="118" align="right">
          <template #default="{ row }">{{ num(row.confirmArea) }}</template>
        </el-table-column>
        <el-table-column label="实测面积(亩)" width="118" align="right">
          <template #default="{ row }">{{ row.measuredArea == null ? '-' : num(row.measuredArea) }}</template>
        </el-table-column>
        <el-table-column label="差异率" width="96" align="right">
          <template #default="{ row }">
            <span :class="rateClass(row.diffRate)">{{ row.diffRate == null ? '-' : rate(row.diffRate) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="statusMeta(row.areaStatus).type" size="small">{{ statusMeta(row.areaStatus).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="248" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
            <el-button link type="success" size="small" @click="openVerify(row)">核查</el-button>
            <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" size="small" :loading="recalcId === row.id" @click="recalc(row)">重算</el-button>
            <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @size-change="load"
          @current-change="load"
        />
      </div>
    </div>

    <PlotDetailDrawer v-model="drawerOpen" :plot-id="activeId" @edit="openEdit" @verify="openVerify" @changed="load" />
    <PlotFormDialog v-model="formOpen" :plot-id="editId" @saved="load" />
    <VerifyDialog v-model="verifyOpen" :plot="verifyPlot" @saved="load" />

    <el-dialog v-model="overlapOpen" title="地块重叠检测结果" width="760px" :destroy-on-close="true">
      <el-alert type="warning" :closable="false" show-icon class="mb12"
        :title="pairs.length ? `共检测到 ${pairs.length} 组地块空间重叠，已在图斑上标记` : '未检测到地块空间重叠'" />
      <el-table :data="pairs" border size="small" max-height="380">
        <el-table-column label="地块 A" min-width="150">
          <template #default="{ row }">{{ row.plotACode }} · {{ row.plotAOwner }}</template>
        </el-table-column>
        <el-table-column label="地块 B" min-width="150">
          <template #default="{ row }">{{ row.plotBCode }} · {{ row.plotBOwner }}</template>
        </el-table-column>
        <el-table-column label="重叠面积(㎡)" width="130" align="right">
          <template #default="{ row }">{{ num(row.overlapArea, 1) }}</template>
        </el-table-column>
        <el-table-column label="占本块比例" width="110" align="right">
          <template #default="{ row }">{{ num(row.overlapRatio, 2) }}%</template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="overlapOpen = false">关闭</el-button>
        <el-button type="primary" @click="$router.push('/map')">在地图中查看</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, RefreshLeft, Search, Upload, Warning } from '@element-plus/icons-vue'
import { api } from '../api'
import { areaStatus, num, rate, rateClass } from '../utils/format'
import PlotDetailDrawer from '../components/PlotDetailDrawer.vue'
import PlotFormDialog from '../components/PlotFormDialog.vue'
import VerifyDialog from '../components/VerifyDialog.vue'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const villages = ref([])
const landTypes = ref([])
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', village: '', landType: '', areaStatus: '' })

const drawerOpen = ref(false)
const activeId = ref(null)
const formOpen = ref(false)
const editId = ref(null)
const verifyOpen = ref(false)
const verifyPlot = ref(null)
const recalcId = ref(null)
const detecting = ref(false)
const overlapOpen = ref(false)
const pairs = ref([])

function statusMeta(s) {
  return areaStatus[s] || areaStatus.UNMEASURED
}

async function load() {
  loading.value = true
  try {
    const page = await api.plotPage({ ...query })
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
  Object.assign(query, { pageNum: 1, keyword: '', village: '', landType: '', areaStatus: '' })
  load()
}

function openCreate() {
  editId.value = null
  formOpen.value = true
}

function openEdit(row) {
  editId.value = row.id
  formOpen.value = true
}

function openDetail(row) {
  activeId.value = row.id
  drawerOpen.value = true
}

function openVerify(row) {
  verifyPlot.value = { ...row }
  verifyOpen.value = true
}

async function recalc(row) {
  recalcId.value = row.id
  try {
    await api.plotRecalc(row.id)
    ElMessage.success(`${row.plotCode} 面积已按拐点坐标重新核算`)
    load()
  } finally {
    recalcId.value = null
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确定删除地块「${row.plotCode}」吗？删除后不影响历史核查记录。`, '删除确认', { type: 'warning' })
  } catch (e) { return }
  await api.plotDelete(row.id)
  ElMessage.success('已删除')
  load()
}

async function doDetect() {
  detecting.value = true
  try {
    pairs.value = (await api.detectOverlaps()) || []
    overlapOpen.value = true
    load()
  } finally {
    detecting.value = false
  }
}

onMounted(async () => {
  load()
  const [vs, ts] = await Promise.all([api.villages(), api.landTypes()])
  villages.value = vs || []
  landTypes.value = ts || []
})
</script>

<style scoped>
.filter-card { padding: 16px 18px 2px; margin-bottom: 16px; }
.filter-card :deep(.el-form-item) { margin-bottom: 14px; }
.code-cell { display: flex; align-items: center; gap: 6px; }
.mini-tag { transform: scale(.86); }
.owner-cell b { display: block; font-size: 13px; color: #22362a; }
.owner-cell span { display: block; font-size: 11.5px; color: #8a988e; margin-top: 2px; }
.pager { display: flex; justify-content: flex-end; padding: 16px 4px 4px; }
.mb12 { margin-bottom: 12px; }
</style>
