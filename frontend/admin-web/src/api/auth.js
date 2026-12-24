import { request, setToken } from './http.js'

export async function adminLogin(phone, password) {
  const data = await request('/api/auth/admin/login', {
    method: 'POST',
    body: { phone, password },
  })
  setToken(data.token)
  return data
}

export function adminMe() {
  return request('/api/admin/me')
}

/** 若依风格：当前管理员动态路由树 */
export function adminRouters() {
  return request('/api/admin/routers')
}

export function adminLogout() {
  setToken('')
}
