import { qs, request } from './http.js'

export function listProviders(params) {
  return request(`/api/model/admin/providers${qs(params)}`)
}

export function getProvider(id) {
  return request(`/api/model/admin/providers/${id}`)
}

export function createProvider(body) {
  return request('/api/model/admin/providers', { method: 'POST', body })
}

export function updateProvider(id, body) {
  return request(`/api/model/admin/providers/${id}`, { method: 'PUT', body })
}

export function setProviderStatus(id, status) {
  return request(`/api/model/admin/providers/${id}/status`, {
    method: 'PUT',
    body: { status },
  })
}

/** 管理端：全平台用户统一 Key（脱敏前缀，无明文） */
export function listAdminKeys(params) {
  return request(`/api/model/admin/keys${qs(params)}`)
}

/** 管理端 Key 查询：服务端筛选/用量状态/排序/分页，usage 来自 bill 汇总。 */
export function queryAdminKeys(params = {}) {
  return request(`/api/model/admin/keys/query${qs(params)}`)
}

/** 调用流水/Key 抽屉的 Key 选择器选项（只含摘要字段）。 */
export function listAdminKeyOptions(params = {}) {
  return request(`/api/model/admin/key-options${qs(params)}`)
}

/** 调用的真实对话（管理员、按需）：只返回该轮 user/assistant 消息。 */
export function getAdminChatRound(requestId) {
  return request(`/api/model/admin/chat-round${qs({ requestId })}`)
}

/** 管理员只读会话（?sessionId= 深链）：仅 user/assistant 消息 + 会话标识。 */
export function getAdminChatSession(sessionId) {
  return request(`/api/model/admin/chat-round${qs({ sessionId })}`)
}

export function setAdminKeyStatus(id, status) {
  return request(`/api/model/admin/keys/${id}/status`, {
    method: 'PUT',
    body: { status },
  })
}

/** 管理员为指定用户新建 Key：返回新明文 apiKey（仅本次展示）。 */
export function createAdminKey(body) {
  return request('/api/model/admin/keys', { method: 'POST', body })
}

/** 管理员重置 Key 密钥：返回新明文 apiKey（仅本次展示）。 */
export function resetAdminKey(id) {
  return request(`/api/model/admin/keys/${id}/reset`, { method: 'POST' })
}

export function deleteAdminKey(id) {
  return request(`/api/model/admin/keys/${id}`, { method: 'DELETE' })
}

export function listContracts(params) {
  return request(`/api/model/admin/contracts${qs(params)}`)
}

export function createContract(body) {
  return request('/api/model/admin/contracts', { method: 'POST', body })
}

export function updateContract(id, body) {
  return request(`/api/model/admin/contracts/${id}`, { method: 'PUT', body })
}

export function setContractStatus(id, status) {
  return request(`/api/model/admin/contracts/${id}/status`, {
    method: 'PUT',
    body: { status },
  })
}

export function uploadContractFile(file) {
  const fd = new FormData()
  fd.append('file', file)
  return request('/api/model/admin/files/contract', { method: 'POST', body: fd })
}

export function listChannels(params) {
  return request(`/api/model/admin/channels${qs(params)}`)
}

export function createChannel(body) {
  return request('/api/model/admin/channels', { method: 'POST', body })
}

export function updateChannel(id, body) {
  return request(`/api/model/admin/channels/${id}`, { method: 'PUT', body })
}

export function setChannelStatus(id, status) {
  return request(`/api/model/admin/channels/${id}/status`, {
    method: 'PUT',
    body: { status },
  })
}

export function listChannelKeys(channelId) {
  return request(`/api/model/admin/channel-keys${qs({ channelId })}`)
}

export function getAdminFile(id) {
  return request(`/api/model/admin/files/${id}`)
}

/** 合同附件预览/下载（带 JWT） */
export async function downloadAdminFile(id) {
  const { getToken } = await import('./http.js')
  const res = await fetch(`/api/model/admin/files/${id}/download`, {
    headers: { Authorization: `Bearer ${getToken()}` },
  })
  if (!res.ok) {
    throw new Error(`下载失败（${res.status}）`)
  }
  const blob = await res.blob()
  const cd = res.headers.get('content-disposition') || ''
  const m = /filename=\"?([^\";]+)\"?/i.exec(cd)
  const name = m ? m[1] : `file-${id}`
  return { blob, name, contentType: res.headers.get('content-type') }
}

export function createChannelKey(body) {
  return request('/api/model/admin/channel-keys', { method: 'POST', body })
}

export function setChannelKeyStatus(id, status) {
  return request(`/api/model/admin/channel-keys/${id}/status`, {
    method: 'PUT',
    body: { status },
  })
}

export function listCatalog(params) {
  return request(`/api/model/admin/catalog${qs(params)}`)
}

/** 公开目录（只读）：没有模型管理权限的财务/流水角色用它映射名称与 Logo。 */
export function listPublicCatalog(params = {}) {
  return request(`/api/model/catalog${qs(params)}`)
}

export function getCatalog(id) {
  return request(`/api/model/admin/catalog/${id}`)
}

export function createCatalog(body) {
  return request('/api/model/admin/catalog', { method: 'POST', body })
}

export function updateCatalog(id, body) {
  return request(`/api/model/admin/catalog/${id}`, { method: 'PUT', body })
}

export function setCatalogStatus(id, status) {
  return request(`/api/model/admin/catalog/${id}/status`, {
    method: 'PUT',
    body: { status },
  })
}
