import { apiJson } from './http.js'

export function listMyKeys() {
  return apiJson('/api/model/key/mine')
}

export function createKey(title, remark) {
  return apiJson('/api/model/key', {
    method: 'POST',
    body: { title, remark: remark || undefined },
  })
}

export function updateKey(id, title, remark) {
  return apiJson(`/api/model/key/${id}`, {
    method: 'PUT',
    body: { title, remark: remark || undefined },
  })
}

export function resetKey(id) {
  return apiJson(`/api/model/key/${id}/reset`, { method: 'POST' })
}

export function setKeyStatus(id, status) {
  return apiJson(`/api/model/key/${id}/status`, {
    method: 'PUT',
    body: { status },
  })
}
