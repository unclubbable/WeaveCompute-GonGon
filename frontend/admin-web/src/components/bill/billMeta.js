import { isValidDateStr } from '../../utils/filterRange.js'

/** 账本业务类型：后端返回真实值，这里只做中文名映射，未知值原样显示。 */
export const BIZ_LABEL = {
  REGISTER_GIFT: '注册赠金',
  ADMIN_GRANT: '管理发放',
  ADMIN_DEDUCT: '管理扣减',
  MODEL_USAGE: '模型扣费',
  USAGE: '模型扣费',
  RECHARGE: '充值入账',
  RECHARGE_MOCK: '模拟充值',
  ALIPAY_RECHARGE: '支付宝充值',
}

export function bizLabel(value) {
  const raw = String(value ?? '').trim()
  if (!raw) return '—'
  return BIZ_LABEL[raw] || raw
}

export function isRechargeBiz(value) {
  const t = String(value ?? '').toUpperCase()
  return t.includes('RECHARGE') || t.includes('ALIPAY')
}

export const NOTIFY_OPTIONS = [
  { value: '', label: '全部' },
  { value: '0', label: '待通知' },
  { value: '1', label: '已发' },
  { value: '2', label: '跳过' },
]

export function notifyLabel(value) {
  if (value == null || value === '') return '—'
  const n = Number(value)
  if (n === 0) return '待通知'
  if (n === 1) return '已发'
  if (n === 2) return '跳过'
  return `通知状态 ${value}`
}

export function notifyTone(value) {
  const n = Number(value)
  if (n === 1) return 'ok'
  if (n === 0) return 'warn'
  return 'off'
}

export const SOURCE_OPTIONS = [
  { value: '', label: '全部' },
  { value: 'API', label: 'API' },
  { value: 'CHAT', label: '网页端 CHAT' },
]

export function sourceKey(value) {
  const s = String(value ?? '').trim().toUpperCase()
  return s === 'API' || s === 'CHAT' ? s : ''
}

export function sourceLabel(value) {
  const raw = String(value ?? '').trim()
  if (!raw) return '—'
  const key = sourceKey(raw)
  if (key === 'API') return 'API'
  if (key === 'CHAT') return '网页端 CHAT'
  return raw
}

export function directionLabel(value) {
  const v = String(value ?? '').trim().toUpperCase()
  if (v === 'IN') return '入账'
  if (v === 'OUT') return '出账'
  return '—'
}

export function qv(value) {
  if (Array.isArray(value)) return value.length ? String(value[0] ?? '') : ''
  return value == null ? '' : String(value)
}

/** URL 中的用户 ID：只接受正整数，规范为不带前导 0 的字符串。 */
export function positiveIntText(value) {
  const raw = qv(value).trim()
  if (!/^\d+$/.test(raw)) return ''
  const n = Number(raw)
  return Number.isSafeInteger(n) && n > 0 ? String(n) : ''
}

/** URL 中的分金额：非负整数（分）。 */
export function nonNegativeIntText(value) {
  const raw = qv(value).trim()
  if (!/^\d+$/.test(raw)) return ''
  const n = Number(raw)
  return Number.isSafeInteger(n) && n >= 0 ? String(n) : ''
}

export function pageFromQuery(value) {
  const raw = qv(value).trim()
  if (!/^\d+$/.test(raw)) return 1
  const n = Number(raw)
  if (!Number.isSafeInteger(n) || n < 1) return 1
  return Math.min(n, 100000)
}

export function isValidRealDate(value) {
  if (!isValidDateStr(value)) return false
  const [y, m, d] = String(value).split('-').map(Number)
  const dt = new Date(Date.UTC(y, m - 1, d))
  return dt.getUTCFullYear() === y && dt.getUTCMonth() === m - 1 && dt.getUTCDate() === d
}

/** 成对的日期范围才生效；非法、反向或半截范围按未设置处理。 */
export function normalizeDateRange(from, to) {
  const f = qv(from).trim()
  const t = qv(to).trim()
  if (!isValidRealDate(f) || !isValidRealDate(t) || f > t) return { from: '', to: '' }
  return { from: f, to: t }
}

/** 2026-12-26T16:44:23 → 2026-12-26 16:44 */
export function formatDateTime(value) {
  const m = /^(\d{4}-\d{2}-\d{2})[T ](\d{2}):(\d{2})/.exec(String(value || ''))
  if (m) return `${m[1]} ${m[2]}:${m[3]}`
  return value ? String(value) : '—'
}

/** 分 → ¥x.xx；负数显示为 −¥x.xx（符号在货币符号之前，便于阅读）。 */
export function formatMoney(cents) {
  if (cents == null || cents === '' || !Number.isFinite(Number(cents))) return '—'
  const n = Number(cents)
  const abs = Math.abs(n) / 100
  return `${n < 0 ? '−' : ''}¥${abs.toFixed(2)}`
}

/** 百分数（后端已按 0–100 返回），null → —。 */
export function formatRate(value) {
  if (value == null || value === '' || !Number.isFinite(Number(value))) return '—'
  const n = Number(value)
  return `${n < 0 ? '−' : ''}${Math.abs(n).toFixed(2)}%`
}

/** 带符号的百分比变化，例如 +12.34% / −3.20% / 0.00%。 */
export function formatSignedPct(value) {
  if (value == null || value === '' || !Number.isFinite(Number(value))) return '—'
  const n = Number(value)
  const sign = n > 0 ? '+' : n < 0 ? '−' : ''
  return `${sign}${Math.abs(n).toFixed(2)}%`
}

/** 带符号的百分点变化，例如 +1.25 个百分点。 */
export function formatSignedPts(value) {
  if (value == null || value === '' || !Number.isFinite(Number(value))) return '—'
  const n = Number(value)
  const sign = n > 0 ? '+' : n < 0 ? '−' : ''
  return `${sign}${Math.abs(n).toFixed(2)} 个百分点`
}

export function countText(value) {
  if (value == null || value === '' || !Number.isFinite(Number(value))) return '—'
  return Number(value).toLocaleString('en-US')
}

export function safeArray(value) {
  return Array.isArray(value) ? value : []
}

export function errorMessage(error, fallback) {
  const msg = String(error?.message || '').trim()
  return msg || fallback
}
