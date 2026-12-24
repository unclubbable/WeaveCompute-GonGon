const TOKEN_KEY = 'zs_admin_token'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function setToken(token) {
  if (token) localStorage.setItem(TOKEN_KEY, token)
  else localStorage.removeItem(TOKEN_KEY)
}

export async function request(path, options = {}) {
  const headers = {
    ...(options.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
    ...(options.headers || {}),
  }
  const token = getToken()
  if (token) headers.Authorization = `Bearer ${token}`

  const res = await fetch(path, {
    ...options,
    headers,
    body: options.body instanceof FormData || typeof options.body === 'string'
      ? options.body
      : options.body != null
        ? JSON.stringify(options.body)
        : undefined,
  })

  if (res.status === 401) {
    setToken('')
    if (!location.pathname.startsWith('/login')) {
      location.href = `/login?redirect=${encodeURIComponent(location.pathname + location.search)}`
    }
    throw new Error('未登录或登录已失效')
  }

  const body = await res.json().catch(() => ({}))
  if (!res.ok) {
    throw new Error(body.msg || `请求失败（${res.status}）`)
  }
  if (body.code !== 0) {
    throw new Error(body.msg || '业务失败')
  }
  return body.data
}

export function qs(params = {}) {
  const sp = new URLSearchParams()
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') sp.set(k, String(v))
  })
  const s = sp.toString()
  return s ? `?${s}` : ''
}

/** 分 → ¥x.xx */
export function formatCents(cents) {
  if (cents == null || Number.isNaN(Number(cents))) return '—'
  return `¥${(Number(cents) / 100).toFixed(2)}`
}

/** 分/百万 token → ¥x.xx/M */
export function formatYuanPerMillion(cents) {
  if (cents == null || Number.isNaN(Number(cents))) return '—'
  const yuan = Number(cents) / 100
  return `¥${yuan.toFixed(yuan >= 10 ? 1 : 2)}/M`
}
