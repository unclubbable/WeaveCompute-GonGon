/**
 * Web chat eligibility for a model catalog row.
 * Mirrors ChatSessionService.requireChatableCatalog check order:
 * status -> visibleC -> chatEnabled.
 */
export function isChatEligible(model) {
  return !!model && model.status === 1 && model.visibleC === 1 && model.chatEnabled === 1
}

export function chatBlockReason(model) {
  if (!model) return '模型不存在'
  if (model.status !== 1) return '已下架'
  if (model.visibleC !== 1) return '未对 C 端可见'
  if (model.chatEnabled !== 1) return '未开启问答'
  return ''
}

export function chatState(model) {
  if (isChatEligible(model)) return { ok: true, label: '可问答', reason: '' }
  return {
    ok: false,
    label: model?.chatEnabled === 1 ? '未生效' : '未开放',
    reason: chatBlockReason(model),
  }
}
