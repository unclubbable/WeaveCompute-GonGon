<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  adjustBalance,
  createAdminUser,
  deleteAdminUser,
  listRoles,
  queryUsers,
  setUserRoles,
  setUserStatus,
} from '../../api/user.js'
import { fmtTime, fmtYuan } from '../../utils/format.js'
import { useAuthStore } from '../../stores/auth.js'
import PageHeader from '../../components/PageHeader.vue'
import AppIcon from '../../components/AppIcon.vue'
import AdminUserPicker from '../../components/AdminUserPicker.vue'
import FilterChips from '../../components/FilterChips.vue'
import UserRelationDrawer from '../../components/user/UserRelationDrawer.vue'

const PAGE_SIZE = 20

const STATUS_TABS = [
  { value: '', label: '全部', countKey: 'all' },
  { value: '1', label: '启用', countKey: 'enabled' },
  { value: '0', label: '停用', countKey: 'disabled' },
]

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const isAdminPage = computed(() => route.meta?.userKind === 'admin')
const canEdit = computed(() => auth.hasPerm('btn:user:edit'))
const canGrant = computed(() => auth.hasPerm('btn:user:balance:grant'))
const canCreateKey = computed(
  () => auth.hasPerm('btn:user:key:edit') || auth.hasPerm('btn:model:key:edit'),
)
const myUserId = computed(() => auth.state.user?.userId)
const pageTitle = computed(() => route.meta?.title || (isAdminPage.value ? '管理端用户' : '用户'))

const loading = ref(false)
const loadError = ref('')
const rows = ref([])
const total = ref(0)
const stats = ref(null)
const statusCounts = ref(null)

const roleOptions = ref([])
const roleLoading = ref(false)

const filter = reactive({ userId: '', status: '', roleCode: '', page: 1 })

/** 抽屉是行级局部状态：行点击只开抽屉，不改筛选；只有 ?userId= 的深链才会自动打开。 */
const drawerUserId = ref(null)
const drawerSnapshot = ref(null)
const pendingOpenUserId = ref(null)

let reqSeq = 0
let lastPath = null
let lastUserId = ''

function qv(value) {
  if (Array.isArray(value)) return value.length ? String(value[0] ?? '') : ''
  return value == null ? '' : String(value)
}

function filterFromQuery(query) {
  const rawUser = qv(query.userId).trim()
  const userId = /^\d+$/.test(rawUser) && Number(rawUser) > 0 ? String(Number(rawUser)) : ''
  const rawStatus = qv(query.status).trim()
  const status = rawStatus === '1' || rawStatus === '0' ? rawStatus : ''
  const roleCode = qv(query.roleCode).trim()
  const pageText = qv(query.page).trim()
  const pageNum = /^\d+$/.test(pageText) ? Number(pageText) : 1
  const page = pageNum > 1 ? Math.min(pageNum, 100000) : 1
  return { userId, status, roleCode, page }
}

function queryOf(f) {
  const query = {}
  if (f.userId !== '' && f.userId != null) query.userId = String(f.userId)
  if (f.status !== '') query.status = String(f.status)
  if (f.roleCode) query.roleCode = f.roleCode
  if (f.page > 1) query.page = String(f.page)
  return query
}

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

const routeKey = computed(() => {
  const query = route.query
  const parts = ['userId', 'status', 'roleCode', 'page'].map((key) => `${key}=${qv(query[key])}`)
  return `${route.path}?${parts.join('&')}`
})

watch(
  routeKey,
  () => {
    const isInitial = lastPath === null
    const pathChanged = !isInitial && lastPath !== route.path
    const prevUserId = lastUserId
    const next = filterFromQuery(route.query)
    lastPath = route.path
    lastUserId = next.userId
    Object.assign(filter, next)

    if (pathChanged) {
      stats.value = null
      statusCounts.value = null
      rows.value = []
      total.value = 0
    }

    if (next.userId !== '' && (isInitial || pathChanged || next.userId !== prevUserId)) {
      pendingOpenUserId.value = next.userId
    }
    if (next.userId === '') {
      pendingOpenUserId.value = null
      if (drawerUserId.value != null) closeDrawer()
    }

    loadUsers(true)
  },
  { immediate: true },
)

async function loadUsers(showLoading = true) {
  const ticket = ++reqSeq
  if (showLoading) loading.value = true
  loadError.value = ''
  try {
    const params = {
      kind: isAdminPage.value ? 'admin' : 'client',
      page: filter.page,
      pageSize: PAGE_SIZE,
    }
    if (filter.userId !== '') params.userId = filter.userId
    if (filter.status !== '') params.status = filter.status
    if (filter.roleCode) params.roleCode = filter.roleCode

    const data = (await queryUsers(params)) || {}
    if (ticket !== reqSeq) return

    const items = Array.isArray(data.items) ? data.items : []

    // 其他页面（流水/账本/预警）的用户深链可能指向管理端用户：
    // 「用户」页只查用户端账号；若深链目标是管理端用户，转到系统管理 → 管理端用户。
    if (!isAdminPage.value && pendingOpenUserId.value != null && !items.length) {
      const wanted = String(pendingOpenUserId.value)
      try {
        const probe = (await queryUsers({ kind: 'all', userId: wanted, page: 1, pageSize: 1 })) || {}
        if (ticket !== reqSeq) return
        const hit = (Array.isArray(probe.items) ? probe.items : [])
          .find((item) => String(item.userId) === wanted)
        if (hit && (hit.roles || []).length && router.resolve('/system/admins').matched.length) {
          pendingOpenUserId.value = null
          loading.value = false
          router.replace({ path: '/system/admins', query: { ...route.query } })
          return
        }
      } catch {
        /* 探针失败不阻断正常空列表展示 */
      }
    }

    rows.value = items
    total.value = Number(data.total) || 0
    stats.value = data.stats || null
    statusCounts.value = data.statusCounts || null

    // 删除/降级后当前页可能越界：按后端 total 回到最后一页。
    if (!items.length && filter.page > 1 && total.value > 0) {
      const lastPage = Math.max(1, Math.ceil(total.value / PAGE_SIZE))
      if (lastPage !== filter.page) {
        commit({ page: lastPage })
        return
      }
    }

    if (pendingOpenUserId.value != null) {
      const wanted = String(pendingOpenUserId.value)
      const hit = items.find((row) => String(row.userId) === wanted)
      pendingOpenUserId.value = null
      if (hit) openDrawer(hit)
    }
  } catch (e) {
    if (ticket !== reqSeq) return
    rows.value = []
    total.value = 0
    loadError.value = e?.message || '加载用户失败'
    pendingOpenUserId.value = null
    ElMessage.error(loadError.value)
  } finally {
    if (ticket === reqSeq) loading.value = false
  }
}

async function loadRoles(showError = true) {
  roleLoading.value = true
  try {
    roleOptions.value = (await listRoles()) || []
  } catch (e) {
    if (showError) ElMessage.error(e?.message || '加载角色失败')
  } finally {
    roleLoading.value = false
  }
}

async function refreshAll() {
  await Promise.all([loadUsers(true), loadRoles()])
}

onMounted(() => {
  loadRoles()
})

const roleSelectOptions = computed(() =>
  roleOptions.value.map((r) => ({
    ...r,
    label: `${r.roleName || r.roleCode} · ${r.roleCode}`,
  })),
)

function roleLabel(code) {
  const hit = roleOptions.value.find((r) => r.roleCode === code)
  return hit?.roleName || code
}

const chips = computed(() => {
  const list = []
  if (filter.userId !== '') {
    const hit = rows.value.find((row) => String(row.userId) === String(filter.userId))
    list.push({
      key: 'userId',
      label: hit ? `用户 ${hit.nickname || `#${hit.userId}`} · #${hit.userId}` : `用户 #${filter.userId}`,
    })
  }
  if (filter.status !== '') {
    list.push({ key: 'status', label: `状态 ${filter.status === '1' ? '启用' : '停用'}` })
  }
  if (filter.roleCode) {
    list.push({ key: 'roleCode', label: `角色 ${roleLabel(filter.roleCode)}` })
  }
  return list
})

const hasActiveFilter = computed(
  () =>
    filter.userId !== '' ||
    filter.status !== '' ||
    filter.roleCode !== '',
)

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))

const emptyText = computed(() => {
  if (hasActiveFilter.value) return '没有符合当前筛选的用户'
  return isAdminPage.value ? '暂无管理端用户' : '暂无用户'
})

function removeChip(key) {
  if (key === 'userId') {
    pendingOpenUserId.value = null
    commit({ userId: '' })
  } else if (key === 'status') {
    commit({ status: '' })
  } else if (key === 'roleCode') {
    commit({ roleCode: '' })
  }
}

function clearAll() {
  pendingOpenUserId.value = null
  commit({ userId: '', status: '', roleCode: '', page: 1 })
}

function onUserPick(value) {
  const userId = value == null || value === '' ? '' : String(value)
  commit({ userId })
}

function onRoleChange(value) {
  const roleCode = value == null ? '' : String(value)
  commit({ roleCode })
}

function onPageChange(page) {
  const next = Number(page)
  if (!Number.isFinite(next) || next < 1 || next === filter.page) return
  commit({ page: next })
}

function isSelf(row) {
  return row != null && myUserId.value != null && Number(row.userId) === Number(myUserId.value)
}

/** 列表、对话框一律只展示脱敏手机号；旧响应缺少 phoneMasked 时在前端兜底脱敏。 */
function maskedPhone(row) {
  if (!row) return '—'
  if (row.phoneMasked) return row.phoneMasked
  const phone = String(row.phone || '')
  if (!phone) return '—'
  if (phone.length <= 4) return '****'
  if (phone.length <= 7) return `****${phone.slice(-4)}`
  return `${phone.slice(0, 3)}****${phone.slice(-4)}`
}

function openDrawer(row) {
  if (!row) return
  drawerUserId.value = row.userId
  drawerSnapshot.value = row
}

function closeDrawer() {
  drawerUserId.value = null
  drawerSnapshot.value = null
}

const drawerUser = computed(() => {
  if (drawerUserId.value == null) return null
  const wanted = String(drawerUserId.value)
  return rows.value.find((row) => String(row.userId) === wanted) || drawerSnapshot.value
})

/* ---------- 行操作：沿用原有真实接口与确认逻辑 ---------- */

async function toggleStatus(row) {
  if (!canEdit.value || !row) return
  if (isSelf(row) && row.status === 1) {
    ElMessage.warning('不能停用当前登录账号')
    return
  }
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      next === 1 ? `确认启用「${row.nickname || maskedPhone(row)}」？` : `确认停用「${row.nickname || maskedPhone(row)}」？`,
      next === 1 ? '启用' : '停用',
      { type: 'warning', confirmButtonText: next === 1 ? '启用' : '停用', cancelButtonText: '取消' },
    )
    await setUserStatus(row.userId, next)
    ElMessage.success(next === 1 ? '已启用' : '已停用')
    await loadUsers(false)
  } catch (e) {
    if (e !== 'cancel' && e !== 'close' && e?.message) ElMessage.error(e.message)
  }
}

const roleOpen = ref(false)
const roleSaving = ref(false)
const roleTarget = ref(null)
const roleCodes = ref([])
const roleMode = ref('edit') // promote | edit

function openPromote(row) {
  if (!canEdit.value || !row) return
  roleMode.value = 'promote'
  roleTarget.value = row
  roleCodes.value = []
  roleOpen.value = true
}

function openRoles(row) {
  if (!canEdit.value || !row) return
  roleMode.value = 'edit'
  roleTarget.value = row
  roleCodes.value = [...(row.roles || [])]
  roleOpen.value = true
}

async function demote(row) {
  if (!canEdit.value || !row || !(row.roles || []).length) return
  if (isSelf(row)) {
    ElMessage.warning('不能把自己降为用户端账号')
    return
  }
  try {
    await ElMessageBox.confirm(
      `确认将「${row.nickname || maskedPhone(row)}」降为用户端用户？将清空全部管理角色，对方无法再登录管理中台。`,
      '降为用户端',
      { type: 'warning', confirmButtonText: '确认降级', cancelButtonText: '取消' },
    )
    await setUserRoles(row.userId, [])
    ElMessage.success('已降为用户端用户')
    await loadUsers(false)
  } catch (e) {
    if (e !== 'cancel' && e !== 'close' && e?.message) ElMessage.error(e.message)
  }
}

async function saveRoles() {
  if (!roleTarget.value) return
  if (roleMode.value === 'promote' && roleCodes.value.length === 0) {
    ElMessage.warning('升为管理端须至少选择一个角色')
    return
  }
  if (isSelf(roleTarget.value) && roleCodes.value.length === 0) {
    ElMessage.warning('不能清空当前账号的管理角色')
    return
  }
  roleSaving.value = true
  try {
    await setUserRoles(roleTarget.value.userId, roleCodes.value)
    ElMessage.success(roleMode.value === 'promote' ? '已升为管理端用户' : '角色已更新')
    roleOpen.value = false
    await loadUsers(false)
  } catch (e) {
    ElMessage.error(e?.message || '更新失败')
  } finally {
    roleSaving.value = false
  }
}

function goCreateKey(user) {
  if (!canCreateKey.value || !user?.userId) return
  closeDrawer()
  router.push({ path: '/user/keys', query: { userId: String(user.userId), create: '1' } })
}

async function removeUser(user) {
  if (!canEdit.value || !user?.userId) return
  if (isSelf(user)) {
    ElMessage.warning('不能删除当前登录账号')
    return
  }
  try {
    await ElMessageBox.confirm(
      `确认删除用户「${user.nickname || maskedPhone(user)}」？将同时删除该用户的 Key、会话、调用、流水、预警与余额数据，且不可恢复。`,
      '删除用户',
      {
        type: 'warning',
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        confirmButtonClass: 'el-button--danger',
      },
    )
    await deleteAdminUser(user.userId)
    ElMessage.success('已删除用户')
    closeDrawer()
    if (String(filter.userId) === String(user.userId)) commit({ userId: '', page: 1 })
    else await loadUsers(false)
  } catch (e) {
    if (e !== 'cancel' && e !== 'close' && e?.message) ElMessage.error(e.message)
  }
}

/* ---------- 新建用户 / 管理端用户 ---------- */

const createOpen = ref(false)
const createSaving = ref(false)
const createForm = reactive({ phone: '', nickname: '', password: '', roleCodes: [] })

function openCreate() {
  if (!canEdit.value) return
  Object.assign(createForm, { phone: '', nickname: '', password: '', roleCodes: [] })
  createOpen.value = true
}

async function submitCreate() {
  const phone = String(createForm.phone || '').trim()
  const password = String(createForm.password || '')
  const nickname = String(createForm.nickname || '').trim()
  if (!/^1\d{10}$/.test(phone)) {
    ElMessage.warning('请输入 11 位手机号')
    return
  }
  if (password.length < 6 || password.length > 32) {
    ElMessage.warning('密码长度需为 6-32 位')
    return
  }
  if (isAdminPage.value && createForm.roleCodes.length === 0) {
    ElMessage.warning('请至少选择一个管理角色')
    return
  }
  createSaving.value = true
  try {
    const created = (await createAdminUser({ phone, password, nickname })) || {}
    const newId = created.userId
    if (isAdminPage.value && createForm.roleCodes.length) {
      try {
        await setUserRoles(newId, [...createForm.roleCodes])
      } catch (e) {
        ElMessage.warning(`用户已创建，但角色未保存：${e?.message || '请到列表中设置角色'}`)
        createOpen.value = false
        router.push({ path: '/user/clients', query: { userId: String(newId) } })
        return
      }
    }
    ElMessage.success(isAdminPage.value ? '已新建管理端用户' : '已新建用户')
    createOpen.value = false
    pendingOpenUserId.value = String(newId)
    commit({ userId: String(newId), status: '', roleCode: '', page: 1 })
    await loadUsers(false)
  } catch (e) {
    ElMessage.error(e?.message || '新建用户失败')
  } finally {
    createSaving.value = false
  }
}

/* ---------- 余额 ---------- */

const balOpen = ref(false)
const balSaving = ref(false)
const balTarget = ref(null)
const balForm = reactive({
  yuan: 1,
  permanent: true,
  expireAt: '',
  remark: '',
})

function openBalance(row) {
  if (!canGrant.value || !row) return
  balTarget.value = row
  balForm.yuan = 1
  balForm.permanent = true
  balForm.expireAt = ''
  balForm.remark = ''
  balOpen.value = true
}

async function saveBalance() {
  if (!balTarget.value) return
  const yuan = Number(balForm.yuan)
  if (!Number.isFinite(yuan) || yuan === 0) {
    ElMessage.warning('金额不能为 0')
    return
  }
  const remark = String(balForm.remark || '').trim()
  if (!remark) {
    ElMessage.warning('原因必填')
    return
  }
  const amountCents = Math.round(yuan * 100)
  const permanent = amountCents > 0 ? !!balForm.permanent : true
  let expireAt
  if (amountCents > 0 && !permanent) {
    if (!balForm.expireAt) {
      ElMessage.warning('非永久发放须填写过期时间')
      return
    }
    expireAt = String(balForm.expireAt).replace('T', ' ')
    if (expireAt.length === 16) expireAt += ':00'
  }
  balSaving.value = true
  try {
    const data = await adjustBalance(balTarget.value.userId, {
      amountCents,
      permanent,
      expireAt,
      remark,
    })
    ElMessage.success(`已调整，可用余额 ${fmtYuan(data?.availableCents)}`)
    balOpen.value = false
    await loadUsers(false)
  } catch (e) {
    ElMessage.error(e?.message || '调余额失败')
  } finally {
    balSaving.value = false
  }
}
</script>

<template>
  <div class="page user-page">
    <PageHeader :title="pageTitle">
      <el-button v-if="canEdit" type="primary" @click="openCreate">
        <AppIcon name="plus" :size="14" style="margin-right: 5px" />
        {{ isAdminPage ? '新建管理端用户' : '新建用户' }}
      </el-button>
      <el-button :disabled="loading" @click="refreshAll">
        <AppIcon name="refresh" :size="14" style="margin-right: 5px" />刷新
      </el-button>
    </PageHeader>

    <div class="statline statline--bordered user-stats" role="group" aria-label="用户统计（当前页面范围全量）">
      <div class="statline__item">
        <span class="statline__label">总用户</span>
        <span class="statline__value num">{{ stats ? stats.total : '—' }}</span>
      </div>
      <div class="statline__item">
        <span class="statline__label">启用</span>
        <span class="statline__value num">{{ stats ? stats.enabled : '—' }}</span>
      </div>
      <div class="statline__item">
        <span class="statline__label">停用</span>
        <span class="statline__value num">{{ stats ? stats.disabled : '—' }}</span>
      </div>
      <div v-if="isAdminPage" class="statline__item">
        <span class="statline__label">有管理角色</span>
        <span class="statline__value is-accent num">{{ stats ? stats.withAdminRole : '—' }}</span>
      </div>
    </div>

    <div class="toolbar toolbar--filters user-toolbar">
      <AdminUserPicker
        :model-value="filter.userId"
        :kind="isAdminPage ? 'admin' : 'client'"
        placeholder="按昵称 / 手机号 / 用户 ID 选人"
        aria-label="按用户筛选"
        @update:model-value="onUserPick"
      />

      <div class="seg" role="tablist" aria-label="用户状态">
        <button
          v-for="tab in STATUS_TABS"
          :key="tab.countKey"
          type="button"
          class="seg-btn"
          :class="{ 'is-active': filter.status === tab.value }"
          role="tab"
          :aria-selected="filter.status === tab.value"
          @click="commit({ status: tab.value })"
        >
          {{ tab.label }}<span v-if="statusCounts" class="n">{{ statusCounts[tab.countKey] ?? 0 }}</span>
        </button>
      </div>

      <el-select
        v-if="isAdminPage"
        class="role-select"
        :model-value="filter.roleCode"
        filterable
        clearable
        placeholder="全部角色"
        aria-label="按角色筛选"
        :loading="roleLoading"
        @update:model-value="onRoleChange"
      >
        <el-option v-for="r in roleSelectOptions" :key="r.roleCode" :label="r.label" :value="r.roleCode">
          <span class="role-opt">
            <span class="role-opt__name">{{ r.roleName }}</span>
            <span class="role-opt__meta">{{ r.roleCode }} · {{ r.userCount ?? 0 }} 人</span>
          </span>
        </el-option>
      </el-select>
    </div>

    <FilterChips v-if="chips.length" :chips="chips" @remove="removeChip" @clear="clearAll" />

    <div
      class="sheet user-sheet"
      v-loading="loading"
      element-loading-text="加载中…"
      element-loading-background="rgba(255, 255, 255, 0.72)"
    >
      <div v-if="loadError" class="load-error" role="alert">
        <AppIcon name="info" :size="17" />
        <div class="load-error__copy">
          <b>用户列表加载失败</b>
          <span>{{ loadError }}</span>
        </div>
        <el-button size="small" @click="loadUsers(true)">重试</el-button>
      </div>

      <template v-else>
        <div class="sheet__scroll">
          <table v-if="rows.length" class="btable user-table">
            <colgroup>
              <col style="width: 23%" />
              <col style="width: 15%" />
              <col style="width: 11%" />
              <col style="width: 8%" />
              <col style="width: 12%" />
              <col style="width: 31%" />
            </colgroup>
            <thead>
              <tr>
                <th>用户身份</th>
                <th>角色</th>
                <th class="right">可用余额</th>
                <th>状态</th>
                <th>注册时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="row in rows"
                :key="row.userId"
                class="clickable"
                :class="{ 'is-selected': String(drawerUserId) === String(row.userId) }"
                tabindex="0"
          :aria-label="`查看 ${row.nickname || '用户'} 的用户详情`"
                @click="openDrawer(row)"
                @keydown.enter.self.prevent="openDrawer(row)"
              >
                <td>
                  <div class="u-main">
                    <div class="u-name">
                      <span class="u-nick" :title="row.nickname || '未设昵称'">{{ row.nickname || '未设昵称' }}</span>
                      <span v-if="isSelf(row)" class="me">我</span>
                    </div>
                    <div class="u-meta">
                      <span class="mono">#{{ row.userId }}</span>
                      <span class="u-dot" aria-hidden="true" />
                      <span class="mono">{{ maskedPhone(row) }}</span>
                    </div>
                  </div>
                </td>
                <td>
                  <div v-if="(row.roles || []).length" class="role-names">
                    <span
                      v-for="code in row.roles"
                      :key="code"
                      class="role-name"
                      :title="`角色码 ${code}`"
                    >{{ roleLabel(code) }}</span>
                  </div>
                  <span v-else class="muted-soft">无管理角色</span>
                </td>
                <td class="right">
                  <span class="num-cell money-cell">{{ fmtYuan(row.availableCents) }}</span>
                </td>
                <td>
                  <span class="state" :class="row.status === 1 ? 'on' : 'off'">{{ row.status === 1 ? '启用' : '停用' }}</span>
                </td>
                <td>
                  <span class="num-cell time-cell" :title="row.createdAt || ''">{{ fmtTime(row.createdAt) }}</span>
                </td>
                <td>
                  <div class="acts">
                    <button
                      type="button"
                      class="link-btn"
                  title="查看用户详情"
                      @click.stop="openDrawer(row)"
                >详情</button>
                    <button
                      v-if="canCreateKey"
                      type="button"
                      class="link-btn"
                      @click.stop="goCreateKey(row)"
                    >新建 Key</button>
                    <button
                      v-if="canGrant"
                      type="button"
                      class="link-btn"
                      @click.stop="openBalance(row)"
                    >调余额</button>
                    <template v-if="canEdit">
                      <button
                        v-if="!(row.roles || []).length"
                        type="button"
                        class="link-btn"
                        @click.stop="openPromote(row)"
                      >升为管理端</button>
                      <template v-else>
                        <button type="button" class="link-btn" @click.stop="openRoles(row)">改角色</button>
                        <button
                          type="button"
                          class="link-btn is-warn"
                          :disabled="isSelf(row)"
                          :title="isSelf(row) ? '不能把自己降为用户端账号' : ''"
                          @click.stop="demote(row)"
                        >降为用户端</button>
                      </template>
                      <button
                        type="button"
                        class="link-btn"
                        :class="row.status === 1 ? 'is-warn' : 'is-ok'"
                        :disabled="isSelf(row) && row.status === 1"
                        :title="isSelf(row) && row.status === 1 ? '不能停用当前登录账号' : ''"
                        @click.stop="toggleStatus(row)"
                      >{{ row.status === 1 ? '停用' : '启用' }}</button>
                      <button
                        type="button"
                        class="link-btn is-warn"
                        :disabled="isSelf(row)"
                        :title="isSelf(row) ? '不能删除当前登录账号' : '删除用户及其业务数据'"
                        @click.stop="removeUser(row)"
                      >删除</button>
                    </template>
                    <span v-if="!canEdit && !canGrant" class="muted-soft">只读</span>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>

          <div v-else-if="!loading" class="empty-block">
            <p class="sheet__empty">{{ emptyText }}</p>
            <el-button v-if="hasActiveFilter" size="small" @click="clearAll">清空筛选</el-button>
          </div>
        </div>

        <div class="list-pager">
          <span class="list-pager__info">
            共 {{ total }} 人<template v-if="total > 0"> · 第 {{ filter.page }} / {{ totalPages }} 页</template>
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
      </template>
    </div>

    <UserRelationDrawer
      :open="drawerUser != null"
      :user="drawerUser"
      :roles="roleOptions"
      :can-edit="canEdit"
      :can-create-key="canCreateKey"
      @close="closeDrawer"
      @delete="removeUser"
      @create-key="goCreateKey"
    />

    <el-dialog
      v-model="roleOpen"
      :title="roleMode === 'promote' ? '升为管理端用户' : '设置管理角色'"
      width="min(460px, calc(100vw - 28px))"
      destroy-on-close
      @closed="roleTarget = null"
    >
      <p v-if="roleTarget" class="dlg-tip">
        {{ roleTarget.nickname || '未设昵称' }} · <span class="mono">{{ maskedPhone(roleTarget) }}</span>
        <span v-if="isSelf(roleTarget)">（当前账号）</span>
      </p>
      <p class="dlg-hint" style="margin-bottom: 12px">
        管理角色只控制<strong>管理中台</strong>能进哪些页、能点哪些按钮；与用户官网登录无关。
      </p>
      <el-checkbox-group v-model="roleCodes" class="role-group">
        <el-checkbox v-for="r in roleSelectOptions" :key="r.roleCode" :value="r.roleCode">
          {{ r.roleName }}<span class="check-code">{{ r.roleCode }}</span>
        </el-checkbox>
      </el-checkbox-group>
      <p v-if="roleMode === 'promote'" class="dlg-hint">须至少选一个角色；保存后该账号可登录管理中台。</p>
      <p v-else class="dlg-hint">清空全部角色等于降为用户端（当前登录账号不允许清空）。</p>
      <template #footer>
        <el-button @click="roleOpen = false">取消</el-button>
        <el-button type="primary" :loading="roleSaving" @click="saveRoles">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="balOpen"
      title="调整余额"
      width="min(460px, calc(100vw - 28px))"
      destroy-on-close
      @closed="balTarget = null"
    >
      <p v-if="balTarget" class="dlg-tip">
        {{ balTarget.nickname || '未设昵称' }} · 当前可用 {{ fmtYuan(balTarget.availableCents) }}
      </p>
      <el-form label-width="96px" @submit.prevent>
        <el-form-item label="金额（元）" required>
          <el-input-number v-model="balForm.yuan" :step="1" :precision="2" controls-position="right" style="width: 100%" />
          <p class="dlg-hint">正数为发放，负数为扣减。</p>
        </el-form-item>
        <el-form-item v-if="Number(balForm.yuan) > 0" label="有效期">
          <el-checkbox v-model="balForm.permanent">永久</el-checkbox>
          <el-date-picker
            v-if="!balForm.permanent"
            v-model="balForm.expireAt"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="过期时间"
            style="width: 100%; margin-top: 8px"
          />
        </el-form-item>
        <el-form-item label="原因" required>
          <el-input
            v-model="balForm.remark"
            type="textarea"
            :rows="2"
            maxlength="255"
            show-word-limit
            placeholder="必填，写入账本备注"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="balOpen = false">取消</el-button>
        <el-button type="primary" :loading="balSaving" @click="saveBalance">确认</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="createOpen"
      :title="isAdminPage ? '新建管理端用户' : '新建用户'"
      width="min(480px, calc(100vw - 28px))"
      destroy-on-close
    >
      <el-form label-position="top" @submit.prevent="submitCreate">
        <el-form-item label="手机号" required>
          <el-input
            v-model="createForm.phone"
            maxlength="11"
            inputmode="numeric"
            placeholder="11 位手机号，用于登录"
            autocomplete="off"
          />
        </el-form-item>
        <el-form-item label="昵称">
          <el-input v-model="createForm.nickname" maxlength="64" placeholder="不填则使用默认昵称" />
        </el-form-item>
        <el-form-item label="初始密码" required>
          <el-input
            v-model="createForm.password"
            type="password"
            show-password
            maxlength="32"
            placeholder="6-32 位"
            autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item v-if="isAdminPage" label="管理角色" required>
          <el-checkbox-group v-model="createForm.roleCodes">
            <el-checkbox v-for="r in roleSelectOptions" :key="r.roleCode" :value="r.roleCode">
              {{ r.roleName }}<span class="check-code">{{ r.roleCode }}</span>
            </el-checkbox>
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <p class="dlg-hint">新账号按注册规则发放注册赠金。</p>
      <template #footer>
        <el-button @click="createOpen = false">取消</el-button>
        <el-button type="primary" :loading="createSaving" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.user-page {
  gap: 12px;
}
.user-stats {
  width: 100%;
}
.user-toolbar {
  row-gap: 8px;
}
.role-select {
  width: 224px;
  max-width: 100%;
}
.role-opt {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  min-width: 0;
}
.role-opt__name {
  overflow: hidden;
  color: var(--zs-ink);
  font-size: 12.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.role-opt__meta {
  flex: none;
  color: var(--zs-text-muted);
  font-family: var(--zs-font-num);
  font-size: 11px;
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
.more-panel__opts {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.more-opt {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 7px 8px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--zs-text);
  text-align: left;
  cursor: pointer;
}
.more-opt:hover {
  background: #f5f9ff;
}
.more-opt.is-active {
  background: #eef6ff;
}
.more-opt__dot {
  position: relative;
  flex: none;
  width: 14px;
  height: 14px;
  border: 1px solid #a9c2de;
  border-radius: 50%;
  background: #fff;
}
.more-opt.is-active .more-opt__dot {
  border-color: var(--zs-accent);
}
.more-opt.is-active .more-opt__dot::after {
  content: "";
  position: absolute;
  inset: 3px;
  border-radius: 50%;
  background: var(--zs-accent);
}
.more-opt__copy {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.more-opt__copy b {
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.45;
}
.more-opt__copy > span {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.45;
}

.user-sheet .sheet__scroll {
  min-height: 176px;
}
.user-table {
  min-width: 900px;
}
.user-table td {
  vertical-align: middle;
}
.u-main {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}
.u-name {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.u-nick {
  overflow: hidden;
  color: var(--zs-ink);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.45;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.me {
  display: inline-flex;
  align-items: center;
  flex: none;
  height: 18px;
  padding: 0 4px;
  border: 1px solid #bdd5f2;
  border-radius: 5px;
  color: var(--zs-accent-deep);
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
}
.u-meta {
  display: flex;
  align-items: center;
  gap: 5px;
  min-width: 0;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.5;
  white-space: nowrap;
}
.u-meta .mono {
  font-size: 11px;
}
.u-dot {
  flex: none;
  width: 2.5px;
  height: 2.5px;
  border-radius: 50%;
  background: #9db6d0;
}
.role-names {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 1px 0;
  min-width: 0;
}
.role-name {
  color: var(--zs-text);
  font-size: 12.5px;
  line-height: 1.55;
}
.role-name + .role-name::before {
  content: "·";
  margin: 0 6px;
  color: #9db6d0;
}
.money-cell {
  color: var(--zs-ink);
  font-weight: 500;
}
.time-cell {
  color: var(--zs-text-secondary);
  font-size: 12px;
}
.acts {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 1px 10px;
}
.empty-block {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding-bottom: 18px;
}
.empty-block .sheet__empty {
  padding-bottom: 4px;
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
}
.load-error__copy b {
  color: var(--zs-text);
  font-size: 12.5px;
  font-weight: 600;
}
.dlg-tip {
  margin: 0 0 14px;
  color: var(--zs-text-muted);
  font-size: 13px;
}
.dlg-hint {
  margin: 6px 0 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.5;
}
.role-group {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
}
.check-code {
  margin-left: 6px;
  color: var(--zs-text-muted);
  font-family: var(--zs-font-num);
  font-size: 11px;
}
@media (max-width: 480px) {
  .role-select {
    width: 100%;
  }
}
</style>
