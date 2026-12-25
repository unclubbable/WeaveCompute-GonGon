import { formatYuanPerMillion } from '../../api/catalog.js'

export const CHAT_SAMPLE_PROMPTS = [
  '总结这段会议纪要的结论、分歧和待办。',
  '把这段接口日志整理成三步排查清单。',
  '写一个 Python 示例，调用当前模型并限制输出长度。',
]

export const DEFAULT_TEMPERATURE = 0.7

const CATEGORY_LABEL = { TEXT: '文本', IMAGE: '生图', VIDEO: '视频', AUDIO: '音频', EMBEDDING: '嵌入' }
const MODALITY_LABEL = { TEXT: '文本', IMAGE: '图片输入', FILE: '文件输入', AUDIO: '音频输入', VIDEO: '视频输入' }

export function formatCtx(n) {
  if (!n) return '—'
  if (n >= 1000000) return `${(n / 1000000).toFixed(n % 1000000 === 0 ? 0 : 1)}M`
  return `${Math.round(n / 1000)}K`
}

export function formatBalance(cents) {
  if (cents == null) return '—'
  return `¥${(Number(cents) / 100).toFixed(2)}`
}

export function modelName(model, fallback = '模型') {
  return model?.displayName || model?.modelCode || fallback
}

export function modelMetaLine(model) {
  if (!model) return ''
  return `${model.providerName || '—'} · ${formatCtx(model.ctxLength)} 上下文`
}

export function priceLine(model) {
  if (!model) return ''
  return `输入 ${formatYuanPerMillion(model.priceIn)}/M · 输出 ${formatYuanPerMillion(model.priceOut)}/M`
}

export function modelPriceIn(model) {
  return formatYuanPerMillion(model?.priceIn)
}

export function modelPriceOut(model) {
  return formatYuanPerMillion(model?.priceOut)
}

export function modelTags(model) {
  if (!model) return []
  const tags = []
  const cat = CATEGORY_LABEL[model.category] || '模型'
  tags.push(cat)
  const mods = String(model.inputModalities || '').split(',').map((s) => s.trim()).filter(Boolean)
  for (const mod of mods) {
    const label = MODALITY_LABEL[mod]
    if (label && label !== cat && !tags.includes(label)) tags.push(label)
  }
  return tags.slice(0, 3)
}

/** 会话最近选用模型（侧栏）；真正本轮模型看消息上的 modelCatalogId / modelCode。 */
export function sessionModel(session, models) {
  if (!session) return null
  return (models || []).find((m) => m.id === session.modelCatalogId || m.modelCode === session.modelCode) || null
}

/** 单条消息选用的目录模型；找不到时用快照拼一个展示对象。 */
export function messageModel(message, models) {
  if (!message) return null
  const hit = (models || []).find(
    (m) => m.id === message.modelCatalogId || m.modelCode === message.modelCode
  )
  if (hit) return hit
  if (!message.modelCode && message.modelCatalogId == null) return null
  return {
    id: message.modelCatalogId,
    modelCode: message.modelCode || 'unknown',
    displayName: message.modelCode || '模型',
    category: 'TEXT',
  }
}

function parseDate(value) {
  if (!value) return null
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? null : d
}

function startOfDay(d) {
  return new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime()
}

/** "今天 / 昨天 / 更早" groups, only when the API actually gives a date. */
export function groupSessions(sessions) {
  const now = new Date()
  const today = startOfDay(now)
  const yesterday = today - 86400000
  const groups = []
  for (const s of sessions || []) {
    const d = parseDate(s.updatedAt || s.createdAt)
    let label = ''
    if (d) {
      const day = startOfDay(d)
      label = day === today ? '今天' : day === yesterday ? '昨天' : '更早'
    }
    let g = groups.find((x) => x.label === label)
    if (!g) { g = { label, items: [] }; groups.push(g) }
    g.items.push(s)
  }
  return groups
}

export function sessionTimeLabel(session) {
  const d = parseDate(session?.updatedAt || session?.createdAt)
  if (!d) return ''
  const now = new Date()
  const dayDiff = Math.round((startOfDay(now) - startOfDay(d)) / 86400000)
  if (dayDiff === 0 || dayDiff === 1) {
    return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
  }
  return `${d.getMonth() + 1}/${d.getDate()}`
}

export function formatMessageTime(value) {
  const d = parseDate(value)
  if (!d) return ''
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

export function clipTitle(text, max = 24) {
  const chars = Array.from(String(text || '').trim())
  return chars.length > max ? `${chars.slice(0, max).join('')}…` : chars.join('')
}

export const MAX_CHAT_ATTACHMENTS = 4
export const MAX_CHAT_FILE_BYTES = 10 * 1024 * 1024

export const CHAT_UPLOAD_IMAGE_EXTS = ['.png', '.jpg', '.jpeg', '.webp', '.gif']
export const CHAT_UPLOAD_FILE_EXTS = [
  '.pdf', '.txt', '.md', '.markdown', '.csv', '.json', '.xml', '.yaml', '.yml', '.log', '.rtf',
  '.doc', '.docx', '.xls', '.xlsx', '.ppt', '.pptx',
]

function fileExt(file) {
  const name = String(file?.name || '')
  const idx = name.lastIndexOf('.')
  return idx >= 0 ? name.slice(idx).toLowerCase() : ''
}

/** 'image' | 'file' | '' — mirrors the backend chat upload allowlist. */
export function chatUploadKind(file) {
  const ext = fileExt(file)
  if (CHAT_UPLOAD_IMAGE_EXTS.includes(ext)) return 'image'
  if (CHAT_UPLOAD_FILE_EXTS.includes(ext)) return 'file'
  return ''
}

export function uploadAccept(canImage, canFile) {
  const list = []
  if (canImage) list.push(...CHAT_UPLOAD_IMAGE_EXTS)
  if (canFile) list.push(...CHAT_UPLOAD_FILE_EXTS)
  return list.join(',')
}

export function modelModalities(model) {
  return new Set(
    String(model?.inputModalities || '')
      .split(',')
      .map((s) => s.trim().toUpperCase())
      .filter(Boolean)
  )
}

export function canModelImage(model) {
  return modelModalities(model).has('IMAGE')
}

export function canModelFile(model) {
  return modelModalities(model).has('FILE')
}

export function attachmentSupportedByModel(attachment, model) {
  if (!attachment || !model) return false
  const mods = modelModalities(model)
  return attachment.kind === 'image' ? mods.has('IMAGE') : mods.has('FILE')
}

export function formatBytes(bytes) {
  const n = Number(bytes || 0)
  if (!Number.isFinite(n) || n <= 0) return ''
  if (n < 1024) return `${n} B`
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(n >= 100 * 1024 ? 0 : 1)} KB`
  return `${(n / (1024 * 1024)).toFixed(1)} MB`
}
