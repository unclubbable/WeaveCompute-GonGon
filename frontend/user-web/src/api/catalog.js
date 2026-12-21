const API_BASE = import.meta.env.VITE_API_BASE || ''

async function getJson(path) {
  const res = await fetch(`${API_BASE}${path}`)
  if (!res.ok) {
    throw new Error(`请求失败（${res.status}）`)
  }
  const body = await res.json()
  if (body.code !== 0) {
    throw new Error(body.msg || '加载失败')
  }
  return body.data
}

/** 广场目录：已上架且 C 端可见 */
export function fetchPlazaCatalog(params = {}) {
  const qs = new URLSearchParams()
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') qs.set(k, String(v))
  })
  const suffix = qs.toString() ? `?${qs}` : ''
  return getJson(`/api/model/catalog${suffix}`)
}

export function fetchPlazaFacets() {
  return getJson('/api/model/catalog/facets')
}

export function fetchPlazaProviders() {
  return getJson('/api/model/catalog/providers')
}

export function fetchPlazaModel(modelCode) {
  return getJson(`/api/model/catalog/code/${encodeURIComponent(modelCode)}`)
}

/** 分/百万 token → ¥x.xx */
export function formatYuanPerMillion(cents) {
  if (cents == null || Number.isNaN(Number(cents))) return '—'
  const yuan = Number(cents) / 100
  return `¥${yuan.toFixed(yuan >= 10 ? 1 : 2)}`
}

export function discountLabel(price, official) {
  if (price == null || official == null || official <= 0 || price >= official) return null
  const fold = Math.round((price / official) * 100) / 10
  if (fold <= 0) return null
  return `${fold % 1 === 0 ? fold.toFixed(0) : fold}折`
}

export const CATEGORY_TABS = [
  { id: 'ALL', label: '全部模型' },
  { id: 'TEXT', label: '文本模型' },
  { id: 'IMAGE', label: '生图模型' },
  { id: 'VIDEO', label: '视频模型' },
  { id: 'AUDIO', label: '音频模型' },
  { id: 'EMBEDDING', label: '嵌入模型' },
]

export function categoryLabel(code) {
  return CATEGORY_TABS.find((t) => t.id === code)?.label || code || '模型'
}
