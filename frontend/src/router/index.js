/**
 * 路由表与访问守卫：未登录跳转登录页，角色不匹配时回到工作台。
 */
import {createRouter, createWebHashHistory} from 'vue-router'
import {auth} from '../store/auth'
import MainLayout from '../layout/MainLayout.vue'

const routes = [
  { path: '/login', name: 'login', component: () => import('../views/Login.vue'), meta: { public: true } },
  {
    path: '/',
    component: MainLayout,
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'dashboard', component: () => import('../views/Dashboard.vue'), meta: { title: '工作台' } },
      { path: 'map', name: 'map', component: () => import('../views/MapView.vue'), meta: { title: '地块一张图' } },
      { path: 'my-plots', name: 'myPlots', component: () => import('../views/MyPlots.vue'), meta: { title: '我的地块', roles: ['FARMER'] } },
      { path: 'plots', name: 'plots', component: () => import('../views/PlotList.vue'), meta: { title: '地块管理', roles: ['ADMIN', 'INSPECTOR'] } },
      { path: 'import', name: 'import', component: () => import('../views/PlotImport.vue'), meta: { title: '批量导入与核算', roles: ['ADMIN', 'INSPECTOR'] } },
      { path: 'tasks', name: 'tasks', component: () => import('../views/TaskList.vue'), meta: { title: '核查任务', roles: ['ADMIN', 'INSPECTOR'] } },
      { path: 'verify', name: 'verify', component: () => import('../views/VerifyList.vue'), meta: { title: '核查记录', roles: ['ADMIN', 'INSPECTOR'] } },
      { path: 'feedback', name: 'feedback', component: () => import('../views/FeedbackList.vue'), meta: { title: '异议反馈' } },
      { path: 'changes', name: 'changes', component: () => import('../views/ChangeList.vue'), meta: { title: '变更留痕', roles: ['ADMIN', 'INSPECTOR'] } },
      { path: 'notices', name: 'notices', component: () => import('../views/NoticeView.vue'), meta: { title: '通知公告' } },
      { path: 'profile', name: 'profile', component: () => import('../views/Profile.vue'), meta: { title: '个人中心' } },
      { path: 'users', name: 'users', component: () => import('../views/admin/UserList.vue'), meta: { title: '用户管理', roles: ['ADMIN'] } },
      { path: 'regions', name: 'regions', component: () => import('../views/admin/RegionList.vue'), meta: { title: '行政区划', roles: ['ADMIN'] } },
      { path: 'configs', name: 'configs', component: () => import('../views/admin/ConfigList.vue'), meta: { title: '系统配置', roles: ['ADMIN'] } },
      { path: 'notice-admin', name: 'noticeAdmin', component: () => import('../views/admin/NoticeList.vue'), meta: { title: '公告管理', roles: ['ADMIN'] } },
      { path: 'logs', name: 'logs', component: () => import('../views/admin/LogList.vue'), meta: { title: '操作日志', roles: ['ADMIN'] } },
      { path: 'dicts', name: 'dicts', component: () => import('../views/admin/DictList.vue'), meta: { title: '数据字典', roles: ['ADMIN'] } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

router.beforeEach((to) => {
  if (to.meta.public) return true
  if (!auth.token || !auth.user) return { path: '/login' }
  if (to.meta.roles && !to.meta.roles.includes(auth.user.role)) return { path: '/dashboard' }
  return true
})

export default router
