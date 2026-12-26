import { qs, request } from './http.js'

/** @param {{ limit?: number, kind?: 'client'|'admin'|'all' }} params */
export function listUsers(params = {}) {
  return request(`/api/admin/users${qs(params)}`)
}

/** 管理端用户查询：服务端筛选/分页 + 全量统计。 */
export function queryUsers(params = {}) {
  return request(`/api/admin/users/query${qs(params)}`)
}

/** 远程人员选择：只返回昵称、ID、手机号后四位。 */
export function searchUserOptions(q = '', limit = 20, kind = 'all') {
  return request(`/api/admin/user-options${qs({ q, limit, kind })}`)
}

export function listRoles() {
  return request('/api/admin/roles')
}

export function listPermissions() {
  return request('/api/admin/permissions')
}

export function createRole(body) {
  return request('/api/admin/roles', {
    method: 'POST',
    body,
  })
}

export function updateRole(roleId, body) {
  return request(`/api/admin/roles/${roleId}`, {
    method: 'PUT',
    body,
  })
}

export function deleteRole(roleId) {
  return request(`/api/admin/roles/${roleId}`, {
    method: 'DELETE',
  })
}

export function setUserStatus(userId, status) {
  return request(`/api/admin/users/${userId}/status`, {
    method: 'PUT',
    body: { status },
  })
}

/** 管理员新建用户端账号（手机号 / 初始密码 / 昵称）。 */
export function createAdminUser(body) {
  return request('/api/admin/users', { method: 'POST', body })
}

/** 管理员删除用户：服务端同步清理该用户 Key、会话、调用、流水、预警与余额数据。 */
export function deleteAdminUser(userId) {
  return request(`/api/admin/users/${userId}`, { method: 'DELETE' })
}

export function setUserRoles(userId, roleCodes) {
  return request(`/api/admin/users/${userId}/roles`, {
    method: 'PUT',
    body: { roleCodes: roleCodes || [] },
  })
}

/**
 * @param {number|string} userId
 * @param {{ amountCents: number, permanent: boolean, expireAt?: string, remark: string }} body
 */
export function adjustBalance(userId, body) {
  return request(`/api/admin/users/${userId}/balance`, {
    method: 'POST',
    body,
  })
}
