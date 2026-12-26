<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createAdminKey,
  deleteAdminKey,
  queryAdminKeys,
  resetAdminKey,
  setAdminKeyStatus,
} from '../../api/model.js'
import { fmtTime, fmtTokens, fmtYuan } from '../../utils/format.js'
import { useAuthStore } from '../../stores/auth.js'
import PageHeader from '../../components/PageHeader.vue'
import AppIcon from '../../components/AppIcon.vue'
import AdminUserPicker from '../../components/AdminUserPicker.vue'
import FilterChips from '../../components/FilterChips.vue'
import KeyDetailDrawer from '../../components/key/KeyDetailDrawer.vue'

const PAGE_SIZE = 20
const SORT_OPTIONS = [
  { value: 'createdAt', label: '创建时间' },
  { value: 'userAmount', label: '消费金额' },
  { value: 'calls', label: '调用次数' },
  { value: 'lastUsedAt', label: '最近使用' },
]
const SORT_VALUES = SORT_OPTIONS.map((o) => o.value)

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const canEdit = computed(
  () => auth.hasPerm('btn:user:key:edit') || auth.hasPerm('btn:model:key:edit'),
)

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
  const statusRaw = String(rawQuery(q, 'status') ?? '').trim()
  const usageRaw = String(rawQuery(q, 'usageState') ?? '').trim().toUpperCase()
  const sortRaw = String(rawQuery(q, 'sort') ?? '').trim()
  const orderRaw = String(rawQuery(q, 'order') ?? '').trim().toLowerCase()
  const pageNum = parseInt(String(rawQuery(q, 'page') ?? '1'), 10)
  return {
    userId: normId(rawQuery(q, 'userId')),
    userQ: String(rawQuery(q, 'userQ') ?? '').trim(),
    status: statusRaw === '0' ? 0 : statusRaw === '1' ? 1 : '',
    usageState: usageRaw === 'USED' || usageRaw === 'NEVER' ? usageRaw : '',
    q: String(rawQuery(q, 'q') ?? '').trim(),
    sort: SORT_VALUES.includes(sortRaw) ? sortRaw : 'createdAt',
    order: orderRaw === 'asc' ? 'asc' : 'desc',
    page: Number.isFinite(pageNum) && pageNum > 0 ? pageNum : 1,
    apiKeyId: normId(rawQuery(q, 'apiKeyId')),
  }
}

function buildQuery(s) {
  const q = {}
  if (s.userId) q.userId = s.userId
  if (s.userQ) q.userQ = s.userQ
  if (s.status === 0 || s.status === 1) q.status = String(s.status)
  if (s.usageState) q.usageState = s.usageState
  if (s.q) q.q = s.q
  if (s.sort !== 'createdAt') q.sort = s.sort
  if (s.order !== 'desc') q.order = s.order
  if (s.page > 1) q.page = String(s.page)
  if (s.apiKeyId) q.apiKeyId = s.apiKeyId
  return q
}

/** apiKeyId 只用于高亮 / 打开抽屉，不是 queryAdminKeys 的筛选参数。 */
function apiParams(s) {
  const p = {
    page: s.page,
    pageSize: PAGE_SIZE,
    sort: s.sort,
    order: s.order,
  }
  if (s.userId) p.userId = Number(s.userId)
  if (s.userQ) p.userQ = s.userQ
  if (s.status === 0 || s.status === 1) p.status = s.status
  if (s.usageState) p.usageState = s.usageState
  if (s.q) p.q = s.q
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
function toCount(value) {
  const n = Number(value)
  return Number.isFinite(n) ? n : 0
}

const state = reactive(readRoute(route.query))
const rows = ref([])
const total = ref(0)
const counts = reactive({ all: 0, enabled: 0, disabled: 0, used: 0, neverUsed: 0 })
const loading = ref(false)
const loaded = ref(false)
const error = ref('')
const selectedId = ref(null)
const moreOpen = ref(false)
const qDraft = ref(state.q)

let loadSeq = 0
let lastRequestKey = ''
let autoOpenedKeyId = ''
let autoCreateKeyHandled = false
let qTimer = null

function syncFromRoute() {
  Object.assign(state, readRoute(route.query))
  qDraft.value = state.q
}

function requestKey() {
  return queryString(apiParams(state))
}

function maybeOpenCreateFromQuery() {
  if (rawQuery(route.query, 'create') !== '1') {
    autoCreateKeyHandled = false
    return
  }
  if (autoCreateKeyHandled || !canEdit.value) return
  autoCreateKeyHandled = true
  openCreateKey(rawQuery(route.query, 'userId') || state.userId || '')
  const nextQuery = { ...route.query }
  delete nextQuery.create
  router.replace({ path: route.path, query: nextQuery }).catch(() => {})
}

function navigate(patch, options = {}) {
  const next = { ...state, ...patch }
  const hasPage = Object.prototype.hasOwnProperty.call(patch, 'page')
  if (!hasPage && !options.keepPage) next.page = 1
  const q = buildQuery(next)
  if (queryString(q) === queryString(route.query)) return
  router.replace({ path: route.path, query: q, hash: route.hash }).catch(() => {})
}

/* ---------------- Key 查询（服务端筛选 / 排序 / 分页） ---------------- */
async function load() {
  const mySeq = ++loadSeq
  lastRequestKey = requestKey()
  loading.value = true
  error.value = ''
  try {
    const data = await queryAdminKeys(apiParams(state))
    if (mySeq !== loadSeq) return
    const items = Array.isArray(data?.items) ? data.items : Array.isArray(data) ? data : []
    rows.value = items
    total.value =
      data && data.total != null && !Number.isNaN(Number(data.total)) ? Number(data.total) : items.length
    const c = data?.counts || {}
    counts.all = toCount(c.all)
    counts.enabled = toCount(c.enabled)
    counts.disabled = toCount(c.disabled)
    counts.used = toCount(c.used)
    counts.neverUsed = toCount(c.neverUsed)
    loaded.value = true

    // apiKeyId 深链（可选）：若该 Key 在当前结果中，则高亮并打开其关系抽屉。
    if (state.apiKeyId) {
      if (autoOpenedKeyId !== state.apiKeyId) {
        const hit = items.find((r) => String(r.id) === state.apiKeyId)
        if (hit) {
          autoOpenedKeyId = state.apiKeyId
          selectedId.value = hit.id
        }
      }
    } else {
      autoOpenedKeyId = ''
    }
    if (selectedId.value != null && !items.some((r) => String(r.id) === String(selectedId.value))) {
      selectedId.value = null
    }
  } catch (e) {
    if (mySeq !== loadSeq) return
    rows.value = []
    total.value = 0
    counts.all = 0
    counts.enabled = 0
    counts.disabled = 0
    counts.used = 0
    counts.neverUsed = 0
    loaded.value = false
    selectedId.value = null
    autoOpenedKeyId = ''
    error.value = e?.message || '加载用户 Key 失败'
    ElMessage.error(error.value)
  } finally {
    if (mySeq === loadSeq) loading.value = false
  }
}

/* ---------------- 启停（真实 API + 确认框） ---------------- */
async function toggle(row) {
  if (!canEdit.value || !row) return
  const next = row.status === 1 ? 0 : 1
  const title = row.title || row.keyPrefix || `Key #${row.id}`
  try {
    await ElMessageBox.confirm(
      next === 1
        ? `确认启用 Key「${title}」？启用后该 Key 可继续调用 API。`
        : `确认停用 Key「${title}」？停用后该 Key 无法再调 API。`,
      next === 1 ? '启用 Key' : '停用 Key',
      { type: 'warning', confirmButtonText: next === 1 ? '启用' : '停用', cancelButtonText: '取消' },
    )
    await setAdminKeyStatus(row.id, next)
    ElMessage.success(next === 1 ? '已启用' : '已停用')
    await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close' && e?.message) ElMessage.error(e.message)
  }
}

/* ---------------- 新建 / 重置 / 删除 Key ---------------- */
const createOpen = ref(false)
const createSaving = ref(false)
const createForm = reactive({ userId: '', title: '', remark: '' })
const secretOpen = ref(false)
const secretValue = ref('')
const secretTitle = ref('')

function openCreateKey(userId = '') {
  if (!canEdit.value) return
  createForm.userId = userId ? String(userId) : state.userId ? String(state.userId) : ''
  createForm.title = ''
  createForm.remark = ''
  createOpen.value = true
}

function onCreateUserPick(value) {
  createForm.userId = value == null || value === '' ? '' : String(value)
}

function showSecret(data, title) {
  secretValue.value = data?.apiKey || ''
  secretTitle.value = title
  secretOpen.value = true
}

async function copySecret() {
  if (!secretValue.value) return
  try {
    await navigator.clipboard.writeText(secretValue.value)
    ElMessage.success('已复制 Key')
  } catch {
    ElMessage.warning('复制失败，请手动选中复制')
  }
}

async function submitCreateKey() {
  if (!canEdit.value) return
  const uid = normId(createForm.userId)
  const title = String(createForm.title || '').trim()
  if (!uid) {
    ElMessage.warning('请选择用户')
    return
  }
  if (!title) {
    ElMessage.warning('请输入 Key 标题')
    return
  }
  createSaving.value = true
  try {
    const data = (await createAdminKey({ userId: Number(uid), title, remark: String(createForm.remark || '').trim() })) || {}
    createOpen.value = false
    showSecret(data, 'Key 已创建')
    const next = {
      userId: uid,
      userQ: '',
      status: '',
      usageState: '',
      q: '',
      page: 1,
      apiKeyId: data.id != null ? String(data.id) : '',
    }
    const before = queryString(buildQuery(state))
    const after = queryString(buildQuery({ ...state, ...next }))
    if (after === before) await load()
    else navigate(next)
  } catch (e) {
    ElMessage.error(e?.message || '新建 Key 失败')
  } finally {
    createSaving.value = false
  }
}

async function resetKey(row) {
  if (!canEdit.value || !row) return
  const title = row.title || row.keyPrefix || `Key #${row.id}`
  try {
    await ElMessageBox.confirm(
      `确认重置 Key「${title}」？旧密钥会立即失效，使用旧密钥的调用将失败。`,
      '重置密钥',
      { type: 'warning', confirmButtonText: '重置密钥', cancelButtonText: '取消' },
    )
    const data = await resetAdminKey(row.id)
    showSecret(data, '密钥已重置')
    await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close' && e?.message) ElMessage.error(e.message)
  }
}

async function removeKey(row) {
  if (!canEdit.value || !row) return
  const title = row.title || row.keyPrefix || `Key #${row.id}`
  try {
    await ElMessageBox.confirm(
      `确认删除 Key「${title}」？删除后该 Key 立即失效，历史调用记录保留。`,
      '删除 Key',
      {
        type: 'warning',
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        confirmButtonClass: 'el-button--danger',
      },
    )
    await deleteAdminKey(row.id)
    ElMessage.success('已删除 Key')
    if (String(selectedId.value) === String(row.id)) closeDrawer()
    await load()
  } catch (e) {
    if (e !== 'cancel' && e !== 'close' && e?.message) ElMessage.error(e.message)
  }
}

/* ---------------- 行 / 抽屉 / 跳转 ---------------- */
const selectedRow = computed(
  () => rows.value.find((r) => String(r.id) === String(selectedId.value)) || null,
)
const locatorMissing = computed(
  () =>
    !!state.apiKeyId &&
    loaded.value &&
    !loading.value &&
    !error.value &&
    !rows.value.some((r) => String(r.id) === state.apiKeyId),
)

function openRow(row) {
  if (row) selectedId.value = row.id
}
function closeDrawer() {
  selectedId.value = null
  if (state.apiKeyId) navigate({ apiKeyId: '' }, { keepPage: true })
}
function onRowKeydown(row, event) {
  if (event.target !== event.currentTarget) return
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    openRow(row)
  }
}
function goUsage(row) {
  if (!row) return
  const query = { apiKeyId: String(row.id) }
  if (row.userId != null) query.userId = String(row.userId)
  router.push({ path: '/user/usage', query })
}

/* ---------------- 筛选控件事件 ---------------- */
function setStatus(value) {
  navigate({ status: value })
}
function setUsageState(value) {
  navigate({ usageState: value })
}
function setSort(value) {
  navigate({ sort: value || 'createdAt' })
}
function toggleOrder() {
  navigate({ order: state.order === 'asc' ? 'desc' : 'asc' })
}
function onUserPicked(value) {
  navigate({ userId: value ? normId(value) : '' })
}
function commitQ() {
  window.clearTimeout(qTimer)
  qTimer = null
  const next = String(qDraft.value || '').trim()
  if (next === state.q) {
    qDraft.value = state.q
    return
  }
  navigate({ q: next })
}
function onQInput() {
  window.clearTimeout(qTimer)
  qTimer = window.setTimeout(() => {
    qTimer = null
    commitQ()
  }, 320)
}
function clearAll() {
  window.clearTimeout(qTimer)
  qTimer = null
  qDraft.value = ''
  selectedId.value = null
  autoOpenedKeyId = ''
  navigate({
    userId: '',
    userQ: '',
    status: '',
    usageState: '',
    q: '',
    sort: 'createdAt',
    order: 'desc',
    page: 1,
    apiKeyId: '',
  })
}

/* ---------------- 已选 chips ---------------- */
const sortLabel = computed(
  () => SORT_OPTIONS.find((o) => o.value === state.sort)?.label || state.sort,
)
const moreActive = computed(() => {
  let n = 0
  if (state.usageState) n += 1
  if (state.q) n += 1
  if (state.sort !== 'createdAt' || state.order !== 'desc') n += 1
  return n
})
const chips = computed(() => {
  const list = []
  if (state.userId) list.push({ key: 'userId', label: `用户 #${state.userId}` })
  if (state.userQ) list.push({ key: 'userQ', label: `用户关键字「${state.userQ}」` })
  if (state.status === 0 || state.status === 1) {
    list.push({ key: 'status', label: `状态 ${state.status === 1 ? '启用' : '停用'}` })
  }
  if (state.usageState) {
    list.push({ key: 'usageState', label: state.usageState === 'USED' ? '有调用' : '从未使用' })
  }
  if (state.q) list.push({ key: 'q', label: `Key 搜索「${state.q}」` })
  if (state.sort !== 'createdAt' || state.order !== 'desc') {
    list.push({
      key: 'sort',
      label: `排序 ${sortLabel.value} · ${state.order === 'asc' ? '升序' : '降序'}`,
    })
  }
  if (state.apiKeyId) list.push({ key: 'apiKeyId', label: `定位 Key #${state.apiKeyId}` })
  return list
})

function removeChip(key) {
  if (key === 'userId') navigate({ userId: '' })
  else if (key === 'userQ') navigate({ userQ: '' })
  else if (key === 'status') navigate({ status: '' })
  else if (key === 'usageState') navigate({ usageState: '' })
  else if (key === 'q') {
    window.clearTimeout(qTimer)
    qTimer = null
    qDraft.value = ''
    navigate({ q: '' })
  } else if (key === 'sort') navigate({ sort: 'createdAt', order: 'desc' })
  else if (key === 'apiKeyId') {
    selectedId.value = null
    navigate({ apiKeyId: '' }, { keepPage: true })
  }
}

/* ---------------- 展示辅助 ---------------- */
function usageOf(row) {
  return row?.usage || {}
}
function usageCalls(row) {
  return Number(row?.usage?.calls || 0)
}
function hadUsage(row) {
  return usageCalls(row) > 0
}
function headerMeta() {
  if (!loaded.value) return '仅展示脱敏前缀，不展示明文 Key'
  return `当前筛选命中 ${total.value} 把 Key · 每页 ${PAGE_SIZE} 把 · 仅展示脱敏前缀`
}

/* ---------------- 路由同步 ---------------- */
watch(
  () => route.query,
  () => {
    const prevLocator = state.apiKeyId
    syncFromRoute()
    const keyChanged = requestKey() !== lastRequestKey
    const locatorChanged = state.apiKeyId !== prevLocator
    if (locatorChanged && state.apiKeyId) autoOpenedKeyId = ''
    if (keyChanged || (locatorChanged && state.apiKeyId)) load()
    maybeOpenCreateFromQuery()
  },
)

onMounted(() => {
  syncFromRoute()
  load()
  maybeOpenCreateFromQuery()
})

onBeforeUnmount(() => {
  loadSeq += 1
  window.clearTimeout(qTimer)
})
</script>

<template>
  <div class="page key-page">
    <PageHeader title="用户 Key" :meta="headerMeta()">
      <el-button v-if="canEdit" type="primary" @click="openCreateKey(state.userId)">
        <AppIcon name="plus" :size="14" style="margin-right: 5px" />新建 Key
      </el-button>
      <el-button :loading="loading" @click="load">
        <AppIcon name="refresh" :size="14" style="margin-right: 5px" />刷新
      </el-button>
    </PageHeader>

    <div class="toolbar toolbar--filters">
      <AdminUserPicker
        :model-value="state.userId"
        aria-label="按用户筛选 Key"
        @update:model-value="onUserPicked"
      />
      <div class="seg" role="tablist" aria-label="Key 状态">
        <button
          type="button"
          class="seg-btn"
          role="tab"
          :aria-selected="state.status === ''"
          :class="{ 'is-active': state.status === '' }"
          @click="setStatus('')"
        >全部<span v-if="loaded" class="n">{{ counts.all }}</span></button>
        <button
          type="button"
          class="seg-btn"
          role="tab"
          :aria-selected="state.status === 1"
          :class="{ 'is-active': state.status === 1 }"
          @click="setStatus(1)"
        >启用<span v-if="loaded" class="n">{{ counts.enabled }}</span></button>
        <button
          type="button"
          class="seg-btn"
          role="tab"
          :aria-selected="state.status === 0"
          :class="{ 'is-active': state.status === 0 }"
          @click="setStatus(0)"
        >停用<span v-if="loaded" class="n">{{ counts.disabled }}</span></button>
      </div>
      <button
        type="button"
        class="more-toggle"
        :class="{ 'is-open': moreOpen, 'is-active': moreActive > 0 }"
        :aria-expanded="moreOpen"
        aria-controls="key-more-filters"
        @click="moreOpen = !moreOpen"
      >
        <AppIcon name="sliders" :size="14" />
        <span>更多筛选</span>
        <span v-if="moreActive" class="more-toggle__count">{{ moreActive }}</span>
        <AppIcon class="more-toggle__chev" name="chevronDown" :size="12" />
      </button>
      <span class="toolbar__spacer" />
      <span class="toolbar__count">共 {{ total }} 把 · 第 {{ state.page }} / {{ Math.max(1, Math.ceil(total / PAGE_SIZE)) }} 页</span>
    </div>

    <div v-if="moreOpen" id="key-more-filters" class="more-panel" role="group" aria-label="更多筛选">
      <div class="more-field">
        <span class="more-field__label">使用情况</span>
        <div class="seg" role="tablist" aria-label="Key 使用情况">
          <button
            type="button"
            class="seg-btn"
            role="tab"
            :aria-selected="state.usageState === ''"
            :class="{ 'is-active': state.usageState === '' }"
            @click="setUsageState('')"
          >全部</button>
          <button
            type="button"
            class="seg-btn"
            role="tab"
            :aria-selected="state.usageState === 'USED'"
            :class="{ 'is-active': state.usageState === 'USED' }"
            @click="setUsageState('USED')"
          >有调用<span v-if="loaded" class="n">{{ counts.used }}</span></button>
          <button
            type="button"
            class="seg-btn"
            role="tab"
            :aria-selected="state.usageState === 'NEVER'"
            :class="{ 'is-active': state.usageState === 'NEVER' }"
            @click="setUsageState('NEVER')"
          >从未使用<span v-if="loaded" class="n">{{ counts.neverUsed }}</span></button>
        </div>
      </div>
      <div class="more-field">
        <span class="more-field__label">排序</span>
        <el-select
          :model-value="state.sort"
          aria-label="排序字段"
          style="width: 134px"
          @update:model-value="setSort"
        >
          <el-option v-for="opt in SORT_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
        <button
          type="button"
          class="order-toggle"
          :aria-label="`当前${state.order === 'asc' ? '升序' : '降序'}，点击切换`"
          @click="toggleOrder"
        >
          <AppIcon :name="state.order === 'asc' ? 'arrowUp' : 'arrowDown'" :size="13" />
          {{ state.order === 'asc' ? '升序' : '降序' }}
        </button>
      </div>
      <div class="more-field">
        <span class="more-field__label">Key 标题 / 前缀</span>
        <el-input
          v-model="qDraft"
          clearable
          placeholder="搜标题或脱敏前缀"
          aria-label="搜索 Key 标题或前缀"
          style="width: 220px"
          @input="onQInput"
          @keyup.enter="commitQ"
          @blur="commitQ"
          @clear="commitQ"
        />
      </div>
    </div>

    <FilterChips :chips="chips" @remove="removeChip" @clear="clearAll" />

    <div class="sheet key-sheet" v-loading="loading">
      <div v-if="error" class="load-error" role="alert">
        <span>用户 Key 加载失败：{{ error }}</span>
        <button type="button" class="link-btn" @click="load">重试</button>
      </div>
      <template v-else>
        <div v-if="locatorMissing" class="locator-note">
          未在当前筛选结果中找到 Key #{{ state.apiKeyId }}，可能不在本页或已被筛除；可移除「定位 Key」条件。
        </div>
        <div class="sheet__scroll">
          <table v-if="rows.length" class="btable key-table">
            <colgroup>
              <col style="width: 114px" />
              <col />
              <col style="width: 108px" />
              <col style="width: 64px" />
              <col style="width: 208px" />
              <col style="width: 94px" />
              <col style="width: 158px" />
            </colgroup>
            <thead>
              <tr>
                <th>归属用户</th>
                <th>标题 / 备注</th>
                <th>脱敏前缀</th>
                <th>状态</th>
                <th>用量摘要</th>
                <th>创建时间</th>
                <th class="right">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="row in rows"
                :key="row.id"
                class="clickable"
                :class="{ 'is-selected': String(selectedId) === String(row.id) }"
                tabindex="0"
          :aria-label="`查看 Key ${row.title || row.keyPrefix || row.id} 的详情`"
                @click="openRow(row)"
                @keydown="onRowKeydown(row, $event)"
              >
                <td data-label="归属用户">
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
                <td data-label="标题 / 备注">
                  <div class="key-title">
                    <b>{{ row.title || '未命名 Key' }}</b>
                    <span v-if="row.remark" class="key-remark" :title="row.remark">{{ row.remark }}</span>
                  </div>
                </td>
                <td data-label="脱敏前缀">
                  <span class="mono key-prefix">{{ row.keyPrefix || '—' }}…</span>
                </td>
                <td data-label="状态">
                  <span class="state" :class="row.status === 1 ? 'on' : 'off'">{{ row.status === 1 ? '启用' : '停用' }}</span>
                </td>
                <td data-label="用量摘要">
                  <div v-if="hadUsage(row)" class="key-usage">
                    <div class="key-usage__main">
                      <span><b class="num">{{ usageCalls(row) }}</b> 次</span>
                      <span class="key-usage__tok">
                        入 <b class="num">{{ fmtTokens(usageOf(row).promptTokens) }}</b>
                        / 出 <b class="num">{{ fmtTokens(usageOf(row).completionTokens) }}</b>
                      </span>
                    </div>
                    <div class="key-usage__sub">
                      <span>消费 <b class="num">{{ fmtYuan(usageOf(row).userAmount) }}</b></span>
                      <span>最近 {{ fmtTime(usageOf(row).lastUsedAt) }}</span>
                    </div>
                  </div>
                  <div v-else class="key-usage">
                    <div class="key-usage__main">
                      <span class="key-usage__never">从未使用</span>
                      <span class="key-usage__tok">0 次</span>
                    </div>
                    <div class="key-usage__sub">
                      <span>消费 <b class="num">¥0.00</b></span>
                      <span>Token 0</span>
                    </div>
                  </div>
                </td>
                <td data-label="创建时间">
                  <span class="mono key-time">{{ fmtTime(row.createdAt) }}</span>
                </td>
                <td data-label="操作">
                  <div class="key-actions">
                    <el-button
                      v-if="canEdit"
                      link
                      :type="row.status === 1 ? 'warning' : 'success'"
                      @click.stop="toggle(row)"
                    >{{ row.status === 1 ? '停用' : '启用' }}</el-button>
                    <el-button
                      v-if="canEdit"
                      link
                      type="danger"
                      @click.stop="removeKey(row)"
                    >删除</el-button>
                    <el-button link type="primary" @click.stop="goUsage(row)">用量</el-button>
                <el-button link type="primary" @click.stop="openRow(row)">详情</el-button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
          <div v-else-if="!loading && loaded" class="sheet__empty">
            <p class="empty-title">没有符合条件的用户 Key</p>
            <p class="empty-sub">可移除部分筛选条件，或确认该用户是否已创建 Key。</p>
            <button v-if="chips.length" type="button" class="link-btn" @click="clearAll">清空筛选</button>
          </div>
        </div>
        <div v-if="loaded" class="list-pager">
          <span class="list-pager__info">共 {{ total }} 把 · 每页 {{ PAGE_SIZE }} 把 · 当前第 {{ state.page }} / {{ Math.max(1, Math.ceil(total / PAGE_SIZE)) }} 页</span>
          <el-pagination
            :current-page="state.page"
            :page-size="PAGE_SIZE"
            :total="total"
            layout="prev, pager, next"
            @current-change="(p) => navigate({ page: Number(p) || 1 })"
          />
        </div>
      </template>
    </div>

    <KeyDetailDrawer
      :open="!!selectedRow"
      :row="selectedRow"
      :can-edit="canEdit"
      @close="closeDrawer"
      @toggle-status="toggle"
      @reset="resetKey"
      @delete="removeKey"
    />

    <el-dialog
      v-model="createOpen"
      title="新建 Key"
      width="min(480px, calc(100vw - 28px))"
      destroy-on-close
    >
      <el-form label-position="top" @submit.prevent="submitCreateKey">
        <el-form-item label="归属用户" required>
          <AdminUserPicker
            :model-value="createForm.userId"
            aria-label="选择 Key 归属用户"
            @update:model-value="onCreateUserPick"
          />
        </el-form-item>
        <el-form-item label="Key 标题" required>
          <el-input v-model="createForm.title" maxlength="64" placeholder="例如：生产环境 / 本地调试" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input
            v-model="createForm.remark"
            type="textarea"
            :rows="2"
            maxlength="255"
            show-word-limit
            placeholder="可选：用途、负责人等"
          />
        </el-form-item>
      </el-form>
      <p class="dlg-hint">创建后会生成新的明文 Key，仅展示一次；请妥善保存。</p>
      <template #footer>
        <el-button @click="createOpen = false">取消</el-button>
        <el-button type="primary" :loading="createSaving" @click="submitCreateKey">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="secretOpen"
      :title="secretTitle"
      width="min(520px, calc(100vw - 28px))"
      destroy-on-close
    >
      <p class="secret-tip">明文 Key 只显示这一次，关闭后无法再次查看。</p>
      <div class="secret-box">
        <code class="secret-value">{{ secretValue }}</code>
      </div>
      <template #footer>
        <el-button @click="secretOpen = false">关闭</el-button>
        <el-button type="primary" @click="copySecret">
          <AppIcon name="copy" :size="14" style="margin-right: 5px" />复制 Key
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.key-page {
  min-width: 0;
}
.key-page :deep(.filter-chips__label) {
  color: var(--zs-text-muted);
}
.key-page :deep(.user-picker__chip-meta) {
  font-size: 11px;
}
.key-page :deep(.seg-btn .n) {
  color: var(--zs-text-muted);
}
.key-page :deep(.seg-btn.is-active .n) {
  color: var(--zs-accent-deep);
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
.order-toggle {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 32px;
  padding: 0 9px;
  border: 1px solid #cfdded;
  border-radius: var(--zs-radius);
  background: #fff;
  color: var(--zs-text);
  font-size: 12px;
  line-height: 1;
  white-space: nowrap;
  cursor: pointer;
}
.order-toggle:hover {
  border-color: #9bbbe6;
  background: #f8fbff;
  color: var(--zs-accent-deep);
}

/* ---------- 表 ---------- */
.key-sheet {
  min-height: 220px;
}
.key-table {
  min-width: 900px;
}
.key-table td {
  overflow: hidden;
}
.key-table .link-user {
  max-width: 100%;
}
.key-table .link-user b {
  max-width: 100%;
}
.key-table .link-user span {
  font-size: 11px;
}
.key-title {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}
.key-title b {
  overflow: hidden;
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.45;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.key-remark {
  overflow: hidden;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.45;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.key-prefix {
  color: var(--zs-text);
  font-size: 11.5px;
  white-space: nowrap;
}
.key-time {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  white-space: nowrap;
}
.key-usage {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}
.key-usage__main {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 1px 8px;
  color: var(--zs-text);
  font-size: 12px;
  line-height: 1.5;
  white-space: nowrap;
}
.key-usage__main b {
  color: var(--zs-ink);
  font-weight: 600;
}
.key-usage__tok {
  color: var(--zs-text-muted);
  font-size: 11.5px;
}
.key-usage__tok b {
  color: var(--zs-text);
  font-weight: 500;
}
.key-usage__never {
  color: var(--zs-text-muted);
  font-size: 12px;
  font-weight: 500;
}
.key-usage__sub {
  display: flex;
  flex-wrap: wrap;
  gap: 1px 8px;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.5;
  white-space: nowrap;
}
.key-usage__sub b {
  color: var(--zs-text);
  font-weight: 500;
}
.key-actions {
  display: flex;
  flex-wrap: nowrap;
  align-items: center;
  justify-content: flex-end;
  gap: 1px 3px;
}
.key-actions :deep(.el-button) {
  font-size: 12px;
  padding: 2px;
}

/* ---------- 状态提示 ---------- */
.load-error {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 6px 10px;
  padding: 28px 16px;
  color: var(--zs-red);
  font-size: 12.5px;
  line-height: 1.6;
}
.locator-note {
  margin: 0;
  padding: 8px 14px;
  border-bottom: 1px solid var(--zs-line-soft);
  background: #fbfdff;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.6;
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

/* ---------- 响应式：≤760px 改卡片 ---------- */
@media (max-width: 760px) {
  .key-table {
    display: block;
    width: 100%;
    min-width: 0;
    table-layout: auto;
  }
  .key-table colgroup,
  .key-table thead {
    display: none;
  }
  .key-table tbody {
    display: flex;
    flex-direction: column;
    gap: 10px;
    padding: 10px;
  }
  .key-table tbody tr {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px 14px;
    padding: 12px;
    border: 1px solid var(--zs-line-soft);
    border-radius: 12px;
    background: #fff;
  }
  .key-table tbody tr.clickable:hover,
  .key-table tbody tr.clickable:focus-visible,
  .key-table tbody tr:focus-within,
  .key-table tbody tr.is-selected {
    background: #f8fbff;
    outline: none;
    box-shadow: none;
  }
  .key-table td {
    display: block;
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
  .key-table td::before {
    content: attr(data-label);
    display: block;
    margin-bottom: 3px;
    color: var(--zs-text-muted);
    font-size: 11px;
    font-weight: 400;
    line-height: 1.3;
  }
  .key-table td:nth-child(1),
  .key-table td:nth-child(2),
  .key-table td:nth-child(5),
  .key-table td:nth-child(7) {
    grid-column: 1 / -1;
  }
  .key-table td:nth-child(1) {
    padding-bottom: 9px !important;
    border-bottom: 1px solid var(--zs-line-soft) !important;
  }
  .key-table td:nth-child(2) {
    padding-bottom: 8px !important;
    border-bottom: 1px dashed var(--zs-line-soft) !important;
  }
  .key-table td:nth-child(7) {
    padding-top: 8px !important;
    border-top: 1px dashed var(--zs-line-soft) !important;
  }
  .key-table .key-actions {
    justify-content: flex-start;
    flex-wrap: wrap;
    gap: 4px 12px;
  }
  .key-prefix,
  .key-time {
    white-space: normal;
  }
  .key-usage__main,
  .key-usage__sub {
    white-space: normal;
  }
}

.dlg-hint {
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.6;
}

.secret-tip {
  margin: 0 0 10px;
  color: var(--zs-text-muted);
  font-size: 12.5px;
  line-height: 1.6;
}

.secret-box {
  padding: 12px 14px;
  border: 1px solid var(--zs-line);
  border-radius: 10px;
  background: #f7fbff;
}

.secret-value {
  display: block;
  color: var(--zs-ink);
  font-family: var(--zs-font-mono);
  font-size: 12.5px;
  line-height: 1.6;
  word-break: break-all;
}
</style>
