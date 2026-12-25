const TOKEN_KEY = 'zs_user_token'
const USER_KEY = 'zs_user_profile'

const API_BASE = import.meta.env.VITE_API_BASE || ''

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function getUser() {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

export function setSession(token, profile) {
  localStorage.setItem(TOKEN_KEY, token || '')
  if (profile) {
    localStorage.setItem(USER_KEY, JSON.stringify(profile))
  }
  window.dispatchEvent(new CustomEvent('zs-auth-changed'))
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  window.dispatchEvent(new CustomEvent('zs-auth-changed'))
}

export function isLoggedIn() {
  return Boolean(getToken())
}

export async function loginWithPassword(phone, password) {
  const res = await fetch(`${API_BASE}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ phone, password }),
  })
  const body = await res.json().catch(() => ({}))
  if (!res.ok || body.code !== 0) {
    throw new Error(body.msg || `登录失败（${res.status}）`)
  }
  const data = body.data || {}
  setSession(data.token, {
    userId: data.userId,
    phone: data.phone,
    nickname: data.nickname,
  })
  return data
}
