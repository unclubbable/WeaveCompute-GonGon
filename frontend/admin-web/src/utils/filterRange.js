/**
 * Admin list filter date helpers. All dates are local calendar days in
 * yyyy-MM-dd; backend treats from/to as inclusive local days.
 */
export function toDateStr(date) {
  const d = date instanceof Date ? date : new Date(date)
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

export function todayStr() {
  return toDateStr(new Date())
}

export function addDays(dateStr, delta) {
  const [y, m, d] = String(dateStr || todayStr()).split('-').map(Number)
  const date = new Date(y, (m || 1) - 1, d || 1)
  date.setDate(date.getDate() + Number(delta || 0))
  return toDateStr(date)
}

export function dayDiff(fromStr, toStr) {
  const [fy, fm, fd] = String(fromStr || '').split('-').map(Number)
  const [ty, tm, td] = String(toStr || '').split('-').map(Number)
  if (!fy || !ty) return NaN
  const a = Date.UTC(fy, fm - 1, fd)
  const b = Date.UTC(ty, tm - 1, td)
  return Math.round((b - a) / 86400000)
}

export const RANGE_PRESETS = [
  { value: 'today', label: '今日', days: 1 },
  { value: '7d', label: '近 7 日', days: 7 },
  { value: '30d', label: '近 30 日', days: 30 },
]

/** preset -> {from, to}; custom needs caller range. */
export function rangeForPreset(preset, anchor = todayStr()) {
  const hit = RANGE_PRESETS.find((p) => p.value === preset)
  if (!hit) return { from: anchor, to: anchor }
  return { from: addDays(anchor, -(hit.days - 1)), to: anchor }
}

export function detectPreset(from, to, anchor = todayStr()) {
  if (!from || !to) return 'custom'
  for (const p of RANGE_PRESETS) {
    const r = rangeForPreset(p.value, anchor)
    if (r.from === from && r.to === to) return p.value
  }
  return 'custom'
}

export function rangeLabel(from, to) {
  const preset = detectPreset(from, to)
  if (preset === 'today') return '今日'
  if (preset === '7d') return '近 7 日'
  if (preset === '30d') return '近 30 日'
  if (from && to) return `${from} 至 ${to}`
  return '全部时间'
}

export function isValidDateStr(v) {
  return /^\d{4}-\d{2}-\d{2}$/.test(String(v || ''))
}
