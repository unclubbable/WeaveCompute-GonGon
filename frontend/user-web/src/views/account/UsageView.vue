<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Activity,
  BellRing,
  ReceiptText,
  RefreshCw,
  Settings2,
} from 'lucide-vue-next'
import {
  fetchAlertThreshold,
  fetchWallet,
  queryMyAlerts,
  queryMyLedger,
  queryMyUsage,
} from '../../api/bill.js'
import { listMyKeys } from '../../api/keys.js'
import { fetchPlazaCatalog } from '../../api/catalog.js'
import { formatCents } from '../../utils/money.js'
import {
  firstQueryValue,
  isValidDateStr,
  positiveInt,
  presetFromRange,
  rangeForPreset,
  rangeLabel,
  todayStr,
} from '../console/date-range.js'
import { bizLabel, keyPrefixLabel } from '../console/console-agg.js'
import UsageTab from './components/UsageTab.vue'
import LedgerTab from './components/LedgerTab.vue'
import AlertsTab from './components/AlertsTab.vue'
import ThresholdDrawer from './components/ThresholdDrawer.vue'

const route = useRoute()
const router = useRouter()

const TABS = [
  { value: 'usage', label: '模型用量', icon: Activity },
  { value: 'ledger', label: '账户流水', icon: ReceiptText },
  { value: 'alerts', label: '余额预警', icon: BellRing },
]
const TAB_DEFAULT_PRESET = { usage: '30d', ledger: '30d', alerts: 'all' }
const TAB_OWN_KEYS = {
  usage: ['source', 'apiKeyId', 'modelCatalogId', 'modelCode'],
  ledger: ['bizType', 'direction'],
  alerts: ['status'],
}
const CLEAR_KEYS = {
  usage: ['from', 'to', 'range', 'source', 'apiKeyId', 'modelCatalogId', 'modelCode', 'page'],
  ledger: ['from', 'to', 'range', 'bizType', 'direction', 'page'],
  alerts: ['from', 'to', 'range', 'status', 'page'],
}
const TODAY = todayStr()
const PAGE_SIZE = 20

const rawQuery = computed(() => route.query || {})

const tab = computed(() => {
  const value = firstQueryValue(rawQuery.value.tab)
  return ['usage', 'ledger', 'alerts'].includes(value) ? value : 'usage'
})
const activeTab = computed(() => TABS.find((t) => t.value === tab.value) || TABS[0])

/* ---------------- URL → 生效筛选 ---------------- */
const timeState = computed(() => {
  const q = rawQuery.value
  if (firstQueryValue(q.range).toLowerCase() === 'all') {
    return { preset: 'all', from: '', to: '' }
  }
  let from = firstQueryValue(q.from)
  let to = firstQueryValue(q.to)
  from = isValidDateStr(from) ? from : ''
  to = isValidDateStr(to) ? to : ''
  if (from && to && from > to) {
    const swap = from
    from = to
    to = swap
  }
  if (from && !to) to = from
  if (to && !from) from = to
  if (from && to) {
    return { preset: presetFromRange(from, to, TODAY), from, to }
  }
  const preset = TAB_DEFAULT_PRESET[tab.value]
  const range = rangeForPreset(preset, TODAY)
  return { preset, from: range.from, to: range.to }
})

const filters = computed(() => {
  const q = rawQuery.value
  const time = timeState.value
  const page = positiveInt(q.page) || 1
  const base = { from: time.from, to: time.to, page, pageSize: PAGE_SIZE }

  if (tab.value === 'usage') {
    const sourceRaw = firstQueryValue(q.source).toUpperCase()
    return {
      ...base,
      source: ['API', 'CHAT'].includes(sourceRaw) ? sourceRaw : '',
      apiKeyId: positiveInt(q.apiKeyId),
      modelCatalogId: positiveInt(q.modelCatalogId),
      modelCode: firstQueryValue(q.modelCode).trim(),
    }
  }
  if (tab.value === 'ledger') {
    const dirRaw = firstQueryValue(q.direction).toUpperCase()
    return {
      ...base,
      bizType: firstQueryValue(q.bizType).trim(),
      direction: ['IN', 'OUT'].includes(dirRaw) ? dirRaw : '',
    }
  }
  const statusRaw = firstQueryValue(q.status)
  return {
    ...base,
    status: statusRaw === '0' || statusRaw === '1' ? statusRaw : '',
  }
})

const apiParams = computed(() => {
  const f = filters.value
  if (tab.value === 'usage') {
    return {
      from: f.from || undefined,
      to: f.to || undefined,
      source: f.source || undefined,
      apiKeyId: f.apiKeyId ?? undefined,
      modelCatalogId: f.modelCatalogId ?? undefined,
      modelCode: f.modelCode || undefined,
      page: f.page,
      pageSize: f.pageSize,
    }
  }
  if (tab.value === 'ledger') {
    return {
      from: f.from || undefined,
      to: f.to || undefined,
      bizType: f.bizType || undefined,
      direction: f.direction || undefined,
      page: f.page,
      pageSize: f.pageSize,
    }
  }
  return {
    from: f.from || undefined,
    to: f.to || undefined,
    status: f.status || undefined,
    page: f.page,
    pageSize: f.pageSize,
  }
})

const signature = computed(() => `${tab.value}|${JSON.stringify(apiParams.value)}`)

/* ---------------- 当前 tab 数据 ---------------- */
const state = reactive({
  usage: { loading: true, error: '', data: null },
  ledger: { loading: true, error: '', data: null },
  alerts: { loading: true, error: '', data: null },
})
let requestSeq = 0

async function loadCurrent({ reset = false } = {}) {
  const seq = ++requestSeq
  const current = tab.value
  const slot = state[current]
  slot.loading = true
  slot.error = ''
  if (reset) slot.data = null
  try {
    const params = apiParams.value
    let data
    if (current === 'usage') data = await queryMyUsage(params)
    else if (current === 'ledger') data = await queryMyLedger(params)
    else data = await queryMyAlerts(params)
    if (seq !== requestSeq) return
    slot.data = data
    const totalCount = Number(data?.total) || 0
    const size = Number(data?.pageSize) || PAGE_SIZE
    const maxPage = Math.max(1, Math.ceil(totalCount / size))
    if (current === tab.value && filters.value.page > maxPage) {
      applyQuery({ page: maxPage > 1 ? String(maxPage) : undefined }, { resetPage: false })
    }
  } catch (e) {
    if (seq !== requestSeq) return
    slot.error = e?.message || '加载失败'
    if (slot.data == null) slot.data = null
  } finally {
    if (seq === requestSeq) slot.loading = false
  }
}

watch(
  signature,
  () => {
    loadCurrent({ reset: true })
  },
  { immediate: true },
)

const pageLoading = computed(() => Boolean(state[tab.value].loading))

/* ---------------- 公共数据：Key / 目录 / 余额 / 阈值 ---------------- */
const keys = ref([])
const keysError = ref('')
const catalog = ref([])
const wallet = ref(null)
const threshold = ref(null)

async function loadAux() {
  const [keyResult, catalogResult, walletResult, thresholdResult] = await Promise.allSettled([
    listMyKeys(),
    fetchPlazaCatalog({}),
    fetchWallet(),
    fetchAlertThreshold(),
  ])

  if (keyResult.status === 'fulfilled') {
    keys.value = Array.isArray(keyResult.value) ? keyResult.value : []
    keysError.value = ''
  } else {
    keysError.value = keyResult.reason?.message || 'Key 列表加载失败'
  }

  catalog.value = catalogResult.status === 'fulfilled' && Array.isArray(catalogResult.value)
    ? catalogResult.value
    : []

  wallet.value = walletResult.status === 'fulfilled'
    && walletResult.value
    && Number.isFinite(Number(walletResult.value.availableCents))
    ? walletResult.value
    : null

  threshold.value = thresholdResult.status === 'fulfilled' ? thresholdResult.value : null
}

async function refresh() {
  await Promise.allSettled([loadAux(), loadCurrent({ reset: false })])
}

onMounted(loadAux)
onBeforeUnmount(() => {
  requestSeq += 1
})

const thresholdLabel = computed(() => {
  const cents = Number(threshold.value?.effectiveThresholdCents)
  return Number.isFinite(cents) ? formatCents(cents) : ''
})
const thresholdCustom = computed(() => Boolean(threshold.value?.usingCustom))
const hasMeta = computed(() => Boolean(wallet.value || thresholdLabel.value))

/* ---------------- 选项 ---------------- */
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
const keyMap = computed(() => {
  const map = new Map()
  for (const key of keys.value) map.set(String(key.id), key)
  return map
})

const modelOptions = computed(() => {
  const list = catalog.value
    .filter((model) => model?.modelCode)
    .map((model) => ({
      value: String(model.modelCode),
      label: model.displayName || model.modelCode,
      sub: String(model.modelCode),
      model,
    }))
  const f = filters.value
  if (tab.value !== 'usage' || (!f.modelCode && !f.modelCatalogId)) return list

  if (f.modelCatalogId != null && (!f.modelCode || !catalogByCode.value.has(f.modelCode))) {
    const byId = catalogById.value.get(String(f.modelCatalogId))
    return [
      {
        value: `__id__${f.modelCatalogId}`,
        label: byId?.displayName || `模型 #${f.modelCatalogId}`,
        sub: byId?.modelCode || '当前筛选',
        ...(byId ? { model: byId } : {}),
      },
      ...list,
    ]
  }
  if (f.modelCode && !list.some((opt) => opt.value === f.modelCode)) {
    const byCode = catalogByCode.value.get(f.modelCode)
    return [
      {
        value: f.modelCode,
        label: byCode?.displayName || f.modelCode,
        sub: '当前筛选',
        ...(byCode ? { model: byCode } : {}),
      },
      ...list,
    ]
  }
  return list
})

const keyOptions = computed(() => {
  const list = keys.value.map((key) => ({
    value: String(key.id),
    label: key.title || `Key #${key.id}`,
    sub: `${keyPrefixLabel(key.keyPrefix)} · ${Number(key.status) === 1 ? '启用' : '停用'}`,
  }))
  const f = filters.value
  if (tab.value === 'usage' && f.apiKeyId && !list.some((opt) => opt.value === String(f.apiKeyId))) {
    list.unshift({
      value: String(f.apiKeyId),
      label: `API Key #${f.apiKeyId}`,
      sub: '当前筛选 · 未在 Key 列表中找到',
    })
  }
  return list
})

/* ---------------- 已选条件 ---------------- */
const chips = computed(() => {
  const list = [
    {
      key: 'time',
      label: `时间 · ${rangeLabel(timeState.value.preset, timeState.value.from, timeState.value.to, TODAY)}`,
    },
  ]
  const f = filters.value
  if (tab.value === 'usage') {
    if (f.source) {
      list.push({ key: 'source', label: `来源 · ${f.source === 'CHAT' ? '网页端' : 'API 调用'}` })
    }
    if (f.modelCode || f.modelCatalogId) {
      const model = f.modelCatalogId != null
        ? catalogById.value.get(String(f.modelCatalogId))
        : catalogByCode.value.get(f.modelCode)
      list.push({
        key: 'model',
        label: `模型 · ${model?.displayName || f.modelCode || `#${f.modelCatalogId}`}`,
      })
    }
    if (f.apiKeyId) {
      const key = keyMap.value.get(String(f.apiKeyId))
      list.push({
        key: 'apiKeyId',
        label: `API Key · ${key ? `${key.title || '未命名 Key'} ${keyPrefixLabel(key.keyPrefix)}` : `#${f.apiKeyId}`}`,
      })
    }
  } else if (tab.value === 'ledger') {
    if (f.bizType) list.push({ key: 'bizType', label: `业务类型 · ${bizLabel(f.bizType)}` })
    if (f.direction) list.push({ key: 'direction', label: `方向 · ${f.direction === 'IN' ? '入账' : '出账'}` })
  } else if (f.status) {
    list.push({ key: 'status', label: `状态 · ${f.status === '0' ? '未处理' : '已确认'}` })
  }
  return list
})

const canClear = computed(() =>
  CLEAR_KEYS[tab.value].some((key) => {
    if (key === 'page') return false
    const value = rawQuery.value[key]
    return value !== undefined && value !== null && value !== ''
  }),
)

/* ---------------- URL 同步 ---------------- */
function applyQuery(patch = {}, { resetPage = true } = {}) {
  const current = rawQuery.value
  const next = { ...current }
  for (const [key, value] of Object.entries(patch)) {
    if (value === undefined || value === null || value === '') delete next[key]
    else next[key] = String(value)
  }
  if (resetPage) delete next.page

  const allKeys = new Set([...Object.keys(current), ...Object.keys(next)])
  let changed = false
  for (const key of allKeys) {
    if (String(current[key] ?? '') !== String(next[key] ?? '')) {
      changed = true
      break
    }
  }
  if (!changed) return
  router.replace({ query: next })
}

function switchTab(value) {
  if (value === tab.value) return
  const patch = { tab: value, page: undefined, threshold: undefined }
  for (const ownKeys of Object.values(TAB_OWN_KEYS)) {
    for (const key of ownKeys) patch[key] = undefined
  }
  applyQuery(patch, { resetPage: false })
}

function goToPage(page) {
  applyQuery({ page: page > 1 ? String(page) : undefined }, { resetPage: false })
}

function clearFilters() {
  const patch = {}
  for (const key of CLEAR_KEYS[tab.value]) patch[key] = undefined
  applyQuery(patch, { resetPage: false })
}

function removeChip(key) {
  if (key === 'time') {
    applyQuery({
      from: undefined,
      to: undefined,
      range: tab.value === 'alerts' ? undefined : 'all',
    })
    return
  }
  if (key === 'model') {
    applyQuery({ modelCode: undefined, modelCatalogId: undefined })
    return
  }
  applyQuery({ [key]: undefined })
}

/* ---------------- 阈值抽屉（URL threshold=1） ---------------- */
const thresholdOpen = computed(() => firstQueryValue(rawQuery.value.threshold) === '1')

function openThreshold() {
  applyQuery({ threshold: '1' }, { resetPage: false })
}

function closeThreshold() {
  applyQuery({ threshold: undefined }, { resetPage: false })
}

async function onThresholdUpdated() {
  try {
    threshold.value = await fetchAlertThreshold()
  } catch {
    // 页头阈值说明是可选信息，失败时保留旧值
  }
  if (tab.value === 'alerts') loadCurrent({ reset: false })
}
</script>

<template>
  <section class="uv uc-page">
    <header class="uc-head">
      <div class="uc-head__main">
        <p class="uc-eyebrow">账户 · 用量与账单</p>
        <h1 class="uc-title">用量与账单</h1>
        <p v-if="hasMeta" class="uc-lead">
          <template v-if="wallet">
            可用余额 <strong class="tabular">{{ formatCents(wallet.availableCents) }}</strong>
          </template>
          <span v-if="wallet && thresholdLabel" class="uc-lead__sep" aria-hidden="true">·</span>
          <template v-if="thresholdLabel">
            预警阈值 <strong class="tabular">{{ thresholdLabel }}</strong>
            <span class="uv__custom-tag">{{ thresholdCustom ? '自设' : '平台默认' }}</span>
          </template>
        </p>
      </div>
      <div class="uc-head__actions">
        <button type="button" class="uc-btn uc-btn--subtle uc-btn--sm" :disabled="pageLoading" @click="refresh">
          <RefreshCw :size="14" :stroke-width="1.9" :class="{ 'uc-spin': pageLoading }" aria-hidden="true" />
          刷新
        </button>
        <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="openThreshold">
          <Settings2 :size="14" :stroke-width="1.9" aria-hidden="true" />
          预警设置
        </button>
      </div>
    </header>

    <div class="uv__tabs" role="tablist" aria-label="用量与账单视图">
      <button
        v-for="item in TABS"
        :key="item.value"
        type="button"
        role="tab"
        class="uv__tab"
        :class="{ 'is-active': tab === item.value }"
        :aria-selected="tab === item.value"
        :tabindex="tab === item.value ? 0 : -1"
        @click="switchTab(item.value)"
      >
        <component :is="item.icon" :size="15" :stroke-width="1.9" aria-hidden="true" />
        <span>{{ item.label }}</span>
      </button>
    </div>

    <div role="tabpanel" :aria-label="activeTab.label" class="uv__panel">
      <UsageTab
        v-if="tab === 'usage'"
        :filters="filters"
        :result="state.usage"
        :keys="keys"
        :keys-error="keysError"
        :key-options="keyOptions"
        :catalog="catalog"
        :model-options="modelOptions"
        :chips="chips"
        :can-clear="canClear"
        :preset="timeState.preset"
        :time-from="timeState.from"
        :time-to="timeState.to"
        @apply="applyQuery"
        @clear="clearFilters"
        @remove-chip="removeChip"
        @page="goToPage"
        @retry="loadCurrent()"
      />
      <LedgerTab
        v-else-if="tab === 'ledger'"
        :filters="filters"
        :result="state.ledger"
        :chips="chips"
        :can-clear="canClear"
        :preset="timeState.preset"
        :time-from="timeState.from"
        :time-to="timeState.to"
        @apply="applyQuery"
        @clear="clearFilters"
        @remove-chip="removeChip"
        @page="goToPage"
        @retry="loadCurrent()"
      />
      <AlertsTab
        v-else
        :filters="filters"
        :result="state.alerts"
        :chips="chips"
        :can-clear="canClear"
        :preset="timeState.preset"
        :time-from="timeState.from"
        :time-to="timeState.to"
        @apply="applyQuery"
        @clear="clearFilters"
        @remove-chip="removeChip"
        @page="goToPage"
        @retry="loadCurrent()"
        @open-threshold="openThreshold"
      />
    </div>

    <ThresholdDrawer
      :open="thresholdOpen"
      @close="closeThreshold"
      @updated="onThresholdUpdated"
    />
  </section>
</template>

<style scoped>
.uv {
  padding-bottom: 8px;
}

.uv__custom-tag {
  display: inline-flex;
  align-items: center;
  height: 19px;
  margin-left: 5px;
  padding: 0 6px;
  border-radius: 999px;
  background: #eaf3ff;
  color: #3b65a5;
  font-size: 11px;
  font-weight: 650;
  line-height: 1;
  vertical-align: middle;
}

.uv__tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 3px;
  width: fit-content;
  max-width: 100%;
  margin: 0 0 16px;
  padding: 4px;
  border: 1px solid rgba(37, 99, 235, 0.08);
  border-radius: 14px;
  background: #edf4fd;
}

.uv__tab {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 37px;
  padding: 0 15px;
  border: 0;
  border-radius: 10px;
  background: transparent;
  color: #4f6888;
  font: inherit;
  font-size: 13px;
  font-weight: 650;
  line-height: 1;
  white-space: nowrap;
  cursor: pointer;
  transition: background 0.16s ease, color 0.16s ease, box-shadow 0.16s ease;
}

.uv__tab svg {
  color: #6b88ad;
  transition: color 0.16s ease;
}

.uv__tab:hover {
  color: #173b6c;
}

.uv__tab.is-active {
  background: #ffffff;
  color: #1d4ed8;
  box-shadow: 0 5px 14px -7px rgba(30, 80, 160, 0.32), 0 1px 2px rgba(9, 19, 38, 0.05);
}

.uv__tab.is-active svg {
  color: #2563eb;
}

.uv__panel {
  min-width: 0;
}

@media (max-width: 640px) {
  .uv__tabs {
    width: 100%;
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 2px;
    padding: 3px;
    border-radius: 12px;
  }

  .uv__tab {
    justify-content: center;
    gap: 5px;
    height: 36px;
    padding: 0 4px;
    border-radius: 9px;
    font-size: 12px;
  }

  .uv__tab svg {
    width: 13px;
    height: 13px;
  }
}
</style>
