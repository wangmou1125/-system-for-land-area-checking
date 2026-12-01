<!-- 登录页：账号密码登录与最新公告展示。 -->
<template>
  <div class="login-page login-bg">
    <div class="bg-orb orb-a"></div>
    <div class="bg-orb orb-b"></div>

    <div class="login-wrap">
      <section class="brand-panel">
        <div class="brand-line">
          <div class="logo">耕</div>
          <div class="brand-copy">
            <div class="brand-name">耕地确权核查平台</div>
            <div class="brand-en">LAND RIGHTS VERIFICATION</div>
          </div>
        </div>

        <h1>
          农村耕地确权
          <span class="hl">土地面积核查系统</span>
        </h1>
        <p class="slogan">WebGIS 一张图 · 拐点坐标自动算面积 · 核查全过程留痕</p>

        <div class="feature-list">
          <div class="feature" v-for="f in features" :key="f.title">
            <div class="f-icon"><el-icon><component :is="f.icon" /></el-icon></div>
            <div>
              <div class="f-title">{{ f.title }}</div>
              <div class="f-desc">{{ f.desc }}</div>
            </div>
          </div>
        </div>

        <div class="metric-row">
          <div class="metric" v-for="m in metrics" :key="m.label">
            <div class="m-icon"><el-icon><component :is="m.icon" /></el-icon></div>
            <div class="m-text">
              <b>{{ m.value }}</b>
              <span>{{ m.label }}</span>
            </div>
          </div>
        </div>

        <div class="login-notice" v-if="notices.length">
          <div class="ni"><el-icon><Bell /></el-icon></div>
          <div class="nt">
            <span class="nt-label">最新公告</span>
            <span class="notice-text">{{ notices[0].title }}</span>
          </div>
        </div>
      </section>

      <section class="login-card">
        <div class="card-head">
          <div class="card-eyebrow">WELCOME BACK</div>
          <h2>账号登录</h2>
          <p>请输入账号与密码登录系统</p>
        </div>

        <el-form :model="form" :rules="rules" ref="formRef" size="large" @keyup.enter="submit">
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="请输入登录账号" :prefix-icon="User" clearable />
          </el-form-item>
          <el-form-item prop="password">
            <el-input v-model="form.password" type="password" show-password placeholder="请输入登录密码" :prefix-icon="Lock" />
          </el-form-item>
          <el-button type="primary" class="login-btn" :loading="loading" @click="submit">登 录</el-button>
        </el-form>

        <div class="login-foot">
          <span class="foot-dot"></span>
          辽宁省阜新蒙古族自治县太平镇 · 耕地确权核查项目
        </div>
      </section>
    </div>

    <div class="copyright">© 2026 农村耕地确权土地面积核查系统 · 毕业设计演示</div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  User,
  Lock,
  Bell,
  MapLocation,
  DataAnalysis,
  DocumentChecked,
  Files,
  UserFilled,
  Warning,
  DataLine
} from '@element-plus/icons-vue'
import { api } from '../api'
import { setAuth } from '../store/auth'

const router = useRouter()
const formRef = ref()
const loading = ref(false)
const notices = ref([])
const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入登录账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入登录密码', trigger: 'blur' }]
}
const features = [
  { icon: MapLocation, title: '地块一张图', desc: '离线卫星底图，鼠标悬停即可查看权属人与联系电话' },
  { icon: DataAnalysis, title: '面积自动核算', desc: '导入拐点坐标自动计算实测面积，与确权面积智能比对' },
  { icon: DocumentChecked, title: '核查全程留痕', desc: '任务、记录、佐证材料、变更信息统一归档可追溯' }
]
const metrics = [
  { value: '121', label: '确权地块', icon: Files },
  { value: '20', label: '权属农户', icon: UserFilled },
  { value: '7', label: '重叠地块', icon: Warning },
  { value: '8', label: '面积异常', icon: DataLine }
]

onMounted(async () => {
  try {
    const data = await api.publicNotices()
    notices.value = data || []
  } catch (e) {
    /* ignore */
  }
})

async function doLogin(username, password) {
  loading.value = true
  try {
    const data = await api.login({ username, password })
    setAuth(data.token, data.user)
    ElMessage.success(`欢迎回来，${data.user.realName || data.user.username}`)
    router.replace('/dashboard')
  } finally {
    loading.value = false
  }
}

function submit() {
  formRef.value.validate((valid) => {
    if (valid) doLogin(form.username, form.password)
  })
}
</script>

<style scoped>
.login-page {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px 20px 56px;
  overflow: hidden;
}
.login-page::before {
  content: "";
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(255, 255, 255, .035) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, .035) 1px, transparent 1px);
  background-size: 56px 56px;
  pointer-events: none;
}
.login-page::after {
  content: "";
  position: absolute;
  inset: -10% -5%;
  background: repeating-radial-gradient(circle at 82% 28%, rgba(255, 255, 255, .055) 0 1px, transparent 1px 86px);
  opacity: .55;
  pointer-events: none;
}
.bg-orb {
  position: absolute;
  border-radius: 50%;
  filter: blur(72px);
  pointer-events: none;
}
.orb-a {
  width: 460px;
  height: 460px;
  left: -140px;
  top: -120px;
  background: rgba(86, 163, 116, .40);
}
.orb-b {
  width: 420px;
  height: 420px;
  right: -110px;
  bottom: -150px;
  background: rgba(202, 162, 90, .26);
}

.login-wrap {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: 1.15fr 440px;
  gap: 64px;
  width: min(1200px, 100%);
  align-items: center;
}
.brand-panel { color: #eaf3ec; padding: 10px 0 10px 12px; }

.brand-line { display: flex; align-items: center; gap: 14px; margin-bottom: 40px; max-width: 560px; }
.logo {
  width: 54px;
  height: 54px;
  border-radius: 15px;
  display: grid;
  place-items: center;
  font-size: 26px;
  font-weight: 800;
  color: #173f2c;
  background: linear-gradient(140deg, #f0dcb2, #caa25a 78%);
  box-shadow: 0 10px 26px rgba(0, 0, 0, .26), inset 0 1px 0 rgba(255, 255, 255, .55);
}
.brand-copy { flex: 1; min-width: 0; }
.brand-name { font-size: 17px; font-weight: 700; letter-spacing: 1.2px; }
.brand-en { font-size: 9px; letter-spacing: 3px; color: #93b3a0; margin-top: 4px; }

h1 {
  font-size: 46px;
  line-height: 1.26;
  margin: 0 0 18px;
  letter-spacing: 1px;
  font-weight: 800;
  color: #f4f9f5;
  text-shadow: 0 2px 18px rgba(0, 0, 0, .18);
}
h1 .hl {
  display: block;
  background: linear-gradient(100deg, #f7ecd2 8%, #dcb878 62%, #caa25a);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
.slogan { font-size: 14.5px; color: #a3c2ae; margin: 0 0 34px; letter-spacing: .6px; }

.feature-list { display: flex; flex-direction: column; gap: 12px; max-width: 520px; }
.feature {
  display: flex;
  gap: 14px;
  align-items: flex-start;
  padding: 13px 15px;
  border-radius: 13px;
  background: rgba(255, 255, 255, .045);
  border: 1px solid rgba(255, 255, 255, .075);
  transition: background .2s, border-color .2s, transform .2s;
}
.feature:hover {
  background: rgba(255, 255, 255, .08);
  border-color: rgba(217, 196, 147, .32);
  transform: translateX(3px);
}
.f-icon {
  flex: 0 0 38px;
  width: 38px;
  height: 38px;
  border-radius: 11px;
  display: grid;
  place-items: center;
  font-size: 18px;
  color: #e0c489;
  background: linear-gradient(150deg, rgba(224, 196, 137, .18), rgba(224, 196, 137, .06));
  border: 1px solid rgba(224, 196, 137, .22);
}
.f-title { font-size: 14.5px; font-weight: 700; color: #f1f8f2; }
.f-desc { font-size: 12.5px; color: #9fbea9; margin-top: 4px; line-height: 1.6; }

.metric-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
  margin-top: 36px;
  padding-top: 26px;
  border-top: 1px solid rgba(255, 255, 255, .13);
  max-width: 560px;
}
.metric {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 12px;
  border-radius: 12px;
  background: rgba(0, 0, 0, .17);
  border: 1px solid rgba(255, 255, 255, .06);
  transition: transform .2s, border-color .2s;
}
.metric:hover { transform: translateY(-2px); border-color: rgba(217, 196, 147, .3); }
.m-icon {
  flex: none;
  width: 31px;
  height: 31px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  font-size: 15px;
  color: #e3ca93;
  background: rgba(227, 202, 147, .12);
}
.m-text { min-width: 0; }
.metric b {
  display: block;
  font-size: 22px;
  line-height: 1.1;
  color: #f7eed9;
  letter-spacing: .5px;
  font-variant-numeric: tabular-nums;
}
.metric span { font-size: 11px; color: #96b5a2; letter-spacing: .3px; }

.login-notice {
  margin-top: 26px;
  display: inline-flex;
  align-items: center;
  gap: 11px;
  padding: 10px 15px 10px 11px;
  border-radius: 12px;
  background: rgba(0, 0, 0, .20);
  border: 1px solid rgba(255, 255, 255, .06);
  max-width: 540px;
}
.login-notice .ni {
  flex: none;
  width: 28px;
  height: 28px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  font-size: 14px;
  color: #e3ca93;
  background: rgba(227, 202, 147, .13);
}
.login-notice .nt { min-width: 0; display: flex; flex-direction: column; gap: 2px; }
.login-notice .nt-label { font-size: 10px; letter-spacing: 2px; color: #8fae9b; }
.login-notice .notice-text {
  color: #d3e4d8;
  font-size: 12.5px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.login-card {
  position: relative;
  overflow: hidden;
  background: linear-gradient(180deg, #ffffff 0%, #f8fbf8 100%);
  border-radius: 22px;
  padding: 40px 40px 28px;
  box-shadow: 0 34px 86px rgba(3, 16, 10, .46), 0 0 0 1px rgba(255, 255, 255, .5) inset;
}
.login-card::before {
  content: "";
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 4px;
  background: linear-gradient(90deg, #2f7a4d, #d5b273 55%, #2f7a4d);
}
.login-card::after {
  content: "";
  position: absolute;
  width: 220px;
  height: 220px;
  right: -90px;
  top: -90px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(47, 122, 77, .10), transparent 70%);
  pointer-events: none;
}

.card-eyebrow { font-size: 10px; letter-spacing: 3px; color: #9aab9f; font-weight: 700; }
.card-head h2 { font-size: 26px; margin: 9px 0 6px; color: #1d2f24; letter-spacing: .5px; }
.card-head p { font-size: 12.5px; color: #8b9a90; margin: 0 0 26px; }

.login-card :deep(.el-form-item) { margin-bottom: 22px; }
.login-card :deep(.el-input__wrapper) {
  border-radius: 11px;
  background: #f6f9f6;
  box-shadow: 0 0 0 1px #e4ece5 inset;
  padding: 3px 13px;
  height: 46px;
  transition: box-shadow .2s, background .2s;
}
.login-card :deep(.el-input__wrapper:hover) { box-shadow: 0 0 0 1px #cfdfd3 inset; }
.login-card :deep(.el-input__wrapper.is-focus) {
  background: #fff;
  box-shadow: 0 0 0 1px #3a8a5c inset, 0 0 0 4px rgba(58, 138, 92, .13);
}
.login-card :deep(.el-input__inner) { color: #24372b; }
.login-card :deep(.el-form-item__error) { padding-top: 4px; }

.login-btn {
  width: 100%;
  height: 48px;
  font-size: 15.5px;
  letter-spacing: 6px;
  border-radius: 11px;
  margin-top: 6px;
  border: none;
  background: linear-gradient(135deg, #358a58, #1f5f3c);
  box-shadow: 0 12px 26px rgba(31, 95, 60, .30);
  transition: transform .18s, box-shadow .18s, filter .18s;
}
.login-btn:hover {
  filter: brightness(1.04);
  transform: translateY(-1px);
  box-shadow: 0 15px 32px rgba(31, 95, 60, .36);
}
.login-btn:active { transform: translateY(0); }

.login-foot {
  margin-top: 24px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  font-size: 10.5px;
  color: #a7b4ab;
  letter-spacing: .5px;
}
.foot-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #cbb078;
}

.copyright {
  position: absolute;
  bottom: 16px;
  left: 0;
  right: 0;
  text-align: center;
  color: rgba(255, 255, 255, .34);
  font-size: 11px;
  letter-spacing: .8px;
}

@media (max-width: 1240px) {
  .login-wrap { gap: 44px; }
  h1 { font-size: 40px; }
  .metric-row { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 980px) {
  .login-wrap { grid-template-columns: 1fr; max-width: 460px; gap: 26px; }
  .brand-panel { display: none; }
  .copyright { position: static; margin-top: 22px; }
}
</style>
