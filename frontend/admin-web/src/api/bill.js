import { qs, request } from './http.js'

export function listAdminUsage(params) {
  return request(`/api/bill/admin/usage${qs(params)}`)
}

/** 管理端调用流水：服务端筛选 + 分页 + 全量三栏汇总。 */
export function queryAdminUsage(params = {}) {
  return request(`/api/bill/admin/usage/query${qs(params)}`)
}

export function listAdminLedger(params = {}) {
  return request(`/api/bill/admin/ledger${qs(params)}`)
}

export function queryAdminLedger(params = {}) {
  return request(`/api/bill/admin/ledger/query${qs(params)}`)
}

export function listAdminAlerts(params = {}) {
  return request(`/api/bill/admin/alerts${qs(params)}`)
}

export function queryAdminAlerts(params = {}) {
  return request(`/api/bill/admin/alerts/query${qs(params)}`)
}

/** 财务分析：期间三栏、日趋势、来源构成、Top 模型、环比与辅助监控。 */
export function getAdminFinanceOverview(params = {}) {
  return request(`/api/bill/admin/finance/overview${qs(params)}`)
}

export function ackAdminAlert(id) {
  return request(`/api/bill/admin/alerts/${id}/ack`, {
    method: 'PUT',
  })
}
