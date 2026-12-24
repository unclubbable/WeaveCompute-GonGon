import {
  AudioLines,
  Box,
  Image as ImageIcon,
  Layers,
  LayoutGrid,
  MessageSquare,
  Video,
} from 'lucide-vue-next'
import { discountLabel } from '../../api/catalog.js'

export const MODALITY_LABELS = Object.freeze({
  TEXT: '文本',
  IMAGE: '图片',
  FILE: '文件',
  AUDIO: '音频',
  VIDEO: '视频',
})

export const MODALITY_ORDER = ['TEXT', 'IMAGE', 'FILE', 'AUDIO', 'VIDEO']

export function splitCsv(value) {
  return String(value || '')
    .split(/[,，]/)
    .map((part) => part.trim())
    .filter(Boolean)
}

export function formatModalities(value, separator = ' / ') {
  const parts = splitCsv(value).map((part) => MODALITY_LABELS[part] || part)
  return parts.length ? parts.join(separator) : '—'
}

export function fmtCtx(value) {
  if (value == null || value === '' || Number.isNaN(Number(value))) return '—'
  const n = Number(value)
  if (n >= 1_000_000) return `${(n / 1_000_000).toFixed(n % 1_000_000 === 0 ? 0 : 1)}M`
  if (n >= 1000) return `${Math.round(n / 1000)}K`
  return String(n)
}

export function fmtLatency(value) {
  if (value == null || value === '' || Number.isNaN(Number(value))) return '—'
  return `${Number(value)} ms`
}

export function fmtStability(value) {
  if (value == null || value === '' || Number.isNaN(Number(value))) return '—'
  return `${Number(value)}%`
}

export function saveRatio(model) {
  if (!model) return 0
  const official = Number(model.officialPriceIn)
  const price = Number(model.priceIn)
  if (!official || official <= 0 || !Number.isFinite(price) || price >= official) return 0
  return (official - price) / official
}

export function savePercent(model) {
  const ratio = saveRatio(model)
  return ratio > 0 ? Math.round(ratio * 100) : 0
}

/** On a card only one badge is shown: the API badge/status label, otherwise a simple discount. */
export function primaryBadge(model) {
  if (!model) return ''
  if (model.badgeText) return String(model.badgeText)
  return discountLabel(model.priceIn, model.officialPriceIn) || ''
}

export const CATEGORY_VISUALS = Object.freeze({
  ALL: { icon: LayoutGrid, short: '全部' },
  TEXT: { icon: MessageSquare, short: '文本' },
  IMAGE: { icon: ImageIcon, short: '生图' },
  VIDEO: { icon: Video, short: '视频' },
  AUDIO: { icon: AudioLines, short: '音频' },
  EMBEDDING: { icon: Layers, short: '嵌入' },
})

export function categoryIcon(code) {
  return (CATEGORY_VISUALS[code] || {}).icon || Box
}

export const PACK_DEFINITIONS = Object.freeze([
  { id: 'chat', name: '对话与推理', categories: ['TEXT'], icon: MessageSquare },
  { id: 'vision', name: '图像与视频', categories: ['IMAGE', 'VIDEO'], icon: ImageIcon },
  { id: 'vector', name: '检索与嵌入', categories: ['EMBEDDING'], icon: Layers },
  { id: 'audio', name: '音频与语音', categories: ['AUDIO'], icon: AudioLines },
])

const OTHER_PACK = Object.freeze({ id: 'other', name: '其他模型', categories: [], icon: Box })

export function packIdForCategory(category) {
  const def = PACK_DEFINITIONS.find((pack) => pack.categories.includes(category))
  return def ? def.id : OTHER_PACK.id
}

export function packLabel(packId) {
  if (packId === OTHER_PACK.id) return OTHER_PACK.name
  return PACK_DEFINITIONS.find((pack) => pack.id === packId)?.name || '其他模型'
}

/** Build ability groups from the live catalog. Unknown categories don't disappear. */
export function buildPackGroups(models) {
  const groups = PACK_DEFINITIONS.map((def) => ({
    ...def,
    models: models.filter((model) => def.categories.includes(model.category)),
  }))
  const matched = new Set(groups.flatMap((group) => group.models.map((m) => m.modelCode ?? m.id)))
  const rest = models.filter((model) => !matched.has(model.modelCode ?? model.id))
  if (rest.length) groups.push({ ...OTHER_PACK, models: rest })
  return groups.filter((group) => group.models.length > 0)
}

export function modelPath(modelCode) {
  return `/plaza/${encodeURIComponent(modelCode)}`
}
