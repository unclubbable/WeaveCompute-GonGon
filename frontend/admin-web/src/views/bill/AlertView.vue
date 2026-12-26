<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ackAdminAlert, queryAdminAlerts } from '../../api/bill.js'
import { fmtTime } from '../../utils/format.js'
import { rangeLabel } from '../../utils/filterRange.js'
import { useAuthStore } from '../../stores/auth.js'
import PageHeader from '../../components/PageHeader.vue'
import AppIcon from '../../components/AppIcon.vue'
import AdminUserPicker from '../../components/AdminUserPicker.vue'
import DateRangePicker from '../../components/DateRangePicker.vue'
import FilterChips from '../../components/FilterChips.vue'
import AlertDetailDrawer from '../../components/bill/AlertDetailDrawer.vue'
import {
  NOTIFY_OPTIONS,
  countText,
  errorMessage,
  formatDateTime,
  formatMoney,
  normalizeDateRange,
  notifyLabel,
  notifyTone,
  pageFromQuery,
  positiveIntText,
  qv,
} from '../../components/bill/billMeta.js'

const PAGE_SIZE = 20
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const canAck = computed(() => auth.hasPerm('btn:bill:alert:ack'))

const STATUS_TABS = [
  { value: '', label: '全部', countKey: 'all' },
  { value: '0', label: '未处理', countKey: 'open' },
  { value: '1', label: '已确认', countKey: 'acked' },
]

const MORE_WIDTH = 'min(352px, calc(100vw - 24px))'

const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const total = ref(0)
const counts = ref(null)
const selectedId = ref(null)
const moreOpen = ref(false)
const ackingId = ref(null)

let reqSeq = 0

function filterFromQuery(query) {
  const range = normalizeDateRange(query.from, query.to)
  const rawStatus = qv(query.status).trim()
  const status = rawStatus === '0' || rawStatus === '1' ? rawStatus : ''
  const rawNotify = qv(query.notifyStatus).trim()
  const notifyStatus = rawNotify === '0' || rawNotify === '1' || rawNotify === '2' ? rawNotify : ''
  return {
    userId: positiveIntText(query.userId),
    status,
    notifyStatus,
    from: range.from,
    to: range.to,
    page: pageFromQuery(query.page),
  }
}

function queryOf(f) {
  const query = {}
  if (f.userId) query.userId = f.userId
  if (f.status !== '') query.status = f.status
  if (f.notifyStatus !== '') query.notifyStatus = f.notifyStatus
  if (f.from && f.to) {
    query.from = f.from
    query.to = f.to
  }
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

const routeKey = computed(() => ['userId', 'status', 'notifyStatus', 'from', 'to', 'page']
  .map((key) => `${key}=${qv(route.query[key])}`)
  .join('&'))

watch(
  routeKey,
  () => {
    Object.assign(filter, filterFromQuery(route.query))
    loadAlerts(true)
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  reqSeq += 1
})

async function loadAlerts(showLoading = true) {
  const ticket = ++reqSeq
  if (showLoading) loading.value = true
  loadError.value = ''
  try {
    const params = { page: filter.page, pageSize: PAGE_SIZE }
    if (filter.userId) params.userId = filter.userId
    if (filter.status !== '') params.status = filter.status
    if (filter.notifyStatus !== '') params.notifyStatus = filter.notifyStatus
    if (filter.from && filter.to) {
      params.from = filter.from
      params.to = filter.to
    }

    const data = (await queryAdminAlerts(params)) || {}
    if (ticket !== reqSeq) return

    const items = Array.isArray(data.items) ? data.items : []
    rows.value = items
    total.value = Number(data.total) || 0
    counts.value = data.counts || null
    if (selectedId.value != null && !items.some((row) => row.id === selectedId.value)) selectedId.value = null

    // 确认/翻页后当前页可能越界：按后端 total 回到最后一页；空结果收回第 1 页。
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
    counts.value = null
    loadError.value = errorMessage(e, '加载余额预警失败')
    ElMessage.error(loadError.value)
  } finally {
    if (ticket === reqSeq) loading.value = false
  }
}

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))
const selectedRow = computed(() => rows.value.find((row) => row.id === selectedId.value) || null)

const metaText = computed(() => {
  if (loadError.value) return '加载失败 · 可重试'
  if (!counts.value) return '正在加载余额预警…'
  return `当前筛选共 ${countText(total.value)} 条 · 每页 20 条`
})

const chips = computed(() => {
  const list = []
  if (filter.userId) list.push({ key: 'userId', label: `用户 #${filter.userId}` })
  if (filter.status !== '') {
    list.push({ key: 'status', label: `状态：${filter.status === '0' ? '未处理' : '已确认'}` })
  }
  if (filter.notifyStatus !== '') {
    list.push({ key: 'notifyStatus', label: `通知：${notifyLabel(filter.notifyStatus)}` })
  }
  if (filter.from && filter.to) list.push({ key: 'range', label: `时间：${rangeLabel(filter.from, filter.to)}` })
  return list
})

const hasActiveFilter = computed(() => chips.value.length > 0)
const moreCount = computed(() => (filter.notifyStatus !== '' ? 1 : 0) + (filter.from && filter.to ? 1 : 0))

function onStatusClick(value) {
  if (filter.status === value) return
  commit({ status: value })
}

function onUserPick(value) {
  const next = value == null || value === '' ? '' : String(value)
  if (next === filter.userId) return
  commit({ userId: next })
}

function onNotifyPick(value) {
  if (filter.notifyStatus === value) return
  commit({ notifyStatus: value })
}

function onRangeChange(range) {
  const from = String(range?.from || '')
  const to = String(range?.to || '')
  if (from && to && from > to) {
    ElMessage.warning('开始日期不能晚于结束日期')
    return
  }
  commit({ from, to })
}

function clearMore() {
  if (moreCount.value === 0) return
  commit({ notifyStatus: '', from: '', to: '' })
}

function onPageChange(page) {
  const next = Number(page)
  if (!Number.isFinite(next) || next < 1 || next === filter.page) return
  commit({ page: next })
}

function removeChip(key) {
  if (key === 'userId') commit({ userId: '' })
  else if (key === 'status') commit({ status: '' })
  else if (key === 'notifyStatus') commit({ notifyStatus: '' })
  else if (key === 'range') commit({ from: '', to: '' })
}

function clearAll() {
  commit({ userId: '', status: '', notifyStatus: '', from: '', to: '' })
}

async function ack(row) {
  if (!canAck.value || !row || Number(row.status) === 1 || ackingId.value != null) return
  try {
    await ElMessageBox.confirm(
      `确认已处理「${userLabel(row)}」的余额预警？确认后记录确认时间，不会改变用户余额。`,
      '确认预警',
      { type: 'warning', confirmButtonText: '确认处理', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  ackingId.value = row.id
  try {
    await ackAdminAlert(row.id)
    ElMessage.success('已确认该预警')
    await loadAlerts(false)
  } catch (e) {
    ElMessage.error(errorMessage(e, '确认预警失败'))
  } finally {
    ackingId.value = null
  }
}

/* ---------- 展示辅助 ---------- */
function userLabel(row) {
  if (!row) return '—'
  if (row.nickname) return row.nickname
  return row.userId != null ? `用户 #${row.userId}` : '—'
}

function statusLabel(row) {
  const n = Number(row?.status)
  if (n === 0) return '未处理'
  if (n === 1) return '已确认'
  return row?.status == null ? '—' : `状态 ${row.status}`
}

function statusTone(row) {
  const n = Number(row?.status)
  if (n === 1) return 'ok'
  if (n === 0) return 'warn'
  return 'off'
}

function shortfallOf(row) {
  if (!row) return null
  if (row.shortfallCents != null && row.shortfallCents !== '' && Number.isFinite(Number(row.shortfallCents))) {
    return Number(row.shortfallCents)
  }
  const available = Number(row.availableCents)
  const threshold = Number(row.thresholdCents)
  if (!Number.isFinite(available) || !Number.isFinite(threshold)) return null
  return threshold - available
}

function shortfallText(row) {
  const diff = shortfallOf(row)
  if (diff == null) return '—'
  if (diff > 0) return `低 ${formatMoney(diff)}`
  if (diff === 0) return '与阈值持平'
  return `高于阈值 ${formatMoney(Math.abs(diff))}`
}

function pairAria(row) {
  const diff = shortfallOf(row)
  const tail = diff == null ? '差额未知' : diff > 0 ? `低 ${formatMoney(diff)}` : diff === 0 ? '与阈值持平' : `高于阈值 ${formatMoney(Math.abs(diff))}`
  return `当时可用 ${formatMoney(row.availableCents)}，阈值 ${formatMoney(row.thresholdCents)}，${tail}`
}

function rowAria(row) {
  return `查看 ${userLabel(row)} 的余额预警：${pairAria(row)}，${statusLabel(row)}，通知 ${notifyLabel(row.notifyStatus)}。`
}

function userTo(row) {
  return { path: '/user/clients', query: { userId: String(row.userId) } }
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
</script>

<template>
  <div class="page alert-page">
    <PageHeader title="余额预警" :meta="metaText">
      <el-button :disabled="loading" @click="loadAlerts(true)">
        <AppIcon name="refresh" :size="14" style="margin-right: 5px" />刷新
      </el-button>
    </PageHeader>

    <div
      v-if="counts && !loadError"
      class="statline statline--bordered alert-stats"
      role="group"
      aria-label="余额预警全量计数；预警总数、未处理、已确认不含状态筛选"
    >
      <div class="statline__item">
        <span class="statline__label">预警总数</span>
        <span class="statline__value num">{{ countText(counts.all) }}<small class="unit">条</small></span>
      </div>
      <div class="statline__item">
        <span class="statline__label">未处理</span>
        <span class="statline__value num" :class="{ 'is-red': Number(counts.open) > 0 }">{{ countText(counts.open) }}<small class="unit">条</small></span>
      </div>
      <div class="statline__item">
        <span class="statline__label">已确认</span>
        <span class="statline__value num">{{ countText(counts.acked) }}<small class="unit">条</small></span>
      </div>
      <div class="statline__item">
        <span class="statline__label">当前匹配</span>
        <span class="statline__value is-accent num">{{ countText(total) }}<small class="unit">条</small></span>
      </div>
    </div>

    <div class="toolbar toolbar--filters alert-toolbar">
      <div class="seg" role="group" aria-label="预警状态">
        <button
          v-for="tab in STATUS_TABS"
          :key="tab.countKey"
          type="button"
          class="seg-btn"
          :class="{ 'is-active': filter.status === tab.value }"
          :aria-pressed="filter.status === tab.value"
          @click="onStatusClick(tab.value)"
        >
          {{ tab.label }}<span v-if="counts" class="n">{{ counts[tab.countKey] ?? 0 }}</span>
        </button>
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
            :class="{ 'is-active': moreCount > 0 }"
            :aria-label="moreCount > 0 ? `更多筛选（已设置 ${moreCount} 项）` : '更多筛选'"
            :aria-expanded="moreOpen"
            aria-haspopup="dialog"
            @keydown.esc="moreOpen = false"
          >
            <AppIcon name="sliders" :size="14" />
            <span>更多筛选</span>
            <span v-if="moreCount" class="more-btn__n num">{{ moreCount }}</span>
          </button>
        </template>

        <div class="more-panel" @keydown.esc="moreOpen = false">
          <p class="more-panel__title">通知状态</p>
          <div class="seg more-seg" role="group" aria-label="通知状态">
            <button
              v-for="opt in NOTIFY_OPTIONS"
              :key="opt.value || 'all'"
              type="button"
              class="seg-btn"
              :class="{ 'is-active': filter.notifyStatus === opt.value }"
              :aria-pressed="filter.notifyStatus === opt.value"
              @click="onNotifyPick(opt.value)"
            >{{ opt.label }}</button>
          </div>

          <p class="more-panel__title more-panel__title--gap">时间范围</p>
          <DateRangePicker :from="filter.from" :to="filter.to" @change="onRangeChange" />

          <div class="more-foot">
            <button type="button" class="more-link" :disabled="moreCount === 0" @click="clearMore">清除本组</button>
            <button type="button" class="more-apply" @click="moreOpen = false">完成</button>
          </div>
        </div>
      </el-popover>
    </div>

    <FilterChips v-if="chips.length" :chips="chips" @remove="removeChip" @clear="clearAll" />

    <div
      class="sheet alert-sheet"
      v-loading="loading"
      element-loading-text="加载中…"
      element-loading-background="rgba(255, 255, 255, 0.72)"
    >
      <div v-if="loadError" class="load-error" role="alert">
        <AppIcon name="info" :size="17" />
        <div class="load-error__copy">
          <b>余额预警加载失败</b>
          <span>{{ loadError }}</span>
        </div>
        <el-button size="small" @click="loadAlerts(true)">重试</el-button>
      </div>

      <template v-else>
        <template v-if="rows.length">
          <div class="sheet__scroll alert-table-wrap">
            <table class="btable alert-table">
              <colgroup>
                <col style="width: 132px" />
                <col style="width: 118px" />
                <col style="width: 216px" />
                <col style="width: 84px" />
                <col style="width: 84px" />
                <col style="width: 124px" />
              </colgroup>
              <thead>
                <tr>
                  <th class="left-pad">时间</th>
                  <th>用户</th>
                  <th>当时可用 → 阈值</th>
                  <th>状态</th>
                  <th>通知</th>
                  <th>操作</th>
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
                    <div class="avail-pair" :aria-label="pairAria(row)">
                      <span class="num">{{ formatMoney(row.availableCents) }}</span>
                      <span class="avail-arrow" aria-hidden="true">→</span>
                      <span class="num">{{ formatMoney(row.thresholdCents) }}</span>
                    </div>
                    <div class="shortfall" :class="{ 'is-short': Number(shortfallOf(row)) > 0 }">{{ shortfallText(row) }}</div>
                  </td>
                  <td><span class="state" :class="statusTone(row)">{{ statusLabel(row) }}</span></td>
                  <td><span class="state" :class="notifyTone(row.notifyStatus)">{{ notifyLabel(row.notifyStatus) }}</span></td>
                  <td>
                    <template v-if="Number(row.status) === 0">
                      <el-button
                        v-if="canAck"
                        link
                        type="primary"
                        size="small"
                        :loading="ackingId === row.id"
                        :disabled="ackingId != null && ackingId !== row.id"
                        @click.stop="ack(row)"
                      >确认</el-button>
                      <span v-else class="op-note">无确认权限</span>
                    </template>
                    <span
                      v-else
                      class="op-note num"
                      :title="row.ackedAt ? `确认于 ${formatDateTime(row.ackedAt)}` : ''"
                    >{{ row.ackedAt ? fmtTime(row.ackedAt) : '—' }}</span>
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
                <span class="state" :class="statusTone(row)">{{ statusLabel(row) }}</span>
              </header>
              <div class="bill-card__user">
                <RouterLink class="link-user" :to="userTo(row)" @click.stop>
                  <b>{{ userLabel(row) }}</b>
                  <span>#{{ row.userId }}</span>
                </RouterLink>
                <span class="state" :class="notifyTone(row.notifyStatus)">{{ notifyLabel(row.notifyStatus) }}</span>
              </div>
              <div class="bill-card__pair">
                <span class="bill-card__pair-k">当时可用 → 阈值</span>
                <div class="avail-pair" :aria-label="pairAria(row)">
                  <span class="num">{{ formatMoney(row.availableCents) }}</span>
                  <span class="avail-arrow" aria-hidden="true">→</span>
                  <span class="num">{{ formatMoney(row.thresholdCents) }}</span>
                </div>
                <span class="shortfall" :class="{ 'is-short': Number(shortfallOf(row)) > 0 }">{{ shortfallText(row) }}</span>
              </div>
              <footer class="bill-card__foot">
                <span class="bill-card__foot-k">操作</span>
                <template v-if="Number(row.status) === 0">
                  <el-button
                    v-if="canAck"
                    link
                    type="primary"
                    size="small"
                    :loading="ackingId === row.id"
                    :disabled="ackingId != null && ackingId !== row.id"
                    @click.stop="ack(row)"
                  >确认已处理</el-button>
                  <span v-else class="op-note">无确认权限</span>
                </template>
                <span v-else class="op-note num">{{ row.ackedAt ? `确认于 ${fmtTime(row.ackedAt)}` : '已确认' }}</span>
              </footer>
            </article>
          </div>
        </template>

        <div v-else-if="!loading" class="bill-empty">
          <span class="bill-empty__icon" aria-hidden="true"><AppIcon name="info" :size="22" /></span>
          <p class="bill-empty__title">{{ hasActiveFilter ? '没有符合当前筛选的预警' : '暂无余额预警' }}</p>
          <p class="bill-empty__sub">
            {{ hasActiveFilter ? '可以放宽时间范围、通知状态或清空筛选后再试。' : '余额低于阈值时，系统会在余额变动后自动生成预警记录。' }}
          </p>
          <el-button v-if="hasActiveFilter" size="small" @click="clearAll">清空筛选</el-button>
        </div>

        <template v-if="counts">
          <div class="list-pager">
            <span class="list-pager__info">
              共 {{ total }} 条<template v-if="total > 0"> · 第 {{ filter.page }} / {{ totalPages }} 页</template>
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
            <span>余额预警在余额变动后自动评估写入；确认仅代表人工已处理，不改变用户余额</span>
            <span>状态计数不含状态筛选 · 顶部计数不受分页影响</span>
          </div>
        </template>
      </template>
    </div>

    <AlertDetailDrawer :row="selectedRow" @close="closeDrawer" />
  </div>
</template>

<style scoped>
.alert-page {
  gap: 12px;
}

.alert-stats {
  width: 100%;
}

.alert-toolbar {
  row-gap: 8px;
}

.unit {
  margin-left: 3px;
  color: var(--zs-text-muted);
  font-family: var(--zs-font-body);
  font-size: 11.5px;
  font-weight: 400;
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

.more-panel__title--gap {
  margin-top: 13px;
}

.more-seg {
  flex-wrap: wrap;
}

.more-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 13px;
  padding-top: 10px;
  border-top: 1px solid var(--zs-line-soft);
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

.alert-sheet {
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

.alert-table {
  min-width: 830px;
}

.alert-table td {
  vertical-align: middle;
}

.bill-time {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  white-space: nowrap;
}

.avail-pair {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 3px 4px;
  color: var(--zs-text);
  font-size: 12.5px;
  line-height: 1.45;
  white-space: nowrap;
}

.avail-arrow {
  color: #90a8c2;
  font-size: 11px;
}

.shortfall {
  margin-top: 1px;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.45;
}

.shortfall.is-short {
  color: var(--zs-amber);
  font-weight: 600;
}

.op-note {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.45;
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
  .alert-table-wrap {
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

  .bill-card__user {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    margin-top: 5px;
  }

  .bill-card__pair {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    gap: 1px;
    margin-top: 8px;
    padding-top: 8px;
    border-top: 1px solid var(--zs-line-soft);
  }

  .bill-card__pair-k {
    color: var(--zs-text-soft);
    font-size: 11px;
    line-height: 1.45;
  }

  .bill-card__foot {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    margin-top: 8px;
    padding-top: 7px;
    border-top: 1px solid var(--zs-line-soft);
    min-height: 26px;
  }

  .bill-card__foot-k {
    color: var(--zs-text-soft);
    font-size: 11px;
    line-height: 1.45;
  }
}
</style>
