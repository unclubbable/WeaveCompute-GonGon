import { apiJson } from './http.js'
import { clearSession, getToken } from './auth.js'

const API_BASE = import.meta.env.VITE_API_BASE || ''

export function listSessions(limit = 50) {
  return apiJson(`/api/model/chat/sessions?limit=${limit}`)
}

export function createSession(modelCatalogId, title) {
  return apiJson('/api/model/chat/sessions', {
    method: 'POST',
    body: { modelCatalogId, title: title || undefined },
  })
}

export function listMessages(sessionId, limit = 200) {
  return apiJson(`/api/model/chat/sessions/${sessionId}/messages?limit=${limit}`)
}

/** 统一余额（只读）。问答完成事件的 availableCents 会同步刷新；初始展示走此已有接口。 */
export function fetchChatWallet() {
  return apiJson('/api/bill/wallet/mine')
}

function authHeader() {
  const token = getToken()
  if (!token) {
    const err = new Error('请先登录')
    err.code = 4010
    throw err
  }
  return { Authorization: `Bearer ${token}` }
}

/** 上传问答附件（multipart）。返回 { id, fileName, contentType, sizeBytes, kind, url }。 */
export async function uploadChatFile(file) {
  const form = new FormData()
  form.append('file', file)
  let res
  try {
    res = await fetch(`${API_BASE}/api/model/chat/files`, {
      method: 'POST',
      headers: { Accept: 'application/json', ...authHeader() },
      body: form,
    })
  } catch {
    throw new Error('上传失败，请检查网络连接')
  }
  const payload = await res.json().catch(() => ({}))
  if (!res.ok || payload.code !== 0) {
    if (res.status === 401 || payload.code === 4010) {
      clearSession()
      const err = new Error(payload.msg || '登录已失效')
      err.code = 4010
      throw err
    }
    throw new Error(payload.msg || `上传失败（${res.status}）`)
  }
  return payload.data
}

/** 带用户 JWT 读取附件二进制；<img> 不能直接带 Authorization，所以由前端转成 object URL。 */
export async function fetchChatFileBlob(fileId) {
  let res
  try {
    res = await fetch(`${API_BASE}/api/model/chat/files/${Number(fileId)}`, {
      headers: authHeader(),
      cache: 'no-store',
    })
  } catch {
    throw new Error('附件加载失败')
  }
  const isJson = String(res.headers.get('content-type') || '').includes('application/json')
  if (!res.ok || isJson) {
    const payload = await res.json().catch(() => ({}))
    if (res.status === 401 || payload.code === 4010) {
      clearSession()
      const err = new Error(payload.msg || '登录已失效')
      err.code = 4010
      throw err
    }
    throw new Error(payload.msg || `附件加载失败（${res.status}）`)
  }
  return res.blob()
}

/** 移除尚未发送的附件（发送后的附件不可移除）。 */
export function discardChatFile(fileId) {
  return apiJson(`/api/model/chat/files/${Number(fileId)}`, { method: 'DELETE' })
}

/** 浏览器经 Vite 代理连网关 WebSocket */
export function chatWsUrl() {
  const token = getToken()
  const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  return `${proto}//${window.location.host}/api/model/chat/ws?token=${encodeURIComponent(token)}`
}
