<!-- 异议反馈弹窗：选择地块、填写问题与上传图片。 -->
<template>
  <el-dialog
    v-model="visible"
    title="提交异议反馈"
    width="600px"
    :destroy-on-close="true">
    <el-alert
      type="info"
      :closable="false"
      show-icon
      style="margin-bottom: 16px"
      title="如发现地块位置、面积、权属人信息与实际不符，请在此提交反馈，核查人员将及时受理。" />

    <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
      <el-form-item label="反馈地块" prop="plotId">
        <el-select
          v-model="form.plotId"
          filterable
          placeholder="选择本人名下的地块"
          style="width: 100%">
          <el-option
            v-for="p in plots"
            :key="p.id"
            :label="`${p.plotCode} · ${p.villageGroup || ''} · ${num(p.confirmArea)} 亩`"
            :value="p.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="反馈标题" prop="title">
        <el-input
          v-model="form.title"
          placeholder="简要描述问题，如：地块东侧边界与实际不符"
          maxlength="80"
          show-word-limit />
      </el-form-item>
      <el-form-item label="问题描述" prop="content">
        <el-input
          v-model="form.content"
          type="textarea"
          :rows="4"
          placeholder="请详细说明地块信息、面积或权属存在的问题"
          maxlength="1000"
          show-word-limit />
      </el-form-item>
      <el-form-item label="联系电话">
        <el-input
          v-model="form.contactPhone"
          placeholder="便于核查人员与您联系" />
      </el-form-item>
      <el-form-item label="佐证图片">
        <div class="image-upload">
          <div class="thumbs">
            <div class="thumb" v-for="(img, i) in images" :key="img.path">
              <img :src="'/' + img.path" alt="" />
              <span class="remove" @click="images.splice(i, 1)">×</span>
            </div>
            <el-upload
              :show-file-list="false"
              :http-request="uploadImage"
              accept="image/*">
              <div class="thumb add" :class="{ loading: uploading }">
                <el-icon v-if="!uploading"><Plus /></el-icon>
                <el-icon v-else class="is-loading"><Loading /></el-icon>
                <span>{{ uploading ? "上传中" : "添加图片" }}</span>
              </div>
            </el-upload>
          </div>
        </div>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit"
        >提交反馈</el-button
      >
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref, watch } from "vue";
import { ElMessage } from "element-plus";
import { Plus, Loading } from "@element-plus/icons-vue";
import { api } from "../api";
import { auth } from "../store/auth";
import { num } from "../utils/format";

const props = defineProps({
  modelValue: Boolean,
  plots: { type: Array, default: () => [] },
  plotId: [Number, String],
});
const emit = defineEmits(["update:modelValue", "saved"]);

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit("update:modelValue", v),
});
const formRef = ref();
const saving = ref(false);
const uploading = ref(false);
const images = ref([]);
const form = reactive({
  plotId: null,
  title: "",
  content: "",
  contactPhone: "",
});
const rules = {
  plotId: [{ required: true, message: "请选择反馈地块", trigger: "change" }],
  title: [{ required: true, message: "请填写反馈标题", trigger: "blur" }],
  content: [{ required: true, message: "请填写问题描述", trigger: "blur" }],
};

watch(
  () => props.modelValue,
  (open) => {
    if (!open) return;
    form.plotId = props.plotId || null;
    form.title = "";
    form.content = "";
    form.contactPhone = auth.user?.phone || "";
    images.value = [];
    formRef.value?.clearValidate();
  },
);

async function uploadImage(option) {
  uploading.value = true;
  try {
    const info = await api.uploadFile(option.file, "FEEDBACK");
    images.value.push({ path: info.filePath, name: info.originalName });
    ElMessage.success("图片已上传");
  } finally {
    uploading.value = false;
  }
}

function submit() {
  formRef.value.validate(async (valid) => {
    if (!valid) return;
    saving.value = true;
    try {
      await api.feedbackCreate({
        plotId: form.plotId,
        title: form.title,
        content: form.content,
        contactPhone: form.contactPhone,
        images: images.value.map((i) => i.path),
      });
      ElMessage.success("反馈已提交，工作人员将尽快受理");
      visible.value = false;
      emit("saved");
    } finally {
      saving.value = false;
    }
  });
}
</script>

<style scoped>
.thumbs {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}
.thumb {
  position: relative;
  width: 84px;
  height: 84px;
  border-radius: 9px;
  overflow: hidden;
  border: 1px solid #e3ebe5;
  background: #f7faf7;
}
.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.thumb .remove {
  position: absolute;
  right: 3px;
  top: 2px;
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.55);
  color: #fff;
  display: grid;
  place-items: center;
  font-size: 13px;
  cursor: pointer;
}
.thumb.add {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  color: #93a198;
  font-size: 11px;
  cursor: pointer;
  border-style: dashed;
}
.thumb.add:hover {
  border-color: #9cc5ad;
  color: var(--lc-primary);
}
.thumb.add.loading {
  pointer-events: none;
}
</style>
