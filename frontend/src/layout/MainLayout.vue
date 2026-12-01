<!-- 主布局：左侧角色菜单、顶部面包屑与用户操作区。 -->
<template>
  <div class="layout">
    <aside class="sidebar" :class="{ collapsed }">
      <div class="logo-area">
        <div class="logo-icon">耕</div>
        <div class="logo-text" v-show="!collapsed">
          <div class="logo-title">耕地确权核查</div>
          <div class="logo-sub">LAND CHECK</div>
        </div>
      </div>

      <div class="role-strip" v-show="!collapsed">
        <span class="role-dot"></span>
        <span>{{ role.label }}工作台</span>
      </div>

      <el-scrollbar class="menu-scroll">
        <el-menu :default-active="$route.path" router :collapse="collapsed" class="side-menu" :collapse-transition="false">
          <el-menu-item-group title="业务工作">
            <el-menu-item index="/dashboard"><el-icon><DataBoard /></el-icon><template #title>工作台</template></el-menu-item>
            <el-menu-item index="/map"><el-icon><MapLocation /></el-icon><template #title>地块一张图</template></el-menu-item>
            <el-menu-item v-if="isFarmer" index="/my-plots"><el-icon><Files /></el-icon><template #title>我的地块</template></el-menu-item>
            <el-menu-item v-if="!isFarmer" index="/plots"><el-icon><Files /></el-icon><template #title>地块管理</template></el-menu-item>
            <el-menu-item v-if="!isFarmer" index="/import"><el-icon><UploadFilled /></el-icon><template #title>批量导入与核算</template></el-menu-item>
            <el-menu-item v-if="!isFarmer" index="/tasks"><el-icon><List /></el-icon><template #title>核查任务</template></el-menu-item>
            <el-menu-item v-if="!isFarmer" index="/verify"><el-icon><Checked /></el-icon><template #title>核查记录</template></el-menu-item>
            <el-menu-item index="/feedback"><el-icon><ChatDotRound /></el-icon><template #title>{{ isFarmer ? '我的反馈' : '异议工单' }}</template></el-menu-item>
            <el-menu-item v-if="!isFarmer" index="/changes"><el-icon><Refresh /></el-icon><template #title>变更留痕</template></el-menu-item>
            <el-menu-item index="/notices"><el-icon><Bell /></el-icon><template #title>通知公告</template></el-menu-item>
          </el-menu-item-group>

          <el-menu-item-group v-if="isAdmin" title="系统管理">
            <el-menu-item index="/users"><el-icon><User /></el-icon><template #title>用户管理</template></el-menu-item>
            <el-menu-item index="/regions"><el-icon><OfficeBuilding /></el-icon><template #title>行政区划</template></el-menu-item>
            <el-menu-item index="/dicts"><el-icon><Collection /></el-icon><template #title>数据字典</template></el-menu-item>
            <el-menu-item index="/configs"><el-icon><Setting /></el-icon><template #title>系统配置</template></el-menu-item>
            <el-menu-item index="/notice-admin"><el-icon><Document /></el-icon><template #title>公告管理</template></el-menu-item>
            <el-menu-item index="/logs"><el-icon><Tickets /></el-icon><template #title>操作日志</template></el-menu-item>
          </el-menu-item-group>
        </el-menu>
      </el-scrollbar>

      <div class="sidebar-foot" v-show="!collapsed">
        <span>阜蒙县 · 太平镇</span>
        <span class="ver">v1.0</span>
      </div>
    </aside>

    <div class="main-wrap">
      <header class="topbar">
        <div class="topbar-left">
          <el-button text class="collapse-btn" @click="collapsed = !collapsed">
            <el-icon :size="18"><Fold v-if="!collapsed" /><Expand v-else /></el-icon>
          </el-button>
          <div class="crumb">
            <span class="crumb-root">耕地确权</span>
            <el-icon><ArrowRight /></el-icon>
            <span class="crumb-current">{{ $route.meta.title }}</span>
          </div>
        </div>
        <div class="topbar-right">
          <div class="today">{{ today }}</div>
          <el-tag :type="role.type" effect="light" round size="small">{{ role.label }}</el-tag>
          <el-dropdown trigger="click" @command="onCommand">
            <div class="user-chip">
              <div class="avatar">{{ (user.realName || user.username || '?').slice(0, 1) }}</div>
              <div class="user-meta">
                <div class="user-name">{{ user.realName || user.username }}</div>
                <div class="user-role">{{ user.username }}</div>
              </div>
              <el-icon><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile"><el-icon><User /></el-icon>个人中心</el-dropdown-item>
                <el-dropdown-item command="logout" divided><el-icon><SwitchButton /></el-icon>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="main-content">
        <router-view v-slot="{ Component }">
          <component :is="Component" :key="$route.fullPath" />
        </router-view>
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  DataBoard, MapLocation, Files, UploadFilled, List, Checked, ChatDotRound, Refresh, Bell,
  User, OfficeBuilding, Collection, Setting, Document, Tickets, Fold, Expand, ArrowRight,
  ArrowDown, SwitchButton
} from '@element-plus/icons-vue'
import { api } from '../api'
import { auth, clearAuth, isAdmin as isAdminRole, isFarmer as isFarmerRole } from '../store/auth'
import { roleMap } from '../utils/format'

const router = useRouter()
const collapsed = ref(false)
const user = computed(() => auth.user || {})
const role = computed(() => roleMap[user.value.role] || { label: '用户', type: 'info' })
const isAdmin = computed(() => isAdminRole())
const isFarmer = computed(() => isFarmerRole())
const today = new Date().toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric', weekday: 'long' })

async function onCommand(cmd) {
  if (cmd === 'profile') return router.push('/profile')
  if (cmd === 'logout') {
    try {
      await ElMessageBox.confirm('确定要退出当前账号吗？', '退出登录', { type: 'warning', confirmButtonText: '退出', cancelButtonText: '取消' })
    } catch (e) {
      return
    }
    try { await api.logout() } catch (e) { /* ignore */ }
    clearAuth()
    ElMessage.success('已安全退出')
    router.replace('/login')
  }
}
</script>

<style scoped>
.layout { display: flex; height: 100vh; overflow: hidden; background: var(--lc-bg); }
.sidebar { width: 234px; flex: 0 0 234px; background: linear-gradient(180deg, #143726 0%, #102b1d 100%); display: flex; flex-direction: column; transition: all .2s; color: #dcebe1; }
.sidebar.collapsed { width: 68px; flex-basis: 68px; }
.logo-area { display: flex; align-items: center; gap: 11px; padding: 18px 16px 15px; border-bottom: 1px solid rgba(255,255,255,.07); min-height: 70px; }
.logo-icon { width: 38px; height: 38px; flex: 0 0 38px; border-radius: 10px; display: grid; place-items: center; font-weight: 800; font-size: 19px; color: #173f2c; background: linear-gradient(135deg, #e7d3a5, #caa25a); }
.logo-title { font-size: 14.5px; font-weight: 800; letter-spacing: 1px; color: #f0f7f1; white-space: nowrap; }
.logo-sub { font-size: 8px; letter-spacing: 3px; color: #7fa08c; margin-top: 2px; }
.role-strip { margin: 13px 16px 5px; padding: 7px 11px; border-radius: 8px; background: rgba(255,255,255,.055); font-size: 11.5px; color: #a9c5b3; display: flex; align-items: center; gap: 7px; white-space: nowrap; }
.role-dot { width: 6px; height: 6px; border-radius: 50%; background: #6fcf97; box-shadow: 0 0 8px #6fcf97; }
.menu-scroll { flex: 1; overflow: hidden; }
.side-menu { border: none; background: transparent; --el-menu-bg-color: transparent; --el-menu-text-color: #b9cfc0; --el-menu-hover-bg-color: rgba(255,255,255,.06); --el-menu-active-color: #ffffff; padding: 6px 8px; }
.side-menu :deep(.el-menu-item) { height: 43px; line-height: 43px; border-radius: 8px; margin: 3px 0; font-size: 13.5px; }
.side-menu :deep(.el-menu-item.is-active) { background: linear-gradient(90deg, #2f7a4d, #256240); color: #fff; box-shadow: 0 5px 14px rgba(0,0,0,.18); }
.side-menu :deep(.el-menu-item-group__title) { padding: 12px 12px 6px !important; font-size: 10px; letter-spacing: 2px; color: #6f8d7b; }
.sidebar-foot { padding: 12px 18px; border-top: 1px solid rgba(255,255,255,.07); display: flex; justify-content: space-between; font-size: 10.5px; color: #6f8d7b; }
.ver { color: #55715f; }
.main-wrap { flex: 1; min-width: 0; display: flex; flex-direction: column; }
.topbar { height: 64px; flex: 0 0 64px; background: #fff; border-bottom: 1px solid #e9efea; display: flex; align-items: center; justify-content: space-between; padding: 0 22px 0 10px; box-shadow: 0 1px 4px rgba(20,55,38,.03); }
.topbar-left { display: flex; align-items: center; gap: 6px; }
.collapse-btn { color: #5c6f63; }
.crumb { display: flex; align-items: center; gap: 7px; font-size: 13px; color: #95a39a; }
.crumb-current { color: #263d2f; font-weight: 700; font-size: 14.5px; }
.topbar-right { display: flex; align-items: center; gap: 15px; }
.today { font-size: 12px; color: #8b9a90; }
.user-chip { display: flex; align-items: center; gap: 9px; cursor: pointer; padding: 4px 6px; border-radius: 10px; }
.user-chip:hover { background: #f4f8f5; }
.avatar { width: 34px; height: 34px; border-radius: 50%; background: linear-gradient(135deg, #37845a, #225f3c); color: #fff; display: grid; place-items: center; font-weight: 700; font-size: 14px; }
.user-name { font-size: 13px; font-weight: 700; color: #22362a; line-height: 1.2; }
.user-role { font-size: 10.5px; color: #94a299; margin-top: 2px; }
.main-content { flex: 1; overflow-y: auto; background: var(--lc-bg); }
@media (max-width: 900px) {
  .sidebar { width: 68px; flex-basis: 68px; }
  .logo-text, .role-strip, .sidebar-foot, .side-menu :deep(.el-menu-item span) { display: none; }
  .today { display: none; }
}
</style>
