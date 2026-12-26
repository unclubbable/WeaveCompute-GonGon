<script setup>
import { computed, onBeforeUnmount, reactive, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { queryAdminKeys } from '../../api/model.js'
import { queryAdminAlerts, queryAdminLedger, queryAdminUsage } from '../../api/bill.js'
import { fmtSignedYuan, fmtTime, fmtTokens, fmtYuan } from '../../utils/format.js'
import EntityDrawer from '../EntityDrawer.vue'
import AppIcon from '../AppIcon.vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  user: { type: Object, default: null },
  roles: { type: Array, default: () => [] },
  canEdit: { type: Boolean, default: false },
  canCreateKey: { type: Boolean, default: false },
})
const emit = defineEmits(['close', 'delete', 'create-key'])

const RESOURCE_KEYS = ['keys', 'usage', 'ledger', 'alerts']
const RESOURCE_LABELS = {
  keys: 'API Key',
  usage: '最近调用',
  ledger: '最近流水',
  alerts: '余额预警',
}

const sections = reactive({
  keys: { state: 'idle', items: [], total: 0, error: '' },
  usage: { state: 'idle', items: [], total: 0, error: '' },
  ledger: { state: 'idle', items: [], total: 0, error: '' },
  alerts: { state: 'idle', items: [], total: 0, error: '' },
})

let seq = 0

const user = computed(() => props.user || null)
const uid = computed(() => (props.user?.userId != null ? String(props.user.userId) : ''))
const initial = computed(() => {
  const name = String(props.user?.nickname || '用').trim()
  return name.slice(0, 1) || '用'
})
const roleNames = computed(() => {
  const codes = props.user?.roles || []
  if (!codes.length) return ['无管理角色']
  return codes.map((code) => props.roles.find((r) => r.roleCode === code)?.roleName || code)
})

function maskedPhone(row) {
  if (!row) return '—'
  if (row.phoneMasked) return row.phoneMasked
  const phone = String(row.phone || '')
  if (!phone) return '—'
  if (phone.length <= 4) return '****'
  if (phone.length <= 7) return `****${phone.slice(-4)}`
  return `${phone.slice(0, 3)}****${phone.slice(-4)}`
}

function fmtFull(value) {
  const m = /^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})/.exec(String(value || ''))
  if (m) return `${m[1]}-${m[2]}-${m[3]} ${m[4]}:${m[5]}`
  return String(value || '—')
}

function unwrap(data) {
  if (Array.isArray(data)) return { items: data, total: data.length }
  const items = Array.isArray(data?.items) ? data.items : []
  const total = data && data.total != null && Number.isFinite(Number(data.total)) ? Number(data.total) : items.length
  return { items, total }
}

function errorOf(key, err) {
  const msg = String(err?.message || '请求失败').trim()
  const label = RESOURCE_LABELS[key] || key
  if (/无权限|权限不足|没有权限|未授权|forbidden|unauthorized|403/i.test(msg)) {
    return `无权限查看该用户的${label}`
  }
  return `${label}加载失败：${msg || '请求失败'}`
}

/** 四个接口并行加载；单个失败只影响自己的区块。 */
function loadAll() {
  const userId = props.user?.userId
  if (userId == null) return
  const ticket = ++seq

  RESOURCE_KEYS.forEach((key) => {
    const section = sections[key]
    section.state = 'loading'
    section.items = []
    section.total = 0
    section.error = ''
  })

  const jobs = {
    keys: queryAdminKeys({ userId, pageSize: 20 }),
    usage: queryAdminUsage({ userId, pageSize: 5 }),
    ledger: queryAdminLedger({ userId, pageSize: 5 }),
    alerts: queryAdminAlerts({ userId, pageSize: 3 }),
  }

  Promise.allSettled(RESOURCE_KEYS.map((key) => jobs[key])).then((results) => {
    if (ticket !== seq) return
    results.forEach((result, index) => {
      const key = RESOURCE_KEYS[index]
      const section = sections[key]
      if (result.status === 'fulfilled') {
        const data = unwrap(result.value)
        section.items = data.items
        section.total = data.total
        section.state = 'ok'
      } else {
        section.items = []
        section.total = 0
        section.state = 'error'
        section.error = errorOf(key, result.reason)
      }
    })
  })
}

watch(
  () => [props.open, props.user?.userId],
  ([open, userId]) => {
    if (open && userId != null) loadAll()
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

function sourceLabel(source) {
  if (source === 'API') return 'API'
  if (source === 'CHAT') return '网页端 CHAT'
  return source || '来源未记录'
}

function modelOf(row) {
  return row?.modelName || row?.modelCode || (row?.modelCatalogId != null ? `模型 #${row.modelCatalogId}` : '未记录模型')
}

function amountClass(value) {
  const n = Number(value)
  if (!Number.isFinite(n)) return ''
  return n >= 0 ? 'money-plus' : 'money-minus'
}

function shortfallOf(alert) {
  if (!alert) return null
  if (alert.shortfallCents != null && Number.isFinite(Number(alert.shortfallCents))) {
    return Number(alert.shortfallCents)
  }
  const available = Number(alert.availableCents)
  const threshold = Number(alert.thresholdCents)
  if (!Number.isFinite(available) || !Number.isFinite(threshold)) return null
  return threshold - available
}
</script>

<template>
  <EntityDrawer :open="open" label="用户详情" @close="close">
    <template v-if="user">
      <div class="ed__head">
        <div class="ed__head-main">
          <p class="ed__eyebrow">用户详情</p>
          <div class="ed__hero">
            <span class="ud-avatar" aria-hidden="true">{{ initial }}</span>
            <div class="ed__hero-copy">
              <div class="ed__hero-name">
                <span>{{ user.nickname || '未设昵称' }}</span>
                <span class="state" :class="user.status === 1 ? 'on' : 'off'">{{ user.status === 1 ? '启用' : '停用' }}</span>
              </div>
              <div class="ed__hero-sub">
                <span class="mono">#{{ user.userId }}</span> · <span class="mono">{{ maskedPhone(user) }}</span>
              </div>
            </div>
          </div>
        </div>
        <button type="button" class="ed__close" data-autofocus aria-label="关闭用户详情" @click="close">
          <AppIcon name="x" :size="16" />
        </button>
      </div>

      <div class="ed__body">
        <section class="ed__section">
          <h3>账户概况</h3>
          <dl class="ud-profile">
            <div>
              <dt>昵称</dt>
              <dd>{{ user.nickname || '未设昵称' }}</dd>
            </div>
            <div>
              <dt>用户 ID</dt>
              <dd class="num">#{{ user.userId }}</dd>
            </div>
            <div>
              <dt>手机号</dt>
              <dd class="mono">{{ maskedPhone(user) }}</dd>
            </div>
            <div>
              <dt>状态</dt>
              <dd><span class="state" :class="user.status === 1 ? 'on' : 'off'">{{ user.status === 1 ? '启用' : '停用' }}</span></dd>
            </div>
            <div>
              <dt>注册时间</dt>
              <dd>{{ fmtFull(user.createdAt) }}</dd>
            </div>
            <div>
              <dt>可用余额</dt>
              <dd class="num ud-amount">{{ fmtYuan(user.availableCents) }}</dd>
            </div>
            <div class="ud-profile__wide">
              <dt>角色</dt>
              <dd class="ud-roles">
                <span v-for="(name, index) in roleNames" :key="index" class="ud-role">{{ name }}</span>
              </dd>
            </div>
          </dl>
        </section>

        <section class="ed__section">
          <h3>使用记录 <span class="count">Key、调用、流水与预警</span></h3>

          <div class="ud-res">
            <div class="ud-res__head">
              <h4>API Key <span v-if="sections.keys.state === 'ok'" class="count">共 {{ sections.keys.total }} 把</span></h4>
              <span class="ud-res__links">
                <button v-if="canCreateKey" type="button" class="more" @click="emit('create-key', user)">新建 Key</button>
                <RouterLink class="more" :to="{ path: '/user/keys', query: { userId: uid } }" @click="close">查看全部</RouterLink>
              </span>
            </div>
            <p v-if="sections.keys.state === 'loading' || sections.keys.state === 'idle'" class="ud-state">
              <span class="ud-spinner" aria-hidden="true" />正在加载…
            </p>
            <div v-else-if="sections.keys.state === 'error'" class="relation-empty ud-error">
              <span>{{ sections.keys.error }}</span>
              <button type="button" class="text-link" @click="loadAll">重试</button>
            </div>
            <p v-else-if="!sections.keys.items.length" class="ed__empty">该用户还没有创建 API Key。</p>
            <ul v-else class="ud-keys">
              <li v-for="k in sections.keys.items" :key="k.id" class="ud-key">
                <div class="ud-key__top">
                  <b class="ud-key__title">{{ k.title || '未命名 Key' }}</b>
                  <span class="state" :class="k.status === 1 ? 'on' : 'off'">{{ k.status === 1 ? '启用' : '停用' }}</span>
                </div>
                <div class="ud-key__prefix mono">{{ k.keyPrefix || '—' }}</div>
                <div class="ud-key__stats">
                  <span>调用 <b class="num">{{ fmtTokens(k.usage?.calls ?? 0) }}</b> 次</span>
                  <span>Token <b class="num">{{ fmtTokens(k.usage?.totalTokens ?? 0) }}</b></span>
                  <span>消费 <b class="num">{{ fmtYuan(k.usage?.userAmount) }}</b></span>
                </div>
                <div class="ud-key__last">最近使用 {{ k.usage?.lastUsedAt ? fmtTime(k.usage.lastUsedAt) : '从未使用' }}</div>
              </li>
            </ul>
          </div>

          <div class="ud-res">
            <div class="ud-res__head">
              <h4>最近调用 <span v-if="sections.usage.state === 'ok'" class="count">共 {{ sections.usage.total }} 条</span></h4>
              <RouterLink class="more" :to="{ path: '/user/usage', query: { userId: uid } }" @click="close">查看全部</RouterLink>
            </div>
            <p v-if="sections.usage.state === 'loading' || sections.usage.state === 'idle'" class="ud-state">
              <span class="ud-spinner" aria-hidden="true" />正在加载…
            </p>
            <div v-else-if="sections.usage.state === 'error'" class="relation-empty ud-error">
              <span>{{ sections.usage.error }}</span>
              <button type="button" class="text-link" @click="loadAll">重试</button>
            </div>
            <p v-else-if="!sections.usage.items.length" class="ed__empty">暂无调用记录。</p>
            <ul v-else class="ud-rows">
              <li v-for="u in sections.usage.items" :key="u.id">
                <RouterLink
                  class="ud-row"
                  :to="{ path: '/user/usage', query: { userId: uid, usageId: String(u.id) } }"
                  @click="close"
                >
                  <span class="ud-row__main">
                    <span class="ud-row__title">{{ modelOf(u) }}</span>
                    <span class="ud-row__sub">{{ fmtTime(u.createdAt) }} · {{ sourceLabel(u.source) }}</span>
                  </span>
                  <span class="ud-row__amt num">{{ fmtYuan(u.userAmount) }}</span>
                </RouterLink>
              </li>
            </ul>
          </div>

          <div class="ud-res">
            <div class="ud-res__head">
              <h4>最近流水 <span v-if="sections.ledger.state === 'ok'" class="count">共 {{ sections.ledger.total }} 条</span></h4>
              <RouterLink class="more" :to="{ path: '/bill/ledger', query: { userId: uid } }" @click="close">查看全部</RouterLink>
            </div>
            <p v-if="sections.ledger.state === 'loading' || sections.ledger.state === 'idle'" class="ud-state">
              <span class="ud-spinner" aria-hidden="true" />正在加载…
            </p>
            <div v-else-if="sections.ledger.state === 'error'" class="relation-empty ud-error">
              <span>{{ sections.ledger.error }}</span>
              <button type="button" class="text-link" @click="loadAll">重试</button>
            </div>
            <p v-else-if="!sections.ledger.items.length" class="ed__empty">暂无账本流水。</p>
            <ul v-else class="ud-rows">
              <li v-for="l in sections.ledger.items" :key="l.id">
                <div class="ud-row is-static" :title="l.remark || ''">
                  <span class="ud-row__main">
                    <span class="ud-row__title mono">{{ l.bizType || '未记录业务类型' }}</span>
                    <span class="ud-row__sub">{{ fmtTime(l.createdAt) }} · 变动后余额 {{ fmtYuan(l.balanceAfter) }}</span>
                  </span>
                  <span class="ud-row__amt num" :class="amountClass(l.changeAmount)">{{ fmtSignedYuan(l.changeAmount) }}</span>
                </div>
              </li>
            </ul>
          </div>

          <div class="ud-res">
            <div class="ud-res__head">
              <h4>余额预警 <span v-if="sections.alerts.state === 'ok'" class="count">共 {{ sections.alerts.total }} 条</span></h4>
              <RouterLink class="more" :to="{ path: '/bill/alerts', query: { userId: uid } }" @click="close">查看全部</RouterLink>
            </div>
            <p v-if="sections.alerts.state === 'loading' || sections.alerts.state === 'idle'" class="ud-state">
              <span class="ud-spinner" aria-hidden="true" />正在加载…
            </p>
            <div v-else-if="sections.alerts.state === 'error'" class="relation-empty ud-error">
              <span>{{ sections.alerts.error }}</span>
              <button type="button" class="text-link" @click="loadAll">重试</button>
            </div>
            <p v-else-if="!sections.alerts.items.length" class="ed__empty">暂无余额预警记录。</p>
            <ul v-else class="ud-rows">
              <li v-for="a in sections.alerts.items" :key="a.id">
                <div class="ud-row is-static">
                  <span class="ud-row__main">
                    <span class="ud-row__title ud-alert-title">
                      <span class="state" :class="a.status === 0 ? 'warn' : 'ok'">{{ a.status === 0 ? '未处理' : '已确认' }}</span>
                      <span class="ud-row__time">{{ fmtTime(a.createdAt) }}</span>
                    </span>
                    <span class="ud-row__sub">当时可用 {{ fmtYuan(a.availableCents) }} · 阈值 {{ fmtYuan(a.thresholdCents) }}</span>
                  </span>
                  <span v-if="shortfallOf(a) != null && shortfallOf(a) > 0" class="ud-row__amt num money-minus">低 {{ fmtYuan(shortfallOf(a)) }}</span>
                  <span v-else class="ud-row__amt num muted-soft">未低于阈值</span>
                </div>
              </li>
            </ul>
          </div>
        </section>

        <div v-if="canEdit" class="ed__actions ud-actions">
          <el-button type="danger" plain @click="emit('delete', user)">删除用户</el-button>
        </div>
      </div>
    </template>
  </EntityDrawer>
</template>

<style scoped>
.ud-avatar {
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
.ud-profile {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px 18px;
  margin: 0;
}
.ud-profile > div {
  min-width: 0;
}
.ud-profile__wide {
  grid-column: 1 / -1;
}
.ud-profile dt {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.5;
}
.ud-profile dd {
  margin: 2px 0 0;
  color: var(--zs-text);
  font-size: 12.5px;
  line-height: 1.55;
  overflow-wrap: anywhere;
}
.ud-profile dd.mono {
  font-size: 11.5px;
}
.ud-amount {
  color: var(--zs-ink);
  font-size: 14px;
  font-weight: 500;
}
.ud-roles {
  display: flex;
  flex-wrap: wrap;
  gap: 2px 12px;
}
.ud-role {
  position: relative;
}
.ud-role + .ud-role::before {
  content: "·";
  margin-right: 12px;
  color: #9db6d0;
}
.ud-res + .ud-res {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid #eef4fb;
}
.ud-res__head {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 4px;
}
.ud-res__head h4 {
  margin: 0;
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.6;
}
.ud-res__head .count {
  margin-left: 2px;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  font-weight: 400;
}
.ud-res__head .more {
  margin-left: auto;
  color: var(--zs-accent-deep);
  font-size: 11.5px;
  font-weight: 500;
  white-space: nowrap;
}
.ud-res__head .more:hover {
  text-decoration: underline;
}
.ud-res__links {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  margin-left: auto;
}
.ud-res__links .more {
  margin-left: 0;
  padding: 0;
  border: 0;
  background: transparent;
  font: inherit;
  font-size: 11.5px;
  font-weight: 500;
  color: var(--zs-accent-deep);
  cursor: pointer;
}
.ud-actions {
  padding-top: 4px;
}
.ud-state {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  padding: 4px 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.6;
}
.ud-spinner {
  flex: none;
  width: 12px;
  height: 12px;
  border: 2px solid #c8dbf4;
  border-top-color: var(--zs-accent);
  border-radius: 50%;
  animation: udspin 0.8s linear infinite;
}
@keyframes udspin {
  to {
    transform: rotate(360deg);
  }
}
.ud-error {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 10px;
}
.ud-keys {
  margin: 0;
  padding: 0;
  list-style: none;
}
.ud-key {
  padding: 7px 0;
}
.ud-key + .ud-key {
  border-top: 1px solid #f1f6fb;
}
.ud-key__top {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}
.ud-key__title {
  flex: 1;
  min-width: 0;
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.5;
  overflow-wrap: anywhere;
}
.ud-key__prefix {
  margin-top: 1px;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.5;
  overflow-wrap: anywhere;
}
.ud-key__stats {
  display: flex;
  flex-wrap: wrap;
  gap: 2px 10px;
  margin-top: 3px;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.55;
}
.ud-key__stats b {
  color: var(--zs-text);
  font-weight: 500;
}
.ud-key__last {
  margin-top: 1px;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.55;
}
.ud-rows {
  margin: 0;
  padding: 0;
  list-style: none;
}
.ud-row {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  padding: 6px 0;
  color: inherit;
  text-decoration: none;
}
.ud-rows > li + li .ud-row {
  border-top: 1px solid #f1f6fb;
}
.ud-row:not(.is-static):hover .ud-row__title {
  color: var(--zs-accent-deep);
  text-decoration: underline;
}
.ud-row.is-static {
  cursor: default;
}
.ud-row__main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}
.ud-row__title {
  color: var(--zs-text);
  font-size: 12.5px;
  font-weight: 500;
  line-height: 1.45;
  overflow-wrap: anywhere;
}
.ud-row__title.mono {
  font-size: 11.5px;
  font-weight: 400;
}
.ud-row__sub {
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.55;
  overflow-wrap: anywhere;
}
.ud-row__amt {
  flex: none;
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 500;
  white-space: nowrap;
}
.ud-alert-title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 8px;
}
.ud-row__time {
  color: var(--zs-text-muted);
  font-family: var(--zs-font-num);
  font-size: 11px;
  font-weight: 400;
  line-height: 1.45;
}
.ud-next {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 6px;
}
.ud-next a {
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
.ud-next a:hover {
  border-color: #c0d8f3;
  background: #f4f9ff;
  color: var(--zs-accent-deep);
}
.ud-next a :deep(.app-icon) {
  color: #5d7b9b;
}
.ud-next a :deep(.app-icon:last-child) {
  margin-left: auto;
  color: #95adc6;
}
.ud-next a span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
@media (max-width: 420px) {
  .ud-next {
    grid-template-columns: 1fr;
  }
}
</style>
