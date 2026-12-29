import { apiJson } from './http.js'

function buildQuery(params = {}) {
  const qs = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value === undefined || value === null || value === '') return
    qs.set(key, String(value))
  })
  const text = qs.toString()
  return text ? `?${text}` : ''
}

export function fetchWallet() {
  return apiJson('/api/bill/wallet/mine')
}

export function fetchBatches() {
  return apiJson('/api/bill/wallet/batches')
}

export function rechargeMock(amountCents, { permanent = true, expireAt } = {}) {
  return apiJson('/api/bill/wallet/recharge-mock', {
    method: 'POST',
    body: {
      amountCents,
      permanent,
      expireAt: expireAt || undefined,
    },
  })
}

/** 支付宝当面付预下单：返回 outTradeNo / qrCode / amountCents 等 */
export function alipayPrecreate(amountCents) {
  return apiJson('/api/bill/pay/alipay/precreate', {
    method: 'POST',
    body: { amountCents },
  })
}

/** 查支付单；待支付时服务端可能查单补入账 */
export function alipayOrderStatus(outTradeNo) {
  return apiJson(`/api/bill/pay/orders/${encodeURIComponent(outTradeNo)}`)
}

/** 本机模拟支付成功（需后端 allow-local-simulate=true） */
export function alipayLocalSimulate(outTradeNo) {
  return apiJson('/api/bill/pay/alipay/local-simulate', {
    method: 'POST',
    body: { outTradeNo },
  })
}

export function fetchLedgerMine(limit = 50) {
  return apiJson(`/api/bill/ledger/mine?limit=${limit}`)
}

export function fetchUsageMine(limit = 100) {
  return apiJson(`/api/bill/usage/mine?limit=${limit}`)
}

export function fetchAlertsMine(limit = 20) {
  return apiJson(`/api/bill/alerts/mine?limit=${limit}`)
}

export function fetchAlertThreshold() {
  return apiJson('/api/bill/alerts/threshold')
}

export function setAlertThreshold(thresholdCents) {
  return apiJson('/api/bill/alerts/threshold', {
    method: 'PUT',
    body: { thresholdCents },
  })
}

export function resetAlertThreshold() {
  return apiJson('/api/bill/alerts/threshold', { method: 'DELETE' })
}

/* -------------------------------------------------------------------------- */
/* 用户端关系化查询（CONTRACT §1.7）。返回字段只含用户可见口径，不含成本/费用。   */
/* -------------------------------------------------------------------------- */

/** 我的模型用量：{items,total,page,pageSize,summary} */
export function queryMyUsage(params = {}) {
  return apiJson(
    `/api/bill/usage/mine/query${buildQuery({
      from: params.from,
      to: params.to,
      source: params.source,
      apiKeyId: params.apiKeyId,
      modelCatalogId: params.modelCatalogId,
      modelCode: params.modelCode,
      page: params.page,
      pageSize: params.pageSize,
    })}`,
  )
}

/** 我的用量概览：{from,to,summary,daily,byModel}（近 7 日默认） */
export function usageMineOverview({ from, to } = {}) {
  return apiJson(`/api/bill/usage/mine/overview${buildQuery({ from, to })}`)
}

/** 我的账户流水：{items,total,page,pageSize,summary,bizTypes} */
export function queryMyLedger(params = {}) {
  return apiJson(
    `/api/bill/ledger/mine/query${buildQuery({
      from: params.from,
      to: params.to,
      bizType: params.bizType,
      direction: params.direction,
      page: params.page,
      pageSize: params.pageSize,
    })}`,
  )
}

/** 我的余额预警：{items,total,page,pageSize,counts} */
export function queryMyAlerts(params = {}) {
  return apiJson(
    `/api/bill/alerts/mine/query${buildQuery({
      status: params.status,
      from: params.from,
      to: params.to,
      page: params.page,
      pageSize: params.pageSize,
    })}`,
  )
}
