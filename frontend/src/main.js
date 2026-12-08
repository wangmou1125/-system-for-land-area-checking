/** 应用入口：注册图标、全局指令、路由与样式（Element Plus 组件按需引入）。 */
import { createApp } from 'vue'
import { ElLoading } from 'element-plus'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import 'element-plus/theme-chalk/base.css'
import 'element-plus/theme-chalk/el-message.css'
import 'element-plus/theme-chalk/el-message-box.css'
import 'element-plus/theme-chalk/el-loading.css'
import 'leaflet/dist/leaflet.css'
import './styles/global.css'
import App from './App.vue'
import router from './router'

const app = createApp(App)
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}
app.directive('loading', ElLoading.directive)
app.use(router)
app.mount('#app')
