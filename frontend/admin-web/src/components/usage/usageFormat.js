import { fmtTime, fmtTokens, fmtYuan } from '../../utils/format.js'

export { fmtTime, fmtTokens, fmtYuan }

/** 中介费等可能为负的金额：负数加 − 号，非负数按普通金额显示，空值 —。 */
export function fmtFee(cents) {
  if (cents == null || cents === '' || Number.isNaN(Number(cents))) return '—'
  const n = Number(cents)
  if (n < 0) return `−${fmtYuan(Math.abs(n))}`
  return fmtYuan(n)
}

/** 占比：分母 <= 0 或无值时显示 —（避免 0/0 与负收入误导）。 */
export function sharePct(part, whole) {
  if (part == null || part === '' || whole == null || whole === '') return '—'
  const p = Number(part)
  const w = Number(whole)
  if (!Number.isFinite(p) || !Number.isFinite(w) || w <= 0) return '—'
  return `${((p / w) * 100).toFixed(1)}%`
}

export function isNegative(value) {
  return value != null && value !== '' && Number(value) < 0
}

/** 只按真实 source 字段归一：API / CHAT。其它值返回空字符串。 */
export function sourceKey(source) {
  const s = String(source ?? '').trim().toUpperCase()
  return s === 'API' || s === 'CHAT' ? s : ''
}

export function isChatSource(source) {
  return sourceKey(source) === 'CHAT'
}

export function isApiSource(source) {
  return sourceKey(source) === 'API'
}

/** 来源文案：只按真实 source 字段，不用「有无 apiKey」猜。 */
export function sourceLabel(source) {
  const raw = String(source ?? '').trim()
  if (!raw) return '—'
  const key = sourceKey(raw)
  if (key === 'API') return 'API'
  if (key === 'CHAT') return '网页端 CHAT'
  return raw
}

/** 调用状态：契约里 status=1 是正常计费，其余为异常；空值 —。 */
export function usageStatusLabel(status) {
  if (status == null || status === '') return '—'
  return Number(status) === 1 ? '正常' : '异常'
}

export function usageStatusClass(status) {
  if (status == null || status === '') return 'off'
  return Number(status) === 1 ? 'ok' : 'warn'
}

export function usageStatusDetail(status) {
  if (status == null || status === '') return ''
  return `status ${status}`
}

export function countText(value) {
  if (value == null || value === '' || Number.isNaN(Number(value))) return '—'
  return Number(value).toLocaleString('en-US')
}
