<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  Activity,
  ArrowDownLeft,
  ArrowRight,
  ArrowUpRight,
  ChartNoAxesColumnIncreasing,
  CircleCheck,
  FlaskConical,
  Info,
  RefreshCw,
  Settings2,
  TrendingUp,
  TriangleAlert,
  Wallet,
  X,
} from 'lucide-vue-next'
import {
  fetchWallet,
  queryMyAlerts,
  queryMyLedger,
  rechargeMock,
  usageMineOverview,
} from '../../api/bill.js'
import { listMyKeys } from '../../api/keys.js'
import { fetchPlazaCatalog } from '../../api/catalog.js'
import { getUser } from '../../api/auth.js'
import { formatCents, formatSignedCents, yuanToCents } from '../../utils/money.js'
import { formatDateTime } from '../../utils/datetime.js'
import { addDays, shortDate, todayStr } from './date-range.js'
import { bizLabel, displayNameOf, formatTokenCount } from './console-agg.js'
import UsageTrendChart from './components/UsageTrendChart.vue'
import ModelSpendBars from './components/ModelSpendBars.vue'
import ConsoleDrawer from './components/ConsoleDrawer.vue'

const router = useRouter()
const user = getUser()
const nickname = displayNameOf(user)

const RANGE_TO = todayStr()
const RANGE_FROM = addDays(RANGE_TO, -6)

const hour = new Date().getHours()
const greeting = hour < 6 ? '夜深了' : hour < 12 ? '上午好' : hour < 18 ? '下午好' : '晚上好'

const sec = reactive({
  wallet: { loading: true, error: '', data: null },
  keys: { loading: true, error: '', data: null },
  overview: { loading: true, error: '', data: null },
  ledger: { loading: true, error: '', data: null },
  alerts: { loading: true, error: '', data: null },
  catalog: { loading: true, error: '', data: [] },
})

async function loadSection(name, task, fallback = null) {
  sec[name].loading = true
  sec[name].error = ''
  try {
    sec[name].data = await task()
  } catch (e) {
    sec[name].error = e?.message || '加载失败'
    if (sec[name].data == null) sec[name].data = fallback
  } finally {
    sec[name].loading = false
  }
}

const loaders = {
  wallet: () => loadSection('wallet', fetchWallet),
  keys: () => loadSection('keys', () => listMyKeys()),
  overview: () => loadSection('overview', () => usageMineOverview({ from: RANGE_FROM, to: RANGE_TO })),
  ledger: () => loadSection('ledger', () => queryMyLedger({ page: 1, pageSize: 5 })),
  alerts: () => loadSection('alerts', () => queryMyAlerts({ status: 0, page: 1, pageSize: 3 })),
  catalog: () => loadSection('catalog', () => fetchPlazaCatalog({}), []),
}

function loadAll() {
  return Promise.allSettled(Object.values(loaders).map((fn) => fn()))
}

const refreshing = computed(() => Object.values(sec).some((s) => s.loading))
const overview = computed(() => sec.overview.data)
const summary = computed(() => overview.value?.summary || null)
const daily = computed(() => (Array.isArray(overview.value?.daily) ? overview.value.daily : []))
const byModel = computed(() => (Array.isArray(overview.value?.byModel) ? overview.value.byModel : []))
const catalog = computed(() => (Array.isArray(sec.catalog.data) ? sec.catalog.data : []))
const hasUsage = computed(() => Boolean(summary.value && Number(summary.value.calls) > 0))

const keysCount = computed(() => (Array.isArray(sec.keys.data) ? sec.keys.data.length : null))
const keysLoading = computed(() => sec.keys.loading && sec.keys.data == null)

const ledgerItems = computed(() => (Array.isArray(sec.ledger.data?.items) ? sec.ledger.data.items : []))
const openAlerts = computed(() => (Array.isArray(sec.alerts.data?.items) ? sec.alerts.data.items : []))
const openAlertCount = computed(() => {
  const fromCounts = sec.alerts.data?.counts?.open
  if (fromCounts != null && Number.isFinite(Number(fromCounts))) return Number(fromCounts)
  if (sec.alerts.data?.total != null && Number.isFinite(Number(sec.alerts.data.total))) {
    return Number(sec.alerts.data.total)
  }
  return null
})

const usageLink = { path: '/account/usage', query: { tab: 'usage', from: RANGE_FROM, to: RANGE_TO } }
const ledgerLink = { path: '/account/usage', query: { tab: 'ledger', range: 'all' } }
const alertsLink = { path: '/account/usage', query: { tab: 'alerts' } }
const alertsOpenLink = { path: '/account/usage', query: { tab: 'alerts', status: '0' } }
const alertSettingLink = { path: '/account/usage', query: { tab: 'alerts', threshold: '1' } }

function ledgerRowLink(row) {
  const query = { tab: 'ledger', range: 'all' }
  if (row?.bizType) query.bizType = row.bizType
  return { path: '/account/usage', query }
}

function ledgerIsIn(row) {
  return Number(row?.changeAmount) >= 0
}

function shortfallCents(row) {
  if (row?.shortfallCents != null && Number.isFinite(Number(row.shortfallCents))) {
    return Math.max(0, Number(row.shortfallCents))
  }
  const available = Number(row?.availableCents)
  const threshold = Number(row?.thresholdCents)
  if (!Number.isFinite(available) || !Number.isFinite(threshold)) return null
  return Math.max(0, threshold - available)
}

function shortfallLabel(row) {
  const cents = shortfallCents(row)
  if (cents == null) return '—'
  return cents > 0 ? `低 ${formatCents(cents)}` : '已回到阈值上'
}

function openDay(date) {
  if (!date) return
  router.push({ path: '/account/usage', query: { tab: 'usage', from: date, to: date } })
}

/* ---------------- 联调充值（真实 recharge-mock） ---------------- */
const rechargeOpen = ref(false)
const rechargeYuan = ref('10')
const recharging = ref(false)
const rechargeError = ref('')
const rechargeQuick = ['10', '50', '100']

const notice = ref(null)
let noticeTimer = 0

function pushNotice(text, type = 'ok') {
  notice.value = { text, type }
  window.clearTimeout(noticeTimer)
  noticeTimer = window.setTimeout(() => { notice.value = null }, 5200)
}

function dismissNotice() {
  window.clearTimeout(noticeTimer)
  notice.value = null
}

function openRecharge() {
  rechargeYuan.value = '10'
  rechargeError.value = ''
  rechargeOpen.value = true
}

function closeRecharge() {
  if (recharging.value) return
  rechargeOpen.value = false
}

async function onRecharge() {
  const cents = yuanToCents(rechargeYuan.value)
  if (cents == null) {
    rechargeError.value = '请输入大于 0 的金额（元）'
    return
  }
  recharging.value = true
  rechargeError.value = ''
  try {
    await rechargeMock(cents, { permanent: true })
    rechargeOpen.value = false
    pushNotice(`已入账 ${formatCents(cents)}（联调假充值）`, 'ok')
    window.dispatchEvent(new CustomEvent('zs-wallet-changed'))
    await Promise.allSettled([loaders.wallet(), loaders.ledger(), loaders.alerts()])
  } catch (e) {
    rechargeError.value = e?.message || '充值失败'
  } finally {
    recharging.value = false
  }
}

onMounted(loadAll)
onBeforeUnmount(() => window.clearTimeout(noticeTimer))
</script>

<template>
  <section class="ov uc-page">
    <header class="uc-head">
      <div class="uc-head__main">
        <p class="uc-eyebrow">个人工作台 · 总览</p>
        <h1 class="uc-title">{{ greeting }}，{{ nickname }}</h1>
        <p class="uc-lead">
          账户余额与近 7 日用量
          <span class="uc-lead__sep" aria-hidden="true">·</span>
          <span class="tabular">{{ shortDate(RANGE_FROM) }} – {{ shortDate(RANGE_TO) }}</span>
        </p>
      </div>
      <div class="uc-head__actions">
        <button
          type="button"
          class="uc-btn uc-btn--subtle uc-btn--sm"
          :disabled="refreshing"
          @click="loadAll"
        >
          <RefreshCw :size="14" :stroke-width="1.9" :class="{ 'uc-spin': refreshing }" aria-hidden="true" />
          刷新
        </button>
        <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="openRecharge">
          <FlaskConical :size="14" :stroke-width="1.9" aria-hidden="true" />
          联调充值
        </button>
      </div>
    </header>

    <div v-if="notice" class="uc-notice ov-notice" :class="`uc-notice--${notice.type}`" role="status">
      <Info :size="15" :stroke-width="1.9" aria-hidden="true" />
      <span class="uc-notice__body">{{ notice.text }}</span>
      <button type="button" class="uc-notice__close" aria-label="关闭提示" @click="dismissNotice">
        <X :size="13" :stroke-width="2" aria-hidden="true" />
      </button>
    </div>

    <!-- 主指标：余额 + 近 7 日速览 -->
    <div class="ov-hero">
      <section class="wallet-card" aria-label="可用余额">
        <RouterLink
          v-if="!sec.wallet.error || sec.wallet.data"
          class="wallet-card__main"
          :to="ledgerLink"
          aria-label="可用余额，查看账户流水"
        >
          <div class="wallet-card__top">
            <span class="wallet-card__label">
              <Wallet :size="15" :stroke-width="1.9" aria-hidden="true" />
              可用余额
            </span>
            <span class="wallet-card__hint">可用批次合计</span>
          </div>
          <span
            v-if="sec.wallet.loading && !sec.wallet.data"
            class="wallet-card__skeleton"
            aria-label="余额加载中"
          />
          <strong v-else class="wallet-card__amount tabular">
            {{ formatCents(sec.wallet.data?.availableCents) }}
          </strong>
          <div class="wallet-card__foot">
            <span class="wallet-card__note">网页端与 API 共用</span>
            <span class="wallet-card__go">
              查看流水
              <ArrowUpRight :size="14" :stroke-width="2" aria-hidden="true" />
            </span>
          </div>
        </RouterLink>

        <div v-else class="wallet-card__main">
          <div class="wallet-card__top">
            <span class="wallet-card__label">
              <Wallet :size="15" :stroke-width="1.9" aria-hidden="true" />
              可用余额
            </span>
            <span class="wallet-card__hint">读取失败</span>
          </div>
          <strong class="wallet-card__amount wallet-card__amount--muted">—</strong>
          <div class="wallet-card__foot">
            <span class="wallet-card__note">余额暂时无法读取</span>
            <button type="button" class="wallet-card__retry" @click="loaders.wallet()">
              <RefreshCw :size="13" :stroke-width="1.9" aria-hidden="true" />
              重新加载
            </button>
          </div>
        </div>
      </section>

      <section class="quick" aria-label="近 7 日速览">
        <div class="quick__head">
          <span class="quick__title">近 7 日速览</span>
          <span class="quick__meta tabular">{{ shortDate(RANGE_FROM) }} – {{ shortDate(RANGE_TO) }}</span>
        </div>
        <div class="quick__grid">
          <RouterLink class="quick__item" :to="usageLink">
            <span class="quick__k">近 7 日消费</span>
            <strong v-if="summary" class="quick__v tabular">{{ formatCents(summary.userAmount) }}</strong>
            <span v-else-if="sec.overview.loading" class="uc-skeleton quick__skeleton" />
            <strong v-else class="quick__v tabular">—</strong>
            <span class="quick__hint">
              按用户消费
              <ArrowRight :size="12" :stroke-width="2" aria-hidden="true" />
            </span>
          </RouterLink>

          <RouterLink class="quick__item" :to="usageLink">
            <span class="quick__k">调用次数</span>
            <strong v-if="summary" class="quick__v tabular">{{ Number(summary.calls) || 0 }}</strong>
            <span v-else-if="sec.overview.loading" class="uc-skeleton quick__skeleton" />
            <strong v-else class="quick__v tabular">—</strong>
            <span class="quick__hint">
              API 与网页端
              <ArrowRight :size="12" :stroke-width="2" aria-hidden="true" />
            </span>
          </RouterLink>

          <RouterLink class="quick__item" :to="'/account/key'">
            <span class="quick__k">我的 Key</span>
            <strong v-if="!keysLoading" class="quick__v tabular">{{ keysCount ?? '—' }}</strong>
            <span v-else class="uc-skeleton quick__skeleton" />
            <span class="quick__hint">
              {{ sec.keys.error && !sec.keys.data ? '暂时无法读取' : '管理 API Key' }}
              <ArrowRight :size="12" :stroke-width="2" aria-hidden="true" />
            </span>
          </RouterLink>
        </div>
      </section>
    </div>

    <!-- 趋势 + 分模型 -->
    <div class="ov-grid ov-grid--top">
      <section class="uc-panel ov-trend">
        <div class="uc-panel__head">
          <div class="uc-panel__heading">
            <h2 class="uc-panel__title">消费趋势</h2>
            <span class="uc-panel__meta">按日 · 近 7 日</span>
          </div>
          <RouterLink class="uc-panel__link" :to="usageLink">
            全部用量
            <ArrowUpRight :size="13" :stroke-width="2" aria-hidden="true" />
          </RouterLink>
        </div>

        <div v-if="sec.overview.loading && !sec.overview.data" class="ov-trend__loading" aria-label="正在加载消费趋势">
          <span class="uc-skeleton" style="height: 258px; border-radius: 14px" />
          <div class="ov-trend__loading-row">
            <span class="uc-skeleton uc-skeleton--text" style="width: 26%" />
            <span class="uc-skeleton uc-skeleton--text" style="width: 26%" />
            <span class="uc-skeleton uc-skeleton--text" style="width: 26%" />
          </div>
        </div>

        <div v-else-if="sec.overview.error && !sec.overview.data" class="uc-state uc-state--error uc-state--compact">
          <span class="uc-state__icon"><ChartNoAxesColumnIncreasing :size="20" :stroke-width="1.8" /></span>
          <p class="uc-state__title">用量概览暂时无法加载</p>
          <p class="uc-state__desc">{{ sec.overview.error }}</p>
          <div class="uc-state__actions">
            <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="loaders.overview()">
              <RefreshCw :size="13" :stroke-width="1.9" aria-hidden="true" />
              重试
            </button>
          </div>
        </div>

        <div v-else-if="!hasUsage" class="uc-state uc-state--compact ov-trend__empty">
          <span class="uc-state__icon"><TrendingUp :size="20" :stroke-width="1.8" /></span>
          <p class="uc-state__title">近 7 日还没有调用</p>
          <p class="uc-state__desc">发起一次对话或调用 API 后，这里会按天记录你的消费与调用次数。</p>
          <div class="uc-state__actions">
            <RouterLink class="uc-btn uc-btn--soft uc-btn--sm" to="/plaza">
              去广场看看
              <ArrowRight :size="13" :stroke-width="2" aria-hidden="true" />
            </RouterLink>
          </div>
        </div>

        <template v-else>
          <div class="ov-trend__chart">
            <UsageTrendChart :days="daily" @pick="openDay" />
          </div>
          <div class="ov-trend__foot">
            <div class="tokcell">
              <span class="tokcell__k">输入 Token</span>
              <strong class="tokcell__v tabular">{{ formatTokenCount(summary?.promptTokens) }}</strong>
            </div>
            <div class="tokcell">
              <span class="tokcell__k">输出 Token</span>
              <strong class="tokcell__v tabular">{{ formatTokenCount(summary?.completionTokens) }}</strong>
            </div>
            <div class="tokcell">
              <span class="tokcell__k">Token 合计</span>
              <strong class="tokcell__v tabular">{{ formatTokenCount(summary?.totalTokens) }}</strong>
            </div>
          </div>
        </template>
      </section>

      <section class="uc-panel ov-models">
        <div class="uc-panel__head">
          <div class="uc-panel__heading">
            <h2 class="uc-panel__title">分模型消费</h2>
            <span class="uc-panel__meta">按用户消费 · 近 7 日</span>
          </div>
          <RouterLink class="uc-panel__link" :to="usageLink">
            用量明细
            <ArrowUpRight :size="13" :stroke-width="2" aria-hidden="true" />
          </RouterLink>
        </div>

        <div v-if="sec.overview.loading && !sec.overview.data" class="ov-models__loading" aria-label="正在加载分模型消费">
          <div v-for="n in 4" :key="n" class="ov-models__skeleton-row">
            <span class="uc-skeleton uc-skeleton--round" style="width: 28px; height: 28px" />
            <div class="ov-models__skeleton-copy">
              <span class="uc-skeleton uc-skeleton--text" style="width: 44%" />
              <span class="uc-skeleton uc-skeleton--text" style="width: 86%; height: 6px" />
            </div>
            <span class="uc-skeleton uc-skeleton--text" style="width: 52px" />
          </div>
        </div>

        <div v-else-if="sec.overview.error && !sec.overview.data" class="uc-state uc-state--error uc-state--compact">
          <span class="uc-state__icon"><ChartNoAxesColumnIncreasing :size="20" :stroke-width="1.8" /></span>
          <p class="uc-state__title">分模型消费暂时无法加载</p>
          <p class="uc-state__desc">{{ sec.overview.error }}</p>
          <div class="uc-state__actions">
            <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="loaders.overview()">
              <RefreshCw :size="13" :stroke-width="1.9" aria-hidden="true" />
              重试
            </button>
          </div>
        </div>

        <div v-else-if="!byModel.length" class="uc-state uc-state--compact">
          <span class="uc-state__icon"><Activity :size="20" :stroke-width="1.8" /></span>
          <p class="uc-state__title">近 7 日暂无模型消费</p>
          <p class="uc-state__desc">有了调用后，这里会按消费金额列出你使用过的模型。</p>
          <div class="uc-state__actions">
            <RouterLink class="uc-btn uc-btn--soft uc-btn--sm" to="/plaza">
              浏览模型
              <ArrowRight :size="13" :stroke-width="2" aria-hidden="true" />
            </RouterLink>
          </div>
        </div>

        <ModelSpendBars
          v-else
          :rows="byModel"
          :catalog="catalog"
          :from="RANGE_FROM"
          :to="RANGE_TO"
        />
      </section>
    </div>

    <!-- 最近流水 + 余额预警 -->
    <div class="ov-grid ov-grid--bottom">
      <section class="uc-panel ov-ledger">
        <div class="uc-panel__head">
          <div class="uc-panel__heading">
            <h2 class="uc-panel__title">最近流水</h2>
            <span class="uc-panel__meta">最新 5 笔</span>
          </div>
          <RouterLink class="uc-panel__link" :to="ledgerLink">
            全部流水
            <ArrowUpRight :size="13" :stroke-width="2" aria-hidden="true" />
          </RouterLink>
        </div>

        <div v-if="sec.ledger.loading && !sec.ledger.data" class="ov-rows-loading" aria-label="正在加载最近流水">
          <div v-for="n in 3" :key="n" class="ov-rows-loading__row">
            <span class="uc-skeleton uc-skeleton--round" style="width: 32px; height: 32px" />
            <div class="ov-rows-loading__copy">
              <span class="uc-skeleton uc-skeleton--text" style="width: 34%" />
              <span class="uc-skeleton uc-skeleton--text" style="width: 56%" />
            </div>
            <span class="uc-skeleton uc-skeleton--text" style="width: 64px" />
          </div>
        </div>

        <div v-else-if="sec.ledger.error && !sec.ledger.data" class="uc-state uc-state--error uc-state--compact">
          <span class="uc-state__icon"><ArrowDownLeft :size="20" :stroke-width="1.8" /></span>
          <p class="uc-state__title">最近流水暂时无法加载</p>
          <p class="uc-state__desc">{{ sec.ledger.error }}</p>
          <div class="uc-state__actions">
            <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="loaders.ledger()">
              <RefreshCw :size="13" :stroke-width="1.9" aria-hidden="true" />
              重试
            </button>
          </div>
        </div>

        <div v-else-if="!ledgerItems.length" class="uc-state uc-state--compact">
          <span class="uc-state__icon"><ArrowDownLeft :size="20" :stroke-width="1.8" /></span>
          <p class="uc-state__title">还没有账户流水</p>
          <p class="uc-state__desc">充值或调用模型后，余额变动会出现在这里。</p>
        </div>

        <div v-else class="ov-ledger__list">
          <RouterLink
            v-for="row in ledgerItems"
            :key="row.id"
            class="lrow"
            :to="ledgerRowLink(row)"
            :title="`查看 ${bizLabel(row.bizType)} 流水`"
          >
            <span class="lrow__icon" :class="ledgerIsIn(row) ? 'is-in' : 'is-out'" aria-hidden="true">
              <ArrowDownLeft v-if="ledgerIsIn(row)" :size="15" :stroke-width="1.9" />
              <ArrowUpRight v-else :size="15" :stroke-width="1.9" />
            </span>
            <span class="lrow__main">
              <span class="lrow__title">{{ bizLabel(row.bizType) }}</span>
              <span class="lrow__meta">
                <span class="tabular">{{ formatDateTime(row.createdAt) }}</span>
                <template v-if="row.remark">
                  <span class="lrow__dot" aria-hidden="true" />
                  <span class="lrow__remark">{{ row.remark }}</span>
                </template>
              </span>
            </span>
            <span class="lrow__right">
              <strong :class="ledgerIsIn(row) ? 'uc-amount-in' : 'uc-amount-out'">
                {{ formatSignedCents(row.changeAmount) }}
              </strong>
              <span class="lrow__bal">余额 {{ formatCents(row.balanceAfter) }}</span>
            </span>
          </RouterLink>
        </div>
      </section>

      <section class="uc-panel ov-alerts">
        <div class="uc-panel__head">
          <div class="uc-panel__heading">
            <h2 class="uc-panel__title">余额预警</h2>
            <span
              v-if="openAlertCount != null"
              class="uc-pill"
              :class="openAlertCount > 0 ? 'uc-pill--warn' : 'uc-pill--on'"
            >
              <span class="uc-pill__dot" aria-hidden="true" />
              {{ openAlertCount > 0 ? `${openAlertCount} 条待处理` : '全部已确认' }}
            </span>
          </div>
        </div>

        <div v-if="sec.alerts.loading && !sec.alerts.data" class="ov-rows-loading" aria-label="正在加载余额预警">
          <div v-for="n in 2" :key="n" class="ov-rows-loading__row">
            <span class="uc-skeleton uc-skeleton--round" style="width: 32px; height: 32px" />
            <div class="ov-rows-loading__copy">
              <span class="uc-skeleton uc-skeleton--text" style="width: 62%" />
              <span class="uc-skeleton uc-skeleton--text" style="width: 42%" />
            </div>
          </div>
        </div>

        <div v-else-if="sec.alerts.error && !sec.alerts.data" class="uc-state uc-state--error uc-state--compact">
          <span class="uc-state__icon"><TriangleAlert :size="20" :stroke-width="1.8" /></span>
          <p class="uc-state__title">余额预警暂时无法加载</p>
          <p class="uc-state__desc">{{ sec.alerts.error }}</p>
          <div class="uc-state__actions">
            <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="loaders.alerts()">
              <RefreshCw :size="13" :stroke-width="1.9" aria-hidden="true" />
              重试
            </button>
          </div>
        </div>

        <div v-else-if="!openAlerts.length" class="uc-state uc-state--compact">
          <span class="uc-state__icon ov-alerts__ok"><CircleCheck :size="20" :stroke-width="1.8" /></span>
          <p class="uc-state__title">当前没有待处理预警</p>
          <p class="uc-state__desc">可用余额低于你设置的阈值时，这里会出现提醒。</p>
        </div>

        <div v-else class="ov-alerts__list">
          <RouterLink
            v-for="row in openAlerts"
            :key="row.id"
            class="arow"
            :to="alertsOpenLink"
            title="查看待处理预警"
          >
            <span class="arow__icon" aria-hidden="true">
              <TriangleAlert :size="15" :stroke-width="1.9" />
            </span>
            <span class="arow__main">
              <span class="arow__title">
                可用 {{ formatCents(row.availableCents) }}
                <span class="arow__arrow" aria-hidden="true">→</span>
                阈值 {{ formatCents(row.thresholdCents) }}
              </span>
              <span class="arow__meta">
                <span class="tabular">{{ formatDateTime(row.createdAt) }}</span>
                <template v-if="row.remark">
                  <span class="lrow__dot" aria-hidden="true" />
                  <span class="lrow__remark">{{ row.remark }}</span>
                </template>
              </span>
            </span>
            <span class="arow__short">{{ shortfallLabel(row) }}</span>
          </RouterLink>
        </div>

        <div class="ov-alerts__foot">
          <RouterLink class="ov-alerts__setting" :to="alertSettingLink">
            <Settings2 :size="13" :stroke-width="1.9" aria-hidden="true" />
            预警设置
          </RouterLink>
          <RouterLink class="uc-panel__link" :to="alertsLink">
            预警记录
            <ArrowUpRight :size="13" :stroke-width="2" aria-hidden="true" />
          </RouterLink>
        </div>
      </section>
    </div>

    <!-- 联调充值抽屉 -->
    <ConsoleDrawer
      :open="rechargeOpen"
      eyebrow="联调工具"
      title="联调充值"
      size="sm"
      @close="closeRecharge"
    >
      <div class="rc">
        <div class="rc__note">
          <span class="rc__note-icon" aria-hidden="true">
            <FlaskConical :size="18" :stroke-width="1.8" />
          </span>
          <div>
            <strong>假充值 · 仅用于联调</strong>
            <p>调用真实 recharge-mock 接口，入账金额会立即计入可用余额（永久有效）。</p>
          </div>
        </div>

        <div class="uc-field">
          <label class="uc-label" for="ov-recharge-amount">充值金额（元）</label>
          <input
            id="ov-recharge-amount"
            v-model="rechargeYuan"
            class="uc-input rc__input"
            type="number"
            inputmode="decimal"
            min="0.01"
            step="0.01"
            autocomplete="off"
            placeholder="例如 10"
            @keyup.enter="onRecharge"
          >
        </div>

        <div class="rc__quick">
          <button
            v-for="amt in rechargeQuick"
            :key="amt"
            type="button"
            class="uc-btn uc-btn--sm"
            :class="Number(rechargeYuan) === Number(amt) ? 'uc-btn--soft' : 'uc-btn--ghost'"
            @click="rechargeYuan = amt"
          >
            {{ amt }} 元
          </button>
        </div>

        <p v-if="rechargeError" class="uc-notice uc-notice--err rc__error" role="alert">
          <Info :size="15" :stroke-width="1.9" aria-hidden="true" />
          <span>{{ rechargeError }}</span>
        </p>

        <p class="uc-help">
          这不是真实支付。充值后的余额可在「账户流水」中看到对应的 RECHARGE_MOCK 记录。
        </p>
      </div>

      <template #footer>
        <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" :disabled="recharging" @click="closeRecharge">
          取消
        </button>
        <button type="button" class="uc-btn uc-btn--primary uc-btn--sm" :disabled="recharging" @click="onRecharge">
          <FlaskConical :size="14" :stroke-width="1.9" aria-hidden="true" />
          {{ recharging ? '入账中…' : '确认充值' }}
        </button>
      </template>
    </ConsoleDrawer>
  </section>
</template>

<style scoped>
.ov {
  padding-bottom: 8px;
}

.ov-notice {
  margin-bottom: 14px;
}

/* ---------------- Hero: wallet + quick stats ---------------- */
.ov-hero {
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(0, 0.92fr);
  gap: 16px;
  margin-bottom: 16px;
}

.wallet-card {
  position: relative;
  min-width: 0;
  min-height: 198px;
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 22px;
  background:
    radial-gradient(120% 150% at 100% 0%, rgba(59, 130, 246, 0.5), transparent 56%),
    radial-gradient(85% 120% at 0% 100%, rgba(34, 211, 238, 0.15), transparent 62%),
    linear-gradient(140deg, #0c2145 0%, #0f2c5b 56%, #123c7c 100%);
  box-shadow: 0 26px 46px -30px rgba(9, 35, 80, 0.8), inset 0 1px 0 rgba(255, 255, 255, 0.12);
  color: #ffffff;
  isolation: isolate;
}

.wallet-card::before {
  content: '';
  position: absolute;
  inset: 0;
  z-index: 0;
  background-image: repeating-linear-gradient(118deg, rgba(147, 197, 253, 0.14) 0 1px, transparent 1px 13px);
  mask-image: linear-gradient(90deg, transparent 32%, #000 100%);
  -webkit-mask-image: linear-gradient(90deg, transparent 32%, #000 100%);
  pointer-events: none;
}

.wallet-card::after {
  content: '';
  position: absolute;
  top: -140px;
  right: -90px;
  z-index: 0;
  width: 280px;
  height: 280px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(96, 165, 250, 0.5) 0%, rgba(96, 165, 250, 0) 66%);
  pointer-events: none;
}

.wallet-card__main {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 198px;
  padding: 20px 24px 18px;
  color: inherit;
  text-decoration: none;
}

.wallet-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.wallet-card__label {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  color: rgba(226, 238, 255, 0.84);
  font-size: 12.5px;
  font-weight: 650;
  letter-spacing: 0.02em;
  line-height: 1.4;
}

.wallet-card__label svg {
  color: #a5ceff;
}

.wallet-card__hint {
  padding: 3px 8px;
  border: 1px solid rgba(255, 255, 255, 0.13);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.07);
  color: #b9d4f8;
  font-size: 11px;
  font-weight: 600;
  line-height: 1.4;
  white-space: nowrap;
}

.wallet-card__amount {
  display: block;
  margin-top: 14px;
  color: #ffffff;
  font-family: var(--zs-font-mono);
  font-size: clamp(2rem, 1.45rem + 1.9vw, 2.72rem);
  font-weight: 700;
  letter-spacing: -0.045em;
  line-height: 1.12;
  text-shadow: 0 6px 24px rgba(7, 25, 60, 0.35);
  overflow-wrap: anywhere;
}

.wallet-card__amount--muted {
  color: rgba(226, 238, 255, 0.55);
}

.wallet-card__skeleton {
  display: block;
  width: 58%;
  height: 46px;
  margin-top: 16px;
  border-radius: 12px;
  background: linear-gradient(90deg, rgba(255, 255, 255, 0.09) 25%, rgba(255, 255, 255, 0.2) 37%, rgba(255, 255, 255, 0.09) 63%);
  background-size: 400% 100%;
  animation: ov-shimmer 1.5s ease infinite;
}

.wallet-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 12px;
  margin-top: auto;
  padding-top: 14px;
}

.wallet-card__note {
  color: rgba(203, 224, 252, 0.68);
  font-size: 11.5px;
  line-height: 1.4;
}

.wallet-card__go {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #e2efff;
  font-size: 12px;
  font-weight: 650;
  line-height: 1.4;
}

.wallet-card__go svg {
  transition: transform 0.16s ease;
}

.wallet-card:hover .wallet-card__go svg {
  transform: translate(2px, -2px);
}

.wallet-card__retry {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 9px;
  border: 1px solid rgba(255, 255, 255, 0.24);
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.08);
  color: #f0f6ff;
  font: inherit;
  font-size: 11.5px;
  font-weight: 650;
  cursor: pointer;
}

.wallet-card__retry:hover {
  background: rgba(255, 255, 255, 0.16);
}

.quick {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 198px;
  padding: 18px 20px 16px;
  border: 1px solid rgba(15, 23, 42, 0.075);
  border-radius: 22px;
  background:
    radial-gradient(105% 120% at 100% 0%, rgba(219, 234, 254, 0.55), transparent 60%),
    #ffffff;
  box-shadow: 0 1px 2px rgba(9, 19, 38, 0.02), 0 22px 44px -34px rgba(26, 63, 120, 0.28);
}

.quick__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px 12px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}

.quick__title {
  color: #274565;
  font-size: 13px;
  font-weight: 750;
  letter-spacing: 0.01em;
  line-height: 1.4;
}

.quick__meta {
  color: #5b7089;
  font-family: var(--zs-font-mono);
  font-size: 11px;
  line-height: 1.4;
}

.quick__grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  align-items: stretch;
  flex: 1;
  margin: 0 -10px;
}

.quick__item {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 5px;
  min-width: 0;
  padding: 8px 12px 8px 14px;
  border-radius: 12px;
  color: inherit;
  text-decoration: none;
  transition: background 0.16s ease;
}

.quick__item + .quick__item::before {
  content: '';
  position: absolute;
  top: 14px;
  bottom: 14px;
  left: 0;
  width: 1px;
  background: rgba(15, 23, 42, 0.06);
}

.quick__item:hover {
  background: #f5faff;
}

.quick__k {
  color: #536b86;
  font-size: 11.5px;
  line-height: 1.4;
}

.quick__v {
  color: #0c2b56;
  font-family: var(--zs-font-mono);
  font-size: clamp(1.16rem, 1rem + 0.5vw, 1.5rem);
  font-weight: 700;
  letter-spacing: -0.03em;
  line-height: 1.3;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.quick__item:hover .quick__v {
  color: #1d4ed8;
}

.quick__hint {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  color: #5f748e;
  font-size: 11px;
  line-height: 1.4;
  white-space: nowrap;
}

.quick__hint svg {
  transition: transform 0.16s ease;
}

.quick__item:hover .quick__hint {
  color: #2563eb;
}

.quick__item:hover .quick__hint svg {
  transform: translateX(2px);
}

.quick__skeleton {
  width: 74%;
  height: 24px;
  margin: 2px 0;
}

/* ---------------- Grid panels ---------------- */
.ov-grid {
  display: grid;
  gap: 16px;
  margin-bottom: 16px;
}

.ov-grid--top {
  grid-template-columns: minmax(0, 1.42fr) minmax(0, 1fr);
}

.ov-grid--bottom {
  grid-template-columns: minmax(0, 1.32fr) minmax(0, 1fr);
}

.ov-trend {
  display: flex;
  flex-direction: column;
}

.ov-trend__chart {
  flex: 1;
  display: flex;
  align-items: center;
  padding: 2px 0 6px;
}

.ov-trend__chart > * {
  width: 100%;
}

.ov-trend__foot {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-top: 10px;
  padding-top: 12px;
  border-top: 1px dashed rgba(15, 23, 42, 0.09);
}

.tokcell {
  min-width: 0;
}

.tokcell__k {
  display: block;
  margin-bottom: 3px;
  color: #5b7089;
  font-size: 11px;
  line-height: 1.4;
}

.tokcell__v {
  display: block;
  color: #1c3c62;
  font-family: var(--zs-font-mono);
  font-size: 13px;
  font-weight: 650;
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ov-trend__loading {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.ov-trend__loading-row {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.ov-trend__empty {
  flex: 1;
  min-height: 252px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.ov-models__loading {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 6px 0 2px;
}

.ov-models__skeleton-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.ov-models__skeleton-copy {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.ov-rows-loading {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 4px 0 2px;
}

.ov-rows-loading__row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.ov-rows-loading__copy {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 7px;
}

/* ---------------- Recent ledger rows ---------------- */
.ov-ledger__list,
.ov-alerts__list {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0 -8px 8px;
}

.lrow,
.arow {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  padding: 9px 8px;
  border-radius: 12px;
  color: inherit;
  text-decoration: none;
  transition: background 0.15s ease;
}

.lrow:hover,
.arow:hover {
  background: #f4f9ff;
}

.lrow__icon,
.arow__icon {
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 32px;
  height: 32px;
  border-radius: 10px;
}

.lrow__icon.is-in {
  background: #e9f8f2;
  color: #059669;
}

.lrow__icon.is-out {
  background: #edf4fd;
  color: #3d6db3;
}

.lrow__main,
.arow__main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.lrow__title,
.arow__title {
  color: #173456;
  font-size: 12.5px;
  font-weight: 650;
  line-height: 1.4;
  overflow-wrap: anywhere;
}

.lrow__meta,
.arow__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 2px 5px;
  min-width: 0;
  color: #5b7089;
  font-size: 11px;
  line-height: 1.45;
}

.lrow__dot {
  flex: none;
  width: 2px;
  height: 2px;
  border-radius: 50%;
  background: #b3c1d2;
}

.lrow__remark {
  overflow: hidden;
  max-width: 190px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.lrow__right {
  flex: none;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
  font-size: 12.5px;
  line-height: 1.4;
  white-space: nowrap;
}

.lrow__right strong {
  font-size: 12.5px;
  font-weight: 700;
}

.lrow__bal {
  color: #5b7089;
  font-size: 11px;
}

/* ---------------- Alerts ---------------- */
.ov-alerts {
  display: flex;
  flex-direction: column;
}

.ov-alerts__ok {
  background: #e9f8f2;
  color: #059669;
}

.arow__icon {
  background: #fff4e4;
  color: #c2740b;
}

.arow__arrow {
  margin: 0 2px;
  color: #9fb2c8;
}

.arow__short {
  flex: none;
  padding: 3px 8px;
  border-radius: 999px;
  background: #fff4e4;
  color: #a85a08;
  font-family: var(--zs-font-mono);
  font-size: 11px;
  font-weight: 650;
  line-height: 1.5;
  white-space: nowrap;
}

.ov-alerts__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 12px;
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px dashed rgba(15, 23, 42, 0.09);
}

.ov-alerts__setting {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 2px;
  border-radius: 6px;
  color: #536b86;
  font-size: 12px;
  font-weight: 600;
  line-height: 1.4;
  text-decoration: none;
}

.ov-alerts__setting:hover {
  color: #1d4ed8;
}

/* ---------------- Recharge drawer ---------------- */
.rc {
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.rc__note {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  padding: 13px 14px;
  border: 1px solid rgba(37, 99, 235, 0.12);
  border-radius: 14px;
  background:
    radial-gradient(90% 160% at 100% 0%, rgba(219, 234, 254, 0.65), transparent 64%),
    linear-gradient(180deg, #fbfdff 0%, #f5faff 100%);
}

.rc__note-icon {
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: #e3efff;
  color: #2563eb;
}

.rc__note strong {
  display: block;
  color: #173456;
  font-size: 13px;
  font-weight: 700;
  line-height: 1.45;
}

.rc__note p {
  margin: 3px 0 0;
  color: #566d88;
  font-size: 12px;
  line-height: 1.6;
}

.rc__input {
  height: 44px;
  font-family: var(--zs-font-mono);
  font-size: 1.05rem;
  font-weight: 650;
}

.rc__quick {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
}

.rc__error {
  margin: 0;
}

@keyframes ov-shimmer {
  0% {
    background-position: 100% 50%;
  }
  100% {
    background-position: 0 50%;
  }
}

@media (max-width: 1180px) {
  .ov-grid--top,
  .ov-grid--bottom {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 960px) {
  .ov-hero {
    grid-template-columns: minmax(0, 1fr);
  }

  .quick {
    min-height: 0;
  }

  .quick__grid {
    margin-top: 2px;
  }
}

@media (max-width: 640px) {
  .wallet-card,
  .wallet-card__main {
    min-height: 178px;
  }

  .wallet-card__main {
    padding: 17px 18px 15px;
  }

  .quick {
    padding: 15px 14px 12px;
    border-radius: 18px;
  }

  .wallet-card {
    border-radius: 18px;
  }

  .quick__grid {
    margin: 0 -7px;
  }

  .quick__item {
    padding: 7px 8px 7px 10px;
    gap: 4px;
  }

  .quick__v {
    font-size: 1.08rem;
  }

  .quick__hint {
    font-size: 11px;
    white-space: normal;
  }

  .lrow__remark {
    max-width: 120px;
  }

  .arow {
    align-items: flex-start;
  }

  .arow__short {
    margin-top: 1px;
  }

  .arow__title {
    font-size: 12px;
  }
}

@media (max-width: 380px) {
  .quick__hint svg {
    display: none;
  }

  .wallet-card__hint {
    display: none;
  }
}

@media (prefers-reduced-motion: reduce) {
  .wallet-card__skeleton {
    animation: none;
  }
}
</style>
