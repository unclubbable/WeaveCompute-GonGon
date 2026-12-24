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

/** 管理端查看用户 API Key（仅用于流水行的只读关联展示） */
export function listAdminKeys(params) {
  return request(`/api/model/admin/keys${qs(params)}`)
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
