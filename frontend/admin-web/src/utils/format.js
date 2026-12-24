export function isBlank(value) {
  return value === null || value === undefined || value === ''
}

export function toNumberOrNull(value) {
  if (isBlank(value)) return null
  const n = Number(value)
  return Number.isFinite(n) ? n : null
}

/** 分 → ¥x.xx */
export function fmtYuan(cents) {
  if (isBlank(cents) || Number.isNaN(Number(cents))) return '—'
  return `¥${(Number(cents) / 100).toFixed(2)}`
}

/** 分 → +¥0.20 / −¥0.20 */
export function fmtSignedYuan(cents) {
  if (isBlank(cents) || Number.isNaN(Number(cents))) return '—'
  const v = Number(cents) / 100
  return `${v >= 0 ? '+' : '−'}¥${Math.abs(v).toFixed(2)}`
}

export function fmtCtx(value) {
  if (isBlank(value) || Number.isNaN(Number(value))) return '—'
  const v = Number(value)
  if (v >= 1000000) return `${(v / 1000000).toFixed(v % 1000000 === 0 ? 0 : 1)}M`
  if (v >= 1000) return `${Math.round(v / 1000)}K`
  return String(v)
}

export function fmtTokens(value) {
  return Number(value || 0).toLocaleString('en-US')
}

/** 2026-12-21T15:03:39 → 12-21 15:03 */
export function fmtTime(value) {
  const m = /^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})/.exec(String(value || ''))
  return m ? `${m[2]}-${m[3]} ${m[4]}:${m[5]}` : String(value || '—')
}

/** 2026-12-21T15:03:39 → 2026-12-21 */
export function fmtDate(value) {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(value || ''))
  return m ? `${m[1]}-${m[2]}-${m[3]}` : String(value || '—')
}

/** 2026-12-21T15:03:39 → 12-21 */
export function fmtMonthDay(value) {
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(value || ''))
  return m ? `${m[2]}-${m[3]}` : '—'
}

/** "TEXT,IMAGE,FILE" → ['TEXT','IMAGE','FILE'] */
export function splitCsv(value) {
  return String(value || '')
    .split(/[,，]/)
    .map((s) => s.trim())
    .filter(Boolean)
}

export function joinCsv(list) {
  const arr = Array.isArray(list) ? list.map((s) => String(s).trim()).filter(Boolean) : []
  return arr.length ? arr.join(',') : null
}

export const CATEGORY_OPTIONS = [
  { value: 'TEXT', label: '文本' },
  { value: 'IMAGE', label: '生图' },
  { value: 'VIDEO', label: '视频' },
  { value: 'AUDIO', label: '音频' },
  { value: 'EMBEDDING', label: '嵌入' },
]

export function categoryLabel(value) {
  return CATEGORY_OPTIONS.find((c) => c.value === value)?.label || value || '—'
}

export const INPUT_MODALITY_OPTIONS = [
  { value: 'TEXT', label: '文本' },
  { value: 'IMAGE', label: '图片' },
  { value: 'FILE', label: '文件' },
  { value: 'AUDIO', label: '音频' },
  { value: 'VIDEO', label: '视频' },
]

export const OUTPUT_MODALITY_OPTIONS = [
  { value: 'TEXT', label: '文本' },
  { value: 'IMAGE', label: '图片' },
  { value: 'VIDEO', label: '视频' },
  { value: 'AUDIO', label: '音频' },
  { value: 'EMBEDDING', label: '嵌入' },
]

const MODALITY_LABEL = Object.fromEntries([...INPUT_MODALITY_OPTIONS, ...OUTPUT_MODALITY_OPTIONS].map((o) => [o.value, o.label]))

export function modalityLabel(value) {
  return MODALITY_LABEL[value] || value
}

export function modalitiesText(value) {
  const arr = splitCsv(value)
  return arr.length ? arr.map(modalityLabel).join(' / ') : '—'
}
