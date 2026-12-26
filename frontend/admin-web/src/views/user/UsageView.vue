<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { queryAdminUsage } from '../../api/bill.js'
import {
  listCatalog,
  listChannels,
  listContracts,
  listProviders,
  listPublicCatalog,
} from '../../api/model.js'
import {
  countText,
  fmtFee,
  fmtTime,
  fmtTokens,
  fmtYuan,
  isNegative,
  sharePct,
  sourceLabel,
} from '../../components/usage/usageFormat.js'
import { isValidDateStr } from '../../utils/filterRange.js'
import PageHeader from '../../components/PageHeader.vue'
import AppIcon from '../../components/AppIcon.vue'
import ModelLogo from '../../components/ModelLogo.vue'
import AdminUserPicker from '../../components/AdminUserPicker.vue'
import DateRangePicker from '../../components/DateRangePicker.vue'
import FilterChips from '../../components/FilterChips.vue'
import ApiKeyPicker from '../../components/usage/ApiKeyPicker.vue'
import ModelPicker from '../../components/usage/ModelPicker.vue'
import UsageDetailDrawer from '../../components/usage/UsageDetailDrawer.vue'
import SessionTranscriptDrawer from '../../components/usage/SessionTranscriptDrawer.vue'

const PAGE_SIZE = 20
const SOURCE_OPTIONS = [
  { value: '', label: '全部' },
  { value: 'API', label: 'API' },
  { value: 'CHAT', label: '网页端 CHAT' },
]

const route = useRoute()
const router = useRouter()

/* ---------------- URL query ⇄ 筛选状态 ---------------- */
function rawQuery(query, key) {
  const v = query?.[key]
  return Array.isArray(v) ? v[0] : v
}
function normId(value) {
  const s = String(value ?? '').trim()
  return /^\d+$/.test(s) && Number(s) > 0 ? String(Number(s)) : ''
}

function readRoute(query) {
  const q = query || {}
  const sourceRaw = String(rawQuery(q, 'source') ?? '').trim().toUpperCase()
  const fromRaw = String(rawQuery(q, 'from') ?? '').trim()
  const toRaw = String(rawQuery(q, 'to') ?? '').trim()
  const pageNum = parseInt(String(rawQuery(q, 'page') ?? '1'), 10)
  return {
    userId: normId(rawQuery(q, 'userId')),
    apiKeyId: normId(rawQuery(q, 'apiKeyId')),
    source: sourceRaw === 'API' || sourceRaw === 'CHAT' ? sourceRaw : '',
    from: isValidDateStr(fromRaw) ? fromRaw : '',
    to: isValidDateStr(toRaw) ? toRaw : '',
    usageId: normId(rawQuery(q, 'usageId')),
    modelCatalogId: normId(rawQuery(q, 'modelCatalogId')),
    modelCode: String(rawQuery(q, 'modelCode') ?? '').trim(),
    page: Number.isFinite(pageNum) && pageNum > 0 ? pageNum : 1,
  }
}

function buildQuery(s) {
  const q = {}
  if (s.userId) q.userId = s.userId
  if (s.apiKeyId) q.apiKeyId = s.apiKeyId
  if (s.source) q.source = s.source
  if (s.from) q.from = s.from
  if (s.to) q.to = s.to
  if (s.usageId) q.usageId = s.usageId
  if (s.modelCatalogId) q.modelCatalogId = s.modelCatalogId
  if (s.modelCode) q.modelCode = s.modelCode
  if (s.page > 1) q.page = String(s.page)
  return q
}

function apiParams(s) {
  const p = { page: s.page, pageSize: PAGE_SIZE }
  if (s.userId) p.userId = Number(s.userId)
  if (s.apiKeyId) p.apiKeyId = Number(s.apiKeyId)
  if (s.source) p.source = s.source
  if (s.from) p.from = s.from
  if (s.to) p.to = s.to
  if (s.usageId) p.usageId = Number(s.usageId)
  if (s.modelCatalogId) p.modelCatalogId = Number(s.modelCatalogId)
  if (s.modelCode) p.modelCode = s.modelCode
  return p
}

function queryString(q) {
  const sp = new URLSearchParams()
  Object.keys(q)
    .sort()
    .forEach((k) => {
      const v = q[k]
      if (v !== undefined && v !== null && v !== '') sp.set(k, String(v))
    })
  return sp.toString()
}

const state = reactive(readRoute(route.query))
const rows = ref([])
const total = ref(0)
const summary = ref(null)
const loading = ref(false)
const loaded = ref(false)
const error = ref('')
const selectedId = ref(null)
const sessionDrawerId = ref('')
const moreOpen = ref(false)
const usageIdDraft = ref(state.usageId)
const pickedKey = ref(null)

let loadSeq = 0
let lastRequestKey = ''
let autoOpenedUsageId = ''

const catalog = ref([])
const catalogStatus = ref('loading')
const contracts = ref([])
const contractsError = ref('')
const channels = ref([])
const channelsError = ref('')
const providers = ref([])
let catalogSeq = 0

function syncFromRoute() {
  Object.assign(state, readRoute(route.query))
  usageIdDraft.value = state.usageId
}

function requestKey() {
  return queryString(apiParams(state))
}

function navigate(patch) {
  const next = { ...state, ...patch }
  if (!Object.prototype.hasOwnProperty.call(patch, 'page')) next.page = 1
  const q = buildQuery(next)
  if (queryString(q) === queryString(route.query)) return
  router.replace({ path: route.path, query: q, hash: route.hash }).catch(() => {})
}

/* ---------------- 调用流水 ---------------- */
async function load() {
  const mySeq = ++loadSeq
  lastRequestKey = requestKey()
  loading.value = true
  error.value = ''
  try {
    const data = await queryAdminUsage(apiParams(state))
    if (mySeq !== loadSeq) return
    const items = Array.isArray(data?.items) ? data.items : Array.isArray(data) ? data : []
    rows.value = items
    total.value = data && data.total != null && !Number.isNaN(Number(data.total)) ? Number(data.total) : items.length
    summary.value = data && data.summary && typeof data.summary === 'object' ? data.summary : null
    loaded.value = true

    // usageId 深链（账本/抽屉跳入）：命中记录后自动打开它；关闭后同一深链刷新不反复弹开。
    if (state.usageId) {
      if (autoOpenedUsageId !== state.usageId) {
        const hit = items.find((r) => String(r.id) === state.usageId)
        if (hit) {
          autoOpenedUsageId = state.usageId
          selectedId.value = hit.id
        }
      }
    } else {
      autoOpenedUsageId = ''
    }
    if (selectedId.value != null && !items.some((r) => String(r.id) === String(selectedId.value))) {
      selectedId.value = null
    }
  } catch (e) {
    if (mySeq !== loadSeq) return
    rows.value = []
    total.value = 0
    summary.value = null
    loaded.value = false
    selectedId.value = null
    autoOpenedUsageId = ''
    error.value = e?.message || '加载调用流水失败'
    ElMessage.error(error.value)
  } finally {
    if (mySeq === loadSeq) loading.value = false
  }
}

function refresh() {
  load()
  if (catalogStatus.value === 'error') loadCatalog()
  if (contractsError.value || channelsError.value) loadRelations()
}

/* ---------------- 模型目录 / 合同 / 渠道 / 厂商 ---------------- */
async function loadCatalog() {
  const mySeq = ++catalogSeq
  if (!catalog.value.length) catalogStatus.value = 'loading'
  try {
    const list = await listCatalog({})
    if (mySeq !== catalogSeq) return
    catalog.value = Array.isArray(list) ? list : []
    catalogStatus.value = 'admin'
  } catch {
    try {
      const list = await listPublicCatalog({})
      if (mySeq !== catalogSeq) return
      catalog.value = Array.isArray(list) ? list : []
      catalogStatus.value = 'public'
    } catch {
      if (mySeq !== catalogSeq) return
      catalog.value = []
      catalogStatus.value = 'error'
    }
  }
}

async function loadRelations() {
  const [ct, ch, pv] = await Promise.allSettled([
    listContracts({}),
    listChannels({}),
    listProviders({}),
  ])
  if (ct.status === 'fulfilled') {
    contracts.value = Array.isArray(ct.value) ? ct.value : []
    contractsError.value = ''
  } else {
    contracts.value = []
    contractsError.value = ct.reason?.message || '加载失败'
  }
  if (ch.status === 'fulfilled') {
    channels.value = Array.isArray(ch.value) ? ch.value : []
    channelsError.value = ''
  } else {
    channels.value = []
    channelsError.value = ch.reason?.message || '加载失败'
  }
  providers.value = pv.status === 'fulfilled' && Array.isArray(pv.value) ? pv.value : []
}

const catalogById = computed(() => {
  const map = {}
  for (const m of catalog.value) if (m && m.id != null) map[String(m.id)] = m
  return map
})
const catalogByCode = computed(() => {
  const map = {}
  for (const m of catalog.value) if (m && m.modelCode) map[String(m.modelCode)] = m
  return map
})
const providerLogoById = computed(() => {
  const map = {}
  for (const p of providers.value) if (p && p.id != null) map[String(p.id)] = p.logoUrl || ''
  return map
})

/** 先按目录 ID 匹配；ID 无对应时以 modelCode 兜底；仍没有则显示 code 并标未匹配。 */
function modelForRow(row) {
  if (!row) return null
  if (row.modelCatalogId != null) {
    const hit = catalogById.value[String(row.modelCatalogId)]
    if (hit) return hit
  }
  if (row.modelCode) return catalogByCode.value[String(row.modelCode)] || null
  return null
}
function modelName(row) {
  if (!row) return '未记录模型'
  const m = modelForRow(row)
  return (
    m?.displayName ||
    row.modelCode ||
    (row.modelCatalogId != null ? `模型 #${row.modelCatalogId}` : '未记录模型')
  )
}
function modelLogoSrc(row) {
  const m = modelForRow(row)
  if (!m) return ''
  return m.logoUrl || m.providerLogo || providerLogoById.value[String(m.providerId)] || ''
}
function modelMissingLabel(row) {
  if (modelForRow(row)) return ''
  if (catalogStatus.value === 'loading') return '目录加载中'
  if (catalogStatus.value === 'error') return '目录不可用'
  return '未匹配目录'
}

/* ---------------- KPI：来自 response.summary（全部筛选结果，与分页无关） ---------------- */
const pageCount = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))
const headerMeta = computed(() =>
  loaded.value
    ? `匹配 ${countText(total.value)} 笔调用 · 金额单位：元 · 汇总为当前筛选全部结果`
    : '逐笔三栏金额、来源与对话关联 · 金额单位：元',
)
const moreActive = computed(() => {
  let n = 0
  if (state.usageId) n += 1
  if (state.modelCatalogId) n += 1
  if (state.modelCode) n += 1
  return n
})

/* ---------------- 已选 chips ---------------- */
function rangeChipLabel() {
  if (state.from && state.to) return `时间 ${state.from} 至 ${state.to}`
  if (state.from) return `时间 自 ${state.from}`
  if (state.to) return `时间 至 ${state.to}`
  return ''
}
function modelCatalogChipLabel() {
  if (!state.modelCatalogId) return ''
  const m = catalogById.value[state.modelCatalogId]
  return m ? `模型 ${m.displayName || m.modelCode}` : `模型目录 #${state.modelCatalogId}（未匹配）`
}
const chips = computed(() => {
  const list = []
  if (state.userId) list.push({ key: 'userId', label: `用户 #${state.userId}` })
  if (state.apiKeyId) {
    const label = pickedKey.value
      ? `API Key「${pickedKey.value.title || '未命名 Key'}」`
      : `API Key #${state.apiKeyId}`
    list.push({ key: 'apiKeyId', label })
  }
  if (state.source) list.push({ key: 'source', label: `来源 ${sourceLabel(state.source)}` })
  if (state.from || state.to) list.push({ key: 'range', label: rangeChipLabel() })
  if (state.usageId) list.push({ key: 'usageId', label: `调用 #${state.usageId}` })
  if (state.modelCatalogId) list.push({ key: 'modelCatalogId', label: modelCatalogChipLabel() })
  if (state.modelCode) {
    list.push({
      key: 'modelCode',
      label: `模型编码 ${state.modelCode}${catalogByCode.value[state.modelCode] ? '' : '（未匹配）'}`,
    })
  }
  return list
})

function removeChip(key) {
  if (key === 'userId') navigate({ userId: '' })
  else if (key === 'apiKeyId') {
    pickedKey.value = null
    navigate({ apiKeyId: '' })
  } else if (key === 'source') navigate({ source: '' })
  else if (key === 'range') navigate({ from: '', to: '' })
  else if (key === 'usageId') {
    usageIdDraft.value = ''
    navigate({ usageId: '' })
  } else if (key === 'modelCatalogId') navigate({ modelCatalogId: '' })
  else if (key === 'modelCode') navigate({ modelCode: '' })
}

function clearFilters() {
  usageIdDraft.value = ''
  pickedKey.value = null
  navigate({
    userId: '',
    apiKeyId: '',
    source: '',
    from: '',
    to: '',
    usageId: '',
    modelCatalogId: '',
    modelCode: '',
    page: 1,
  })
}

/* ---------------- 筛选事件 ---------------- */
function onUserPicked(value) {
  navigate({ userId: value ? normId(value) : '' })
}
function setSource(value) {
  navigate({ source: value || '' })
}
function onApiKeyPicked(value) {
  navigate({ apiKeyId: value ? normId(value) : '' })
}
function onKeyChange(option) {
  pickedKey.value = option || null
}
function onRangeChange({ from, to }) {
  navigate({ from: from || '', to: to || '' })
}
const modelPickerValue = computed(() => {
  if (state.modelCatalogId) return `id:${state.modelCatalogId}`
  if (state.modelCode) return `code:${state.modelCode}`
  return ''
})
function onModelPicked(value) {
  const raw = String(value || '')
  if (raw.startsWith('id:')) {
    navigate({ modelCatalogId: normId(raw.slice(3)), modelCode: '' })
  } else if (raw.startsWith('code:')) {
    navigate({ modelCatalogId: '', modelCode: raw.slice(5) || '' })
  } else {
    navigate({ modelCatalogId: '', modelCode: '' })
  }
}
function applyUsageId(warn = false) {
  const raw = String(usageIdDraft.value ?? '').trim()
  if (!raw) {
    if (state.usageId) navigate({ usageId: '' })
    return
  }
  const id = normId(raw)
  if (!id) {
    if (warn) ElMessage.warning('调用 ID 须为正整数')
    else usageIdDraft.value = state.usageId
    return
  }
  usageIdDraft.value = id
  if (id === state.usageId) return
  navigate({ usageId: id })
}
function clearUsageId() {
  usageIdDraft.value = ''
  if (state.usageId) navigate({ usageId: '' })
}
function onPageChange(page) {
  const p = Number(page)
  if (Number.isFinite(p) && p >= 1) navigate({ page: p })
}

/* ---------------- 关系抽屉 ---------------- */
const selectedRow = computed(
  () => rows.value.find((r) => String(r.id) === String(selectedId.value)) || null,
)
function openRow(row) {
  if (row) selectedId.value = row.id
}
function closeDrawer() {
  selectedId.value = null
}

/* 会话只读深链：/user/usage?sessionId=1（从调用抽屉的会话行进入）。 */
function openSession(id) {
  if (id == null) return
  selectedId.value = null
  router.replace({
    path: route.path,
    query: { ...route.query, sessionId: String(id) },
    hash: route.hash,
  }).catch(() => {})
}
function closeSession() {
  sessionDrawerId.value = ''
  const query = { ...route.query }
  delete query.sessionId
  router.replace({ path: route.path, query, hash: route.hash }).catch(() => {})
}
watch(
  () => route.query.sessionId,
  (value) => {
    const raw = Array.isArray(value) ? value[0] : value
    const id = Number(raw)
    sessionDrawerId.value = Number.isFinite(id) && id > 0 ? String(id) : ''
  },
  { immediate: true },
)
function onRowKeydown(row, event) {
  if (event.target !== event.currentTarget) return
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    openRow(row)
  }
}

watch(
  () => route.query,
  () => {
    syncFromRoute()
    if (requestKey() !== lastRequestKey) load()
  },
)

onMounted(() => {
  syncFromRoute()
  load()
  loadCatalog()
  loadRelations()
})

onBeforeUnmount(() => {
  loadSeq += 1
  catalogSeq += 1
})
</script>

<template>
  <div class="page usage-page">
    <PageHeader title="调用流水" :meta="headerMeta">
      <el-button :loading="loading" @click="refresh">
        <AppIcon name="refresh" :size="14" style="margin-right: 5px" />刷新
      </el-button>
    </PageHeader>

    <section class="usage-kpi panel" aria-label="当前筛选全量汇总">
      <div class="usage-kpi__main">
        <div class="usage-kpi__col">
          <div class="usage-kpi__label">用户扣费</div>
          <div class="usage-kpi__value" :title="fmtYuan(summary?.userAmount)">{{ fmtYuan(summary?.userAmount) }}</div>
          <div class="usage-kpi__sub">平台收入口径 · 逐笔用户扣费合计</div>
        </div>
        <div class="usage-kpi__col">
          <div class="usage-kpi__label">上游成本</div>
          <div class="usage-kpi__value" :title="fmtYuan(summary?.upstreamAmount)">{{ fmtYuan(summary?.upstreamAmount) }}</div>
          <div class="usage-kpi__sub">
            占用户扣费 <b class="num">{{ sharePct(summary?.upstreamAmount, summary?.userAmount) }}</b>
          </div>
        </div>
        <div class="usage-kpi__col">
          <div class="usage-kpi__label">
            中介费
            <span v-if="isNegative(summary?.feeAmount)" class="neg-flag">负毛利</span>
          </div>
          <div
            class="usage-kpi__value"
            :class="{ 'is-negative': isNegative(summary?.feeAmount) }"
            :title="fmtFee(summary?.feeAmount)"
          >{{ fmtFee(summary?.feeAmount) }}</div>
          <div class="usage-kpi__sub">
            占用户扣费 <b class="num">{{ sharePct(summary?.feeAmount, summary?.userAmount) }}</b> · 毛利 = 用户扣费 − 上游成本
          </div>
        </div>
      </div>
      <div class="usage-kpi__foot">
        <span class="usage-kpi__foot-item">调用次数 <b class="num">{{ summary ? countText(summary.calls) : '—' }}</b></span>
        <span class="usage-kpi__foot-item">
          Token 合计 <b class="num">{{ summary ? fmtTokens(summary.totalTokens) : '—' }}</b>
          <span v-if="summary" class="usage-kpi__split">输入 {{ fmtTokens(summary.promptTokens) }} · 输出 {{ fmtTokens(summary.completionTokens) }}</span>
        </span>
        <span class="usage-kpi__scope">当前筛选全部结果汇总 · 不受分页影响</span>
      </div>
    </section>

    <div class="toolbar toolbar--filters">
      <AdminUserPicker
        :model-value="state.userId"
        aria-label="按用户筛选调用流水"
        @update:model-value="onUserPicked"
      />
      <div class="seg" role="tablist" aria-label="调用来源">
        <button
          v-for="opt in SOURCE_OPTIONS"
          :key="opt.value"
          type="button"
          class="seg-btn"
          role="tab"
          :aria-selected="state.source === opt.value"
          :class="{ 'is-active': state.source === opt.value }"
          @click="setSource(opt.value)"
        >{{ opt.label }}</button>
      </div>
      <ApiKeyPicker
        :model-value="state.apiKeyId"
        :user-id="state.userId"
        aria-label="按 API Key 筛选调用流水"
        @update:model-value="onApiKeyPicked"
        @change="onKeyChange"
      />
      <DateRangePicker :from="state.from" :to="state.to" @change="onRangeChange" />
      <button
        type="button"
        class="more-toggle"
        :class="{ 'is-open': moreOpen, 'is-active': moreActive > 0 }"
        :aria-expanded="moreOpen"
        aria-controls="usage-more-filters"
        @click="moreOpen = !moreOpen"
      >
        <AppIcon name="sliders" :size="14" />
        <span>更多筛选</span>
        <span v-if="moreActive" class="more-toggle__count">{{ moreActive }}</span>
        <AppIcon class="more-toggle__chev" name="chevronDown" :size="12" />
      </button>
      <span class="toolbar__spacer" />
      <span class="toolbar__count">共 {{ total }} 条 · 第 {{ state.page }} / {{ pageCount }} 页</span>
    </div>

    <div v-if="moreOpen" id="usage-more-filters" class="more-panel" role="group" aria-label="更多筛选">
      <div class="more-field">
        <span class="more-field__label">模型</span>
        <ModelPicker
          :model-value="modelPickerValue"
          :catalog="catalog"
          :catalog-status="catalogStatus"
          aria-label="按模型筛选调用流水"
          @update:model-value="onModelPicked"
        />
      </div>
      <div class="more-field">
        <span class="more-field__label">调用 ID</span>
        <el-input
          v-model="usageIdDraft"
          clearable
          placeholder="精确命中一条调用"
          aria-label="调用 ID"
          inputmode="numeric"
          style="width: 178px"
          @keyup.enter="applyUsageId(true)"
          @blur="applyUsageId(false)"
          @clear="clearUsageId"
        />
        <el-button @click="applyUsageId(true)">定位</el-button>
      </div>
      <span v-if="!catalog.length && catalogStatus === 'error'" class="more-panel__warn">
        模型目录未加载（可能无权限），暂不能按模型搜索；仍可输入调用 ID。
      </span>
    </div>

    <FilterChips :chips="chips" @remove="removeChip" @clear="clearFilters" />

    <div class="sheet usage-sheet" v-loading="loading">
      <div v-if="error" class="load-error" role="alert">
        <span>调用流水加载失败：{{ error }}</span>
        <button type="button" class="link-btn" @click="load">重试</button>
      </div>
      <template v-else>
        <div class="sheet__scroll usage-sheet__scroll">
          <table v-if="rows.length" class="btable usage-table">
            <colgroup>
              <col style="width: 102px" />
              <col style="width: 118px" />
              <col />
              <col style="width: 122px" />
              <col style="width: 90px" />
              <col style="width: 90px" />
              <col style="width: 100px" />
              <col style="width: 94px" />
              <col style="width: 86px" />
            </colgroup>
            <thead>
              <tr>
                <th class="c-time c-sticky c-sticky-1">时间</th>
                <th class="c-user c-sticky c-sticky-2">用户</th>
                <th class="c-model">模型</th>
                <th class="right c-token">Token 入 / 出</th>
                <th class="right c-charge">用户扣费</th>
                <th class="right c-cost">上游成本</th>
                <th class="right c-fee">中介费</th>
                <th class="c-source">来源</th>
                <th class="right c-rel">关联</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="row in rows"
                :key="row.id"
                class="clickable"
                :class="{ 'is-selected': String(selectedId) === String(row.id) }"
                tabindex="0"
          :aria-label="`查看调用 #${row.id} ${modelName(row)} 的详情`"
                @click="openRow(row)"
                @keydown="onRowKeydown(row, $event)"
              >
                <td class="c-time c-sticky c-sticky-1" data-label="时间">
                  <span class="mono usage-time">{{ fmtTime(row.createdAt) }}</span>
                </td>
                <td class="c-user c-sticky c-sticky-2" data-label="用户">
                  <RouterLink
                    v-if="row.userId != null"
                    class="link-user"
                    :to="{ path: '/user/clients', query: { userId: String(row.userId) } }"
                    @click.stop
                  >
                    <b>{{ row.nickname || '未设昵称' }}</b>
                    <span>ID {{ row.userId }}</span>
                  </RouterLink>
                  <span v-else class="muted">—</span>
                </td>
                <td class="c-model" data-label="模型">
                  <div class="modelcell">
                    <ModelLogo
                      :src="modelLogoSrc(row)"
                      :name="modelName(row)"
                      :mark="modelForRow(row)?.markLetter || ''"
                      :code="modelForRow(row)?.modelCode || row.modelCode || ''"
                      :category="modelForRow(row)?.category || ''"
                      :size="28"
                    />
                    <div class="modelcell__copy">
                      <div class="modelcell__name">{{ modelName(row) }}</div>
                      <div class="modelcell__sub">
                        <span class="mono">{{ row.modelCode || (row.modelCatalogId != null ? `#${row.modelCatalogId}` : '—') }}</span>
                        <template v-if="modelMissingLabel(row)">
                          <span class="sep" />
                          <span>{{ modelMissingLabel(row) }}</span>
                        </template>
                      </div>
                    </div>
                  </div>
                </td>
                <td class="right c-token num-cell" data-label="Token 入 / 出">
                  {{ fmtTokens(row.promptTokens) }} <span class="tok-sep">/</span> {{ fmtTokens(row.completionTokens) }}
                </td>
                <td class="right c-charge num-cell usage-money" data-label="用户扣费">
                  {{ fmtYuan(row.userAmount) }}
                </td>
                <td class="right c-cost num-cell usage-money" data-label="上游成本">
                  {{ fmtYuan(row.upstreamAmount) }}
                </td>
                <td class="right c-fee" data-label="中介费">
                  <div class="fee-cell num-cell" :class="{ 'is-negative': isNegative(row.feeAmount) }">
                    <span class="usage-money" :title="fmtFee(row.feeAmount)">{{ fmtFee(row.feeAmount) }}</span>
                    <span v-if="isNegative(row.feeAmount)" class="neg-flag">负毛利</span>
                  </div>
                </td>
                <td class="c-source" data-label="来源">
                  <span class="source-text">{{ sourceLabel(row.source) }}</span>
                </td>
                <td class="right c-rel" data-label="关联">
                  <button type="button" class="rel-cue" @click.stop="openRow(row)">
          详情 <AppIcon name="chevronRight" :size="12" />
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
          <div v-else-if="!loading && loaded" class="sheet__empty">
            <p class="empty-title">没有符合条件的调用流水</p>
            <p class="empty-sub">可移除部分筛选条件，或检查时间范围、调用 ID 是否命中记录。</p>
            <button v-if="chips.length" type="button" class="link-btn" @click="clearFilters">清空筛选</button>
          </div>
        </div>
        <div v-if="loaded" class="list-pager">
          <span class="list-pager__info">共 {{ total }} 条 · 每页 {{ PAGE_SIZE }} 条 · 当前第 {{ state.page }} / {{ pageCount }} 页</span>
          <el-pagination
            :current-page="state.page"
            :page-size="PAGE_SIZE"
            :total="total"
            layout="prev, pager, next"
            @current-change="onPageChange"
          />
        </div>
      </template>
    </div>

    <UsageDetailDrawer
      :open="!!selectedRow"
      :row="selectedRow"
      :catalog="catalog"
      :catalog-status="catalogStatus"
      :contracts="contracts"
      :contracts-error="contractsError"
      :channels="channels"
      :channels-error="channelsError"
      :providers="providers"
      @close="closeDrawer"
      @open-session="openSession"
    />
    <SessionTranscriptDrawer
      :open="!!sessionDrawerId"
      :session-id="sessionDrawerId"
      @close="closeSession"
    />
  </div>
</template>

<style scoped>
.usage-page {
  min-width: 0;
}
.usage-page :deep(.filter-chips__label) {
  color: var(--zs-text-muted);
}
.usage-page :deep(.user-picker__chip-meta) {
  font-size: 11px;
}

/* ---------- KPI：三栏全量汇总 ---------- */
.usage-kpi {
  padding: 0;
  overflow: hidden;
}
.usage-kpi__main {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
}
.usage-kpi__col {
  min-width: 0;
  padding: 13px 16px 11px;
  border-left: 1px solid var(--zs-line-soft);
}
.usage-kpi__col:first-child {
  border-left: 0;
}
.usage-kpi__label {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 6px;
  min-height: 18px;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.5;
}
.usage-kpi__value {
  margin-top: 3px;
  overflow: hidden;
  color: var(--zs-ink);
  font-family: var(--zs-font-num);
  font-variant-numeric: tabular-nums;
  font-size: 27px;
  font-weight: 500;
  line-height: 1.2;
  letter-spacing: -0.01em;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.usage-kpi__value.is-negative {
  color: var(--zs-red);
}
.usage-kpi__sub {
  margin-top: 4px;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.55;
}
.usage-kpi__sub b {
  color: var(--zs-text);
  font-family: var(--zs-font-num);
  font-weight: 600;
}
.usage-kpi__foot {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 4px 18px;
  padding: 8px 16px 9px;
  border-top: 1px solid var(--zs-line-soft);
  background: var(--zs-surface-soft);
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.6;
}
.usage-kpi__foot-item b {
  color: var(--zs-ink);
  font-family: var(--zs-font-num);
  font-size: 13px;
  font-weight: 600;
}
.usage-kpi__split {
  margin-left: 5px;
  color: var(--zs-text-muted);
  font-size: 11.5px;
}
.usage-kpi__scope {
  margin-left: auto;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  white-space: nowrap;
}
.neg-flag {
  color: var(--zs-red);
  font-size: 11px;
  font-weight: 600;
  line-height: 1.5;
  white-space: nowrap;
}

/* ---------- 更多筛选 ---------- */
.more-toggle {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 32px;
  padding: 0 10px;
  border: 1px solid #cfdded;
  border-radius: var(--zs-radius);
  background: #fff;
  color: var(--zs-text);
  font-size: 12.5px;
  line-height: 1;
  white-space: nowrap;
  cursor: pointer;
}
.more-toggle:hover,
.more-toggle.is-open {
  border-color: #9bbbe6;
  background: #f8fbff;
  color: var(--zs-accent-deep);
}
.more-toggle.is-active {
  color: var(--zs-accent-deep);
}
.more-toggle__count {
  display: inline-grid;
  place-items: center;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 5px;
  background: #e4eefc;
  color: #1c4f98;
  font-family: var(--zs-font-num);
  font-size: 10.5px;
  line-height: 1;
}
.more-toggle__chev {
  color: #6685a8;
  transition: transform 0.16s ease;
}
.more-toggle.is-open .more-toggle__chev {
  transform: rotate(180deg);
}
.more-panel {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px 22px;
  padding: 10px 14px;
  border: 1px solid var(--zs-line);
  border-radius: var(--zs-radius);
  background: var(--zs-surface-soft);
}
.more-field {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 8px;
  min-width: 0;
}
.more-field__label {
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.5;
  white-space: nowrap;
}
.more-panel__warn {
  color: var(--zs-amber);
  font-size: 12px;
  line-height: 1.5;
}

/* ---------- 表 ---------- */
.usage-sheet {
  min-height: 220px;
}
.usage-sheet__scroll {
  max-height: max(320px, calc(100vh - 392px));
  overflow: auto;
  overscroll-behavior: contain;
}
.usage-table {
  min-width: 1000px;
}
.usage-table thead th {
  position: sticky;
  top: 0;
  z-index: 3;
  background: #f8fbff;
  box-shadow: inset 0 -1px 0 var(--zs-line-soft);
}
.usage-table th.c-sticky,
.usage-table td.c-sticky {
  position: sticky;
  z-index: 2;
}
.usage-table th.c-sticky {
  z-index: 5;
  background: #f8fbff;
}
.usage-table th.c-sticky-1,
.usage-table td.c-sticky-1 {
  left: 0;
}
.usage-table th.c-sticky-2,
.usage-table td.c-sticky-2 {
  left: 102px;
}
.usage-table td.c-sticky {
  background: var(--zs-surface);
}
.usage-table td.c-sticky-2 {
  box-shadow: 1px 0 0 var(--zs-line-soft);
}
.usage-table tbody tr.clickable:hover td.c-sticky,
.usage-table tbody tr.clickable:focus-visible td.c-sticky,
.usage-table tbody tr:focus-within td.c-sticky {
  background: #f7fbff;
}
.usage-table tbody tr.is-selected td.c-sticky {
  background: #f5faff;
}
.usage-table th.c-time,
.usage-table td.c-time {
  padding-left: 16px;
  padding-right: 8px;
}
.usage-table th.c-user,
.usage-table td.c-user {
  padding-left: 10px;
  padding-right: 8px;
}
.usage-time {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  white-space: nowrap;
}
.usage-table .link-user {
  max-width: 100%;
}
.usage-table .link-user b {
  max-width: 100%;
}
.usage-table .link-user span {
  font-size: 11px;
  white-space: nowrap;
}
.tok-sep {
  color: #93abc4;
}
.usage-money {
  color: var(--zs-text);
  font-size: 12.5px;
  white-space: nowrap;
}
.fee-cell {
  display: inline-flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 1px;
  white-space: nowrap;
}
.fee-cell.is-negative .usage-money {
  color: var(--zs-red);
  font-weight: 600;
}
.neg-flag {
  line-height: 1.35;
}
.source-text {
  color: var(--zs-text-muted);
  font-size: 12px;
  white-space: nowrap;
}
.rel-cue {
  display: inline-flex;
  align-items: center;
  gap: 1px;
  padding: 2px 0;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: var(--zs-accent-deep);
  font-family: inherit;
  font-size: 12px;
  line-height: 1.5;
  white-space: nowrap;
  cursor: pointer;
}
.rel-cue:hover {
  text-decoration: underline;
}

/* ---------- 空 / 错误 ---------- */
.load-error {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 10px;
  padding: 28px 16px;
  color: var(--zs-red);
  font-size: 12.5px;
  line-height: 1.6;
  justify-content: center;
}
.sheet__empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}
.empty-title {
  margin: 0;
  color: var(--zs-text);
  font-size: 13px;
  font-weight: 500;
}
.empty-sub {
  margin: 0 0 4px;
  color: var(--zs-text-muted);
  font-size: 12px;
}

/* ---------- 分页 ---------- */
.list-pager :deep(.el-pagination) {
  --el-pagination-font-size: 12px;
  --el-pagination-button-width: 28px;
  --el-pagination-button-height: 28px;
  --el-pagination-bg-color: transparent;
  --el-pagination-button-bg-color: transparent;
  --el-pagination-hover-color: var(--zs-accent-deep);
}

/* ---------- 响应式：KPI 堆叠 ---------- */
@media (max-width: 640px) {
  .usage-kpi__main {
    grid-template-columns: 1fr;
  }
  .usage-kpi__col {
    border-left: 0;
  }
  .usage-kpi__col + .usage-kpi__col {
    border-top: 1px solid var(--zs-line-soft);
  }
  .usage-kpi__scope {
    margin-left: 0;
    white-space: normal;
  }
}

/* ---------- 响应式：表格改卡片（≤760px） ---------- */
@media (max-width: 760px) {
  .usage-sheet__scroll {
    max-height: none;
    overflow: visible;
  }
  .usage-table {
    display: block;
    width: 100%;
    min-width: 0;
    table-layout: auto;
  }
  .usage-table colgroup,
  .usage-table thead {
    display: none;
  }
  .usage-table tbody {
    display: flex;
    flex-direction: column;
    gap: 10px;
    padding: 10px;
  }
  .usage-table tbody tr {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px 14px;
    padding: 12px;
    border: 1px solid var(--zs-line-soft);
    border-radius: 12px;
    background: #fff;
  }
  .usage-table tbody tr.clickable:hover,
  .usage-table tbody tr.clickable:focus-visible,
  .usage-table tbody tr:focus-within,
  .usage-table tbody tr.is-selected {
    background: #f8fbff;
    outline: none;
    box-shadow: none;
  }
  .usage-table td {
    display: block;
    position: static !important;
    min-width: 0;
    padding: 0 !important;
    border: 0 !important;
    border-radius: 0 !important;
    background: transparent !important;
    box-shadow: none !important;
    text-align: left !important;
    overflow: visible;
    white-space: normal;
  }
  .usage-table td::before {
    content: attr(data-label);
    display: block;
    margin-bottom: 3px;
    color: var(--zs-text-muted);
    font-family: var(--zs-font-body);
    font-size: 11px;
    font-weight: 400;
    line-height: 1.3;
  }
  .usage-table td.c-time {
    order: 1;
    grid-column: 1 / -1;
  }
  .usage-table td.c-model {
    order: 2;
    grid-column: 1 / -1;
    padding-bottom: 9px !important;
    border-bottom: 1px solid var(--zs-line-soft) !important;
  }
  .usage-table td.c-user {
    order: 3;
  }
  .usage-table td.c-source {
    order: 4;
  }
  .usage-table td.c-token {
    order: 5;
    grid-column: 1 / -1;
  }
  .usage-table td.c-charge {
    order: 6;
  }
  .usage-table td.c-cost {
    order: 7;
  }
  .usage-table td.c-fee {
    order: 8;
  }
  .usage-table td.c-rel {
    order: 9;
    grid-column: 1 / -1;
    padding-top: 8px !important;
    border-top: 1px dashed var(--zs-line-soft) !important;
  }
  .usage-table td.c-fee .fee-cell {
    align-items: flex-start;
  }
  .usage-table .c-time::before {
    margin-bottom: 2px;
  }
  .usage-table .usage-time {
    white-space: normal;
  }
  .usage-table .rel-cue {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
