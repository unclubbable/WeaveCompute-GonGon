<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getAdminFinanceOverview } from '../../api/bill.js'
import { listCatalog, listPublicCatalog } from '../../api/model.js'
import { dayDiff, rangeForPreset, rangeLabel } from '../../utils/filterRange.js'
import PageHeader from '../../components/PageHeader.vue'
import AppIcon from '../../components/AppIcon.vue'
import DateRangePicker from '../../components/DateRangePicker.vue'
import FilterChips from '../../components/FilterChips.vue'
import FinanceTrendChart from '../../components/finance/FinanceTrendChart.vue'
import FinanceSourceChart from '../../components/finance/FinanceSourceChart.vue'
import FinanceTopModels from '../../components/finance/FinanceTopModels.vue'
import {
  SOURCE_OPTIONS,
  countText,
  formatMoney,
  formatRate,
  formatSignedPct,
  formatSignedPts,
  normalizeDateRange,
  qv,
  safeArray,
  sourceKey,
  sourceLabel,
} from '../../components/bill/billMeta.js'

const route = useRoute()
const router = useRouter()

const DEFAULT_RANGE = rangeForPreset('7d')
const DEFAULT_FROM = DEFAULT_RANGE.from
const DEFAULT_TO = DEFAULT_RANGE.to

const loading = ref(false)
const error = ref('')
const data = ref(null)
const catalog = ref([])
const catalogState = ref('loading')
let reqSeq = 0

function filterFromQuery(query) {
  const range = normalizeDateRange(query.from, query.to)
  return {
    from: range.from || DEFAULT_FROM,
    to: range.to || DEFAULT_TO,
    source: sourceKey(qv(query.source)),
  }
}

function queryOf(f) {
  const query = {}
  if (f.from !== DEFAULT_FROM || f.to !== DEFAULT_TO) {
    query.from = f.from
    query.to = f.to
  }
  if (f.source) query.source = f.source
  return query
}

function sameAsRoute(query) {
  const current = route.query
  const qKeys = Object.keys(query)
  const cKeys = Object.keys(current)
  if (qKeys.length !== cKeys.length) return false
  return qKeys.every((key) => current[key] !== undefined && qv(current[key]) === String(query[key]))
}

const filter = reactive(filterFromQuery(route.query))

/** 所有筛选变更统一走 URL，route watcher 是唯一的取数入口。 */
function commit(patch) {
  const next = { ...filter, ...patch }
  const query = queryOf(next)
  if (sameAsRoute(query)) return false
  router.replace({ path: route.path, query }).catch(() => {})
  return true
}

const routeKey = computed(() => ['from', 'to', 'source']
  .map((key) => `${key}=${qv(route.query[key])}`)
  .join('&'))

watch(
  routeKey,
  () => {
    Object.assign(filter, filterFromQuery(route.query))
    loadOverview()
  },
  { immediate: true },
)

async function loadOverview() {
  const ticket = ++reqSeq
  loading.value = true
  error.value = ''
  try {
    const params = { from: filter.from, to: filter.to }
    if (filter.source) params.source = filter.source
    const res = await getAdminFinanceOverview(params)
    if (ticket !== reqSeq) return
    if (!res || !res.summary) throw new Error('财务概览暂无数据')
    data.value = res
  } catch (e) {
    if (ticket !== reqSeq) return
    data.value = null
    error.value = e?.message || '加载财务分析失败'
  } finally {
    if (ticket === reqSeq) loading.value = false
  }
}

async function loadCatalog() {
  catalogState.value = 'loading'
  let list = null
  try {
    const res = await listCatalog({})
    list = Array.isArray(res) ? res : []
  } catch {
    list = null
  }
  if (!list || !list.length) {
    try {
      const pub = await listPublicCatalog({})
      const pubList = Array.isArray(pub) ? pub : []
      if (pubList.length || list == null) list = pubList
    } catch {
      if (list == null) {
        catalog.value = []
        catalogState.value = 'failed'
        return
      }
    }
  }
  catalog.value = list || []
  catalogState.value = 'ready'
}

function refreshAll() {
  loadOverview()
  if (catalogState.value === 'failed') loadCatalog()
}

onMounted(loadCatalog)

const catalogById = computed(() => {
  const map = {}
  for (const item of catalog.value || []) {
    if (item?.id != null) map[String(item.id)] = item
  }
  return map
})

const catalogByCode = computed(() => {
  const map = {}
  for (const item of catalog.value || []) {
    const code = String(item?.modelCode || '')
    if (code) map[code] = item
  }
  return map
})

const metaText = computed(() => {
  if (error.value) return `${rangeLabel(filter.from, filter.to)} · 加载失败`
  if (!data.value) return `${rangeLabel(filter.from, filter.to)} · 正在加载财务概览`
  const d = data.value
  return `${d.from} 至 ${d.to} · ${countText(d.summary?.calls)} 次调用 · 对比上期 ${d.previousFrom} 至 ${d.previousTo}`
})

const chips = computed(() => {
  const list = []
  if (filter.from !== DEFAULT_FROM || filter.to !== DEFAULT_TO) {
    list.push({ key: 'range', label: `时间：${rangeLabel(filter.from, filter.to)}` })
  }
  if (filter.source) list.push({ key: 'source', label: `来源：${sourceLabel(filter.source)}` })
  return list
})

function onRangeChange(range) {
  const from = String(range?.from || '')
  const to = String(range?.to || '')
  if (!from || !to) {
    commit({ from: DEFAULT_FROM, to: DEFAULT_TO })
    return
  }
  if (from > to) {
    ElMessage.warning('开始日期不能晚于结束日期')
    return
  }
  if (dayDiff(from, to) > 365) {
    ElMessage.warning('时间范围最多 366 天')
    return
  }
  commit({ from, to })
}

function onSourceClick(value) {
  if (filter.source === value) return
  commit({ source: value })
}

function removeChip(key) {
  if (key === 'range') commit({ from: DEFAULT_FROM, to: DEFAULT_TO })
  else if (key === 'source') commit({ source: '' })
}

function clearAll() {
  commit({ from: DEFAULT_FROM, to: DEFAULT_TO, source: '' })
}

function deltaInfo(value, formatter) {
  if (value == null || value === '' || !Number.isFinite(Number(value))) return { text: '—', dir: 'na' }
  const n = Number(value)
  const arrow = n > 0 ? '↑ ' : n < 0 ? '↓ ' : ''
  return {
    text: `${arrow}${formatter(n)}`,
    dir: n > 0 ? 'up' : n < 0 ? 'down' : 'flat',
  }
}

const kpis = computed(() => {
  const d = data.value
  if (!d) return []
  const s = d.summary || {}
  const p = d.previous || {}
  const c = d.changes || {}
  const revenueDelta = deltaInfo(c.revenuePct, formatSignedPct)
  const costDelta = deltaInfo(c.costPct, formatSignedPct)
  const profitDelta = deltaInfo(c.profitPct, formatSignedPct)
  const marginDelta = deltaInfo(c.marginPts, formatSignedPts)
  return [
    {
      key: 'revenue',
      label: '用户扣费',
      value: formatMoney(s.revenueCents),
      negative: Number(s.revenueCents) < 0,
      deltaText: revenueDelta.text,
      deltaDir: revenueDelta.dir,
      prev: `上期 ${formatMoney(p.revenueCents)}`,
      hint: '平台收入口径 · 用户实际扣费汇总',
    },
    {
      key: 'cost',
      label: '上游成本',
      value: formatMoney(s.costCents),
      negative: Number(s.costCents) < 0,
      deltaText: costDelta.text,
      deltaDir: costDelta.dir,
      prev: `上期 ${formatMoney(p.costCents)}`,
      hint: '按调用绑定合同的采购价汇总',
    },
    {
      key: 'profit',
      label: '中介费',
      value: formatMoney(s.profitCents),
      negative: Number(s.profitCents) < 0,
      deltaText: profitDelta.text,
      deltaDir: profitDelta.dir,
      prev: `上期 ${formatMoney(p.profitCents)}`,
      hint: '用户扣费 − 上游成本；即平台毛利',
    },
    {
      key: 'margin',
      label: '毛利率',
      value: formatRate(s.marginRate),
      negative: s.marginRate != null && Number(s.marginRate) < 0,
      deltaText: marginDelta.text,
      deltaDir: marginDelta.dir,
      prev: `上期 ${formatRate(p.marginRate)}`,
      hint: '中介费 ÷ 用户扣费；收入为 0 时显示 —',
    },
  ]
})

const sourceRows = computed(() => {
  const list = safeArray(data.value?.bySource)
  const order = ['API', 'CHAT']
  return order.map((src) => {
    const hit = list.find((item) => sourceKey(item?.source) === src) || {}
    const share = Number.isFinite(Number(hit.revenueShare)) ? Number(hit.revenueShare) : 0
    return {
      source: src,
      label: sourceLabel(src),
      calls: Number(hit.calls) || 0,
      revenueCents: Number(hit.revenueCents) || 0,
      share,
      shareWidth: Math.max(0, Math.min(100, share)),
    }
  })
})

function sourceAria(row) {
  return `${row.label}，用户扣费 ${formatMoney(row.revenueCents)}，收入占比 ${row.share.toFixed(2)}%，调用 ${countText(row.calls)} 次。查看该来源调用流水。`
}

function openSource(row) {
  const d = data.value
  if (!d || !row) return
  router.push({
    path: '/user/usage',
    query: { from: d.from, to: d.to, source: row.source },
  })
}

function openDay(day) {
  if (!day?.date) return
  const query = { from: day.date, to: day.date }
  if (filter.source) query.source = filter.source
  router.push({ path: '/user/usage', query })
}

function openModel(model) {
  if (!model) return
  const d = data.value
  const query = { from: d?.from || filter.from, to: d?.to || filter.to }
  if (filter.source) query.source = filter.source
  if (model.modelCode) query.modelCode = String(model.modelCode)
  router.push({ path: '/user/usage', query })
}

const aux = computed(() => data.value?.auxiliary || {})
</script>

<template>
  <div class="page finance-page">
    <PageHeader title="财务分析" :meta="metaText">
      <el-button :disabled="loading" @click="refreshAll">
        <AppIcon name="refresh" :size="14" style="margin-right: 5px" />刷新
      </el-button>
    </PageHeader>

    <div class="toolbar toolbar--filters fin-toolbar">
      <DateRangePicker :from="filter.from" :to="filter.to" @change="onRangeChange" />
      <div class="seg" role="group" aria-label="调用来源">
        <button
          v-for="opt in SOURCE_OPTIONS"
          :key="opt.value || 'all'"
          type="button"
          class="seg-btn"
          :class="{ 'is-active': filter.source === opt.value }"
          :aria-pressed="filter.source === opt.value"
          @click="onSourceClick(opt.value)"
        >{{ opt.label }}</button>
      </div>
    </div>

    <FilterChips v-if="chips.length" :chips="chips" @remove="removeChip" @clear="clearAll" />

    <div v-if="error" class="fin-error panel" role="alert">
      <span class="fin-error__icon" aria-hidden="true"><AppIcon name="info" :size="19" /></span>
      <div class="fin-error__copy">
        <b>财务概览加载失败</b>
        <span>{{ error }}</span>
      </div>
      <el-button size="small" @click="loadOverview">重试</el-button>
    </div>

    <div
      v-else-if="data"
      class="fin-content"
      v-loading="loading"
      element-loading-text="加载中…"
      element-loading-background="rgba(255, 255, 255, 0.62)"
    >
      <section class="fin-kpis" aria-label="本期核心指标">
        <article v-for="k in kpis" :key="k.key" class="fin-kpi">
          <h2 class="fin-kpi__label">{{ k.label }}</h2>
          <p class="fin-kpi__value num" :class="{ 'is-neg': k.negative }">{{ k.value }}</p>
          <p class="fin-kpi__compare">
            <span class="fin-kpi__delta" :class="`is-${k.deltaDir}`">较上期 {{ k.deltaText }}</span>
            <span class="fin-kpi__prev">{{ k.prev }}</span>
          </p>
          <p class="fin-kpi__foot">{{ k.hint }}</p>
        </article>
      </section>

      <section class="fin-panel panel" aria-labelledby="fin-trend-title">
        <header class="fin-panel__head">
          <div>
            <h2 id="fin-trend-title" class="fin-panel__title">每日趋势</h2>
            <p class="fin-panel__hint">按日统计 · 点击某天查看当日调用</p>
          </div>
        </header>
        <div class="fin-panel__body fin-trend-body">
          <FinanceTrendChart
            :daily="data.daily || []"
            :empty="Number(data.summary?.calls || 0) === 0"
            @select="openDay"
          />
        </div>
      </section>

      <section class="fin-panel panel" aria-labelledby="fin-sources-title">
        <header class="fin-panel__head">
          <div>
            <h2 id="fin-sources-title" class="fin-panel__title">来源收入构成</h2>
            <p class="fin-panel__hint">按调用来源统计</p>
          </div>
        </header>
        <FinanceSourceChart :rows="sourceRows" @select="openSource" />
      </section>

      <section class="fin-panel panel" aria-labelledby="fin-models-title">
        <header class="fin-panel__head">
          <div>
            <h2 id="fin-models-title" class="fin-panel__title">Top 模型</h2>
            <p class="fin-panel__hint">按用户扣费降序 · 最多 10 个</p>
          </div>
        </header>
        <div class="fin-models-body">
          <FinanceTopModels
            :models="data.topModels || []"
            :by-id="catalogById"
            :by-code="catalogByCode"
            :catalog-state="catalogState"
            @select="openModel"
          />
        </div>
      </section>

      <section class="fin-panel panel" aria-labelledby="fin-aux-title">
        <header class="fin-panel__head">
          <div>
            <h2 id="fin-aux-title" class="fin-panel__title">辅助监控</h2>
            <p class="fin-panel__hint">仅作监控，不计入收入 / 毛利</p>
          </div>
        </header>
        <div class="aux-grid">
          <RouterLink
            class="aux-cell aux-cell--link"
            :to="{ path: '/bill/alerts', query: { status: '0' } }"
            :aria-label="`未处理预警 ${countText(aux.pendingAlerts)} 条，查看全库待处理余额预警`"
          >
            <span class="aux-cell__label">未处理预警</span>
            <span class="aux-cell__value num">{{ countText(aux.pendingAlerts) }}<small>条</small></span>
            <span class="aux-cell__note">全库待处理余额预警 <span class="aux-cell__go">查看预警 <AppIcon name="arrowRight" :size="12" /></span></span>
          </RouterLink>
          <div class="aux-cell">
            <span class="aux-cell__label">负毛利调用</span>
            <span class="aux-cell__value num" :class="{ 'is-warn': Number(aux.negativeProfitCalls) > 0 }">{{ countText(aux.negativeProfitCalls) }}<small>笔</small></span>
            <span class="aux-cell__note">本期中介费为负的调用</span>
          </div>
          <div class="aux-cell">
            <span class="aux-cell__label">异常调用</span>
            <span class="aux-cell__value num" :class="{ 'is-warn': Number(aux.abnormalCalls) > 0 }">{{ countText(aux.abnormalCalls) }}<small>笔</small></span>
            <span class="aux-cell__note">本期调用状态 ≠ 成功（status ≠ 1）</span>
          </div>
          <div class="aux-cell">
            <span class="aux-cell__label">用户余额</span>
            <span class="aux-cell__value num">{{ formatMoney(aux.userBalanceCents) }}</span>
            <span class="aux-cell__note">全库当前可用批次余额，非本期收入</span>
          </div>
        </div>
      </section>
    </div>

    <div v-else class="fin-loading panel" role="status">
      <span class="fin-loading__spinner" aria-hidden="true" />
      正在加载财务概览…
    </div>
  </div>
</template>

<style scoped>
.finance-page {
  gap: 13px;
}

.fin-toolbar {
  row-gap: 8px;
}

.fin-content {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;
}

.fin-loading {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 9px;
  min-height: 220px;
  color: var(--zs-text-muted);
  font-size: 12.5px;
}

.fin-loading__spinner {
  width: 15px;
  height: 15px;
  border: 2px solid #cfe0f4;
  border-top-color: var(--zs-accent);
  border-radius: 50%;
  animation: finSpin 0.8s linear infinite;
}

@keyframes finSpin {
  to {
    transform: rotate(360deg);
  }
}

.fin-error {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 18px 16px;
}

.fin-error__icon {
  display: inline-flex;
  flex: none;
  color: #a06706;
}

.fin-error__copy {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.55;
}

.fin-error__copy b {
  color: var(--zs-text);
  font-size: 12.5px;
  font-weight: 600;
}

.fin-kpis {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.fin-kpi {
  min-width: 0;
  padding: 13px 16px 14px;
  background: #fff;
  border: 1px solid var(--zs-line);
  border-radius: var(--zs-radius-card);
}

.fin-kpi__label {
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  font-weight: 500;
  line-height: 1.5;
}

.fin-kpi__value {
  margin: 5px 0 0;
  color: var(--zs-ink);
  font-size: clamp(22px, 2vw, 28px);
  font-variant-numeric: tabular-nums;
  font-weight: 600;
  letter-spacing: -0.01em;
  line-height: 1.18;
  overflow-wrap: anywhere;
}

.fin-kpi__value.is-neg {
  color: var(--zs-red);
}

.fin-kpi__compare {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 3px 10px;
  margin: 8px 0 0;
  font-size: 12px;
  line-height: 1.5;
}

.fin-kpi__delta {
  color: var(--zs-text-muted);
  font-weight: 500;
  white-space: nowrap;
}

.fin-kpi__delta.is-up {
  color: var(--zs-accent-deep);
  font-weight: 600;
}

.fin-kpi__delta.is-down {
  color: var(--zs-red);
  font-weight: 600;
}

.fin-kpi__prev {
  color: var(--zs-text-soft);
  font-size: 11.5px;
  white-space: nowrap;
}

.fin-kpi__foot {
  margin: 8px 0 0;
  padding-top: 7px;
  border-top: 1px solid var(--zs-line-soft);
  color: var(--zs-text-soft);
  font-size: 11.5px;
  line-height: 1.5;
}

.fin-panel {
  min-width: 0;
  overflow: hidden;
}

.fin-panel__head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 4px 14px;
  padding: 14px 16px 0;
}

.fin-panel__title {
  margin: 0;
  color: var(--zs-ink);
  font-size: 14px;
  font-weight: 600;
  letter-spacing: -0.005em;
  line-height: 1.45;
}

.fin-panel__hint {
  margin: 3px 0 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.55;
}

.fin-panel__body {
  padding: 8px 12px 12px;
}

.fin-trend-body {
  padding: 5px 10px 10px;
}

.fin-models-body {
  padding: 9px 0 4px;
}

.source-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 1px;
  margin-top: 12px;
  border-top: 1px solid var(--zs-line-soft);
  background: var(--zs-line-soft);
}

.source-cell {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
  width: 100%;
  margin: 0;
  padding: 13px 16px 12px;
  border: 0;
  border-radius: 0;
  background: #fff;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: background 0.12s ease;
}

.source-cell:hover {
  background: #f8fbff;
}

.source-cell:focus-visible {
  outline: 2px solid var(--zs-accent);
  outline-offset: -2px;
  background: #f8fbff;
}

.source-cell__top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  min-width: 0;
}

.source-cell__name {
  color: var(--zs-ink);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.45;
}

.source-cell__amount {
  color: var(--zs-ink);
  font-size: 19px;
  font-weight: 600;
  line-height: 1.2;
  white-space: nowrap;
}

.source-cell__bar {
  display: block;
  height: 5px;
  overflow: hidden;
  border-radius: 3px;
  background: #edf3fa;
}

.source-cell__bar i {
  display: block;
  height: 100%;
  min-width: 0;
  border-radius: 3px;
  background: var(--zs-accent);
}

.source-cell__bar i.is-chat {
  background: #0f766e;
}

.source-cell__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 2px 14px;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.5;
}

.source-cell__meta b {
  color: var(--zs-text);
  font-weight: 600;
}

.source-cell__more {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  margin-top: 1px;
  color: var(--zs-accent-deep);
  font-size: 11.5px;
  line-height: 1.5;
}

.aux-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 1px;
  margin-top: 12px;
  border-top: 1px solid var(--zs-line-soft);
  background: var(--zs-line-soft);
}

.aux-cell {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  min-width: 0;
  padding: 12px 16px;
  background: #fff;
  color: inherit;
  font-size: 12px;
  line-height: 1.5;
}

.aux-cell--link {
  cursor: pointer;
  transition: background 0.12s ease;
}

.aux-cell--link:hover {
  background: #f8fbff;
}

.aux-cell--link:focus-visible {
  outline: 2px solid var(--zs-accent);
  outline-offset: -2px;
}

.aux-cell__label {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.45;
}

.aux-cell__value {
  color: var(--zs-ink);
  font-size: 21px;
  font-weight: 600;
  line-height: 1.2;
  overflow-wrap: anywhere;
}

.aux-cell__value.is-warn {
  color: var(--zs-red);
}

.aux-cell__value small {
  margin-left: 3px;
  color: var(--zs-text-muted);
  font-family: var(--zs-font-body);
  font-size: 11px;
  font-weight: 400;
}

.aux-cell__note {
  color: var(--zs-text-soft);
  font-size: 11px;
  line-height: 1.55;
}

.aux-cell__go {
  display: inline-flex;
  align-items: center;
  gap: 1px;
  margin-left: 4px;
  color: var(--zs-accent-deep);
  white-space: nowrap;
}

@media (max-width: 900px) {
  .fin-kpis {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 760px) {
  .aux-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .source-grid {
    grid-template-columns: 1fr;
  }

  .fin-panel__head {
    padding: 12px 14px 0;
  }

  .fin-panel__hint {
    font-size: 11.5px;
  }

  .fin-trend-body {
    padding: 4px 5px 8px;
  }
}

@media (max-width: 600px) {
  .fin-kpis {
    grid-template-columns: 1fr;
  }

  .fin-kpi {
    padding: 12px 14px;
  }
}

@media (max-width: 440px) {
  .aux-grid {
    grid-template-columns: 1fr;
  }
}
</style>
