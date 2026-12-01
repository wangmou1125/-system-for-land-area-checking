/**
 * 展示层格式化工具：状态字典、数值/面积/差异率格式化、日期与文件大小。
 */
export const areaStatus = {
  NORMAL: { label: '面积一致', type: 'success', color: '#2f9e5d' },
  ABNORMAL: { label: '面积异常', type: 'danger', color: '#d9534f' },
  UNMEASURED: { label: '待实测', type: 'warning', color: '#d99b2b' }
}

export const taskStatus = {
  PENDING: { label: '待核查', type: 'warning' },
  PROCESSING: { label: '核查中', type: 'primary' },
  DONE: { label: '已完成', type: 'success' }
}

export const ticketStatus = {
  PENDING: { label: '待受理', type: 'warning' },
  PROCESSING: { label: '处理中', type: 'primary' },
  DONE: { label: '已办结', type: 'success' },
  REJECTED: { label: '已驳回', type: 'info' }
}

export const changeType = {
  AREA: { label: '面积变更', type: 'warning' },
  OWNER: { label: '权属变更', type: 'primary' },
  GEOM: { label: '图形变更', type: 'success' },
  OTHER: { label: '其他', type: 'info' }
}

export const roleMap = {
  ADMIN: { label: '管理员', type: 'danger' },
  INSPECTOR: { label: '核查人员', type: 'primary' },
  FARMER: { label: '农户', type: 'success' }
}

export const taskType = {
  ROUTINE: '例行核查',
  FEEDBACK: '异议核查',
  CHANGE: '变更核查'
}

export const noticeType = {
  NOTICE: { label: '通知', type: 'primary' },
  POLICY: { label: '政策', type: 'warning' },
  WORK: { label: '工作', type: 'success' }
}

/** 数值保留指定小数位，空值显示为 - */
export function num(v, digits = 2) {
  if (v === null || v === undefined || v === '') return '-'
  const n = Number(v)
  if (Number.isNaN(n)) return v
  return n.toFixed(digits)
}

/** 面积格式化，单位统一为亩 */
export function area(v) {
  return v === null || v === undefined || v === '' ? '-' : `${Number(v).toFixed(2)} 亩`
}

/** 差异率格式化，正数补 + 号 */
export function rate(v) {
  if (v === null || v === undefined || v === '') return '-'
  return `${Number(v) > 0 ? '+' : ''}${Number(v).toFixed(2)}%`
}

/** 差异率配色：超过 3% 红色、超过 1% 橙色，其余绿色 */
export function rateClass(v) {
  if (v === null || v === undefined) return ''
  const n = Math.abs(Number(v))
  if (n > 3) return 'danger-text'
  if (n > 1) return 'warning-text'
  return 'success-text'
}

/** 文件大小格式化 */
export function fileSize(size) {
  if (!size) return '-'
  if (size < 1024) return size + ' B'
  if (size < 1024 * 1024) return (size / 1024).toFixed(1) + ' KB'
  return (size / 1024 / 1024).toFixed(2) + ' MB'
}

/** 日期时间显示，兼容后端返回的 ISO 字符串 */
export function dateTime(v) {
  if (!v) return '-'
  return String(v).replace('T', ' ').slice(0, 19)
}

/** 只显示日期部分 */
export function dateOnly(v) {
  if (!v) return '-'
  return String(v).slice(0, 10)
}
