import { clearSession, getToken } from './auth.js'

const API_BASE = import.meta.env.VITE_API_BASE || ''

export async function apiJson(path, { method = 'GET', body, auth = true } = {}) {
  const headers = { Accept: 'application/json' }
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
  }
  if (auth) {
    const token = getToken()
    if (!token) {
      const err = new Error('请先登录')
      err.code = 4010
      throw err
    }
    headers.Authorization = `Bearer ${token}`
  }

  const res = await fetch(`${API_BASE}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  })

  const payload = await res.json().catch(() => ({}))
  if (res.status === 401 || payload.code === 4010) {
    clearSession()
    const err = new Error(payload.msg || '登录已失效')
    err.code = 4010
    throw err
  }
  if (!res.ok || payload.code !== 0) {
    const err = new Error(payload.msg || `请求失败（${res.status}）`)
    err.code = payload.code
    throw err
  }
  return payload.data
}
