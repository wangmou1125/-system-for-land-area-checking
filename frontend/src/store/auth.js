/**
 * 登录态：token 与用户信息持久化到 localStorage，供路由守卫与页面复用。
 */
import {reactive} from 'vue'

const savedUser = localStorage.getItem('lc_user')
export const auth = reactive({
  token: localStorage.getItem('lc_token') || '',
  user: savedUser ? JSON.parse(savedUser) : null
})

export function setAuth(token, user) {
  auth.token = token
  auth.user = user
  localStorage.setItem('lc_token', token)
  localStorage.setItem('lc_user', JSON.stringify(user))
}

export function setUser(user) {
  auth.user = user
  localStorage.setItem('lc_user', JSON.stringify(user))
}

export function clearAuth() {
  auth.token = ''
  auth.user = null
  localStorage.removeItem('lc_token')
  localStorage.removeItem('lc_user')
}

export function isAdmin() {
  return auth.user?.role === 'ADMIN'
}

export function isInspector() {
  return auth.user?.role === 'INSPECTOR'
}

export function isFarmer() {
  return auth.user?.role === 'FARMER'
}
