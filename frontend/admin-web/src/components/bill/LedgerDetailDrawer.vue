<script setup>
import { computed, onBeforeUnmount, reactive, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { queryAdminLedger, queryAdminUsage } from '../../api/bill.js'
import { fmtSignedYuan, fmtTime } from '../../utils/format.js'
import EntityDrawer from '../EntityDrawer.vue'
import AppIcon from '../AppIcon.vue'
import {
  bizLabel,
  formatDateTime,
  formatMoney,
  isRechargeBiz,
  sourceLabel,
} from './billMeta.js'

const props = defineProps({
  row: { type: Object, default: null },
})
const emit = defineEmits(['close'])

const sections = reactive({
  ledger: { state: 'idle', items: [], total: 0, error: '' },
  usage: { state: 'idle', items: [], total: 0, error: '' },
})
let seq = 0

const uid = computed(() => (props.row?.userId != null ? String(props.row.userId) : ''))
const initial = computed(() => {
  const name = String(props.row?.nickname || '用').trim()
  return name.slice(0, 1) || '用'
})
const isUsageType = computed(() => String(props.row?.bizType || '').toUpperCase() === 'USAGE')

function userLabel(row) {
  if (!row) return '—'
  if (row.nickname) return row.nickname
  return row.userId != null ? `用户 #${row.userId}` : '—'
}

function dirWord(amount) {
  const n = Number(amount)
  if (!Number.isFinite(n)) return '—'
  if (n > 0) return '入账'
  if (n < 0) return '出账'
  return '无变动'
}

function changeClass(amount) {
  const n = Number(amount)
  if (n > 0) return 'is-plus'
  if (n < 0) return 'is-minus'
  return ''
}

function bizIdLabel(row) {
  const type = String(row?.bizType || '').toUpperCase()
  if (type === 'USAGE') return '调用请求号 requestId'
  if (isRechargeBiz(type)) return '支付 / 充值业务单号'
  return '业务关联号 bizId'
}

function bizIdHint(row) {
  const type = String(row?.bizType || '').toUpperCase()
  if (type === 'USAGE') {
    return row?.usageId != null
      ? `对应调用 #${row.usageId} 的请求号`
      : '未匹配到调用记录（可能为历史数据）'
  }
  if (isRechargeBiz(type)) return '支付流水号通常写在备注里'
  return '来自 zs_ledger.biz_id'
}

function unwrap(data) {
  if (Array.isArray(data)) return { items: data, total: data.length }
  const items = Array.isArray(data?.items) ? data.items : []
  const total = data?.total != null && Number.isFinite(Number(data.total)) ? Number(data.total) : items.length
  return { items, total }
}

function errorOf(label, err) {
  const msg = String(err?.message || '请求失败').trim()
  if (/无权限|权限不足|没有权限|未授权|forbidden|unauthorized|403/i.test(msg)) {
    return `无权限查看该用户的${label}`
  }
  return `${label}加载失败：${msg || '请求失败'}`
}

function loadRelations() {
  const userId = props.row?.userId
  if (userId == null) return
  const ticket = ++seq
  sections.ledger.state = 'loading'
  sections.ledger.items = []
  sections.ledger.total = 0
  sections.ledger.error = ''
  sections.usage.state = 'loading'
  sections.usage.items = []
  sections.usage.total = 0
  sections.usage.error = ''

  Promise.allSettled([
    queryAdminLedger({ userId, pageSize: 5 }),
    queryAdminUsage({ userId, pageSize: 3 }),
  ]).then((results) => {
    if (ticket !== seq) return
    const ledger = results[0]
    if (ledger.status === 'fulfilled') {
      const data = unwrap(ledger.value)
      sections.ledger.items = data.items
      sections.ledger.total = data.total
      sections.ledger.state = 'ok'
    } else {
      sections.ledger.state = 'error'
      sections.ledger.error = errorOf('最近流水', ledger.reason)
    }
    const usage = results[1]
    if (usage.status === 'fulfilled') {
      const data = unwrap(usage.value)
      sections.usage.items = data.items
      sections.usage.total = data.total
      sections.usage.state = 'ok'
    } else {
      sections.usage.state = 'error'
      sections.usage.error = errorOf('最近调用', usage.reason)
    }
  })
}

watch(
  () => [props.row?.userId, props.row?.id],
  ([userId]) => {
    if (props.row && userId != null) loadRelations()
    else seq += 1
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  seq += 1
})

function close() {
  emit('close')
}
</script>

<template>
  <EntityDrawer :open="!!row" label="流水详情" @close="close">
    <template v-if="row">
      <div class="ed__head">
        <div class="ed__head-main">
          <p class="ed__eyebrow">账务流水 <span class="mono">#{{ row.id }}</span></p>
          <div class="ed__hero">
            <span class="bd-avatar" aria-hidden="true">{{ initial }}</span>
            <div class="ed__hero-copy">
              <div class="ed__hero-name">
                <span>{{ userLabel(row) }}</span>
                <span class="bd-dir" :class="{ 'is-out': Number(row.changeAmount) < 0, 'is-zero': Number(row.changeAmount) === 0 }">
                  {{ dirWord(row.changeAmount) }}
                </span>
              </div>
              <div class="ed__hero-sub">{{ formatDateTime(row.createdAt) }} · {{ bizLabel(row.bizType) }}</div>
            </div>
          </div>
        </div>
        <button type="button" class="ed__close" data-autofocus aria-label="关闭流水详情" @click="close">
          <AppIcon name="x" :size="16" />
        </button>
      </div>

      <div class="ed__body">
        <section class="ed__section">
          <h3>用户</h3>
          <div class="rel-list">
            <RouterLink
              class="rel-tile"
              :to="{ path: '/user/clients', query: { userId: uid } }"
              @click="close"
            >
              <span class="rel-tile__ico"><AppIcon name="user" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">归属用户</span>
                <span class="rel-tile__v">{{ userLabel(row) }} <span class="mono bd-id">#{{ row.userId }}</span></span>
                <span class="rel-tile__s">打开用户详情、角色与余额</span>
              </span>
              <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
            </RouterLink>
          </div>
        </section>

        <section class="ed__section">
          <h3>这笔变动 <span class="count">账本记录 #{{ row.id }}</span></h3>
          <div class="ed-price-row">
            <span>变动金额</span>
            <b :class="changeClass(row.changeAmount)">{{ fmtSignedYuan(row.changeAmount) }}</b>
          </div>
          <div class="ed-price-row">
            <span>变动后余额</span>
            <b>{{ formatMoney(row.balanceAfter) }}</b>
          </div>
          <div class="ed-price-row">
            <span>业务类型</span>
            <span>{{ bizLabel(row.bizType) }} <span class="mono bd-code">{{ row.bizType || '—' }}</span></span>
          </div>
          <div class="ed-price-row">
            <span>发生时间</span>
            <span class="num">{{ formatDateTime(row.createdAt) }}</span>
          </div>
          <div class="bd-remark">
            <span class="bd-remark__k">备注</span>
            <p>{{ row.remark || '—' }}</p>
          </div>
        </section>

        <section class="ed__section">
          <h3>关联 <span class="count">批次 / 业务单号 / 调用</span></h3>
          <div class="rel-list">
            <RouterLink
              v-if="row.usageId != null"
              class="rel-tile"
              :to="{ path: '/user/usage', query: { usageId: String(row.usageId) } }"
              @click="close"
            >
              <span class="rel-tile__ico"><AppIcon name="activity" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">关联调用</span>
                <span class="rel-tile__v">调用 #{{ row.usageId }}</span>
                  <span class="rel-tile__s">查看该笔调用的三栏金额与详情</span>
              </span>
              <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
            </RouterLink>
            <div v-else-if="isUsageType" class="rel-tile is-static">
              <span class="rel-tile__ico"><AppIcon name="activity" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">关联调用</span>
                <span class="rel-tile__v bd-missing">调用未匹配</span>
                <span class="rel-tile__s" :title="row.bizId || ''">该笔扣费未匹配到调用记录（可能为历史数据）</span>
              </span>
            </div>

            <div v-if="row.batchId != null" class="rel-tile is-static">
              <span class="rel-tile__ico"><AppIcon name="layers" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">余额批次</span>
                <span class="rel-tile__v">批次 #{{ row.batchId }}</span>
                <span class="rel-tile__s">扣费 / 发放命中的首个余额批次</span>
              </span>
            </div>
            <div v-if="row.bizId" class="rel-tile is-static">
              <span class="rel-tile__ico"><AppIcon name="tag" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">{{ bizIdLabel(row) }}</span>
                <span class="rel-tile__v mono bd-bizid" :title="String(row.bizId)">{{ row.bizId }}</span>
                <span class="rel-tile__s">{{ bizIdHint(row) }}</span>
              </span>
            </div>

            <p
              v-if="row.usageId == null && !isUsageType && row.batchId == null && !row.bizId"
              class="ed__empty"
            >该笔流水没有记录关联实体。</p>
          </div>
        </section>

        <section class="ed__section">
          <h3>最近记录 <span class="count">该用户的最近流水与调用</span></h3>

          <div class="bd-res">
            <div class="bd-res__head">
              <h4>最近流水 <span v-if="sections.ledger.state === 'ok'" class="count">共 {{ sections.ledger.total }} 条</span></h4>
              <RouterLink class="more" :to="{ path: '/bill/ledger', query: { userId: uid } }" @click="close">查看全部</RouterLink>
            </div>
            <p v-if="sections.ledger.state === 'loading' || sections.ledger.state === 'idle'" class="bd-state">
              <span class="bd-spinner" aria-hidden="true" />正在加载…
            </p>
            <div v-else-if="sections.ledger.state === 'error'" class="relation-empty bd-error">
              <span>{{ sections.ledger.error }}</span>
              <button type="button" class="text-link" @click="loadRelations">重试</button>
            </div>
            <p v-else-if="!sections.ledger.items.length" class="ed__empty">该用户暂无账本流水。</p>
            <ul v-else class="bd-rows">
              <li v-for="item in sections.ledger.items" :key="item.id">
                <div class="bd-row is-static">
                  <span class="bd-row__main">
                    <span class="bd-row__title">{{ bizLabel(item.bizType) }}<span v-if="item.id === row.id" class="bd-here">本笔</span></span>
                    <span class="bd-row__sub">{{ fmtTime(item.createdAt) }} · 变动后余额 {{ formatMoney(item.balanceAfter) }}</span>
                  </span>
                  <span class="bd-row__amt num" :class="changeClass(item.changeAmount)">{{ fmtSignedYuan(item.changeAmount) }}</span>
                </div>
              </li>
            </ul>
          </div>

          <div class="bd-res">
            <div class="bd-res__head">
              <h4>最近调用 <span v-if="sections.usage.state === 'ok'" class="count">共 {{ sections.usage.total }} 条</span></h4>
              <RouterLink class="more" :to="{ path: '/user/usage', query: { userId: uid } }" @click="close">查看全部</RouterLink>
            </div>
            <p v-if="sections.usage.state === 'loading' || sections.usage.state === 'idle'" class="bd-state">
              <span class="bd-spinner" aria-hidden="true" />正在加载…
            </p>
            <div v-else-if="sections.usage.state === 'error'" class="relation-empty bd-error">
              <span>{{ sections.usage.error }}</span>
              <button type="button" class="text-link" @click="loadRelations">重试</button>
            </div>
            <p v-else-if="!sections.usage.items.length" class="ed__empty">该用户暂无调用记录。</p>
            <ul v-else class="bd-rows">
              <li v-for="item in sections.usage.items" :key="item.id">
                <RouterLink
                  class="bd-row"
                  :to="{ path: '/user/usage', query: { usageId: String(item.id) } }"
                  @click="close"
                >
                  <span class="bd-row__main">
                    <span class="bd-row__title">{{ item.modelCode || '未记录模型' }}</span>
                    <span class="bd-row__sub">{{ fmtTime(item.createdAt) }} · {{ sourceLabel(item.source) }}</span>
                  </span>
                  <span class="bd-row__amt num">{{ formatMoney(item.userAmount) }}</span>
                </RouterLink>
              </li>
            </ul>
          </div>
        </section>

        <section class="ed__section">
          <h3>快捷入口 <span class="count">按该用户筛选</span></h3>
          <div class="bd-next">
            <RouterLink :to="{ path: '/user/clients', query: { userId: uid } }" @click="close">
              <AppIcon name="user" :size="15" /><span>用户详情</span><AppIcon name="chevronRight" :size="13" />
            </RouterLink>
            <RouterLink :to="{ path: '/user/usage', query: { userId: uid } }" @click="close">
              <AppIcon name="activity" :size="15" /><span>调用流水</span><AppIcon name="chevronRight" :size="13" />
            </RouterLink>
            <RouterLink :to="{ path: '/bill/ledger', query: { userId: uid } }" @click="close">
              <AppIcon name="file" :size="15" /><span>账户流水</span><AppIcon name="chevronRight" :size="13" />
            </RouterLink>
            <RouterLink :to="{ path: '/bill/alerts', query: { userId: uid } }" @click="close">
              <AppIcon name="info" :size="15" /><span>余额预警</span><AppIcon name="chevronRight" :size="13" />
            </RouterLink>
          </div>
        </section>
      </div>
    </template>
  </EntityDrawer>
</template>

<style scoped>
.bd-avatar {
  display: grid;
  place-items: center;
  flex: none;
  width: 40px;
  height: 40px;
  border-radius: 10px;
  background: #e4effd;
  color: #245b9f;
  font-size: 16px;
  font-weight: 600;
}

.bd-dir {
  display: inline-flex;
  align-items: center;
  height: 19px;
  padding: 0 6px;
  border: 1px solid #c6dbf4;
  border-radius: 5px;
  color: var(--zs-accent-deep);
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
}

.bd-dir.is-out {
  border-color: #efc9c5;
  color: var(--zs-red);
}

.bd-dir.is-zero {
  border-color: var(--zs-line);
  color: var(--zs-text-muted);
}

.bd-id {
  color: var(--zs-text-muted);
  font-size: 11px;
  font-weight: 400;
}

.bd-code {
  margin-left: 4px;
  color: var(--zs-text-muted);
  font-size: 11px;
}

.bd-remark {
  margin-top: 7px;
  padding: 8px 10px;
  border: 1px solid var(--zs-line-soft);
  border-radius: 8px;
  background: #fbfdff;
}

.bd-remark__k {
  display: block;
  margin-bottom: 2px;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.4;
}

.bd-remark p {
  margin: 0;
  color: var(--zs-text);
  font-size: 12px;
  line-height: 1.65;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.bd-bizid {
  font-size: 11.5px;
  font-weight: 500;
}

.bd-missing {
  color: #8a6100;
}

.bd-res + .bd-res {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid #eef4fb;
}

.bd-res__head {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 4px;
}

.bd-res__head h4 {
  margin: 0;
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.6;
}

.bd-res__head .count {
  margin-left: 2px;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  font-weight: 400;
}

.bd-res__head .more {
  margin-left: auto;
  color: var(--zs-accent-deep);
  font-size: 11.5px;
  font-weight: 500;
  white-space: nowrap;
}

.bd-res__head .more:hover {
  text-decoration: underline;
}

.bd-state {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  padding: 4px 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.6;
}

.bd-spinner {
  flex: none;
  width: 12px;
  height: 12px;
  border: 2px solid #c8dbf4;
  border-top-color: var(--zs-accent);
  border-radius: 50%;
  animation: bdspin 0.8s linear infinite;
}

@keyframes bdspin {
  to {
    transform: rotate(360deg);
  }
}

.bd-error {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 10px;
}

.bd-rows {
  margin: 0;
  padding: 0;
  list-style: none;
}

.bd-row {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  padding: 6px 0;
  color: inherit;
  text-decoration: none;
}

.bd-rows > li + li .bd-row {
  border-top: 1px solid #f1f6fb;
}

.bd-row:not(.is-static):hover .bd-row__title {
  color: var(--zs-accent-deep);
  text-decoration: underline;
}

.bd-row.is-static {
  cursor: default;
}

.bd-row__main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.bd-row__title {
  color: var(--zs-text);
  font-size: 12.5px;
  font-weight: 500;
  line-height: 1.45;
  overflow-wrap: anywhere;
}

.bd-here {
  margin-left: 6px;
  color: var(--zs-accent-deep);
  font-size: 11px;
  font-weight: 500;
}

.bd-row__sub {
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.55;
  overflow-wrap: anywhere;
}

.bd-row__amt {
  flex: none;
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 500;
  white-space: nowrap;
}

.bd-row__amt.is-plus {
  color: #1350ac;
}

.bd-row__amt.is-minus {
  color: var(--zs-red);
}

.bd-next {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 6px;
}

.bd-next a {
  display: flex;
  align-items: center;
  gap: 6px;
  height: 36px;
  min-width: 0;
  padding: 0 9px;
  border: 1px solid var(--zs-line-soft);
  border-radius: 8px;
  background: #fbfdff;
  color: var(--zs-text);
  font-size: 12px;
  line-height: 1.2;
  transition: background 0.15s ease, border-color 0.15s ease, color 0.15s ease;
}

.bd-next a:hover {
  border-color: #c0d8f3;
  background: #f4f9ff;
  color: var(--zs-accent-deep);
}

.bd-next a :deep(.app-icon) {
  color: #5d7b9b;
}

.bd-next a :deep(.app-icon:last-child) {
  margin-left: auto;
  color: #95adc6;
}

.bd-next a span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 420px) {
  .bd-next {
    grid-template-columns: 1fr;
  }
}
</style>
