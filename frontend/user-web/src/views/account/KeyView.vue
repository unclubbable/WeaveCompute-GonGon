<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowUpRight,
  CalendarDays,
  Check,
  Clock,
  Copy,
  Eye,
  Info,
  KeyRound,
  Pencil,
  Plus,
  Power,
  RefreshCw,
  RotateCcw,
  TriangleAlert,
  X,
} from 'lucide-vue-next'
import ModelLogo from '../plaza/components/ModelLogo.vue'
import ConsoleDrawer from '../console/components/ConsoleDrawer.vue'
import {
  createKey,
  listMyKeys,
  resetKey,
  setKeyStatus,
  updateKey,
} from '../../api/keys.js'
import { queryMyUsage } from '../../api/bill.js'
import { fetchPlazaCatalog } from '../../api/catalog.js'
import { formatCents } from '../../utils/money.js'
import { formatDateTime } from '../../utils/datetime.js'
import { positiveInt } from '../console/date-range.js'
import {
  formatTokenCount,
  keyPrefixLabel,
  readKeyUsage,
} from '../console/console-agg.js'

const MAX_KEYS = 20
const route = useRoute()
const router = useRouter()

const rows = ref([])
const loading = ref(true)
const error = ref('')
const catalog = ref([])
let loadSeq = 0

const initialLoading = computed(() => loading.value && !rows.value.length)
const limitReached = computed(() => rows.value.length >= MAX_KEYS)
const enabledCount = computed(() => rows.value.filter((row) => Number(row.status) === 1).length)

const viewKeys = computed(() =>
  rows.value.map((key) => ({
    ...key,
    viewPrefix: keyPrefixLabel(key.keyPrefix),
    viewEnabled: Number(key.status) === 1,
    viewUsage: readKeyUsage(key),
  })),
)

async function load() {
  const seq = ++loadSeq
  loading.value = true
  error.value = ''
  try {
    const data = await listMyKeys()
    if (seq !== loadSeq) return
    rows.value = Array.isArray(data) ? data : []
  } catch (e) {
    if (seq !== loadSeq) return
    error.value = e?.message || '加载失败'
  } finally {
    if (seq === loadSeq) loading.value = false
  }
}

async function loadCatalog() {
  try {
    const data = await fetchPlazaCatalog({})
    catalog.value = Array.isArray(data) ? data : []
  } catch {
    catalog.value = []
  }
}

/* ---------------- 页面提示 ---------------- */
const notice = ref(null)
let noticeTimer = 0

function showNotice(text, type = 'ok') {
  notice.value = { text, type }
  window.clearTimeout(noticeTimer)
  noticeTimer = window.setTimeout(() => { notice.value = null }, 5200)
}

function dismissNotice() {
  window.clearTimeout(noticeTimer)
  notice.value = null
}

async function copyText(text) {
  if (navigator.clipboard?.writeText) {
    try {
      await navigator.clipboard.writeText(text)
      return true
    } catch {
      // 继续走 execCommand 兜底
    }
  }
  try {
    const area = document.createElement('textarea')
    area.value = text
    area.setAttribute('readonly', '')
    area.style.position = 'fixed'
    area.style.top = '-1000px'
    area.style.opacity = '0'
    document.body.appendChild(area)
    area.select()
    const ok = document.execCommand('copy')
    document.body.removeChild(area)
    return ok
  } catch {
    return false
  }
}

/* ---------------- 完整 Key 一次性展示 ---------------- */
const revealOpen = ref(false)
const revealSecret = ref('')
const revealTitle = ref('')
const revealAction = ref('created')
const revealCopied = ref(false)
const revealError = ref('')

function openReveal(secret, title, action) {
  revealSecret.value = secret
  revealTitle.value = title || '未命名 Key'
  revealAction.value = action
  revealCopied.value = false
  revealError.value = ''
  revealOpen.value = true
}

function closeReveal() {
  if (!revealOpen.value) return
  if (revealSecret.value && !window.confirm('完整 Key 只显示这一次，关闭后将无法再次查看。确认已经保存？')) {
    return
  }
  revealOpen.value = false
  revealSecret.value = ''
  revealTitle.value = ''
  revealCopied.value = false
  revealError.value = ''
}

async function copySecret() {
  if (!revealSecret.value) return
  const ok = await copyText(revealSecret.value)
  if (ok) {
    revealCopied.value = true
    revealError.value = ''
  } else {
    revealError.value = '复制失败，请手动选中完整 Key 后复制。'
  }
}

/* ---------------- 新建 Key ---------------- */
const createOpen = ref(false)
const createTitle = ref('')
const createRemark = ref('')
const createError = ref('')
const creating = ref(false)

function openCreate() {
  if (limitReached.value) {
    showNotice(`每个账号最多 ${MAX_KEYS} 把 Key，请先停用或继续使用已有 Key。`, 'err')
    return
  }
  createTitle.value = ''
  createRemark.value = ''
  createError.value = ''
  createOpen.value = true
}

function closeCreate() {
  if (creating.value) return
  createOpen.value = false
}

async function onCreate() {
  const title = createTitle.value.trim()
  if (!title) {
    createError.value = '请填写 Key 标题'
    return
  }
  if (title.length > 64) {
    createError.value = 'Key 标题不能超过 64 个字符'
    return
  }
  creating.value = true
  createError.value = ''
  try {
    const created = await createKey(title, createRemark.value.trim())
    createOpen.value = false
    createTitle.value = ''
    createRemark.value = ''
    const secret = created?.apiKey || ''
    if (secret) {
      openReveal(secret, created?.title || title, 'created')
    } else {
      showNotice('Key 已创建，但接口未返回完整 Key，请在详情中重置后重新获取。', 'err')
    }
    await load()
  } catch (e) {
    createError.value = e?.message || '创建失败'
  } finally {
    creating.value = false
  }
}

/* ---------------- 详情抽屉（route.query.keyId） ---------------- */
const detailId = computed(() => positiveInt(route.query.keyId))
const detailOpen = computed(() => detailId.value != null)
const detailKey = computed(() => rows.value.find((row) => Number(row.id) === detailId.value) || null)
const detailUsage = computed(() => (detailKey.value ? readKeyUsage(detailKey.value) : null))
const detailTitle = computed(() => (editMode.value ? '编辑 API Key' : 'Key 详情'))

const editMode = ref(false)
const editTitle = ref('')
const editRemark = ref('')
const editError = ref('')
const savingEdit = ref(false)
const drawerError = ref('')

const recentState = reactive({ loading: false, error: '', data: null })
let recentSeq = 0

const catalogByCode = computed(() => {
  const map = new Map()
  for (const model of catalog.value) {
    if (model?.modelCode) map.set(String(model.modelCode), model)
  }
  return map
})
const catalogById = computed(() => {
  const map = new Map()
  for (const model of catalog.value) {
    if (model?.id != null) map.set(String(model.id), model)
  }
  return map
})

const recentItems = computed(() =>
  (Array.isArray(recentState.data?.items) ? recentState.data.items : []).map((row) => {
    const matched = catalogByCode.value.get(String(row.modelCode || ''))
      || (row.modelCatalogId != null ? catalogById.value.get(String(row.modelCatalogId)) : null)
    const name = matched?.displayName || row.modelCode || '未知模型'
    const code = row.modelCode || ''
    return {
      ...row,
      viewName: name,
      viewCode: code && code !== name ? code : '',
      viewModel: matched || { displayName: name, modelCode: code || 'unknown', category: 'TEXT' },
    }
  }),
)

const recentTotal = computed(() => {
  const n = Number(recentState.data?.total)
  return Number.isFinite(n) ? n : null
})

function openDetail(key) {
  if (!key?.id) return
  if (detailId.value === Number(key.id)) return
  editMode.value = false
  drawerError.value = ''
  router.replace({ query: { ...route.query, keyId: String(key.id) } })
}

function closeDetail() {
  if (savingEdit.value) return
  const query = { ...route.query }
  delete query.keyId
  router.replace({ query })
}

async function loadRecent(id) {
  const seq = ++recentSeq
  recentState.loading = true
  recentState.error = ''
  recentState.data = null
  try {
    const data = await queryMyUsage({ apiKeyId: id, page: 1, pageSize: 5 })
    if (seq !== recentSeq || detailId.value !== Number(id)) return
    recentState.data = data
  } catch (e) {
    if (seq !== recentSeq || detailId.value !== Number(id)) return
    recentState.error = e?.message || '最近调用加载失败'
  } finally {
    if (seq === recentSeq) recentState.loading = false
  }
}

watch(
  detailId,
  (id) => {
    editMode.value = false
    editError.value = ''
    drawerError.value = ''
    recentSeq += 1
    recentState.loading = false
    recentState.error = ''
    recentState.data = null
    if (id != null) loadRecent(id)
  },
  { immediate: true },
)

function startEdit() {
  const key = detailKey.value
  if (!key) return
  editTitle.value = key.title || ''
  editRemark.value = key.remark || ''
  editError.value = ''
  drawerError.value = ''
  editMode.value = true
}

function cancelEdit() {
  if (savingEdit.value) return
  editMode.value = false
  editError.value = ''
}

async function saveEdit() {
  const key = detailKey.value
  if (!key) return
  const title = editTitle.value.trim()
  if (!title) {
    editError.value = '请填写 Key 标题'
    return
  }
  if (title.length > 64) {
    editError.value = 'Key 标题不能超过 64 个字符'
    return
  }
  savingEdit.value = true
  editError.value = ''
  try {
    await updateKey(key.id, title, editRemark.value.trim())
    await load()
    editMode.value = false
    drawerError.value = ''
  } catch (e) {
    editError.value = e?.message || '保存失败'
  } finally {
    savingEdit.value = false
  }
}

/* ---------------- 启停 / 重置 ---------------- */
const actingId = ref(null)
const actingType = ref('')

async function onToggle(row) {
  if (!row || actingId.value != null) return
  const next = Number(row.status) === 1 ? 0 : 1
  const fromDetail = detailId.value === Number(row.id)
  actingId.value = row.id
  actingType.value = 'toggle'
  drawerError.value = ''
  try {
    await setKeyStatus(row.id, next)
    await load()
    if (fromDetail) {
      drawerError.value = ''
    } else {
      showNotice(next === 1 ? `已启用「${row.title || '未命名 Key'}」` : `已停用「${row.title || '未命名 Key'}」`, 'ok')
    }
  } catch (e) {
    const text = e?.message || '状态更新失败'
    if (fromDetail) drawerError.value = text
    else showNotice(text, 'err')
  } finally {
    actingId.value = null
    actingType.value = ''
  }
}

async function onReset(row) {
  if (!row || actingId.value != null) return
  if (!window.confirm(`重置「${row.title || '未命名 Key'}」后旧密钥立即失效，确认继续？`)) return
  const fromDetail = detailId.value === Number(row.id)
  actingId.value = row.id
  actingType.value = 'reset'
  drawerError.value = ''
  try {
    const out = await resetKey(row.id)
    const secret = out?.apiKey || ''
    if (fromDetail) {
      const query = { ...route.query }
      delete query.keyId
      await router.replace({ query })
    }
    await load()
    if (secret) {
      openReveal(secret, out?.title || row.title || '未命名 Key', 'reset')
    } else {
      showNotice('已重置，但接口未返回完整 Key，请再次重置以获取新 Key。', 'err')
    }
  } catch (e) {
    const text = e?.message || '重置失败'
    if (fromDetail) drawerError.value = text
    else showNotice(text, 'err')
  } finally {
    actingId.value = null
    actingType.value = ''
  }
}

onMounted(async () => {
  await Promise.allSettled([load(), loadCatalog()])
})

onBeforeUnmount(() => {
  loadSeq += 1
  recentSeq += 1
  window.clearTimeout(noticeTimer)
})
</script>

<template>
  <section class="keys uc-page">
    <header class="uc-head">
      <div class="uc-head__main">
        <p class="uc-eyebrow">账户 · API 访问</p>
        <h1 class="uc-title">我的 Key</h1>
        <p class="uc-lead">
          用于 OpenAI 兼容接口鉴权。完整 Key 只在创建或重置后显示一次，每个账号最多创建 {{ MAX_KEYS }} 把。
        </p>
      </div>
      <div class="uc-head__actions">
        <button type="button" class="uc-btn uc-btn--subtle uc-btn--sm" :disabled="loading" @click="load">
          <RefreshCw :size="14" :stroke-width="1.9" :class="{ 'uc-spin': loading }" aria-hidden="true" />
          刷新
        </button>
        <button
          type="button"
          class="uc-btn uc-btn--primary uc-btn--sm"
          :disabled="limitReached"
          :title="limitReached ? `已达到 ${MAX_KEYS} 把 Key 的创建上限` : '新建 API Key'"
          @click="openCreate"
        >
          <Plus :size="15" :stroke-width="2.1" aria-hidden="true" />
          新建 Key
        </button>
      </div>
    </header>

    <div v-if="notice" class="uc-notice keys__notice" :class="`uc-notice--${notice.type}`" role="status">
      <Info :size="15" :stroke-width="1.9" aria-hidden="true" />
      <span class="uc-notice__body">{{ notice.text }}</span>
      <button type="button" class="uc-notice__close" aria-label="关闭提示" @click="dismissNotice">
        <X :size="13" :stroke-width="2" aria-hidden="true" />
      </button>
    </div>

    <p v-if="error && rows.length" class="uc-inline-error" role="alert">
      {{ error }}
      <button type="button" class="uc-link" @click="load">重试</button>
    </p>

    <!-- 顶部配额条 -->
    <div v-if="rows.length" class="keys__quota">
      <span class="keys__quota-main">
        已创建 <strong class="tabular">{{ rows.length }}</strong>
        <span class="keys__quota-sep">/</span>
        {{ MAX_KEYS }} 把
      </span>
      <span class="keys__quota-dot" aria-hidden="true" />
      <span>启用 <strong class="tabular">{{ enabledCount }}</strong> 把</span>
      <span v-if="limitReached" class="uc-pill uc-pill--warn keys__quota-limit">已达创建上限</span>
    </div>

    <!-- 加载 -->
    <div v-if="initialLoading" class="keys__grid" aria-label="正在加载我的 Key">
      <div v-for="n in 2" :key="n" class="kcard kcard--skeleton">
        <div class="kcard__top">
          <span class="uc-skeleton uc-skeleton--round" style="width: 38px; height: 38px" />
          <div class="keys__skeleton-copy">
            <span class="uc-skeleton uc-skeleton--title" style="width: 42%" />
            <span class="uc-skeleton uc-skeleton--text" style="width: 58%; margin-top: 8px" />
          </div>
        </div>
        <span class="uc-skeleton" style="display: block; height: 70px; border-radius: 13px; margin: 14px 0 12px" />
        <div class="keys__skeleton-foot">
          <span class="uc-skeleton uc-skeleton--text" style="width: 34%" />
          <span class="uc-skeleton uc-skeleton--title" style="width: 34%; height: 30px" />
        </div>
      </div>
    </div>

    <!-- 首屏失败 -->
    <div v-else-if="error && !rows.length" class="uc-panel">
      <div class="uc-state uc-state--error">
        <span class="uc-state__icon"><KeyRound :size="21" :stroke-width="1.8" /></span>
        <p class="uc-state__title">我的 Key 暂时无法加载</p>
        <p class="uc-state__desc">{{ error }}</p>
        <div class="uc-state__actions">
          <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="load">
            <RefreshCw :size="13" :stroke-width="1.9" aria-hidden="true" />
            重新加载
          </button>
        </div>
      </div>
    </div>

    <!-- 空态 -->
    <div v-else-if="!rows.length" class="uc-panel keys__empty">
      <div class="uc-state">
        <span class="uc-state__icon"><KeyRound :size="22" :stroke-width="1.8" /></span>
        <p class="uc-state__title">还没有 API Key</p>
        <p class="uc-state__desc">
          创建第一把 Key，用它调用 OpenAI 兼容接口。创建后可以在这里查看每把 Key 的调用、Token 与消费，但完整明文只会显示一次。
        </p>
        <div class="uc-state__actions">
          <button type="button" class="uc-btn uc-btn--primary" @click="openCreate">
            <Plus :size="15" :stroke-width="2.1" aria-hidden="true" />
            新建第一把 Key
          </button>
        </div>
      </div>
    </div>

    <!-- Key 卡片 -->
    <div v-else class="keys__grid">
      <article v-for="key in viewKeys" :key="key.id" class="kcard">
        <div class="kcard__top">
          <span class="kcard__icon" aria-hidden="true">
            <KeyRound :size="18" :stroke-width="1.8" />
          </span>
          <div class="kcard__id">
            <button
              type="button"
              class="kcard__title"
              :title="`查看 ${key.title || '未命名 Key'} 详情`"
              @click="openDetail(key)"
            >
              {{ key.title || '未命名 Key' }}
            </button>
            <div class="kcard__sub">
              <code class="kcard__prefix">{{ key.viewPrefix }}</code>
              <span class="uc-pill" :class="key.viewEnabled ? 'uc-pill--on' : 'uc-pill--off'">
                <span class="uc-pill__dot" aria-hidden="true" />
                {{ key.viewEnabled ? '启用' : '停用' }}
              </span>
            </div>
            <p v-if="key.remark" class="kcard__remark">{{ key.remark }}</p>
          </div>
        </div>

        <div class="kcard__stats">
          <div class="kcell">
            <span>调用次数</span>
            <strong class="tabular">{{ key.viewUsage.calls }}<small>次</small></strong>
          </div>
          <div class="kcell">
            <span>消费金额</span>
            <strong class="tabular kcell--amt">{{ formatCents(key.viewUsage.userAmount) }}</strong>
          </div>
          <div class="kcell">
            <span>输入 Token</span>
            <strong class="tabular">{{ formatTokenCount(key.viewUsage.promptTokens) }}</strong>
          </div>
          <div class="kcell">
            <span>输出 Token</span>
            <strong class="tabular">{{ formatTokenCount(key.viewUsage.completionTokens) }}</strong>
          </div>
        </div>

        <div class="kcard__foot">
          <div class="kcard__times">
            <span class="kcard__last">
              <Clock :size="13" :stroke-width="1.8" aria-hidden="true" />
              {{ key.viewUsage.neverUsed ? '从未使用' : `最近使用 ${formatDateTime(key.viewUsage.lastUsedAt)}` }}
            </span>
            <span class="kcard__created">
              <CalendarDays :size="13" :stroke-width="1.8" aria-hidden="true" />
              创建于 {{ formatDateTime(key.createdAt) }}
            </span>
          </div>
          <div class="kcard__actions">
            <RouterLink
              class="uc-btn uc-btn--soft uc-btn--sm"
              :to="{ path: '/account/usage', query: { tab: 'usage', apiKeyId: String(key.id) } }"
              :aria-label="`查看 ${key.title || '未命名 Key'} 的用量`"
            >
              <ArrowUpRight :size="14" :stroke-width="2" aria-hidden="true" />
              用量
            </RouterLink>
            <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="openDetail(key)">
              <Eye :size="14" :stroke-width="1.8" aria-hidden="true" />
              详情
            </button>
            <button
              type="button"
              class="uc-btn uc-btn--subtle uc-btn--sm"
              :disabled="actingId === key.id"
              @click="onToggle(key)"
            >
              <Power :size="14" :stroke-width="1.9" aria-hidden="true" />
              {{ key.viewEnabled ? '停用' : '启用' }}
            </button>
            <button
              type="button"
              class="uc-btn uc-btn--subtle uc-btn--danger uc-btn--sm"
              :disabled="actingId === key.id"
              @click="onReset(key)"
            >
              <RotateCcw :size="13" :stroke-width="1.9" aria-hidden="true" />
              重置
            </button>
          </div>
        </div>
      </article>
    </div>

    <!-- 新建抽屉 -->
    <ConsoleDrawer
      :open="createOpen"
      eyebrow="API 访问"
      title="新建 API Key"
      size="sm"
      @close="closeCreate"
    >
      <div class="kform">
        <div class="kform__note">
          <span class="kform__note-icon" aria-hidden="true">
            <KeyRound :size="18" :stroke-width="1.8" />
          </span>
          <p>创建后会显示一次完整 Key。请立即复制保存到安全位置，列表中只会保留脱敏前缀。</p>
        </div>

        <div class="uc-field">
          <label class="uc-label" for="key-create-title">标题 <span class="kform__req" aria-hidden="true">*</span></label>
          <input
            id="key-create-title"
            v-model="createTitle"
            class="uc-input"
            type="text"
            maxlength="64"
            autocomplete="off"
            placeholder="例如：本机开发"
            @keyup.enter="onCreate"
          >
          <p class="uc-help">用于在用量里区分来源，建议写清设备或用途。最多 64 个字符。</p>
        </div>

        <div class="uc-field">
          <label class="uc-label" for="key-create-remark">备注（可选）</label>
          <textarea
            id="key-create-remark"
            v-model="createRemark"
            class="uc-textarea"
            maxlength="120"
            rows="3"
            placeholder="用途说明，最多 120 个字符"
          />
        </div>

        <p v-if="createError" class="uc-notice uc-notice--err kform__error" role="alert">
          <Info :size="15" :stroke-width="1.9" aria-hidden="true" />
          <span>{{ createError }}</span>
        </p>

        <p class="uc-help">
          每个账号最多 {{ MAX_KEYS }} 把 Key，当前已创建 {{ rows.length }} 把。停用后 Key 立即失效，需要时可随时再次启用。
        </p>
      </div>

      <template #footer>
        <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" :disabled="creating" @click="closeCreate">
          取消
        </button>
        <button type="button" class="uc-btn uc-btn--primary uc-btn--sm" :disabled="creating" @click="onCreate">
          <Plus :size="15" :stroke-width="2.1" aria-hidden="true" />
          {{ creating ? '创建中…' : '创建 Key' }}
        </button>
      </template>
    </ConsoleDrawer>

    <!-- 完整 Key 只展示一次 -->
    <ConsoleDrawer
      :open="revealOpen"
      eyebrow="只显示一次"
      title="请保存你的完整 API Key"
      size="md"
      top
      @close="closeReveal"
    >
      <div class="reveal">
        <div class="reveal__warn">
          <TriangleAlert :size="17" :stroke-width="1.9" aria-hidden="true" />
          <p>关闭本窗口后将无法再次查看完整 Key，请立即复制并保存到安全位置。</p>
        </div>

        <div class="reveal__keymeta">
          <span>{{ revealAction === 'reset' ? '重置后的完整 Key' : '新创建的完整 Key' }}</span>
          <strong>{{ revealTitle }}</strong>
        </div>

        <div class="reveal__box">
          <code class="reveal__secret">{{ revealSecret }}</code>
        </div>

        <button type="button" class="uc-btn uc-btn--primary uc-btn--block reveal__copy" @click="copySecret">
          <Check v-if="revealCopied" :size="15" :stroke-width="2.2" aria-hidden="true" />
          <Copy v-else :size="15" :stroke-width="1.9" aria-hidden="true" />
          {{ revealCopied ? '已复制，可再次复制' : '复制完整 Key' }}
        </button>

        <p v-if="revealError" class="uc-form-error" role="alert">{{ revealError }}</p>

        <p class="uc-help reveal__help">
          请勿把 Key 写入公开仓库或前端代码。完整 Key 只保存在当前页面内存中，刷新或关闭后将不再显示；如果遗失，请回到列表重置。
        </p>
      </div>

      <template #footer>
        <button type="button" class="uc-btn uc-btn--ghost" @click="closeReveal">我已保存，关闭</button>
        <button type="button" class="uc-btn uc-btn--primary" @click="copySecret">
          <Copy :size="15" :stroke-width="1.9" aria-hidden="true" />
          复制完整 Key
        </button>
      </template>
    </ConsoleDrawer>

    <!-- Key 详情 / 用量抽屉 -->
    <ConsoleDrawer
      :open="detailOpen"
      eyebrow="API Key"
      :title="detailTitle"
      size="md"
      @close="closeDetail"
    >
      <div v-if="!detailKey && loading" class="kd__loading" aria-label="正在加载 Key 详情">
        <span class="uc-skeleton" style="height: 76px; border-radius: 16px" />
        <span class="uc-skeleton" style="display: block; height: 176px; border-radius: 16px; margin-top: 12px" />
      </div>

      <div v-else-if="!detailKey && error" class="uc-state uc-state--compact">
        <span class="uc-state__icon"><KeyRound :size="21" :stroke-width="1.8" /></span>
        <p class="uc-state__title">Key 列表加载失败，暂时无法确认详情</p>
        <p class="uc-state__desc">{{ error }}</p>
        <div class="uc-state__actions">
          <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="load">
            <RefreshCw :size="13" :stroke-width="1.9" aria-hidden="true" />
            重新加载
          </button>
          <button type="button" class="uc-btn uc-btn--subtle uc-btn--sm" @click="closeDetail">关闭</button>
        </div>
      </div>

      <div v-else-if="!detailKey" class="uc-state uc-state--compact">
        <span class="uc-state__icon"><KeyRound :size="21" :stroke-width="1.8" /></span>
        <p class="uc-state__title">未找到这把 Key</p>
        <p class="uc-state__desc">它可能已被删除，或当前账号无权查看。请关闭后刷新列表。</p>
        <div class="uc-state__actions">
          <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="closeDetail">关闭</button>
        </div>
      </div>

      <!-- 编辑 -->
      <div v-else-if="editMode" class="kform">
        <div class="uc-field">
          <label class="uc-label" for="key-edit-title">标题 <span class="kform__req" aria-hidden="true">*</span></label>
          <input
            id="key-edit-title"
            v-model="editTitle"
            class="uc-input"
            type="text"
            maxlength="64"
            autocomplete="off"
            placeholder="例如：本机开发"
          >
        </div>
        <div class="uc-field">
          <label class="uc-label" for="key-edit-remark">备注（可选）</label>
          <textarea
            id="key-edit-remark"
            v-model="editRemark"
            class="uc-textarea"
            maxlength="120"
            rows="3"
            placeholder="用途说明，最多 120 个字符"
          />
        </div>
        <p v-if="editError" class="uc-notice uc-notice--err kform__error" role="alert">
          <Info :size="15" :stroke-width="1.9" aria-hidden="true" />
          <span>{{ editError }}</span>
        </p>
        <p class="uc-help">修改标题和备注不会改变 Key 本身，也不会重置密钥。</p>
      </div>

      <!-- 详情视图 -->
      <div v-else class="kd">
        <div class="kd__hero">
          <span class="kd__icon" aria-hidden="true">
            <KeyRound :size="20" :stroke-width="1.8" />
          </span>
          <div class="kd__id">
            <h3 class="kd__name">{{ detailKey.title || '未命名 Key' }}</h3>
            <div class="kd__sub">
              <code class="kd__prefix">{{ keyPrefixLabel(detailKey.keyPrefix) }}</code>
              <span class="uc-pill" :class="Number(detailKey.status) === 1 ? 'uc-pill--on' : 'uc-pill--off'">
                <span class="uc-pill__dot" aria-hidden="true" />
                {{ Number(detailKey.status) === 1 ? '启用' : '停用' }}
              </span>
            </div>
          </div>
        </div>

        <p v-if="detailKey.remark" class="kd__remark">{{ detailKey.remark }}</p>

        <dl class="kd__meta">
          <div>
            <dt>创建时间</dt>
            <dd class="tabular">{{ formatDateTime(detailKey.createdAt) }}</dd>
          </div>
          <div>
            <dt>最近更新</dt>
            <dd class="tabular">{{ formatDateTime(detailKey.updatedAt) }}</dd>
          </div>
        </dl>

        <p v-if="drawerError" class="uc-notice uc-notice--err kd__error" role="alert">
          <Info :size="15" :stroke-width="1.9" aria-hidden="true" />
          <span>{{ drawerError }}</span>
        </p>

        <section class="kd__section">
          <div class="kd__section-head">
            <h4>用量概览</h4>
            <span>只含你的调用与消费</span>
          </div>
          <div class="kd__stats">
            <div class="kdstat">
              <span class="kdstat__k">调用次数</span>
              <strong class="kdstat__v tabular">{{ detailUsage.calls }} <small>次</small></strong>
            </div>
            <div class="kdstat">
              <span class="kdstat__k">消费金额</span>
              <strong class="kdstat__v tabular">{{ formatCents(detailUsage.userAmount) }}</strong>
            </div>
            <div class="kdstat">
              <span class="kdstat__k">输入 Token</span>
              <strong class="kdstat__v tabular">{{ formatTokenCount(detailUsage.promptTokens) }}</strong>
            </div>
            <div class="kdstat">
              <span class="kdstat__k">输出 Token</span>
              <strong class="kdstat__v tabular">{{ formatTokenCount(detailUsage.completionTokens) }}</strong>
            </div>
            <div class="kdstat">
              <span class="kdstat__k">Token 合计</span>
              <strong class="kdstat__v tabular">{{ formatTokenCount(detailUsage.totalTokens) }}</strong>
            </div>
            <div class="kdstat">
              <span class="kdstat__k">最近使用</span>
              <strong class="kdstat__v kdstat__v--date tabular">
                {{ detailUsage.neverUsed ? '从未使用' : formatDateTime(detailUsage.lastUsedAt) }}
              </strong>
            </div>
          </div>
        </section>

        <section class="kd__section">
          <div class="kd__section-head">
            <h4>最近调用</h4>
            <span v-if="recentTotal != null">共 {{ recentTotal }} 次</span>
          </div>

          <div v-if="recentState.loading" class="kd__recent-loading" aria-label="正在加载最近调用">
            <span v-for="n in 3" :key="n" class="uc-skeleton" style="height: 50px; border-radius: 12px" />
          </div>

          <div v-else-if="recentState.error" class="uc-inline-error">
            {{ recentState.error }}
            <button type="button" class="uc-link" @click="loadRecent(detailKey.id)">重试</button>
          </div>

          <div v-else-if="!recentItems.length" class="uc-state uc-state--compact kd__recent-empty">
            <span class="uc-state__icon"><Clock :size="20" :stroke-width="1.8" /></span>
            <p class="uc-state__title">这把 Key 还没有调用</p>
            <p class="uc-state__desc">用它完成一次 API 调用后，最近的用量记录会出现在这里。</p>
          </div>

          <div v-else class="kd__recent-list">
            <article v-for="row in recentItems" :key="row.id" class="krec">
              <ModelLogo :model="row.viewModel" size="sm" />
              <div class="krec__main">
                <div class="krec__name">{{ row.viewName }}</div>
                <div class="krec__meta">
                  <span class="tabular">{{ formatDateTime(row.createdAt) }}</span>
                  <span class="krec__dot" aria-hidden="true" />
                  <span>入 {{ formatTokenCount(row.promptTokens) }} / 出 {{ formatTokenCount(row.completionTokens) }}</span>
                </div>
              </div>
              <strong class="krec__amt tabular">{{ formatCents(row.userAmount) }}</strong>
            </article>
          </div>
        </section>
      </div>

      <template #footer>
        <template v-if="detailKey && editMode">
          <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" :disabled="savingEdit" @click="cancelEdit">
            取消
          </button>
          <button type="button" class="uc-btn uc-btn--primary uc-btn--sm" :disabled="savingEdit" @click="saveEdit">
            {{ savingEdit ? '保存中…' : '保存修改' }}
          </button>
        </template>
        <template v-else-if="detailKey">
          <RouterLink
            class="uc-btn uc-btn--primary uc-btn--sm"
            :to="{ path: '/account/usage', query: { tab: 'usage', apiKeyId: String(detailKey.id) } }"
          >
            <ArrowUpRight :size="14" :stroke-width="2" aria-hidden="true" />
            查看全部用量
          </RouterLink>
          <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="startEdit">
            <Pencil :size="14" :stroke-width="1.8" aria-hidden="true" />
            编辑
          </button>
          <button
            type="button"
            class="uc-btn uc-btn--ghost uc-btn--sm"
            :disabled="actingId === detailKey.id"
            @click="onToggle(detailKey)"
          >
            <Power :size="14" :stroke-width="1.9" aria-hidden="true" />
            {{ Number(detailKey.status) === 1 ? '停用' : '启用' }}
          </button>
          <button
            type="button"
            class="uc-btn uc-btn--danger uc-btn--sm"
            :disabled="actingId === detailKey.id"
            @click="onReset(detailKey)"
          >
            <RotateCcw :size="13" :stroke-width="1.9" aria-hidden="true" />
            重置 Key
          </button>
        </template>
        <button v-else type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="closeDetail">
          关闭
        </button>
      </template>
    </ConsoleDrawer>
  </section>
</template>

<style scoped>
.keys {
  padding-bottom: 8px;
}

.keys__notice {
  margin-bottom: 12px;
}

.keys__quota {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 9px;
  margin-bottom: 12px;
  padding: 0 2px;
  color: #536b86;
  font-size: 12px;
  line-height: 1.5;
}

.keys__quota-main strong,
.keys__quota strong {
  color: #24405f;
  font-family: var(--zs-font-mono);
  font-weight: 700;
}

.keys__quota-sep {
  margin: 0 2px;
  color: #a8b7c9;
}

.keys__quota-dot {
  width: 2px;
  height: 2px;
  border-radius: 50%;
  background: #b3c1d2;
}

.keys__quota-limit {
  margin-left: 2px;
}

.keys__grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 440px), 1fr));
  gap: 14px;
}

.keys__empty {
  padding: 10px 20px;
}

.keys__skeleton-copy {
  flex: 1;
  min-width: 0;
}

.keys__skeleton-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.kcard {
  min-width: 0;
  padding: 17px 19px 15px;
  border: 1px solid rgba(15, 23, 42, 0.075);
  border-radius: 20px;
  background:
    radial-gradient(110% 130% at 100% 0%, rgba(219, 234, 254, 0.36), transparent 56%),
    #ffffff;
  box-shadow: 0 1px 2px rgba(9, 19, 38, 0.02), 0 22px 44px -34px rgba(26, 63, 120, 0.28);
  transition: border-color 0.16s ease, box-shadow 0.16s ease;
}

.kcard:hover {
  border-color: rgba(37, 99, 235, 0.16);
  box-shadow: 0 1px 2px rgba(9, 19, 38, 0.02), 0 26px 48px -32px rgba(26, 63, 120, 0.34);
}

.kcard--skeleton:hover {
  border-color: rgba(15, 23, 42, 0.075);
  box-shadow: 0 1px 2px rgba(9, 19, 38, 0.02), 0 22px 44px -34px rgba(26, 63, 120, 0.28);
}

.kcard__top {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  min-width: 0;
}

.kcard__icon {
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 38px;
  height: 38px;
  border-radius: 12px;
  background: linear-gradient(140deg, #e8f3ff 0%, #d8eaff 100%);
  color: #2563eb;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.7);
}

.kcard__id {
  flex: 1;
  min-width: 0;
}

.kcard__title {
  display: block;
  max-width: 100%;
  margin: 1px 0 0;
  padding: 0;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #173456;
  font: inherit;
  font-family: var(--zs-font-display);
  font-size: 15px;
  font-weight: 750;
  letter-spacing: -0.012em;
  line-height: 1.4;
  text-align: left;
  overflow-wrap: anywhere;
  cursor: pointer;
  transition: color 0.15s ease;
}

.kcard__title:hover {
  color: #1d4ed8;
}

.kcard__sub {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 5px;
}

.kcard__prefix {
  padding: 3px 7px;
  border: 1px solid rgba(37, 99, 235, 0.08);
  border-radius: 7px;
  background: #f1f6fd;
  color: #4f6987;
  font-family: var(--zs-font-mono);
  font-size: 11px;
  font-weight: 600;
  line-height: 1.3;
}

.kcard__remark {
  margin: 7px 0 0;
  color: #5b7089;
  font-size: 12px;
  line-height: 1.55;
  overflow-wrap: anywhere;
}

.kcard__stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  margin: 13px 0 12px;
  padding: 11px 4px;
  border: 1px solid rgba(15, 23, 42, 0.055);
  border-radius: 13px;
  background: #f8fbff;
}

.kcell {
  min-width: 0;
  padding: 0 10px;
  border-left: 1px solid rgba(15, 23, 42, 0.06);
}

.kcell:first-child {
  border-left: 0;
}

.kcell > span {
  display: block;
  margin-bottom: 3px;
  color: #5b7089;
  font-size: 11px;
  line-height: 1.4;
  white-space: nowrap;
}

.kcell > strong {
  display: block;
  overflow: hidden;
  color: #1c3c62;
  font-family: var(--zs-font-mono);
  font-size: 13px;
  font-weight: 650;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.kcell > strong small {
  margin-left: 2px;
  color: #5b7089;
  font-family: var(--zs-font-body);
  font-size: 11px;
  font-weight: 500;
}

.kcell > strong.kcell--amt {
  color: #0c2b56;
  font-size: 14px;
  font-weight: 700;
}

.kcard__foot {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 9px 12px;
}

.kcard__times {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.kcard__last,
.kcard__created {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: #5b7089;
  font-size: 11px;
  line-height: 1.5;
  white-space: nowrap;
}

.kcard__last svg,
.kcard__created svg {
  flex: none;
  color: #94a8c0;
}

.kcard__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  margin-left: auto;
}

.kcard__actions .uc-btn--sm {
  padding: 0 9px;
}

/* ---------------- Create / Edit forms ---------------- */
.kform {
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.kform__note {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  padding: 12px 13px;
  border: 1px solid rgba(37, 99, 235, 0.12);
  border-radius: 14px;
  background:
    radial-gradient(90% 160% at 100% 0%, rgba(219, 234, 254, 0.65), transparent 64%),
    linear-gradient(180deg, #fbfdff 0%, #f5faff 100%);
}

.kform__note-icon {
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: #e3efff;
  color: #2563eb;
}

.kform__note p {
  margin: 2px 0 0;
  color: #566d88;
  font-size: 12px;
  line-height: 1.65;
}

.kform__req {
  color: #d97706;
}

.kform__error {
  margin: 0;
}

/* ---------------- One-time reveal ---------------- */
.reveal {
  display: flex;
  flex-direction: column;
  gap: 13px;
}

.reveal__warn {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  padding: 11px 12px;
  border: 1px solid rgba(245, 158, 11, 0.24);
  border-radius: 12px;
  background: #fff9ee;
  color: #92400e;
  font-size: 12.5px;
  line-height: 1.65;
}

.reveal__warn svg {
  flex: none;
  margin-top: 2px;
  color: #c2740b;
}

.reveal__warn p {
  margin: 0;
}

.reveal__keymeta {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 4px 8px;
  color: #5b7089;
  font-size: 12px;
}

.reveal__keymeta strong {
  color: #173456;
  font-size: 13px;
  font-weight: 700;
  overflow-wrap: anywhere;
}

.reveal__box {
  position: relative;
  padding: 14px 15px;
  border: 1px solid rgba(37, 99, 235, 0.2);
  border-radius: 13px;
  background:
    radial-gradient(110% 140% at 100% 0%, rgba(219, 234, 254, 0.55), transparent 60%),
    #f6faff;
}

.reveal__secret {
  display: block;
  color: #0c2b56;
  font-family: var(--zs-font-mono);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.7;
  letter-spacing: 0.01em;
  overflow-wrap: anywhere;
  word-break: break-all;
  user-select: all;
}

.reveal__copy {
  height: 42px;
}

.reveal__help {
  margin: 0;
}

/* ---------------- Key detail drawer ---------------- */
.kd__loading {
  display: flex;
  flex-direction: column;
}

.kd__hero {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border: 1px solid rgba(37, 99, 235, 0.11);
  border-radius: 16px;
  background:
    radial-gradient(95% 150% at 100% 0%, rgba(219, 234, 254, 0.62), transparent 64%),
    linear-gradient(180deg, #fbfdff 0%, #f6faff 100%);
}

.kd__icon {
  display: grid;
  place-items: center;
  flex: none;
  width: 44px;
  height: 44px;
  border-radius: 13px;
  background: linear-gradient(140deg, #e8f3ff 0%, #d6e9ff 100%);
  color: #2563eb;
}

.kd__id {
  min-width: 0;
}

.kd__name {
  margin: 0;
  color: #0f2f54;
  font-family: var(--zs-font-display);
  font-size: 1.08rem;
  font-weight: 780;
  letter-spacing: -0.02em;
  line-height: 1.4;
  overflow-wrap: anywhere;
}

.kd__sub {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 5px;
}

.kd__prefix {
  padding: 3px 7px;
  border: 1px solid rgba(37, 99, 235, 0.08);
  border-radius: 7px;
  background: #ffffff;
  color: #4f6987;
  font-family: var(--zs-font-mono);
  font-size: 11px;
  font-weight: 600;
  line-height: 1.3;
}

.kd__remark {
  margin: 12px 2px 0;
  color: #566d88;
  font-size: 12.5px;
  line-height: 1.65;
  overflow-wrap: anywhere;
}

.kd__meta {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 9px;
  margin: 13px 0 0;
}

.kd__meta > div {
  min-width: 0;
  padding: 10px 12px;
  border: 1px solid rgba(15, 23, 42, 0.06);
  border-radius: 12px;
  background: #fbfdff;
}

.kd__meta dt {
  color: #5b7089;
  font-size: 11px;
  line-height: 1.4;
}

.kd__meta dd {
  margin: 3px 0 0;
  color: #294a70;
  font-family: var(--zs-font-mono);
  font-size: 11.5px;
  font-weight: 600;
  line-height: 1.45;
  white-space: nowrap;
}

.kd__error {
  margin: 12px 0 0;
}

.kd__section {
  margin-top: 18px;
}

.kd__section-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px 12px;
  margin-bottom: 9px;
}

.kd__section-head h4 {
  margin: 0;
  color: #274565;
  font-size: 12.5px;
  font-weight: 750;
  letter-spacing: 0.01em;
  line-height: 1.4;
}

.kd__section-head span {
  color: #5f748e;
  font-size: 11px;
  line-height: 1.4;
}

.kd__stats {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.kdstat {
  min-width: 0;
  padding: 10px 12px;
  border: 1px solid rgba(15, 23, 42, 0.06);
  border-radius: 12px;
  background: linear-gradient(180deg, #fbfdff 0%, #f7fbff 100%);
}

.kdstat__k {
  display: block;
  margin-bottom: 3px;
  color: #5b7089;
  font-size: 11px;
  line-height: 1.4;
}

.kdstat__v {
  display: block;
  overflow: hidden;
  color: #0c2b56;
  font-family: var(--zs-font-mono);
  font-size: 15px;
  font-weight: 700;
  letter-spacing: -0.015em;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.kdstat__v small {
  margin-left: 2px;
  color: #5b7089;
  font-family: var(--zs-font-body);
  font-size: 11px;
  font-weight: 500;
}

.kdstat__v--date {
  font-size: 12px;
  font-weight: 600;
}

.kd__recent-loading {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.kd__recent-empty {
  padding: 20px 10px 22px;
}

.kd__recent-list {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.krec {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
  padding: 8px 9px;
  border: 1px solid rgba(15, 23, 42, 0.055);
  border-radius: 12px;
  background: #fdfeff;
}

.krec__main {
  flex: 1;
  min-width: 0;
}

.krec__name {
  overflow: hidden;
  color: #173456;
  font-size: 12.5px;
  font-weight: 650;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.krec__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 2px 5px;
  margin-top: 2px;
  color: #5b7089;
  font-size: 11px;
  line-height: 1.45;
}

.krec__meta .tabular {
  font-family: var(--zs-font-mono);
}

.krec__dot {
  width: 2px;
  height: 2px;
  border-radius: 50%;
  background: #bdc9d8;
}

.krec__amt {
  flex: none;
  color: #0c2b56;
  font-family: var(--zs-font-mono);
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}

@media (max-width: 640px) {
  .keys__grid {
    gap: 11px;
  }

  .kcard {
    padding: 15px 15px 13px;
    border-radius: 18px;
  }

  .kcard__actions .uc-btn--sm {
    padding: 0 8px;
  }
}

@media (max-width: 460px) {
  .kcard__stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px 0;
    padding: 11px 2px;
  }

  .kcell:nth-child(3) {
    border-left: 0;
  }

  .kcell:nth-child(n + 3) {
    padding-top: 10px;
    border-top: 1px dashed rgba(15, 23, 42, 0.08);
  }

  .kcard__actions {
    width: 100%;
    margin-left: 0;
  }

  .kcard__actions > * {
    flex: 1 1 auto;
  }

  .kd__stats {
    gap: 7px;
  }
}
</style>
