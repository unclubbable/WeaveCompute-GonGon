import { qs, request } from './http.js'

export function listAdminUsage(params) {
  return request(`/api/bill/admin/usage${qs(params)}`)
}
