<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { queryAdminLedger } from '../../api/bill.js'
import { fmtSignedYuan } from '../../utils/format.js'
import { rangeLabel } from '../../utils/filterRange.js'
import PageHeader from '../../components/PageHeader.vue'
import AppIcon from '../../components/AppIcon.vue'
import AdminUserPicker from '../../components/AdminUserPicker.vue'
import DateRangePicker from '../../components/DateRangePicker.vue'
import FilterChips from '../../components/FilterChips.vue'
import LedgerDetailDrawer from '../../components/bill/LedgerDetailDrawer.vue'
import {
  bizLabel,
  countText,
  directionLabel,
  errorMessage,
  formatDateTime,
  formatMoney,
  isRechargeBiz,
  nonNegativeIntText,
  normalizeDateRange,
  pageFromQuery,
  positiveIntText,
  qv,
} from '../../components/bill/billMeta.js'

const PAGE_SIZE = 20
const route = useRoute()
const router = useRouter()

const DIRECTION_OPTIONS = [
  { value: '', label: '全部' },
  { value: 'IN', label: '入账' },
  { value: 'OUT', label: '出账' },
]

const MORE_WIDTH = 'min(352px, calc(100vw - 24px))'

const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const total = ref(0)
const summary = ref(null)
const bizTypes = ref([])
const bizKeyword = ref('')
const selectedId = ref(null)
const moreOpen = ref(false)
const amountDraft = reactive({ min: '', max: '' })
const amountError = ref('')

let reqSeq = 0

function filterFromQuery(query) {
  const range = normalizeDateRange(query.from, query.to)
  const rawDirection = qv(query.direction).trim().toUpperCase()
  const rawBizType = qv(query.bizType).trim()
  let minAmount = nonNegativeIntText(query.minAmount)
  let maxAmount = nonNegativeIntText(query.maxAmount)
  if (minAmount !== '' && maxAmount !== '' && Number(minAmount) > Number(maxAmount)) {
    minAmount = ''
    maxAmount = ''
  }
  return {
    userId: positiveIntText(query.userId),
    bizType: rawBizType.toUpperCase() === 'ALL' ? '' : rawBizType,
    direction: rawDirection === 'IN' || rawDirection === 'OUT' ? rawDirection : '',
    from: range.from,
    to: range.to,
    minAmount,
    maxAmount,
    page: pageFromQuery(query.page),
  }
}

function queryOf(f) {
  const query = {}
  if (f.userId) query.userId = f.userId
  if (f.bizType) query.bizType = f.bizType
  if (f.direction) query.direction = f.direction
  if (f.from && f.to) {
    query.from = f.from
    query.to = f.to
  }
  if (f.minAmount !== '') query.minAmount = f.minAmount
  if (f.maxAmount !== '') query.maxAmount = f.maxAmount
  if (f.page > 1) query.page = String(f.page)
  return query
}

const filter = reactive(filterFromQuery(route.query))

function sameAsRoute(query) {
  const current = route.query
  const qKeys = Object.keys(query)
  const cKeys = Object.keys(current)
  if (qKeys.length !== cKeys.length) return false
  return qKeys.every((key) => current[key] !== undefined && qv(current[key]) === String(query[key]))
}

/** 所有筛选、分页变更统一写回 URL；route watcher 是唯一的取数入口。 */
function commit(patch) {
  const next = { ...filter, ...patch }
  if (!('page' in patch)) next.page = 1
  const query = queryOf(next)
  if (sameAsRoute(query)) return false
  router.replace({ path: route.path, query }).catch(() => {})
  return true
}

const routeKey = computed(() => ['userId', 'bizType', 'direction', 'from', 'to', 'minAmount', 'maxAmount', 'page']
  .map((key) => `${key}=${qv(route.query[key])}`)
  .join('&'))

watch(
  routeKey,
  () => {
    Object.assign(filter, filterFromQuery(route.query))
    loadLedger(true)
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  reqSeq += 1
})

async function loadLedger(showLoading = true) {
  const ticket = ++reqSeq
  if (showLoading) loading.value = true
  loadError.value = ''
  try {
    const params = { page: filter.page, pageSize: PAGE_SIZE }
    if (filter.userId) params.userId = filter.userId
    if (filter.bizType) params.bizType = filter.bizType
    if (filter.direction) params.direction = filter.direction
    if (filter.from && filter.to) {
      params.from = filter.from
      params.to = filter.to
    }
    if (filter.minAmount !== '') params.minAmount = filter.minAmount
    if (filter.maxAmount !== '') params.maxAmount = filter.maxAmount

    const data = (await queryAdminLedger(params)) || {}
    if (ticket !== reqSeq) return

    const items = Array.isArray(data.items) ? data.items : []
    rows.value = items
    total.value = Number(data.total) || 0
    summary.value = data.summary || null
    bizTypes.value = Array.isArray(data.bizTypes) ? data.bizTypes : []
    if (selectedId.value != null && !items.some((row) => row.id === selectedId.value)) selectedId.value = null

    // 删除/翻页后当前页可能越界：按后端 total 回到最后一页；空结果收回第 1 页。
    if (!items.length && filter.page > 1) {
      if (total.value > 0) {
        const lastPage = Math.max(1, Math.ceil(total.value / PAGE_SIZE))
        if (lastPage !== filter.page) {
          commit({ page: lastPage })
          return
        }
      } else {
        commit({ page: 1 })
      }
    }
  } catch (e) {
    if (ticket !== reqSeq) return
    rows.value = []
    total.value = 0
    summary.value = null
    loadError.value = errorMessage(e, '加载账本流水失败')
    ElMessage.error(loadError.value)
  } finally {
    if (ticket === reqSeq) loading.value = false
  }
}

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))
const selectedRow = computed(() => rows.value.find((row) => row.id === selectedId.value) || null)
const activeMoreCount = computed(() => (filter.minAmount !== '' ? 1 : 0) + (filter.maxAmount !== '' ? 1 : 0))

const metaText = computed(() => {
  if (loadError.value) return '加载失败 · 可重试'
  if (!summary.value) return '正在加载账本流水…'
  return `当前筛选共 ${countText(total.value)} 笔 · 全量汇总不受分页影响`
})

const bizOptions = computed(() => {
  const list = (bizTypes.value || [])
    .map((item) => ({
      value: String(item?.value ?? ''),
      count: item?.count != null && Number.isFinite(Number(item.count)) ? Number(item.count) : null,
    }))
    .filter((item) => item.value)
  if (filter.bizType && !list.some((item) => item.value === filter.bizType)) {
    list.unshift({ value: filter.bizType, count: null, missing: true })
  }
  return list
})

const shownBizOptions = computed(() => {
  const keyword = bizKeyword.value.trim().toLowerCase()
  if (!keyword) return bizOptions.value
  return bizOptions.value.filter((item) => (
    bizLabel(item.value).toLowerCase().includes(keyword)
    || item.value.toLowerCase().includes(keyword)
  ))
})

const chips = computed(() => {
  const list = []
  if (filter.userId) list.push({ key: 'userId', label: `用户 #${filter.userId}` })
  if (filter.bizType) list.push({ key: 'bizType', label: `业务：${bizLabel(filter.bizType)}` })
  if (filter.direction) list.push({ key: 'direction', label: `方向：${directionLabel(filter.direction)}` })
  if (filter.from && filter.to) list.push({ key: 'range', label: `时间：${rangeLabel(filter.from, filter.to)}` })
  if (filter.minAmount !== '') list.push({ key: 'minAmount', label: `变动 ≥ ${formatMoney(filter.minAmount)}` })
  if (filter.maxAmount !== '') list.push({ key: 'maxAmount', label: `变动 ≤ ${formatMoney(filter.maxAmount)}` })
  return list
})

const hasActiveFilter = computed(() => chips.value.length > 0)

function onRangeChange(range) {
  const from = String(range?.from || '')
  const to = String(range?.to || '')
  if (from && to && from > to) {
    ElMessage.warning('开始日期不能晚于结束日期')
    return
  }
  commit({ from, to })
}

function onBizTypeChange(value) {
  const next = value == null ? '' : String(value)
  if (next === filter.bizType) return
  commit({ bizType: next })
}

function onBizFilter(query) {
  bizKeyword.value = String(query || '')
}

function onBizVisible(visible) {
  if (!visible) bizKeyword.value = ''
}

function onDirectionClick(value) {
  if (filter.direction === value) return
  commit({ direction: value })
}

function onUserPick(value) {
  const next = value == null || value === '' ? '' : String(value)
  if (next === filter.userId) return
  commit({ userId: next })
}

function onPageChange(page) {
  const next = Number(page)
  if (!Number.isFinite(next) || next < 1 || next === filter.page) return
  commit({ page: next })
}

function removeChip(key) {
  if (key === 'userId') commit({ userId: '' })
  else if (key === 'bizType') commit({ bizType: '' })
  else if (key === 'direction') commit({ direction: '' })
  else if (key === 'range') commit({ from: '', to: '' })
  else if (key === 'minAmount') commit({ minAmount: '' })
  else if (key === 'maxAmount') commit({ maxAmount: '' })
}

function clearAll() {
  commit({
    userId: '',
    bizType: '',
    direction: '',
    from: '',
    to: '',
    minAmount: '',
    maxAmount: '',
  })
}

/* ---------- 金额范围（元 ⇄ 分） ---------- */
function centsToYuanInput(cents) {
  if (cents === '' || cents == null) return ''
  const n = Number(cents)
  if (!Number.isFinite(n)) return ''
  if (n % 100 === 0) return String(n / 100)
  return (n / 100).toFixed(2).replace(/0$/, '')
}

function syncAmountDraft() {
  amountDraft.min = centsToYuanInput(filter.minAmount)
  amountDraft.max = centsToYuanInput(filter.maxAmount)
  amountError.value = ''
}

function parseYuan(raw) {
  const text = String(raw ?? '').trim().replace(/,/g, '')
  if (text === '') return { empty: true }
  if (!/^(?:\d+(?:\.\d{0,2})?|\.\d{1,2})$/.test(text)) return { error: '请输入最多两位小数的金额' }
  const n = Number(text)
  if (!Number.isFinite(n) || n < 0) return { error: '金额不能为负数' }
  const cents = Math.round(n * 100)
  if (!Number.isSafeInteger(cents)) return { error: '金额过大' }
  return { cents }
}

function applyAmounts() {
  const min = parseYuan(amountDraft.min)
  const max = parseYuan(amountDraft.max)
  if (min.error) {
    amountError.value = `最小金额：${min.error}`
    return
  }
  if (max.error) {
    amountError.value = `最大金额：${max.error}`
    return
  }
  if (!min.empty && !max.empty && min.cents > max.cents) {
    amountError.value = '最小金额不能大于最大金额'
    return
  }
  amountError.value = ''
  const minAmount = min.empty ? '' : String(min.cents)
  const maxAmount = max.empty ? '' : String(max.cents)
  const same = minAmount === filter.minAmount && maxAmount === filter.maxAmount
  moreOpen.value = false
  if (same) return
  commit({ minAmount, maxAmount })
}

function clearAmounts() {
  amountDraft.min = ''
  amountDraft.max = ''
  amountError.value = ''
  if (filter.minAmount === '' && filter.maxAmount === '') return
  commit({ minAmount: '', maxAmount: '' })
}

watch(moreOpen, (open) => {
  if (open) syncAmountDraft()
})

/* ---------- 表格/卡片展示 ---------- */
function userLabel(row) {
  if (!row) return '—'
  if (row.nickname) return row.nickname
  return row.userId != null ? `用户 #${row.userId}` : '—'
}

function changeClass(amount) {
  const n = Number(amount)
  if (n > 0) return 'money-plus'
  if (n < 0) return 'money-minus'
  return 'muted-soft'
}

function dirWord(amount) {
  const n = Number(amount)
  if (n > 0) return '入账'
  if (n < 0) return '出账'
  return '无变动'
}

function relationItems(row) {
  const list = []
  const type = String(row?.bizType || '').toUpperCase()
  if (row?.usageId != null) {
    list.push({
      key: 'usage',
      kind: 'link',
      label: `调用 #${row.usageId}`,
      to: { path: '/user/usage', query: { usageId: String(row.usageId) } },
    })
  } else if (type === 'USAGE') {
    list.push({
      key: 'usage',
      kind: 'missing',
      label: '调用未匹配',
      title: row?.bizId ? `requestId ${row.bizId}` : '',
    })
  }
  if (row?.batchId != null) list.push({ key: 'batch', kind: 'text', label: `批次 #${row.batchId}` })
  if (
    row?.bizId
    && String(row.bizId) !== String(row.batchId ?? '')
    && type !== 'USAGE'
    && !(row.userId != null && String(row.bizId) === String(row.userId))
  ) {
    list.push({
      key: 'biz',
      kind: 'text',
      label: isRechargeBiz(type) ? `支付单 ${row.bizId}` : `业务单 ${row.bizId}`,
      title: String(row.bizId),
      mono: true,
    })
  }
  return list
}

function rowAria(row) {
  return `查看 ${userLabel(row)} 的账务流水：${bizLabel(row.bizType)}，${fmtSignedYuan(row.changeAmount)}，变动后余额 ${formatMoney(row.balanceAfter)}。`
}

function openRow(row) {
  selectedId.value = row.id
}

function closeDrawer() {
  selectedId.value = null
}

function onRowKeydown(row, event) {
  if (event.target !== event.currentTarget) return
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    openRow(row)
  }
}

function userTo(row) {
  return { path: '/user/clients', query: { userId: String(row.userId) } }
}
</script>

<template>
  <div class="page ledger-page">
    <PageHeader title="账户流水" :meta="metaText">
      <el-button :disabled="loading" @click="loadLedger(true)">
        <AppIcon name="refresh" :size="14" style="margin-right: 5px" />刷新
      </el-button>
    </PageHeader>

    <div
      v-if="summary && !loadError"
      class="statline statline--bordered ledger-stats"
      role="group"
      aria-label="当前筛选全量汇总，不受分页影响"
    >
      <div class="statline__item">
        <span class="statline__label">入账合计</span>
        <span class="statline__value num">{{ formatMoney(summary.inCents) }}</span>
      </div>
      <div class="statline__item">
        <span class="statline__label">出账合计</span>
        <span class="statline__value num">{{ formatMoney(summary.outCents) }}</span>
      </div>
      <div class="statline__item">
        <span class="statline__label">净变动</span>
        <span class="statline__value num" :class="{ 'is-red': Number(summary.netCents) < 0 }">{{ fmtSignedYuan(summary.netCents) }}</span>
      </div>
      <div class="statline__item">
        <span class="statline__label">明细笔数</span>
        <span class="statline__value num">{{ countText(summary.count) }}<small class="unit">笔</small></span>
      </div>
    </div>

    <div class="toolbar toolbar--filters ledger-toolbar">
      <DateRangePicker :from="filter.from" :to="filter.to" @change="onRangeChange" />

      <el-select
        class="biz-select"
        :model-value="filter.bizType"
        filterable
        clearable
        placeholder="全部业务类型"
        aria-label="按业务类型筛选"
        :filter-method="onBizFilter"
        @update:model-value="onBizTypeChange"
        @visible-change="onBizVisible"
      >
        <el-option v-for="opt in shownBizOptions" :key="opt.value" :label="bizLabel(opt.value)" :value="opt.value">
          <span class="biz-opt">
            <span class="biz-opt__name">{{ bizLabel(opt.value) }}</span>
            <span class="biz-opt__meta">
              <span class="mono">{{ opt.value }}</span>
              <template v-if="opt.count != null"> · {{ opt.count }} 笔</template>
              <template v-else-if="opt.missing"> · 当前筛选</template>
            </span>
          </span>
        </el-option>
      </el-select>

      <div class="seg" role="group" aria-label="收支方向">
        <button
          v-for="opt in DIRECTION_OPTIONS"
          :key="opt.value || 'all'"
          type="button"
          class="seg-btn"
          :class="{ 'is-active': filter.direction === opt.value }"
          :aria-pressed="filter.direction === opt.value"
          @click="onDirectionClick(opt.value)"
        >{{ opt.label }}</button>
      </div>

      <AdminUserPicker
        :model-value="filter.userId"
        placeholder="按昵称 / 手机号 / 用户 ID 选人"
        aria-label="按用户筛选"
        @update:model-value="onUserPick"
      />

      <el-popover
        v-model:visible="moreOpen"
        trigger="click"
        placement="bottom-start"
        :width="MORE_WIDTH"
      >
        <template #reference>
          <button
            type="button"
            class="more-btn"
            :class="{ 'is-active': activeMoreCount > 0 }"
            :aria-label="activeMoreCount > 0 ? `更多筛选（金额已设置 ${activeMoreCount} 项）` : '更多筛选'"
            :aria-expanded="moreOpen"
            aria-haspopup="dialog"
            @keydown.esc="moreOpen = false"
          >
            <AppIcon name="sliders" :size="14" />
            <span>更多筛选</span>
            <span v-if="activeMoreCount" class="more-btn__n num">{{ activeMoreCount }}</span>
          </button>
        </template>

        <div class="more-panel" @keydown.esc="moreOpen = false">
          <p class="more-panel__title">变动金额范围（元）</p>
          <div class="amount-range">
            <label class="amount-field">
              <span class="amount-field__k">最小</span>
              <input
                v-model="amountDraft.min"
                type="text"
                inputmode="decimal"
                autocomplete="off"
                placeholder="0.00"
                aria-label="最小变动金额（元）"
                @input="amountError = ''"
                @keyup.enter="applyAmounts"
              >
            </label>
            <span class="amount-sep" aria-hidden="true">至</span>
            <label class="amount-field">
              <span class="amount-field__k">最大</span>
              <input
                v-model="amountDraft.max"
                type="text"
                inputmode="decimal"
                autocomplete="off"
                placeholder="不限"
                aria-label="最大变动金额（元）"
                @input="amountError = ''"
                @keyup.enter="applyAmounts"
              >
            </label>
          </div>
          <p class="more-hint">按变动金额的绝对值筛选；输入元，应用时换算为分。</p>
          <p v-if="amountError" class="more-error" role="alert">{{ amountError }}</p>
          <div class="more-foot">
            <button
              type="button"
              class="more-link"
              :disabled="activeMoreCount === 0 && amountDraft.min === '' && amountDraft.max === ''"
              @click="clearAmounts"
            >清除金额</button>
            <button type="button" class="more-apply" @click="applyAmounts">应用</button>
          </div>
        </div>
      </el-popover>
    </div>

    <FilterChips v-if="chips.length" :chips="chips" @remove="removeChip" @clear="clearAll" />

    <div
      class="sheet ledger-sheet"
      v-loading="loading"
      element-loading-text="加载中…"
      element-loading-background="rgba(255, 255, 255, 0.72)"
    >
      <div v-if="loadError" class="load-error" role="alert">
        <AppIcon name="info" :size="17" />
        <div class="load-error__copy">
          <b>账本流水加载失败</b>
          <span>{{ loadError }}</span>
        </div>
        <el-button size="small" @click="loadLedger(true)">重试</el-button>
      </div>

      <template v-else>
        <template v-if="rows.length">
          <div class="sheet__scroll bill-table-wrap">
            <table class="btable ledger-table">
              <colgroup>
                <col style="width: 132px" />
                <col style="width: 118px" />
                <col style="width: 138px" />
                <col style="width: 104px" />
                <col style="width: 104px" />
                <col />
                <col style="width: 132px" />
              </colgroup>
              <thead>
                <tr>
                  <th class="left-pad">时间</th>
                  <th>用户</th>
                  <th>业务类型</th>
                  <th class="right">变动</th>
                  <th class="right">变动后余额</th>
                  <th>备注</th>
                  <th>关联</th>
                </tr>
              </thead>
              <tbody>
                <tr
                  v-for="row in rows"
                  :key="row.id"
                  class="clickable"
                  :class="{ 'is-selected': selectedId === row.id }"
                  tabindex="0"
                  :aria-label="rowAria(row)"
                  @click="openRow(row)"
                  @keydown="onRowKeydown(row, $event)"
                >
                  <td class="num bill-time" :title="String(row.createdAt || '')">{{ formatDateTime(row.createdAt) }}</td>
                  <td>
                    <RouterLink class="link-user" :to="userTo(row)" title="打开用户详情" @click.stop>
                      <b>{{ userLabel(row) }}</b>
                      <span>#{{ row.userId }}</span>
                    </RouterLink>
                  </td>
                  <td>
                    <span class="biz-name" :title="bizLabel(row.bizType)">{{ bizLabel(row.bizType) }}</span>
                    <span class="biz-code mono" :title="row.bizType || ''">{{ row.bizType || '—' }}</span>
                  </td>
                  <td class="right">
                    <span class="change num" :class="changeClass(row.changeAmount)">{{ fmtSignedYuan(row.changeAmount) }}</span>
                    <span class="change-dir">{{ dirWord(row.changeAmount) }}</span>
                  </td>
                  <td class="right num balance">{{ formatMoney(row.balanceAfter) }}</td>
                  <td><span class="remark-text" :title="row.remark || ''">{{ row.remark || '—' }}</span></td>
                  <td>
                    <div class="rel-cell">
                      <template v-for="item in relationItems(row)" :key="item.key">
                        <RouterLink
                          v-if="item.kind === 'link'"
                          class="rel-link"
                          :to="item.to"
                          :title="item.label"
                          @click.stop
                        >{{ item.label }}</RouterLink>
                        <span v-else-if="item.kind === 'missing'" class="rel-missing" :title="item.title">{{ item.label }}</span>
                        <span v-else class="rel-text" :class="{ mono: item.mono }" :title="item.title">{{ item.label }}</span>
                      </template>
                      <span v-if="!relationItems(row).length" class="muted-soft">—</span>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>

          <div class="bill-cards">
            <article
              v-for="row in rows"
              :key="row.id"
              class="bill-card"
              :class="{ 'is-selected': selectedId === row.id }"
              tabindex="0"
              :aria-label="rowAria(row)"
              @click="openRow(row)"
              @keydown="onRowKeydown(row, $event)"
            >
              <header class="bill-card__head">
                <span class="bill-card__time num">{{ formatDateTime(row.createdAt) }}</span>
                <span class="bill-card__change num" :class="changeClass(row.changeAmount)">{{ fmtSignedYuan(row.changeAmount) }}</span>
              </header>
              <div class="bill-card__user">
                <RouterLink class="link-user" :to="userTo(row)" @click.stop>
                  <b>{{ userLabel(row) }}</b>
                  <span>#{{ row.userId }}</span>
                </RouterLink>
                <span class="bill-card__dir">{{ dirWord(row.changeAmount) }}</span>
              </div>
              <dl class="bill-card__grid">
                <div>
                  <dt>业务类型</dt>
                  <dd>{{ bizLabel(row.bizType) }} <span class="mono bill-card__code">{{ row.bizType || '—' }}</span></dd>
                </div>
                <div>
                  <dt>变动后余额</dt>
                  <dd class="num">{{ formatMoney(row.balanceAfter) }}</dd>
                </div>
                <div>
                  <dt>关联</dt>
                  <dd>
                    <div class="rel-cell">
                      <template v-for="item in relationItems(row)" :key="item.key">
                        <RouterLink
                          v-if="item.kind === 'link'"
                          class="rel-link"
                          :to="item.to"
                          :title="item.label"
                          @click.stop
                        >{{ item.label }}</RouterLink>
                        <span v-else-if="item.kind === 'missing'" class="rel-missing" :title="item.title">{{ item.label }}</span>
                        <span v-else class="rel-text" :class="{ mono: item.mono }" :title="item.title">{{ item.label }}</span>
                      </template>
                      <span v-if="!relationItems(row).length" class="muted-soft">—</span>
                    </div>
                  </dd>
                </div>
                <div class="bill-card__wide">
                  <dt>备注</dt>
                  <dd class="bill-card__remark">{{ row.remark || '—' }}</dd>
                </div>
              </dl>
            </article>
          </div>
        </template>

        <div v-else-if="!loading" class="bill-empty">
          <span class="bill-empty__icon" aria-hidden="true"><AppIcon name="file" :size="22" /></span>
          <p class="bill-empty__title">{{ hasActiveFilter ? '没有符合当前筛选的流水' : '暂无账务流水' }}</p>
          <p class="bill-empty__sub">
            {{ hasActiveFilter ? '可以放宽时间范围或清空筛选后再试。' : '用户充值、发放与扣费后，会在这里生成账本记录。' }}
          </p>
          <el-button v-if="hasActiveFilter" size="small" @click="clearAll">清空筛选</el-button>
        </div>

        <template v-if="summary">
          <div class="list-pager">
            <span class="list-pager__info">
              共 {{ total }} 笔<template v-if="total > 0"> · 第 {{ filter.page }} / {{ totalPages }} 页</template>
            </span>
            <el-pagination
              v-if="total > PAGE_SIZE"
              :current-page="filter.page"
              :page-size="PAGE_SIZE"
              :pager-count="5"
              :total="total"
              layout="prev, pager, next"
              @current-change="onPageChange"
            />
          </div>
          <div class="sheet__foot">
            <span>账本来自 zs_ledger；顶部合计为当前全部筛选结果，不受分页影响</span>
            <span>金额单位：元 · 点击任意行查看流水详情</span>
          </div>
        </template>
      </template>
    </div>

    <LedgerDetailDrawer :row="selectedRow" @close="closeDrawer" />
  </div>
</template>

<style scoped>
.ledger-page {
  gap: 12px;
}

.ledger-stats {
  width: 100%;
}

.ledger-toolbar {
  row-gap: 8px;
}

.unit {
  margin-left: 3px;
  color: var(--zs-text-muted);
  font-family: var(--zs-font-body);
  font-size: 11.5px;
  font-weight: 400;
}

.biz-select {
  width: 230px;
  max-width: 100%;
}

.biz-opt {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  min-width: 0;
}

.biz-opt__name {
  overflow: hidden;
  color: var(--zs-ink);
  font-size: 12.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.biz-opt__meta {
  flex: none;
  color: var(--zs-text-muted);
  font-size: 11px;
  white-space: nowrap;
}

.more-btn {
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
  white-space: nowrap;
  cursor: pointer;
}

.more-btn:hover {
  border-color: #9bbbe6;
  background: #f8fbff;
}

.more-btn.is-active {
  border-color: #b9d4f5;
  background: #f3f8ff;
  color: var(--zs-accent-deep);
}

.more-btn :deep(.app-icon) {
  color: #54779d;
}

.more-btn__n {
  display: inline-grid;
  place-items: center;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 5px;
  background: var(--zs-accent-soft);
  color: var(--zs-accent-deep);
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
}

.more-panel__title {
  margin: 0 0 8px;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  letter-spacing: 0.02em;
}

.amount-range {
  display: flex;
  align-items: flex-end;
  gap: 7px;
}

.amount-field {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.amount-field__k {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.4;
}

.amount-field input {
  width: 100%;
  min-width: 0;
  height: 32px;
  padding: 0 9px;
  border: 1px solid #cfdded;
  border-radius: 8px;
  background: #fff;
  color: var(--zs-text);
  font-family: var(--zs-font-num);
  font-size: 12.5px;
  outline: none;
}

.amount-field input:focus {
  border-color: var(--zs-accent);
  box-shadow: 0 0 0 3px rgba(29, 99, 255, 0.1);
}

.amount-field input::placeholder {
  color: #7993ae;
}

.amount-sep {
  padding-bottom: 7px;
  color: var(--zs-text-muted);
  font-size: 11.5px;
}

.more-hint {
  margin: 8px 0 0;
  color: var(--zs-text-soft);
  font-size: 11.5px;
  line-height: 1.55;
}

.more-error {
  margin: 6px 0 0;
  color: var(--zs-red);
  font-size: 11.5px;
  line-height: 1.5;
}

.more-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 11px;
}

.more-link {
  padding: 2px 0;
  border: 0;
  background: transparent;
  color: var(--zs-text-muted);
  font-size: 12px;
  cursor: pointer;
}

.more-link:hover:not(:disabled) {
  color: var(--zs-accent-deep);
  text-decoration: underline;
}

.more-link:disabled {
  cursor: default;
  opacity: 0.45;
}

.more-apply {
  height: 29px;
  padding: 0 14px;
  border: 0;
  border-radius: 7px;
  background: var(--zs-accent);
  color: #fff;
  font-size: 12px;
  cursor: pointer;
}

.more-apply:hover {
  background: var(--zs-accent-deep);
}

.ledger-sheet {
  min-height: 196px;
}

.load-error {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 20px 16px;
  color: var(--zs-text-muted);
}

.load-error :deep(.app-icon) {
  flex: none;
  color: #a06706;
}

.load-error__copy {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  font-size: 12px;
  line-height: 1.55;
}

.load-error__copy b {
  color: var(--zs-text);
  font-size: 12.5px;
  font-weight: 600;
}

.ledger-table {
  min-width: 880px;
}

.ledger-table td {
  vertical-align: middle;
}

.bill-time {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  white-space: nowrap;
}

.biz-name {
  display: block;
  overflow: hidden;
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.45;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.biz-code {
  display: block;
  overflow: hidden;
  margin-top: 1px;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.change {
  display: block;
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.45;
  white-space: nowrap;
}

.change-dir {
  display: block;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.4;
}

.balance {
  color: var(--zs-text);
  white-space: nowrap;
}

.remark-text {
  display: block;
  overflow: hidden;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.5;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rel-cell {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 1px;
  min-width: 0;
}

.rel-link {
  max-width: 100%;
  overflow: hidden;
  color: var(--zs-accent-deep);
  font-size: 12px;
  font-weight: 500;
  line-height: 1.45;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rel-link:hover {
  text-decoration: underline;
}

.rel-text {
  max-width: 100%;
  overflow: hidden;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.5;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rel-missing {
  color: #8a6100;
  font-size: 11.5px;
  font-weight: 500;
  line-height: 1.5;
  white-space: nowrap;
}

.bill-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  padding: 40px 16px 34px;
  text-align: center;
}

.bill-empty__icon {
  display: inline-flex;
  margin-bottom: 3px;
  color: #7b97b5;
}

.bill-empty__title {
  margin: 0;
  color: var(--zs-ink);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.5;
}

.bill-empty__sub {
  margin: 0 0 8px;
  max-width: 320px;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.65;
}

.bill-cards {
  display: none;
}

@media (max-width: 760px) {
  .bill-table-wrap {
    display: none;
  }

  .bill-cards {
    display: flex;
    flex-direction: column;
    gap: 8px;
    padding: 10px;
    background: #f8fbff;
  }

  .bill-card {
    padding: 11px 12px;
    border: 1px solid var(--zs-line-soft);
    border-radius: 10px;
    background: #fff;
    cursor: pointer;
  }

  .bill-card:focus-visible {
    outline: 2px solid var(--zs-accent);
    outline-offset: 1px;
  }

  .bill-card.is-selected {
    border-color: #b7d2f2;
    background: #f8fbff;
  }

  .bill-card__head {
    display: flex;
    align-items: baseline;
    justify-content: space-between;
    gap: 10px;
  }

  .bill-card__time {
    color: var(--zs-text-muted);
    font-size: 11.5px;
    white-space: nowrap;
  }

  .bill-card__change {
    font-size: 15px;
    font-weight: 600;
    white-space: nowrap;
  }

  .bill-card__user {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    margin-top: 4px;
  }

  .bill-card__dir {
    color: var(--zs-text-muted);
    font-size: 11px;
  }

  .bill-card__grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 7px 12px;
    margin: 9px 0 0;
    padding-top: 8px;
    border-top: 1px solid var(--zs-line-soft);
  }

  .bill-card__grid > div {
    min-width: 0;
  }

  .bill-card__grid dt {
    color: var(--zs-text-soft);
    font-size: 11px;
    line-height: 1.45;
  }

  .bill-card__grid dd {
    margin: 1px 0 0;
    color: var(--zs-text);
    font-size: 12px;
    line-height: 1.55;
    overflow-wrap: anywhere;
  }

  .bill-card__grid .rel-cell {
    align-items: flex-start;
  }

  .bill-card__wide {
    grid-column: 1 / -1;
  }

  .bill-card__code {
    color: var(--zs-text-muted);
    font-size: 11px;
  }

  .bill-card__remark {
    color: var(--zs-text-muted) !important;
    white-space: pre-wrap;
  }
}
</style>
