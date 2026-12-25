import { chatWsUrl } from '../api/chat.js'

/**
 * 简易问答 WebSocket：ready 后可 chat；回调 onEvent(msg)。
 */
export function openChatSocket({ onEvent, onStatus } = {}) {
  let ws = null
  let closed = false

  function connect() {
    if (closed) return
    onStatus?.('connecting')
    ws = new WebSocket(chatWsUrl())
    ws.onopen = () => onStatus?.('open')
    ws.onclose = () => {
      onStatus?.('closed')
      ws = null
    }
    ws.onerror = () => onStatus?.('error')
    ws.onmessage = (ev) => {
      try {
        const msg = JSON.parse(String(ev.data))
        onEvent?.(msg)
      } catch {
        onEvent?.({ type: 'error', code: 4000, msg: '无法解析服务端消息' })
      }
    }
  }

  connect()

  return {
    sendChat({ sessionId, modelCatalogId, content, attachmentIds, temperature, maxTokens }) {
      if (!ws || ws.readyState !== WebSocket.OPEN) {
        throw new Error('连接未就绪')
      }
      const payload = { type: 'chat', sessionId, content }
      if (modelCatalogId != null && modelCatalogId !== '') {
        payload.modelCatalogId = Number(modelCatalogId)
      }
      if (Array.isArray(attachmentIds) && attachmentIds.length) {
        payload.attachmentIds = attachmentIds.map((id) => Number(id)).filter((n) => Number.isFinite(n) && n > 0)
      }
      if (temperature != null && temperature !== '') payload.temperature = Number(temperature)
      if (maxTokens != null && maxTokens !== '') payload.maxTokens = Number(maxTokens)
      ws.send(JSON.stringify(payload))
    },
    ping() {
      if (ws?.readyState === WebSocket.OPEN) {
        ws.send(JSON.stringify({ type: 'ping' }))
      }
    },
    close() {
      closed = true
      try {
        ws?.close()
      } catch {
        /* ignore */
      }
      ws = null
    },
    get ready() {
      return ws?.readyState === WebSocket.OPEN
    },
  }
}
