<!-- 核查提交弹窗：录入实测面积与核查结论。 -->
<template>
  <el-dialog v-model="visible" title="填写核查结果" width="580px" :destroy-on-close="true">
    <div class="plot-brief" v-if="plot">
      <div class="brief-code">{{ plot.plotCode }}</div>
      <div class="brief-owner">{{ plot.ownerName }} · {{ plot.villageGroup }}</div>
      <div class="brief-area">确权 {{ num(plot.confirmArea) }} 亩 / 原实测 {{ num(plot.measuredArea) }} 亩</div>
    </div>

    <el-form ref="formRef" :model="form" :rules="rules" label-width="92px" style="margin-top:16px">
      <el-form-item label="实测面积" prop="measuredArea">
        <el-input-number v-model="form.measuredArea" :min="0" :precision="4" :step="0.1" controls-position="right" style="width:100%" />
      </el-form-item>
      <div class="diff-line">
        <span>面积差：<b>{{ num(diff, 4) }} 亩</b></span>
        <span>差异率：<b :class="rateClass(diffRate)">{{ rate(diffRate) }}</b></span>
        <el-tag :type="abnormal ? 'danger' : 'success'" size="small" effect="light">{{ abnormal ? `超过 ${threshold}% 容差，标记异常` : '在容差范围内，面积一致' }}</el-tag>
      </div>
      <el-form-item label="核查日期">
        <el-date-picker v-model="form.verifyDate" type="date" value-format="YYYY-MM-DD" style="width:100%" />
      </el-form-item>
      <el-form-item label="核查结论" prop="conclusion">
        <el-input v-model="form.conclusion" type="textarea" :rows="4" placeholder="填写实地核查情况、面积差异原因及处理建议" />
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" placeholder="选填" />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">提交核查结果</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { num, rate, rateClass } from '../utils/format'

const props = defineProps({
  modelValue: Boolean,
  plot: Object,
  taskId: [Number, String]
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
})
const formRef = ref()
const saving = ref(false)
const threshold = ref(3)
const form = reactive({ measuredArea: null, verifyDate: today(), conclusion: '', remark: '' })
const rules = {
  measuredArea: [{ required: true, message: '请填写实测面积', trigger: 'blur' }],
  conclusion: [{ required: true, message: '请填写核查结论', trigger: 'blur' }]
}

const diff = computed(() => {
  const confirm = Number(props.plot?.confirmArea || 0)
  const measured = Number(form.measuredArea || 0)
  return measured - confirm
})
const diffRate = computed(() => {
  const confirm = Number(props.plot?.confirmArea || 0)
  if (!confirm) return 0
  return (diff.value / confirm) * 100
})
const abnormal = computed(() => Math.abs(diffRate.value) > Number(threshold.value))

function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

watch(() => props.modelValue, async (open) => {
  if (!open || !props.plot) return
  form.measuredArea = Number(props.plot.measuredArea || props.plot.confirmArea || 0)
  form.verifyDate = today()
  form.conclusion = ''
  form.remark = ''
  try {
    const cfg = await api.commonConfigs()
    if (cfg?.area_diff_threshold) threshold.value = Number(cfg.area_diff_threshold)
  } catch (e) { /* ignore */ }
})

async function submit() {
  formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      await api.verifyCreate({
        plotId: props.plot.id,
        taskId: props.taskId || null,
        measuredArea: form.measuredArea,
        conclusion: form.conclusion,
        verifyDate: form.verifyDate,
        remark: form.remark
      })
      ElMessage.success(abnormal.value ? '核查结果已提交，地块已标记为面积异常' : '核查结果已提交，地块面积一致')
      visible.value = false
      emit('saved')
    } finally {
      saving.value = false
    }
  })
}
</script>

<style scoped>
.plot-brief { background: #f5faf6; border: 1px solid #e2eee6; border-radius: 10px; padding: 13px 16px; display: flex; align-items: baseline; gap: 14px; flex-wrap: wrap; }
.brief-code { font-size: 18px; font-weight: 800; color: #26452f; }
.brief-owner { font-size: 12.5px; color: #5d7064; }
.brief-area { font-size: 12px; color: #8b9a90; margin-left: auto; }
.diff-line { margin: -4px 0 16px 92px; display: flex; gap: 18px; align-items: center; font-size: 12.5px; color: #6c7d72; flex-wrap: wrap; }
</style>
