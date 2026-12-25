<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { TriangleAlert, Wallet, WifiOff } from 'lucide-vue-next'
import { fetchPlazaCatalog } from '../../api/catalog.js'
import {
  createSession,
  discardChatFile,
  fetchChatWallet,
  listMessages,
  listSessions,
  uploadChatFile,
} from '../../api/chat.js'
import { isLoggedIn } from '../../api/auth.js'
import { openChatSocket } from '../../utils/chatWs.js'
import ChatSidebar from './components/ChatSidebar.vue'
import ChatTopbar from './components/ChatTopbar.vue'
import ChatThread from './components/ChatThread.vue'
import ChatComposer from './components/ChatComposer.vue'
import ChatModelPicker from './components/ChatModelPicker.vue'
import ChatParamsDrawer from './components/ChatParamsDrawer.vue'
import {
  DEFAULT_TEMPERATURE,
  MAX_CHAT_ATTACHMENTS,
  MAX_CHAT_FILE_BYTES,
  attachmentSupportedByModel,
  canModelFile,
  canModelImage,
  chatUploadKind,
  clipTitle,
  formatBalance,
  modelName,
  sessionModel,
  uploadAccept,
} from './chat-helpers.js'
import './chat.css'

const route = useRoute()
const router = useRouter()

const sessions = ref([])
const messages = ref([])
const chatModels = ref([])
const activeSessionId = ref(null)
const draft = ref('')
const streaming = ref(false)
const sending = ref(false)
const streamBuf = ref('')
const error = ref('')
const loadingSessions = ref(false)
const loadingMessages = ref(false)
const modelsLoading = ref(false)
const modelsReady = ref(false)
const modelsError = ref('')
const availableCents = ref(null)
const wsStatus = ref('closed')
const temperature = ref(DEFAULT_TEMPERATURE)
const maxTokens = ref('')
const pickModelId = ref(null)
const pendingAttachments = ref([])
const uploading = ref(0)

const isMobile = ref(false)
const sidebarCollapsed = ref(false)
const sidebarOpen = ref(false)
const modelPickerOpen = ref(false)
const modelPickerIntent = ref('switch')
const paramsOpen = ref(false)
const toast = ref('')

const composerRef = ref(null)
const threadEl = ref(null)

let socket = null
let toastTimer = null
let followStream = true
let lastFocus = null

/* ---------- Derived state ---------- */
const activeSession = computed(() =>
  sessions.value.find((s) => s.id === activeSessionId.value) || null
)

/** 顶栏/发送用的当前模型：以 pickModelId 为准，同会话内可换。 */
const selectedModel = computed(() =>
  chatModels.value.find((m) => m.id === pickModelId.value) || null
)

const displayModel = computed(() => {
  if (selectedModel.value) return selectedModel.value
  const session = activeSession.value
  if (!session) return null
  return {
    displayName: session.modelCode || '模型不可用',
    modelCode: session.modelCode || 'unavailable-model',
    category: 'TEXT',
  }
})

const modelUnavailable = computed(() =>
  Boolean(modelsReady.value && pickModelId.value && !selectedModel.value)
)
const noModels = computed(() => Boolean(modelsReady.value && !chatModels.value.length))
const title = computed(() => activeSession.value?.title || '新对话')
const balanceLabel = computed(() => formatBalance(availableCents.value))
const lowBalance = computed(() =>
  availableCents.value != null && Number(availableCents.value) <= 0
)
const sidebarExpanded = computed(() =>
  isMobile.value ? sidebarOpen.value : !sidebarCollapsed.value
)

const pickerCurrent = computed(() => selectedModel.value || displayModel.value)
const activeModelName = computed(() =>
  modelName(selectedModel.value || displayModel.value, '')
)
const canImage = computed(() => canModelImage(selectedModel.value))
const canFile = computed(() => canModelFile(selectedModel.value))
const canUpload = computed(() =>
  Boolean(selectedModel.value && !modelUnavailable.value && !noModels.value && (canImage.value || canFile.value))
)
const uploadAcceptString = computed(() => uploadAccept(canImage.value, canFile.value))
const attachmentsSupported = computed(() =>
  pendingAttachments.value.every((att) => attachmentSupportedByModel(att, selectedModel.value))
)

const canSend = computed(() => {
  if (streaming.value || sending.value || uploading.value > 0 || loadingMessages.value) return false
  if (!draft.value.trim() && !pendingAttachments.value.length) return false
  if (wsStatus.value !== 'open') return false
  if (lowBalance.value) return false
  if (modelUnavailable.value || noModels.value) return false
  if (!attachmentsSupported.value) return false
  return Boolean(selectedModel.value && Number(selectedModel.value.chatEnabled) === 1)
})

const notice = computed(() => {
  if (error.value) return { type: 'error', icon: TriangleAlert, text: error.value, action: '' }
  if (pendingAttachments.value.length && !attachmentsSupported.value) {
    return {
      type: 'warn',
      icon: TriangleAlert,
      text: '当前模型不支持已选附件，请切换模型或移除附件。',
      action: 'switch',
    }
  }
  if (modelUnavailable.value) {
    return {
      type: 'error',
      icon: TriangleAlert,
      text: '当前选用的模型已关闭网页问答，请切换其他模型后继续。',
      action: 'switch',
    }
  }
  if (lowBalance.value) {
    return { type: 'warn', icon: Wallet, text: '余额不足，请先到控制台充值后再继续。', action: 'console' }
  }
  if (wsStatus.value === 'closed' || wsStatus.value === 'error') {
    return { type: 'warn', icon: WifiOff, text: '连接已断开，消息不会发送成功。', action: 'reconnect' }
  }
  return null
})

/* ---------- Small UI helpers ---------- */
function showToast(message) {
  window.clearTimeout(toastTimer)
  toast.value = message
  toastTimer = window.setTimeout(() => { toast.value = '' }, 2800)
}

async function copyText(text) {
  const value = String(text == null ? '' : text)
  try {
    if (navigator.clipboard && window.isSecureContext) {
      await navigator.clipboard.writeText(value)
      showToast('已复制')
      return
    }
  } catch { /* fall through to legacy path */ }
  try {
    const ta = document.createElement('textarea')
    ta.value = value
    ta.setAttribute('readonly', '')
    ta.style.position = 'fixed'
    ta.style.left = '-9999px'
    document.body.appendChild(ta)
    ta.select()
    document.execCommand('copy')
    ta.remove()
    showToast('已复制')
  } catch {
    showToast('复制失败，请手动选择文本复制')
  }
}

function onDraftUpdate(value) {
  draft.value = value
  if (error.value) error.value = ''
}

/* ---------- Chat attachments (zs_file + LOCAL storage) ---------- */
function clearPendingAttachments({ discard = true } = {}) {
  const list = pendingAttachments.value
  pendingAttachments.value = []
  if (!discard) return
  for (const att of list) {
    if (att?.id) discardChatFile(att.id).catch(() => {})
  }
}

function removePendingAttachment(id) {
  const hit = pendingAttachments.value.find((att) => att.id === id)
  pendingAttachments.value = pendingAttachments.value.filter((att) => att.id !== id)
  if (hit) discardChatFile(hit.id).catch(() => {})
}

async function onFilesSelected(fileList) {
  const incoming = Array.from(fileList || [])
  if (!incoming.length) return
  const model = selectedModel.value
  if (!model) {
    showToast('请先选择模型')
    return
  }
  const freeSlots = MAX_CHAT_ATTACHMENTS - pendingAttachments.value.length - uploading.value
  if (freeSlots <= 0) {
    showToast(`每条消息最多添加 ${MAX_CHAT_ATTACHMENTS} 个附件`)
    return
  }
  let candidates = incoming
  if (incoming.length > freeSlots) {
    candidates = incoming.slice(0, freeSlots)
    showToast(`每条消息最多添加 ${MAX_CHAT_ATTACHMENTS} 个附件，已选取前 ${freeSlots} 个`)
  }
  const accepted = []
  for (const file of candidates) {
    const kind = chatUploadKind(file)
    if (!kind) {
      showToast(`不支持的文件类型：${file.name}`)
      continue
    }
    if (kind === 'image' && !canModelImage(model)) {
      showToast('当前模型不支持图片输入，请切换模型')
      continue
    }
    if (kind === 'file' && !canModelFile(model)) {
      showToast('当前模型不支持文件输入，请切换模型')
      continue
    }
    if (file.size > MAX_CHAT_FILE_BYTES) {
      showToast(`${file.name} 超过 10 MB`)
      continue
    }
    if (!file.size) {
      showToast(`${file.name} 是空文件`)
      continue
    }
    accepted.push(file)
  }
  for (const file of accepted) {
    uploading.value += 1
    try {
      const attachment = await uploadChatFile(file)
      pendingAttachments.value = [...pendingAttachments.value, attachment]
    } catch (e) {
      if (e.code === 4010) {
        router.replace({ name: 'login', query: { redirect: route.fullPath } })
        break
      }
      showToast(`${file.name}：${e.message || '上传失败'}`)
    } finally {
      uploading.value = Math.max(0, uploading.value - 1)
    }
  }
  if (pendingAttachments.value.length) {
    nextTick(() => composerRef.value?.focus())
  }
}

function restartFollowScroll() {
  followStream = true
}

function waitUntil(pred, ms) {
  return new Promise((resolve, reject) => {
    const started = Date.now()
    const tick = () => {
      if (pred()) return resolve()
      if (Date.now() - started > ms) return reject(new Error('WebSocket 连接超时'))
      window.setTimeout(tick, 30)
    }
    tick()
  })
}

/* ---------- Scrolling: only follow when the reader was already near the bottom ---------- */
function isNearBottom(threshold = 120) {
  const el = threadEl.value
  if (!el) return true
  return el.scrollHeight - el.scrollTop - el.clientHeight < threshold
}

function scrollBottom(smooth = false) {
  nextTick(() => {
    const el = threadEl.value
    if (!el) return
    el.scrollTo({ top: el.scrollHeight, behavior: smooth ? 'smooth' : 'auto' })
  })
}

function onThreadScroll() {
  if (streaming.value) followStream = isNearBottom()
}

/* ---------- Data loading ---------- */
async function loadModels({ silent = false } = {}) {
  if (!silent) modelsLoading.value = true
  modelsError.value = ''
  try {
    const list = await fetchPlazaCatalog({})
    const enabled = (list || []).filter((m) => Number(m.chatEnabled) === 1)
    chatModels.value = enabled
    modelsReady.value = true
    if (!enabled.some((m) => m.id === pickModelId.value)) {
      pickModelId.value = enabled.length ? enabled[0].id : null
    }
  } catch (e) {
    modelsError.value = e.message || '加载模型失败'
    if (!silent) {
      // Keep an already-loaded list on a silent refresh failure.
      if (!chatModels.value.length) modelsReady.value = true
    }
  } finally {
    modelsLoading.value = false
  }
}

async function loadWallet() {
  try {
    const wallet = await fetchChatWallet()
    if (wallet && wallet.availableCents != null) availableCents.value = Number(wallet.availableCents)
  } catch (e) {
    if (e.code === 4010) throw e
    // The balance chip can stay at "—" if the wallet endpoint is temporarily unavailable.
  }
}

async function loadSessions({ silent = false } = {}) {
  if (!silent) loadingSessions.value = true
  try {
    sessions.value = (await listSessions(50)) || []
  } finally {
    if (!silent) loadingSessions.value = false
  }
}

/* ---------- Sessions ---------- */
function syncPickFromSession(session) {
  const bound = sessionModel(session, chatModels.value)
  if (bound) {
    pickModelId.value = bound.id
    return
  }
  if (session?.modelCatalogId != null) {
    pickModelId.value = session.modelCatalogId
    return
  }
  if (!chatModels.value.some((m) => m.id === pickModelId.value)) {
    pickModelId.value = chatModels.value[0]?.id ?? null
  }
}

async function selectSession(id) {
  if (!id) return
  if (streaming.value) {
    showToast('正在生成回答，稍后再切换会话')
    return
  }
  if (uploading.value > 0) {
    showToast('正在上传附件，请稍候')
    return
  }
  clearPendingAttachments()
  activeSessionId.value = id
  const session = sessions.value.find((s) => s.id === id) || null
  syncPickFromSession(session)
  error.value = ''
  streamBuf.value = ''
  messages.value = []
  loadingMessages.value = true
  restartFollowScroll()
  if (isMobile.value) sidebarOpen.value = false
  try {
    const data = await listMessages(id)
    if (activeSessionId.value !== id) return
    messages.value = data || []
    await nextTick()
    scrollBottom(false)
  } catch (e) {
    if (activeSessionId.value !== id) return
    if (e.code === 4010) {
      router.replace({ name: 'login', query: { redirect: route.fullPath } })
      return
    }
    error.value = e.message || '加载消息失败'
  } finally {
    if (activeSessionId.value === id) loadingMessages.value = false
  }
}

function onPickExample(text) {
  draft.value = text
  error.value = ''
  nextTick(() => composerRef.value?.focus())
}

/* ---------- WebSocket / sending ---------- */
function ensureSocket() {
  if (socket?.ready) return
  socket?.close()
  socket = openChatSocket({
    onStatus: (s) => {
      wsStatus.value = s
      if ((s === 'closed' || s === 'error') && streaming.value) {
        streaming.value = false
        streamBuf.value = ''
        error.value = error.value || '连接已断开'
      }
    },
    onEvent: (msg) => {
      if (msg.type === 'ready' || msg.type === 'pong') return
      if (msg.sessionId != null && Number(msg.sessionId) !== Number(activeSessionId.value)) return
      if (msg.type === 'delta') {
        streamBuf.value += msg.content || ''
        if (followStream) scrollBottom(false)
        return
      }
      if (msg.type === 'done') {
        streaming.value = false
        if (msg.availableCents != null) availableCents.value = Number(msg.availableCents)
        const content = streamBuf.value
        streamBuf.value = ''
        const modelCatalogId = msg.modelCatalogId ?? pickModelId.value
        const modelCode = msg.modelCode || selectedModel.value?.modelCode || ''
        messages.value = [
          ...messages.value,
          {
            id: msg.assistantMessageId || `assistant-${Date.now()}`,
            role: 'assistant',
            content,
            modelCatalogId,
            modelCode,
            tokenIn: msg.usage?.promptTokens ?? null,
            tokenOut: msg.usage?.completionTokens ?? null,
            createdAt: new Date().toISOString(),
          },
        ]
        if (activeSession.value && modelCatalogId != null) {
          activeSession.value.modelCatalogId = modelCatalogId
          if (modelCode) activeSession.value.modelCode = modelCode
        }
        loadSessions({ silent: true }).catch(() => {})
        if (followStream) scrollBottom(false)
        return
      }
      if (msg.type === 'error') {
        streaming.value = false
        streamBuf.value = ''
        error.value = msg.msg || '对话失败'
      }
    },
  })
}

function reconnect() {
  if (wsStatus.value === 'open') {
    showToast('WebSocket 已连接')
    return
  }
  ensureSocket()
}

async function sendMessage() {
  if (!canSend.value) return
  const content = draft.value.trim()
  const targetModel = selectedModel.value
  if (!targetModel) {
    openModelPicker('switch')
    return
  }
  const sendingAttachments = pendingAttachments.value.slice()

  // Lock before the first await (session creation) so a double click can't send twice.
  sending.value = true
  error.value = ''
  let sessionId = activeSessionId.value

  // Lazy session creation: a new chat becomes a real session on its first send.
  if (!sessionId) {
    try {
      const titleSeed = content || (sendingAttachments.length ? `附件 · ${sendingAttachments[0].fileName}` : '新对话')
      const row = await createSession(Number(targetModel.id), clipTitle(titleSeed))
      sessions.value = [row, ...sessions.value.filter((s) => s.id !== row.id)]
      activeSessionId.value = row.id
      sessionId = row.id
      pickModelId.value = targetModel.id
    } catch (e) {
      if (e.code === 4010) {
        router.replace({ name: 'login', query: { redirect: route.fullPath } })
        sending.value = false
        return
      }
      error.value = e.message || '创建会话失败'
      sending.value = false
      return
    }
  }

  draft.value = ''
  pendingAttachments.value = []
  error.value = ''
  messages.value = [
    ...messages.value,
    {
      id: `local-${Date.now()}`,
      role: 'user',
      content,
      attachments: sendingAttachments,
      modelCatalogId: targetModel.id,
      modelCode: targetModel.modelCode,
      createdAt: new Date().toISOString(),
    },
  ]
  streaming.value = true
  sending.value = false
  streamBuf.value = ''
  restartFollowScroll()
  await nextTick()
  scrollBottom(false)

  try {
    ensureSocket()
    await waitUntil(() => wsStatus.value === 'open', 8000)
    socket.sendChat({
      sessionId,
      modelCatalogId: targetModel.id,
      content,
      attachmentIds: sendingAttachments.map((att) => att.id),
      temperature: temperature.value,
      maxTokens: maxTokens.value === '' ? undefined : maxTokens.value,
    })
  } catch (e) {
    streaming.value = false
    streamBuf.value = ''
    error.value = e.message || '发送失败'
  }
}

/* ---------- Sidebar ---------- */
function toggleSidebar() {
  if (isMobile.value) sidebarOpen.value = !sidebarOpen.value
  else sidebarCollapsed.value = !sidebarCollapsed.value
}

function onResize() {
  const mobile = window.matchMedia('(max-width: 900px)').matches
  if (mobile === isMobile.value) return
  isMobile.value = mobile
  if (mobile) sidebarCollapsed.value = false
  else sidebarOpen.value = false
}

/* ---------- Model picker ---------- */
function openModelPicker(intent = 'switch') {
  if (streaming.value) {
    showToast('正在生成回答，稍后再切换模型')
    return
  }
  if (uploading.value > 0) {
    showToast('正在上传附件，请稍候')
    return
  }
  if (modelPickerOpen.value && modelPickerIntent.value === intent) {
    closeModelPicker({ restoreFocus: false })
    return
  }
  lastFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null
  paramsOpen.value = false
  modelPickerIntent.value = intent
  modelPickerOpen.value = true
  void loadModels({ silent: true })
}

function restoreLastFocus() {
  const target = lastFocus
  lastFocus = null
  if (target && document.contains(target)) target.focus({ preventScroll: true })
}

function closeModelPicker({ restoreFocus = true } = {}) {
  if (!modelPickerOpen.value) return
  modelPickerOpen.value = false
  if (restoreFocus) restoreLastFocus()
}

function onSelectModel(model) {
  if (!model) return
  const intent = modelPickerIntent.value
  if (intent === 'switch' && selectedModel.value && selectedModel.value.id === model.id) {
    closeModelPicker()
    return
  }

  modelPickerOpen.value = false
  modelPickerIntent.value = 'switch'
  pickModelId.value = model.id
  error.value = ''
  restoreLastFocus()
  nextTick(() => composerRef.value?.focus())

  if (intent === 'new') {
    clearPendingAttachments()
    activeSessionId.value = null
    messages.value = []
    streamBuf.value = ''
    loadingMessages.value = false
    restartFollowScroll()
    showToast(`已开始新对话 · ${modelName(model)}`)
    return
  }

  // 同会话换模：只改后续发送使用的模型，不清空历史。
  if (activeSession.value) {
    showToast(`已切换到 ${modelName(model)}，之后的消息使用该模型`)
    return
  }
  showToast(`已选择 ${modelName(model)}`)
}

function onNewChat() {
  if (isMobile.value) sidebarOpen.value = false
  openModelPicker('new')
}

/* ---------- Parameters ---------- */
function openParams() {
  lastFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null
  modelPickerOpen.value = false
  paramsOpen.value = true
}

function closeParams({ restoreFocus = true } = {}) {
  if (!paramsOpen.value) return
  paramsOpen.value = false
  if (restoreFocus) restoreLastFocus()
}

function applyParams(next) {
  temperature.value = next.temperature
  maxTokens.value = next.maxTokens
  closeParams()
  showToast('参数已应用，对之后的发送生效')
}

/* ---------- Keyboard / focus management ---------- */
function onKeydown(event) {
  if (event.key === 'Escape') {
    if (paramsOpen.value) { closeParams(); return }
    if (modelPickerOpen.value) { closeModelPicker(); return }
    if (isMobile.value && sidebarOpen.value) { sidebarOpen.value = false; return }
    return
  }
  if (event.key !== 'Tab') return
  if (!modelPickerOpen.value && !paramsOpen.value) return
  const dialog = document.querySelector('.wb-chat .model-pop, .wb-chat .params-drawer')
  if (!dialog) return
  const focusables = Array.from(dialog.querySelectorAll(
    'button:not([disabled]), [href], input:not([disabled]), textarea:not([disabled]), select:not([disabled]), [tabindex]:not([tabindex="-1"])'
  )).filter((el) => el.getClientRects().length && getComputedStyle(el).visibility !== 'hidden')
  if (!focusables.length) return
  const first = focusables[0]
  const last = focusables[focusables.length - 1]
  if (event.shiftKey && (document.activeElement === first || !dialog.contains(document.activeElement))) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && (document.activeElement === last || !dialog.contains(document.activeElement))) {
    event.preventDefault()
    first.focus()
  }
}

/* ---------- Route / lifecycle ---------- */
function applyQueryModel() {
  const code = typeof route.query.model === 'string' ? route.query.model : ''
  if (!code || !chatModels.value.length) return false
  const hit = chatModels.value.find((m) => m.modelCode === code)
  if (!hit) return false
  pickModelId.value = hit.id
  clearPendingAttachments()
  activeSessionId.value = null
  messages.value = []
  streamBuf.value = ''
  error.value = ''
  loadingMessages.value = false
  restartFollowScroll()
  if (isMobile.value) sidebarOpen.value = false
  nextTick(() => scrollBottom(false))
  return true
}

watch(
  () => route.query.model,
  (code) => {
    if (!code || streaming.value) return
    applyQueryModel()
  }
)

onMounted(async () => {
  isMobile.value = window.matchMedia('(max-width: 900px)').matches
  window.addEventListener('keydown', onKeydown)
  window.addEventListener('resize', onResize)
  if (!isLoggedIn()) {
    router.replace({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  try {
    await loadModels()
    await loadWallet()
    await loadSessions()
    ensureSocket()
    const fromQuery = applyQueryModel()
    if (!fromQuery && sessions.value.length) await selectSession(sessions.value[0].id)
  } catch (e) {
    if (e.code === 4010) {
      router.replace({ name: 'login', query: { redirect: route.fullPath } })
      return
    }
    error.value = e.message || '初始化失败'
  }
})

onUnmounted(() => {
  window.removeEventListener('keydown', onKeydown)
  window.removeEventListener('resize', onResize)
  window.clearTimeout(toastTimer)
  socket?.close()
  socket = null
})
</script>

<template>
  <div
    class="wb-chat"
    :class="{
      'is-side-collapsed': !isMobile && sidebarCollapsed,
      'is-side-open': isMobile && sidebarOpen,
    }"
  >
    <ChatSidebar
      :sessions="sessions"
      :models="chatModels"
      :active-id="activeSessionId"
      :loading="loadingSessions"
      :balance-label="balanceLabel"
      @select="selectSession"
      @new="onNewChat"
      @close="toggleSidebar"
    />

    <div class="side-scrim" aria-hidden="true" @click="sidebarOpen = false"></div>

    <section class="chat-main" aria-label="对话工作区">
      <ChatTopbar
        :title="title"
        :ws-status="wsStatus"
        :balance-label="balanceLabel"
        :low-balance="lowBalance"
        :sidebar-expanded="sidebarExpanded"
        :params-open="paramsOpen"
        @toggle-sidebar="toggleSidebar"
        @reconnect="reconnect"
        @open-params="openParams"
      />

      <div
        id="wbChatThread"
        ref="threadEl"
        class="thread"
        tabindex="-1"
        role="log"
        aria-live="polite"
        aria-label="对话消息"
        @scroll.passive="onThreadScroll"
      >
        <div class="thread__inner">
          <ChatThread
            :messages="messages"
            :models="chatModels"
            :streaming="streaming"
            :stream-buf="streamBuf"
            :loading="loadingMessages"
            :model="displayModel"
            :no-models="noModels"
            :model-unavailable="modelUnavailable"
            :models-loading="modelsLoading"
            :models-error="modelsError"
            @copy="copyText"
            @notify="showToast"
            @pick-example="onPickExample"
            @open-models="openModelPicker('switch')"
            @new-chat="onNewChat"
          />
        </div>
      </div>

      <div class="composer-dock" id="wbChatComposerDock">
        <ChatComposer
          ref="composerRef"
          :model="displayModel"
          :draft="draft"
          :attachments="pendingAttachments"
          :uploading="uploading"
          :can-upload="canUpload"
          :accept="uploadAcceptString"
          :streaming="streaming"
          :can-send="canSend"
          :input-disabled="noModels || modelUnavailable"
          :models-open="modelPickerOpen"
          :no-models="noModels"
          :model-unavailable="modelUnavailable"
          @update:draft="onDraftUpdate"
          @files="onFilesSelected"
          @remove-attachment="removePendingAttachment"
          @notify="showToast"
          @send="sendMessage"
          @open-models="openModelPicker('switch')"
        >
          <template #notice>
            <div
              v-if="notice"
              class="composer-notice"
              :class="{ 'is-error': notice.type === 'error' }"
              role="status"
            >
              <component :is="notice.icon" :size="15" :stroke-width="1.8" aria-hidden="true" />
              <span>
                {{ notice.text }}
                <button v-if="notice.action === 'reconnect'" type="button" class="composer-notice__link" @click="reconnect">重连</button>
                <button v-if="notice.action === 'switch'" type="button" class="composer-notice__link" @click="openModelPicker('switch')">切换模型</button>
                <button v-if="notice.action === 'new'" type="button" class="composer-notice__link" @click="onNewChat">新建对话</button>
                <RouterLink v-if="notice.action === 'console'" class="composer-notice__link" to="/console">前往控制台</RouterLink>
              </span>
            </div>
          </template>
        </ChatComposer>
      </div>
    </section>

    <!-- Overlays live at the component root so fixed positioning is not clipped by the workspace column. -->
    <ChatModelPicker
      :open="modelPickerOpen"
      :models="chatModels"
      :current="pickerCurrent"
      :has-active-session="Boolean(activeSession)"
      :active-model-name="activeModelName"
      :loading="modelsLoading"
      :error="modelsError"
      @close="closeModelPicker()"
      @select="onSelectModel"
    />

    <ChatParamsDrawer
      :open="paramsOpen"
      :model="displayModel"
      :temperature="temperature"
      :max-tokens="maxTokens"
      @close="closeParams()"
      @apply="applyParams"
    />

    <div class="toast" :class="{ 'is-visible': Boolean(toast) }" role="status" aria-live="polite">{{ toast }}</div>
  </div>
</template>
