/**
 * 控制台文案与展示辅助。
 * 注意：用户端指标一律来自 /usage/mine/overview、/usage/mine/query、key.usage 等
 * 服务端返回的 summary / usage 对象，不在这里对列表做截断汇总。
 */

export const BIZ_LABEL = {
  REGISTER_GIFT: '注册赠金',
  ADMIN_GRANT: '管理发放',
  ADMIN_DEDUCT: '管理扣减',
  USAGE: '模型扣费',
  MODEL_USAGE: '模型扣费',
  RECHARGE_MOCK: '联调充值',
  RECHARGE: '支付宝充值',
  ALIPAY_RECHARGE: '支付宝充值',
  COMPUTE: '算力消费',
}

export function bizLabel(type) {
  if (!type) return '—'
  return BIZ_LABEL[type] || type
}

export function sourceLabel(source) {
  const value = String(source || '').toUpperCase()
  if (value === 'CHAT') return '网页端'
  if (value === 'API') return 'API 调用'
  return '全部来源'
}

export function sourceShortLabel(source) {
  const value = String(source || '').toUpperCase()
  if (value === 'CHAT') return '网页端'
  if (value === 'API') return 'API'
  return '—'
}

export function safeNumber(value) {
  const n = Number(value)
  return Number.isFinite(n) ? n : 0
}

/** 仅用于展示数字，不用于指标聚合。 */
export function formatTokenCount(value) {
  const n = Number(value)
  if (!Number.isFinite(n)) return '—'
  return Math.max(0, Math.trunc(n)).toLocaleString('zh-CN')
}

/** 单把 Key 的 usage 读取（服务端返回，缺省补 0）。 */
export function readKeyUsage(key) {
  const usage = key?.usage && typeof key.usage === 'object' ? key.usage : {}
  const calls = safeNumber(usage.calls)
  const promptTokens = safeNumber(usage.promptTokens)
  const completionTokens = safeNumber(usage.completionTokens)
  const totalTokens = usage.totalTokens == null
    ? promptTokens + completionTokens
    : safeNumber(usage.totalTokens)
  const userAmount = safeNumber(usage.userAmount)
  const lastUsedAt = usage.lastUsedAt || null
  return {
    calls,
    promptTokens,
    completionTokens,
    totalTokens,
    userAmount,
    lastUsedAt,
    neverUsed: calls <= 0 && !lastUsedAt,
  }
}

export function avatarLetter(user) {
  const name = String(user?.nickname || user?.phone || '用户').trim()
  return Array.from(name)[0]?.toUpperCase() || '用'
}

export function displayNameOf(user) {
  return String(user?.nickname || user?.phone || '用户').trim() || '用户'
}

/** 脱敏前缀展示：统一补一个省略号，不显示完整 Key。 */
export function keyPrefixLabel(prefix) {
  const text = String(prefix || '').trim()
  if (!text) return '—'
  return /(…|\.\.\.)$/.test(text) ? text : `${text}…`
}
