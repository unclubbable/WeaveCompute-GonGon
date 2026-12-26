/** 用户端控制台日期范围辅助：YYYY-MM-DD，含首尾两天。 */

function pad(n) {
  return String(n).padStart(2, '0')
}

export function dateToStr(date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

export function todayStr(now = new Date()) {
  return dateToStr(now)
}

export function addDays(dateStr, days) {
  const [y, m, d] = String(dateStr).split('-').map(Number)
  const date = new Date(y, m - 1, d)
  date.setDate(date.getDate() + Number(days || 0))
  return dateToStr(date)
}

export function isValidDateStr(value) {
  if (typeof value !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return false
  const [y, m, d] = value.split('-').map(Number)
  if (m < 1 || m > 12 || d < 1 || d > 31) return false
  const date = new Date(y, m - 1, d)
  return date.getFullYear() === y && date.getMonth() === m - 1 && date.getDate() === d
}

/** 预设：today | 7d | 30d | all | custom */
export function rangeForPreset(preset, today = todayStr()) {
  if (preset === 'today') return { from: today, to: today }
  if (preset === '7d') return { from: addDays(today, -6), to: today }
  if (preset === '30d') return { from: addDays(today, -29), to: today }
  return { from: '', to: '' }
}

export function presetFromRange(from, to, today = todayStr()) {
  if (!from || !to) return 'all'
  if (from === today && to === today) return 'today'
  if (from === addDays(today, -6) && to === today) return '7d'
  if (from === addDays(today, -29) && to === today) return '30d'
  return 'custom'
}

/** 紧凑日期：同一年省略年份。 */
export function shortDate(value, today = todayStr()) {
  if (!isValidDateStr(value)) return '—'
  return value.slice(0, 4) === today.slice(0, 4) ? value.slice(5).replace('-', '/') : value
}

export function rangeLabel(preset, from, to, today = todayStr()) {
  if (preset === 'all') return '全部时间'
  if (preset === 'today') return '今日'
  if (preset === '7d') return '近 7 日'
  if (preset === '30d') return '近 30 日'
  if (!from || !to) return '全部时间'
  if (from === to) return shortDate(from, today)
  return `${shortDate(from, today)} - ${shortDate(to, today)}`
}

/** 月份日期（用于标题与提示）：12 月 20 日 */
export function dayLabel(value) {
  if (!isValidDateStr(value)) return '—'
  const [, m, d] = value.split('-').map(Number)
  return `${m} 月 ${d} 日`
}

export const PRESET_OPTIONS = [
  { value: 'today', label: '今日' },
  { value: '7d', label: '近 7 日' },
  { value: '30d', label: '近 30 日' },
  { value: 'all', label: '全部' },
  { value: 'custom', label: '自定义' },
]

export function firstQueryValue(value) {
  if (Array.isArray(value)) return value.length ? String(value[0] ?? '') : ''
  return value == null ? '' : String(value)
}

export function positiveInt(value) {
  const n = Number(firstQueryValue(value))
  if (!Number.isFinite(n) || n < 1) return null
  return Math.trunc(n)
}
