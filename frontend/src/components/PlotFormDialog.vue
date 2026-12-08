<!-- 地块编辑弹窗：属性录入、坐标粘贴与面积预览。 -->
<template>
  <el-dialog v-model="visible" :title="isEdit ? '编辑地块信息' : '新增地块'" width="780px" :destroy-on-close="true" top="5vh">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="98px" size="default">
      <div class="form-grid">
        <el-form-item label="地块编号" prop="plotCode">
          <el-input v-model="form.plotCode" placeholder="如 P001" />
        </el-form-item>
        <el-form-item label="村组" prop="villageGroup">
          <el-select v-model="form.villageGroup" filterable allow-create default-first-option placeholder="选择或输入村组" style="width:100%">
            <el-option v-for="v in villages" :key="v" :label="v" :value="v" />
          </el-select>
        </el-form-item>
        <el-form-item label="权属农户">
          <el-select v-model="form.farmerId" filterable clearable placeholder="关联农户档案（可选）" style="width:100%" @change="onFarmerChange">
            <el-option v-for="f in farmers" :key="f.id" :label="`${f.farmerName} · ${f.villageGroup || ''} · ${f.phone || ''}`" :value="f.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="地类" prop="landType">
          <el-select v-model="form.landType" style="width:100%">
            <el-option v-for="t in landTypes" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="权属人" prop="ownerName">
          <el-input v-model="form.ownerName" placeholder="权属人姓名" />
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="form.ownerPhone" placeholder="地图悬停展示的联系电话" />
        </el-form-item>
        <el-form-item label="确权面积">
          <el-input-number v-model="form.confirmArea" :min="0" :precision="4" :step="0.1" style="width:100%" controls-position="right" />
        </el-form-item>
        <el-form-item label="登记地址">
          <el-input v-model="form.address" placeholder="选填，默认按村组生成" />
        </el-form-item>
      </div>

      <el-alert
        v-if="geometryReadOnly"
        type="info"
        :closable="false"
        show-icon
        style="margin-bottom:12px"
        title="该地块为多部件或带洞几何，边界请通过重新导入维护；此处仅可编辑属性。" />
      <el-form-item label="拐点坐标" prop="coords">
        <el-input v-model="form.coords" type="textarea" :rows="8" :disabled="geometryReadOnly" placeholder="每行一个拐点：经度,纬度&#10;121.19500000,42.27300000&#10;121.19580000,42.27300000&#10;..." />
      </el-form-item>
      <div class="coord-bar">
        <div class="coord-hint">按顺序粘贴地块边界拐点，系统自动闭合、计算实测面积。坐标采用 WGS84 经纬度。</div>
        <div class="coord-btns">
          <el-button size="small" :disabled="geometryReadOnly" @click="fillDemo">填入示例坐标</el-button>
          <el-button size="small" :disabled="geometryReadOnly" @click="form.coords = ''">清空</el-button>
        </div>
      </div>

      <div class="preview" v-if="preview.area > 0">
        <div class="preview-item"><span>坐标计算面积</span><b>{{ num(preview.area, 4) }} 亩</b></div>
        <div class="preview-item"><span>确权面积</span><b>{{ num(confirmValue, 4) }} 亩</b></div>
        <div class="preview-item"><span>预计差异率</span><b :class="rateClass(preview.rate)">{{ rate(preview.rate) }}</b></div>
        <div class="preview-item"><span>计算结果</span>
          <el-tag :type="preview.abnormal ? 'danger' : 'success'" size="small" effect="light">{{ preview.abnormal ? '将标记为面积异常' : '面积一致' }}</el-tag>
        </div>
      </div>

      <el-form-item label="备注">
        <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="地块备注信息" />
      </el-form-item>
      <el-form-item v-if="isEdit" label="变更原因">
        <el-input v-model="form.changeReason" placeholder="修改地块将自动留存变更记录，请填写变更原因" />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">{{ isEdit ? '保存修改' : '确认新增' }}</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { center, parseCoordsText, ringToText } from '../utils/geo'
import { num, rate, rateClass } from '../utils/format'

const props = defineProps({
  modelValue: Boolean,
  plotId: [Number, String]
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
})
const isEdit = computed(() => !!props.plotId)
const formRef = ref()
const saving = ref(false)
const farmers = ref([])
const villages = ref([])
const landTypes = ref(['旱地', '水浇地', '树地'])
const form = reactive({
  plotCode: '', villageGroup: '', farmerId: null, ownerName: '', ownerPhone: '',
  landType: '旱地', confirmArea: null, coords: '', address: '', remark: '', changeReason: ''
})
const rules = {
  plotCode: [{ required: true, message: '请填写地块编号', trigger: 'blur' }],
  villageGroup: [{ required: true, message: '请选择或输入村组', trigger: 'change' }],
  landType: [{ required: true, message: '请选择地类', trigger: 'change' }],
  ownerName: [{ required: true, message: '请填写权属人', trigger: 'blur' }],
  coords: [{
    validator: (rule, value, cb) => {
      if (geometryReadOnly.value) return cb()
      const ring = parseCoordsText(value)
      if (ring.length < 3) return cb(new Error('至少需要 3 个有效拐点坐标'))
      cb()
    },
    trigger: 'blur'
  }]
}

const previewArea = ref(0)
const geometryReadOnly = ref(false)
let previewTimer = null

const preview = computed(() => {
  const a = previewArea.value
  if (!a || a <= 0) return { area: 0, rate: 0, abnormal: false }
  const confirm = form.confirmArea && Number(form.confirmArea) > 0 ? Number(form.confirmArea) : a
  const r = confirm > 0 ? ((a - confirm) / confirm) * 100 : 0
  return { area: a, rate: r, abnormal: Math.abs(r) > 3 }
})

/**
 * 面积预览统一调用后端 /plots/calc-area，避免前端维护第二套公式。
 */
function schedulePreview() {
  clearTimeout(previewTimer)
  if (geometryReadOnly.value && !form.coords) return
  const ring = parseCoordsText(form.coords)
  if (ring.length < 3) {
    previewArea.value = 0
    return
  }
  previewTimer = setTimeout(async () => {
    try {
      const data = await api.plotCalcArea(form.coords)
      previewArea.value = Number(data?.area) || 0
    } catch (e) {
      previewArea.value = 0
    }
  }, 300)
}

watch(() => form.coords, schedulePreview)
onBeforeUnmount(() => clearTimeout(previewTimer))
const confirmValue = computed(() => (form.confirmArea && Number(form.confirmArea) > 0 ? Number(form.confirmArea) : preview.value.area))

watch(() => props.modelValue, async (open) => {
  if (!open) return
  await loadOptions()
  if (props.plotId) {
    await loadPlot()
  } else {
    reset()
  }
})

function reset() {
  geometryReadOnly.value = false
  previewArea.value = 0
  Object.assign(form, {
    plotCode: '', villageGroup: '', farmerId: null, ownerName: '', ownerPhone: '',
    landType: '旱地', confirmArea: null, coords: '', address: '', remark: '', changeReason: ''
  })
  formRef.value?.clearValidate()
}

async function loadOptions() {
  try {
    const [f, v, t] = await Promise.all([api.farmers(), api.villages(), api.landTypes()])
    farmers.value = f || []
    villages.value = v || []
    if (t?.length) landTypes.value = t
  } catch (e) { /* ignore */ }
}

async function loadPlot() {
  const data = await api.plotDetail(props.plotId)
  const p = data.plot
  const geom = data.geometry
  const simple = geom?.type === 'Polygon' && Array.isArray(geom.coordinates) && geom.coordinates.length === 1
  geometryReadOnly.value = !simple
  let coords = ''
  if (simple) {
    if (data.vertices?.length) coords = ringToText(data.vertices.map((v) => [Number(v.lng), Number(v.lat)]))
    else if (geom.coordinates?.[0]) coords = ringToText(geom.coordinates[0])
  }
  Object.assign(form, {
    plotCode: p.plotCode, villageGroup: p.villageGroup, farmerId: p.farmerId, ownerName: p.ownerName,
    ownerPhone: p.ownerPhone, landType: p.landType, confirmArea: Number(p.confirmArea), coords,
    address: p.address, remark: p.remark || '', changeReason: ''
  })
  // 多部件/带洞几何不重建坐标，直接使用后端已核算面积
  previewArea.value = simple ? 0 : (Number(p.measuredArea) || 0)
}

function onFarmerChange(id) {
  const f = farmers.value.find((x) => x.id === id)
  if (f) {
    form.ownerName = f.farmerName
    form.ownerPhone = f.phone
    if (!form.villageGroup) form.villageGroup = f.villageGroup
  }
}

function fillDemo() {
  let base = [121.1959, 42.2733]
  const ring = parseCoordsText(form.coords)
  if (ring.length >= 3) base = center(ring)
  const dx = 0.0006, dy = 0.0005
  form.coords = [
    `${(base[0] - dx).toFixed(8)},${(base[1] - dy).toFixed(8)}`,
    `${(base[0] + dx).toFixed(8)},${(base[1] - dy).toFixed(8)}`,
    `${(base[0] + dx).toFixed(8)},${(base[1] + dy).toFixed(8)}`,
    `${(base[0] - dx).toFixed(8)},${(base[1] + dy).toFixed(8)}`,
    `${(base[0] - dx).toFixed(8)},${(base[1] - dy).toFixed(8)}`
  ].join('\n')
}

function submit() {
  formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const payload = { ...form }
      if (geometryReadOnly.value) delete payload.coords
      if (!payload.farmerId) payload.farmerId = null
      if (!payload.confirmArea) payload.confirmArea = null
      if (props.plotId) {
        await api.plotUpdate(props.plotId, payload)
        ElMessage.success('地块信息已保存，变更已留痕')
      } else {
        await api.plotSave(payload)
        ElMessage.success('地块新增成功，已按坐标核算面积')
      }
      visible.value = false
      emit('saved')
    } finally {
      saving.value = false
    }
  })
}
</script>

<style scoped>
.form-grid { display: grid; grid-template-columns: 1fr 1fr; column-gap: 16px; }
.coord-bar { display: flex; justify-content: space-between; gap: 16px; margin: -8px 0 14px 98px; align-items: center; }
.coord-hint { font-size: 11.5px; color: #8b9a90; line-height: 1.5; }
.coord-btns { white-space: nowrap; }
.preview { margin: 0 0 16px 98px; display: flex; gap: 22px; flex-wrap: wrap; padding: 12px 16px; background: #f6faf7; border: 1px solid #e3eee6; border-radius: 10px; }
.preview-item { font-size: 12px; color: #7d8b81; }
.preview-item b { display: block; font-size: 15px; color: #263d2f; margin-top: 4px; }
</style>
