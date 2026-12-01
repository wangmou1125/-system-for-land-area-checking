<!-- 地块详情抽屉：属性、拐点、附件、核查与变更历史。 -->
<template>
  <el-drawer v-model="visible" size="760px" :destroy-on-close="true" class="plot-drawer">
    <template #header>
      <div class="drawer-head" v-if="plot">
        <div>
          <div class="drawer-code">{{ plot.plotCode }}</div>
          <div class="drawer-sub">{{ plot.ownerName }} · {{ plot.villageGroup }}</div>
        </div>
        <div class="drawer-tags">
          <el-tag :type="statusMeta.type" effect="dark">{{ statusMeta.label }}</el-tag>
          <el-tag v-if="plot.overlapFlag" type="danger" effect="plain">重叠冲突</el-tag>
        </div>
      </div>
    </template>

    <div v-loading="loading">
      <template v-if="plot">
        <el-alert v-if="plot.overlapFlag" type="error" show-icon :closable="false" style="margin-bottom:14px" title="该地块存在压盖重叠">
          <template #default><span style="font-size:12.5px">{{ plot.overlapInfo }}</span></template>
        </el-alert>

        <el-tabs v-model="tab">
          <el-tab-pane label="基本信息" name="base">
            <el-descriptions :column="2" border size="small">
              <el-descriptions-item label="地块编号">{{ plot.plotCode }}</el-descriptions-item>
              <el-descriptions-item label="权属人">
                <b>{{ plot.ownerName }}</b>
                <span class="phone">{{ plot.ownerPhone }}</span>
              </el-descriptions-item>
              <el-descriptions-item label="村组">{{ plot.villageGroup || '-' }}</el-descriptions-item>
              <el-descriptions-item label="地类">{{ plot.landType || '-' }}</el-descriptions-item>
              <el-descriptions-item label="确权登记面积">
                <b>{{ num(plot.confirmArea) }}</b> 亩
              </el-descriptions-item>
              <el-descriptions-item label="实测面积">
                <b>{{ num(plot.measuredArea) }}</b> 亩
              </el-descriptions-item>
              <el-descriptions-item label="面积差异">
                <span :class="rateClass(plot.diffRate)">{{ num(plot.diffArea) }} 亩 / {{ rate(plot.diffRate) }}</span>
              </el-descriptions-item>
              <el-descriptions-item label="面积状态">
                <el-tag :type="statusMeta.type" size="small" effect="light">{{ statusMeta.label }}</el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="图斑中心">
                {{ num(plot.centerLng, 6) }}, {{ num(plot.centerLat, 6) }}
              </el-descriptions-item>
              <el-descriptions-item label="拐点数量">{{ vertices.length }} 个</el-descriptions-item>
              <el-descriptions-item label="地块地址" :span="2">{{ plot.address || '-' }}</el-descriptions-item>
              <el-descriptions-item label="备注" :span="2">{{ plot.remark || '-' }}</el-descriptions-item>
              <el-descriptions-item label="登记时间" :span="2">{{ dateTime(plot.createTime) }}</el-descriptions-item>
            </el-descriptions>

            <el-collapse style="margin-top:14px">
              <el-collapse-item :title="`拐点坐标明细（${vertices.length}）`" name="1">
                <el-table :data="vertices" size="small" max-height="260">
                  <el-table-column prop="seq" label="序号" width="70" />
                  <el-table-column prop="lng" label="经度" />
                  <el-table-column prop="lat" label="纬度" />
                </el-table>
              </el-collapse-item>
            </el-collapse>
          </el-tab-pane>

          <el-tab-pane :label="`权属材料 (${attachments.length})`" name="files">
            <div class="upload-bar" v-if="!isFarmer">
              <el-select v-model="uploadType" style="width:130px" size="small">
                <el-option label="权属材料" value="权属材料" />
                <el-option label="实测成果" value="实测成果" />
                <el-option label="佐证照片" value="佐证照片" />
                <el-option label="其他附件" value="其他附件" />
              </el-select>
              <el-upload :show-file-list="false" :http-request="doUpload">
                <el-button type="primary" size="small" :loading="uploading"><el-icon><Upload /></el-icon> 上传材料</el-button>
              </el-upload>
            </div>
            <div v-if="attachments.length" class="file-list">
              <div class="file-item" v-for="f in attachments" :key="f.id">
                <div class="file-icon"><el-icon><Document /></el-icon></div>
                <div class="file-main">
                  <a :href="'/' + f.filePath" target="_blank" class="file-name">{{ f.originalName || f.fileName }}</a>
                  <div class="file-meta">{{ f.fileType }} · {{ fileSize(f.fileSize) }} · {{ dateTime(f.uploadTime) }}</div>
                </div>
                <el-button v-if="!isFarmer" text type="danger" size="small" @click="removeAttachment(f)">删除</el-button>
              </div>
            </div>
            <div v-else class="empty-tip">暂无权属材料，可上传权属证明、实测成果等佐证材料</div>
          </el-tab-pane>

          <el-tab-pane :label="`核查记录 (${records.length})`" name="records">
            <el-timeline v-if="records.length" style="padding-top:6px">
              <el-timeline-item v-for="r in records" :key="r.record.id" :timestamp="dateOnly(r.record.verifyDate)" placement="top" :color="r.record.isAbnormal ? '#d9534f' : '#2f9e5d'">
                <div class="record-card">
                  <div class="record-head">
                    <b>{{ r.record.isAbnormal ? '面积异常' : '核查通过' }}</b>
                    <span class="rc-area">实测 {{ num(r.record.measuredArea) }} 亩 · 差异 {{ rate(r.record.diffRate) }}</span>
                  </div>
                  <div class="record-conclusion">{{ r.record.conclusion || '无核查结论' }}</div>
                  <div class="record-meta">核查人：{{ r.inspectorName || '-' }} · {{ dateTime(r.record.createTime) }}</div>
                </div>
              </el-timeline-item>
            </el-timeline>
            <div v-else class="empty-tip">暂无核查记录</div>
          </el-tab-pane>

          <el-tab-pane :label="`变更留痕 (${changes.length})`" name="changes">
            <div v-if="changes.length" class="change-list">
              <div class="change-item" v-for="c in changes" :key="c.id">
                <div class="change-head">
                  <el-tag size="small" :type="changeMeta(c.changeType).type">{{ changeMeta(c.changeType).label }}</el-tag>
                  <span class="change-time">{{ dateTime(c.changeTime) }}</span>
                </div>
                <div class="change-reason">{{ c.reason }}</div>
                <div class="change-diff">
                  <div><div class="diff-label">变更前</div><pre>{{ pretty(c.beforeData) }}</pre></div>
                  <div><div class="diff-label">变更后</div><pre>{{ pretty(c.afterData) }}</pre></div>
                </div>
              </div>
            </div>
            <div v-else class="empty-tip">暂无变更记录</div>
          </el-tab-pane>
        </el-tabs>
      </template>
    </div>

    <template #footer>
      <div class="drawer-footer" v-if="plot">
        <el-button @click="visible = false">关闭</el-button>
        <template v-if="isFarmer">
          <el-button type="primary" @click="$emit('feedback', plot)">提交异议反馈</el-button>
        </template>
        <template v-else>
          <el-button @click="doRecalc" :loading="recalcing">重新核算</el-button>
          <el-button @click="$emit('edit', plot)">编辑地块</el-button>
          <el-button type="primary" @click="$emit('verify', plot)">新建核查</el-button>
        </template>
      </div>
    </template>
  </el-drawer>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Upload, Document } from '@element-plus/icons-vue'
import { api } from '../api'
import { isFarmer as isFarmerRole } from '../store/auth'
import { areaStatus, changeType, dateOnly, dateTime, fileSize, num, rate, rateClass } from '../utils/format'

const isFarmer = computed(() => isFarmerRole())

const props = defineProps({
  modelValue: Boolean,
  plotId: [Number, String]
})
const emit = defineEmits(['update:modelValue', 'edit', 'verify', 'feedback', 'changed'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
})
const loading = ref(false)
const plot = ref(null)
const vertices = ref([])
const attachments = ref([])
const records = ref([])
const changes = ref([])
const tab = ref('base')
const uploading = ref(false)
const uploadType = ref('权属材料')
const recalcing = ref(false)

const statusMeta = computed(() => areaStatus[plot.value?.areaStatus] || areaStatus.UNMEASURED)

watch(() => [props.modelValue, props.plotId], async ([open, id]) => {
  if (open && id) {
    tab.value = 'base'
    await load()
  }
})

async function load() {
  loading.value = true
  try {
    const data = await api.plotDetail(props.plotId)
    plot.value = data.plot
    vertices.value = data.vertices || []
    attachments.value = data.attachments || []
    records.value = data.records || []
    changes.value = data.changes || []
  } finally {
    loading.value = false
  }
}

async function doUpload(option) {
  uploading.value = true
  try {
    await api.uploadPlotAttachment(props.plotId, option.file, uploadType.value)
    ElMessage.success('材料上传成功')
    attachments.value = await api.plotAttachments(props.plotId)
    emit('changed')
  } finally {
    uploading.value = false
  }
}

async function removeAttachment(f) {
  try {
    await ElMessageBox.confirm(`确定删除附件「${f.originalName || f.fileName}」吗？`, '删除确认', { type: 'warning' })
  } catch (e) { return }
  await api.deletePlotAttachment(f.id)
  ElMessage.success('已删除')
  attachments.value = await api.plotAttachments(props.plotId)
}

async function doRecalc() {
  recalcing.value = true
  try {
    await api.plotRecalc(props.plotId)
    ElMessage.success('已按拐点坐标重新核算面积')
    await load()
    emit('changed')
  } finally {
    recalcing.value = false
  }
}

function changeMeta(type) {
  return changeType[type] || { label: type || '变更', type: 'info' }
}

function pretty(json) {
  if (!json) return '-'
  try {
    const obj = JSON.parse(json)
    const out = {}
    for (const [k, v] of Object.entries(obj)) {
      if (k === 'geom') out[k] = v ? '（几何坐标已变更）' : v
      else out[k] = v
    }
    return JSON.stringify(out, null, 2)
  } catch (e) {
    return json
  }
}
</script>

<style scoped>
.drawer-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 20px; width: 100%; padding-right: 20px; }
.drawer-code { font-size: 22px; font-weight: 800; color: #1f3528; letter-spacing: .5px; }
.drawer-sub { font-size: 12.5px; color: #87968c; margin-top: 5px; }
.drawer-tags { display: flex; gap: 8px; padding-top: 4px; }
.phone { color: #7d8b81; font-size: 12px; margin-left: 8px; }
.upload-bar { display: flex; gap: 10px; align-items: center; margin-bottom: 14px; }
.file-list { display: flex; flex-direction: column; gap: 9px; }
.file-item { display: flex; align-items: center; gap: 12px; padding: 11px 13px; border: 1px solid #e8efe9; border-radius: 10px; background: #fbfdfb; }
.file-icon { width: 34px; height: 34px; border-radius: 8px; background: #eaf4ee; color: #2f7a4d; display: grid; place-items: center; font-size: 17px; }
.file-main { flex: 1; min-width: 0; }
.file-name { font-size: 13px; font-weight: 600; color: #2b3d31; }
.file-name:hover { color: var(--lc-primary); text-decoration: underline; }
.file-meta { font-size: 11px; color: #93a198; margin-top: 3px; }
.record-card { background: #fafcf9; border: 1px solid #e8efe9; border-radius: 10px; padding: 12px 14px; }
.record-head { display: flex; justify-content: space-between; gap: 10px; font-size: 13px; }
.rc-area { font-size: 12px; color: #6c7d72; }
.record-conclusion { font-size: 12.5px; color: #3d4e43; margin-top: 7px; line-height: 1.6; }
.record-meta { font-size: 11px; color: #95a39a; margin-top: 7px; }
.change-list { display: flex; flex-direction: column; gap: 12px; }
.change-item { border: 1px solid #e8efe9; border-radius: 10px; padding: 12px 14px; }
.change-head { display: flex; justify-content: space-between; align-items: center; }
.change-time { font-size: 11px; color: #95a39a; }
.change-reason { font-size: 12.5px; color: #3d4e43; margin: 8px 0; }
.change-diff { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
.diff-label { font-size: 10.5px; color: #95a39a; margin-bottom: 5px; }
.change-diff pre { margin: 0; background: #f6f9f6; border-radius: 8px; padding: 9px 11px; font-size: 10.5px; color: #4d5f53; max-height: 190px; overflow: auto; white-space: pre-wrap; }
.drawer-footer { display: flex; justify-content: flex-end; gap: 10px; }
</style>
