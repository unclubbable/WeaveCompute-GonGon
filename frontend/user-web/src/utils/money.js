/** 分 → ¥x.xx */
export function formatCents(cents) {
  const n = Number(cents)
  if (!Number.isFinite(n)) return '¥—'
  const sign = n < 0 ? '-' : ''
  return `${sign}¥${(Math.abs(n) / 100).toFixed(2)}`
}

/** 流水增减：正数带 + */
export function formatSignedCents(cents) {
  const n = Number(cents)
  if (!Number.isFinite(n)) return '—'
  if (n > 0) return `+${formatCents(n)}`
  return formatCents(n)
}

/** 元输入 → 分；非法返回 null */
export function yuanToCents(yuan) {
  const n = Number(String(yuan || '').trim())
  if (!Number.isFinite(n) || n <= 0) return null
  return Math.round(n * 100)
}
