<!-- 个人中心：资料维护与密码修改。 -->
<template>
  <div class="page">
    <div class="page-header">
      <div>
        <div class="page-title">个人中心</div>
        <div class="page-sub">维护个人资料与登录密码</div>
      </div>
    </div>

    <div class="profile-grid">
      <div class="card hero-card">
        <div class="hero-bg"></div>
        <div class="hero-avatar">{{ (auth.user?.realName || '用').slice(0, 1) }}</div>
        <div class="hero-name">{{ auth.user?.realName || auth.user?.username }}</div>
        <el-tag :type="roleMeta.type" effect="dark" class="hero-role">{{ roleMeta.label }}</el-tag>
        <div class="hero-rows">
          <div class="hero-row"><span>登录账号</span><b>{{ auth.user?.username }}</b></div>
          <div class="hero-row"><span>联系电话</span><b>{{ auth.user?.phone || '未登记' }}</b></div>
          <div class="hero-row"><span>邮箱</span><b>{{ auth.user?.email || '未登记' }}</b></div>
          <div class="hero-row"><span>最近登录</span><b>{{ dateTime(auth.user?.lastLoginTime) }}</b></div>
        </div>
      </div>

      <div class="right-col">
        <div class="card">
          <div class="card-title">基本资料</div>
          <el-form ref="profileRef" :model="profile" :rules="profileRules" label-width="88px" style="max-width: 520px">
            <el-form-item label="真实姓名" prop="realName">
              <el-input v-model="profile.realName" maxlength="20" />
            </el-form-item>
            <el-form-item label="联系电话" prop="phone">
              <el-input v-model="profile.phone" maxlength="11" />
            </el-form-item>
            <el-form-item label="电子邮箱" prop="email">
              <el-input v-model="profile.email" maxlength="60" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="saveProfile">保存资料</el-button>
              <el-button @click="resetProfile">还原</el-button>
            </el-form-item>
          </el-form>
          <div class="tip">修改姓名与电话后，本人名下地块的权属人信息会同步更新，确保地图悬停信息准确。</div>
        </div>

        <div class="card">
          <div class="card-title">修改密码</div>
          <el-form ref="pwdRef" :model="pwd" :rules="pwdRules" label-width="88px" style="max-width: 520px">
            <el-form-item label="原密码" prop="oldPassword">
              <el-input v-model="pwd.oldPassword" type="password" show-password autocomplete="off" />
            </el-form-item>
            <el-form-item label="新密码" prop="newPassword">
              <el-input v-model="pwd.newPassword" type="password" show-password autocomplete="off" />
            </el-form-item>
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input v-model="pwd.confirmPassword" type="password" show-password autocomplete="off" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="changing" @click="savePassword">更新密码</el-button>
            </el-form-item>
          </el-form>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { auth, clearAuth, setUser } from '../store/auth'
import { dateTime, roleMap } from '../utils/format'

const roleMeta = computed(() => roleMap[auth.user?.role] || { label: '用户', type: 'info' })

const profileRef = ref()
const pwdRef = ref()
const saving = ref(false)
const changing = ref(false)

const profile = reactive({
  realName: auth.user?.realName || '',
  phone: auth.user?.phone || '',
  email: auth.user?.email || ''
})
const pwd = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const profileRules = {
  realName: [{ required: true, message: '请填写真实姓名', trigger: 'blur' }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '请输入有效手机号', trigger: 'blur' }],
  email: [{ type: 'email', message: '请输入有效邮箱', trigger: 'blur' }]
}
const pwdRules = {
  oldPassword: [{ required: true, message: '请填写原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请填写新密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度 6-32 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次填写新密码', trigger: 'blur' },
    {
      validator: (rule, value, cb) => {
        if (value !== pwd.newPassword) return cb(new Error('两次输入的密码不一致'))
        cb()
      },
      trigger: 'blur'
    }
  ]
}

function resetProfile() {
  profile.realName = auth.user?.realName || ''
  profile.phone = auth.user?.phone || ''
  profile.email = auth.user?.email || ''
}

async function saveProfile() {
  await profileRef.value.validate()
  saving.value = true
  try {
    await api.updateProfile({ ...profile })
    const info = await api.info()
    const user = info?.user || info
    if (user) setUser({ ...auth.user, ...user })
    ElMessage.success('个人资料已更新')
  } finally {
    saving.value = false
  }
}

async function savePassword() {
  await pwdRef.value.validate()
  changing.value = true
  try {
    await api.changePassword({ oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
    ElMessage.success('密码修改成功，请重新登录')
    Object.assign(pwd, { oldPassword: '', newPassword: '', confirmPassword: '' })
    clearAuth()
    setTimeout(() => { location.hash = '#/login' }, 500)
  } finally {
    changing.value = false
  }
}
</script>

<style scoped>
.profile-grid {
  display: grid;
  grid-template-columns: 320px 1fr;
  gap: 16px;
  align-items: start;
}
@media (max-width: 1100px) {
  .profile-grid { grid-template-columns: 1fr; }
}
.hero-card {
  position: relative;
  overflow: hidden;
  padding: 0 0 18px;
  text-align: center;
}
.hero-bg {
  height: 96px;
  background: linear-gradient(120deg, #1c4a30, #2f7a4d 60%, #46a06b);
}
.hero-avatar {
  width: 78px;
  height: 78px;
  margin: -39px auto 0;
  border-radius: 50%;
  border: 4px solid #fff;
  display: grid;
  place-items: center;
  font-size: 30px;
  font-weight: 800;
  color: #1c4a30;
  background: linear-gradient(135deg, #f2e4bd, #d8b66a);
  box-shadow: 0 8px 20px rgba(28, 74, 48, .18);
}
.hero-name { margin-top: 10px; font-size: 18px; font-weight: 800; color: #1c3527; }
.hero-role { margin-top: 8px; }
.hero-rows { margin-top: 18px; padding: 0 20px; text-align: left; }
.hero-row {
  display: flex;
  justify-content: space-between;
  padding: 9px 0;
  border-bottom: 1px dashed #eef4f0;
  font-size: 12.5px;
}
.hero-row:last-child { border-bottom: none; }
.hero-row span { color: #8a988e; }
.hero-row b { color: #33473a; font-weight: 600; }
.right-col { display: flex; flex-direction: column; gap: 16px; }
.right-col .card { padding: 18px 22px 8px; }
.tip {
  margin: 4px 0 14px;
  padding: 10px 14px;
  border-radius: 8px;
  background: #f4f9f6;
  border-left: 3px solid var(--lc-primary);
  font-size: 12px;
  color: #5d6f63;
  line-height: 1.7;
}
</style>
