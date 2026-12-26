/** 兼容后端 LocalDateTime 字符串或 Jackson 数组 */
export function parseDateTime(raw) {
  if (raw == null || raw === '') return null
  if (Array.isArray(raw) && raw.length >= 3) {
    const [y, m, d, h = 0, mi = 0, s = 0] = raw
    return new Date(y, m - 1, d, h, mi, s)
  }
  const str = String(raw).replace(' ', 'T')
  const d = new Date(str)
  return Number.isNaN(d.getTime()) ? null : d
}

export function formatDateTime(raw) {
  const d = parseDateTime(raw)
  if (!d) return '—'
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

export function formatDateKey(raw) {
  const d = parseDateTime(raw)
  if (!d) return ''
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

export function dayKeysBack(days) {
  const out = []
  const now = new Date()
  now.setHours(0, 0, 0, 0)
  for (let i = days - 1; i >= 0; i -= 1) {
    const d = new Date(now)
    d.setDate(now.getDate() - i)
    const pad = (n) => String(n).padStart(2, '0')
    out.push(`${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`)
  }
  return out
}
