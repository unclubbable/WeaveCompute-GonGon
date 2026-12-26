<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createRole,
  deleteRole,
  listPermissions,
  listRoles,
  updateRole,
} from '../../api/user.js'
import { useAuthStore } from '../../stores/auth.js'
import PageHeader from '../../components/PageHeader.vue'
import AppIcon from '../../components/AppIcon.vue'

const auth = useAuthStore()
const canEdit = computed(() => auth.hasPerm('btn:user:role:edit'))

const GROUP_ORDER = ['menu:user', 'menu:bill', 'menu:model', 'menu:system']
const GROUP_LABELS = {
  'menu:user': '用户',
  'menu:bill': '财务',
  'menu:model': '模型',
  'menu:system': '系统',
}

const loading = ref(false)
const loadError = ref('')
const roles = ref([])
const permissions = ref([])
const selectedId = ref(null)

const roleKeyword = ref('')
const permKeyword = ref('')

/** 当前角色的权限草稿；切换角色、保存成功或还原时由角色 canonical permCodes 重建。 */
const draftCodes = ref([])
const savingPerms = ref(false)

const selected = computed(() => roles.value.find((r) => r.id === selectedId.value) || null)

/* ---------- 权限树：只按 parentCode 归树，不写死权限点 ---------- */

const tree = computed(() => {
  const nodes = permissions.value
    .filter((p) => p && p.permCode)
    .map((p) => ({ ...p, children: [], descendantCodes: [], subtreeCodes: [] }))
  const map = new Map(nodes.map((n) => [n.permCode, n]))
  const roots = []
  for (const node of nodes) {
    const parent = node.parentCode ? map.get(node.parentCode) : null
    if (parent) parent.children.push(node)
    else roots.push(node)
  }

  const rank = (code) => {
    const index = GROUP_ORDER.indexOf(code)
    return index === -1 ? GROUP_ORDER.length : index
  }
  roots.sort((a, b) => rank(a.permCode) - rank(b.permCode))

  function annotate(node) {
    const descendants = []
    for (const child of node.children) {
      descendants.push(child.permCode, ...annotate(child))
    }
    node.descendantCodes = descendants
    node.subtreeCodes = [node.permCode, ...descendants]
    return descendants
  }
  roots.forEach(annotate)
  return roots
})

const nodeByCode = computed(() => {
  const map = new Map()
  const walk = (node) => {
    map.set(node.permCode, node)
    node.children.forEach(walk)
  }
  tree.value.forEach(walk)
  return map
})

const parentByCode = computed(() => {
  const map = new Map()
  for (const p of permissions.value) {
    if (p && p.permCode) map.set(p.permCode, p.parentCode || null)
  }
  return map
})

const allPermCodes = computed(() => tree.value.flatMap((root) => root.subtreeCodes))
const allPermCodeSet = computed(() => new Set(allPermCodes.value))
const totalPermCount = computed(() => allPermCodes.value.length)
const draftSet = computed(() => new Set(draftCodes.value))
const selectedCount = computed(() => {
  let count = 0
  for (const code of draftCodes.value) {
    if (allPermCodeSet.value.has(code)) count += 1
  }
  return count
})

function knownPermCount(role) {
  const known = allPermCodeSet.value
  let count = 0
  for (const code of role?.permCodes || []) {
    if (known.has(code)) count += 1
  }
  return count
}

function signature(codes) {
  return [...new Set(codes || [])].sort().join('|')
}

const dirty = computed(() => {
  if (!selected.value) return false
  return signature(draftCodes.value) !== signature(selected.value.permCodes || [])
})

const readonlyTree = computed(() => !canEdit.value || !!selected.value?.builtIn)

const treeHint = computed(() => {
  if (!selected.value) return ''
  if (selected.value.builtIn) return 'SUPER 内置权限受保护，权限树只读；仍可修改角色名称。'
  if (!canEdit.value) return '当前账号没有角色编辑权限，仅可查看权限配置。'
  return ''
})

function useRoleDraft(role) {
  draftCodes.value = [...(role?.permCodes || [])]
}

function isChecked(node) {
  return node.subtreeCodes.every((code) => draftSet.value.has(code))
}

function isIndeterminate(node) {
  if (isChecked(node)) return false
  return node.subtreeCodes.some((code) => draftSet.value.has(code))
}

function addAncestors(set, node) {
  let parent = parentByCode.value.get(node.permCode) || null
  let guard = 0
  while (parent && guard++ < 24) {
    set.add(parent)
    parent = parentByCode.value.get(parent) || null
  }
}

function pruneAncestors(set, node) {
  let parent = parentByCode.value.get(node.permCode) || null
  let guard = 0
  while (parent && guard++ < 24) {
    const ancestor = nodeByCode.value.get(parent)
    if (!ancestor) break
    const stillUsed = ancestor.descendantCodes.some((code) => set.has(code))
    if (stillUsed) break
    set.delete(parent)
    parent = parentByCode.value.get(parent) || null
  }
}

/**
 * 勾选：节点整棵子树 + 祖先；取消：节点整棵子树，并清理不再有选中后代的祖先。
 * 父节点复选框只在整棵子树全选时呈现 checked，部分选中为 indeterminate。
 */
function toggleNode(node, next) {
  if (readonlyTree.value) return
  const set = new Set(draftCodes.value)
  if (next) {
    for (const code of node.subtreeCodes) set.add(code)
    addAncestors(set, node)
  } else {
    for (const code of node.subtreeCodes) set.delete(code)
    pruneAncestors(set, node)
  }
  draftCodes.value = [...set]
}

const keywordNorm = computed(() => permKeyword.value.trim().toLowerCase())

function textMatches(node, kw) {
  return `${node.permName || ''} ${node.permCode || ''}`.toLowerCase().includes(kw)
}

function subtreeMatches(node, kw) {
  if (textMatches(node, kw)) return true
  return node.children.some((child) => subtreeMatches(child, kw))
}

const matchCount = computed(() => {
  const kw = keywordNorm.value
  if (!kw) return 0
  return permissions.value.filter((p) => p && textMatches(p, kw)).length
})

function groupLabel(root) {
  return GROUP_LABELS[root.permCode] || root.permName || root.permCode
}

const groups = computed(() => {
  const kw = keywordNorm.value
  const set = draftSet.value
  const result = []
  for (const root of tree.value) {
    if (kw && !subtreeMatches(root, kw)) continue
    const rows = []
    const collect = (node, depth) => {
      if (kw && !subtreeMatches(node, kw)) return
      rows.push({ node, depth })
      for (const child of node.children) collect(child, depth + 1)
    }
    for (const child of root.children) collect(child, 1)
    result.push({
      root,
      label: groupLabel(root),
      rows,
      total: root.subtreeCodes.length,
      selected: root.subtreeCodes.reduce((n, code) => n + (set.has(code) ? 1 : 0), 0),
    })
  }
  return result
})

/** 权限名 / 权限码里的命中片段高亮（不使用 v-html）。 */
function highlight(text) {
  const raw = String(text || '')
  const kw = keywordNorm.value
  if (!kw) return [{ text: raw, hit: false }]
  const lower = raw.toLowerCase()
  const parts = []
  let from = 0
  while (from < raw.length) {
    const hit = lower.indexOf(kw, from)
    if (hit === -1) {
      parts.push({ text: raw.slice(from), hit: false })
      break
    }
    if (hit > from) parts.push({ text: raw.slice(from, hit), hit: false })
    parts.push({ text: raw.slice(hit, hit + kw.length), hit: true })
    from = hit + kw.length
  }
  return parts.length ? parts : [{ text: raw, hit: false }]
}

function rowIndent(depth) {
  return { paddingLeft: `${Math.max(0, depth - 1) * 18}px` }
}

/* ---------- 加载与选择 ---------- */

function applySelection(preferredId) {
  const wanted = preferredId === undefined ? selectedId.value : preferredId
  const hit = wanted != null ? roles.value.find((r) => r.id === wanted) : null
  selectedId.value = hit ? hit.id : roles.value[0]?.id ?? null
  useRoleDraft(selected.value)
}

async function loadAll(showLoading = true, preferredId) {
  if (showLoading) loading.value = true
  loadError.value = ''
  try {
    const [roleRes, permRes] = await Promise.allSettled([listRoles(), listPermissions()])
    const errors = []
    let rolesOk = false
    if (roleRes.status === 'fulfilled') {
      roles.value = Array.isArray(roleRes.value) ? roleRes.value : []
      rolesOk = true
    } else {
      errors.push(roleRes.reason?.message || '加载角色失败')
    }
    if (permRes.status === 'fulfilled') {
      permissions.value = Array.isArray(permRes.value) ? permRes.value : []
    } else {
      errors.push(permRes.reason?.message || '加载权限点失败')
    }
    if (rolesOk) applySelection(preferredId)
    if (errors.length) {
      loadError.value = errors.join('；')
      ElMessage.error(loadError.value)
    }
  } finally {
    if (showLoading) loading.value = false
  }
}

async function confirmLeaveDirty(actionLabel) {
  if (!dirty.value) return true
  try {
    await ElMessageBox.confirm(
      `当前角色有未保存的权限修改，${actionLabel}后将丢失。继续？`,
      '未保存的修改',
      { type: 'warning', confirmButtonText: '继续', cancelButtonText: '取消' },
    )
    return true
  } catch {
    return false
  }
}

async function refreshAll() {
  if (!(await confirmLeaveDirty('刷新'))) return
  await loadAll(true, selectedId.value)
}

async function selectRole(role) {
  if (!role || role.id === selectedId.value) return
  if (!(await confirmLeaveDirty('切换角色'))) return
  selectedId.value = role.id
  useRoleDraft(role)
}

function revertDraft() {
  if (!selected.value || !dirty.value) return
  useRoleDraft(selected.value)
}

/* ---------- 保存权限 / 改名 / 新建 / 删除 ---------- */

async function savePerms() {
  const role = selected.value
  if (!role || !canEdit.value || role.builtIn || !dirty.value) return
  savingPerms.value = true
  try {
    await updateRole(role.id, { roleName: role.roleName, permCodes: [...draftCodes.value] })
    ElMessage.success('权限已保存')
    await loadAll(false, role.id)
  } catch (e) {
    ElMessage.error(e?.message || '保存权限失败')
  } finally {
    savingPerms.value = false
  }
}

const renameOpen = ref(false)
const renameSaving = ref(false)
const renameTarget = ref(null)
const renameName = ref('')

function openRename(role) {
  if (!canEdit.value || !role) return
  if (dirty.value) {
    ElMessage.warning('请先保存或还原权限修改，再修改角色名称')
    return
  }
  renameTarget.value = role
  renameName.value = role.roleName || ''
  renameOpen.value = true
}

async function saveRename() {
  const role = renameTarget.value
  if (!role || !canEdit.value) return
  const name = String(renameName.value || '').trim()
  if (!name) {
    ElMessage.warning('角色名称必填')
    return
  }
  if (name.length > 64) {
    ElMessage.warning('角色名称不能超过 64 个字符')
    return
  }
  renameSaving.value = true
  try {
    // 改名同样调用唯一更新接口，必须携带该角色现有权限，避免误清空。
    await updateRole(role.id, { roleName: name, permCodes: [...(role.permCodes || [])] })
    ElMessage.success('角色名称已更新')
    renameOpen.value = false
    await loadAll(false, role.id)
  } catch (e) {
    ElMessage.error(e?.message || '修改角色名称失败')
  } finally {
    renameSaving.value = false
  }
}

const createOpen = ref(false)
const createSaving = ref(false)
const createForm = reactive({ roleCode: '', roleName: '' })

async function openCreate() {
  if (!canEdit.value) return
  if (!(await confirmLeaveDirty('新建角色'))) return
  createForm.roleCode = ''
  createForm.roleName = ''
  createOpen.value = true
}

function onRoleCodeInput(value) {
  createForm.roleCode = String(value || '').toUpperCase()
}

async function saveCreate() {
  if (!canEdit.value) return
  const code = String(createForm.roleCode || '').trim().toUpperCase()
  const name = String(createForm.roleName || '').trim()
  if (!/^[A-Z][A-Z0-9_]{1,31}$/.test(code)) {
    ElMessage.warning('角色码须为大写字母开头，仅含大写字母/数字/下划线，2～32 位')
    return
  }
  if (!name) {
    ElMessage.warning('角色名称必填')
    return
  }
  createSaving.value = true
  try {
    const created = await createRole({ roleCode: code, roleName: name, permCodes: [] })
    ElMessage.success('角色已创建，可在右侧配置权限')
    createOpen.value = false
    await loadAll(false, created?.id)
  } catch (e) {
    ElMessage.error(e?.message || '创建角色失败')
  } finally {
    createSaving.value = false
  }
}

function deleteBlockedReason(role) {
  if (!role) return ''
  if (role.builtIn) return 'SUPER 为内置角色，不可删除'
  if ((role.userCount || 0) > 0) return `仍有 ${role.userCount} 个成员绑定，需先解绑或降级`
  return ''
}

async function removeRole(role) {
  if (!canEdit.value || !role || deleteBlockedReason(role)) return
  try {
    await ElMessageBox.confirm(
      `确认删除角色「${role.roleName}」（${role.roleCode}）？删除后无法恢复。`,
      '删除角色',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' },
    )
    await deleteRole(role.id)
    ElMessage.success('角色已删除')
    if (selectedId.value === role.id) selectedId.value = null
    await loadAll(false)
  } catch (e) {
    if (e !== 'cancel' && e !== 'close' && e?.message) ElMessage.error(e.message)
  }
}

/* ---------- 左列搜索与空态 ---------- */

const roleFiltered = computed(() => {
  const kw = roleKeyword.value.trim().toLowerCase()
  if (!kw) return roles.value
  return roles.value.filter((r) =>
    `${r.roleName || ''} ${r.roleCode || ''}`.toLowerCase().includes(kw),
  )
})

const roleListCount = computed(() =>
  roleKeyword.value.trim() ? roleFiltered.value.length : roles.value.length,
)

const headerMeta = computed(() => {
  if (loadError.value) return roles.value.length ? `${roles.value.length} 个角色` : ''
  if (loading.value && !roles.value.length && !permissions.value.length) return '正在加载角色与权限…'
  const builtIn = roles.value.filter((r) => r.builtIn).length
  return `${roles.value.length} 个角色${builtIn ? `（${builtIn} 个内置）` : ''} · ${permissions.value.length} 个可分配权限点`
})

const blankTitle = computed(() => (roles.value.length ? '从左侧选择一个角色' : '暂无角色'))
const blankDesc = computed(() => {
  if (roles.value.length) {
    return '查看成员与权限配置；有编辑权限时可在右侧调整并保存。'
  }
  return canEdit.value
    ? '点击左侧「新建角色」创建第一个管理角色。'
    : '当前账号没有可查看的角色。'
})

onMounted(() => {
  loadAll(true)
})
</script>

<template>
  <div class="page role-page">
    <PageHeader title="角色列表" :meta="headerMeta">
      <el-button :disabled="loading" @click="refreshAll">
        <AppIcon name="refresh" :size="14" style="margin-right: 5px" />刷新
      </el-button>
    </PageHeader>

    <div v-if="loadError && roles.length" class="load-inline" role="alert">
      <AppIcon name="info" :size="16" />
      <span class="load-inline__text">{{ loadError }}</span>
      <el-button size="small" @click="loadAll(true, selectedId ?? undefined)">重试</el-button>
    </div>

    <div v-if="loadError && !roles.length" class="sheet load-panel" role="alert">
      <AppIcon name="info" :size="20" />
      <div class="load-panel__copy">
        <b>角色与权限加载失败</b>
        <span>{{ loadError }}</span>
      </div>
      <el-button @click="loadAll(true)">重试</el-button>
    </div>

    <div
      v-else
      class="role-layout"
      v-loading="loading"
      element-loading-text="加载中…"
      element-loading-background="rgba(255, 255, 255, 0.72)"
    >
      <aside class="sheet role-side" aria-label="角色列表">
        <div class="role-side__head">
          <div class="role-side__title">
            <h2>角色</h2>
            <span class="role-side__n num">{{ roleListCount }}</span>
          </div>
          <el-button v-if="canEdit" type="primary" size="small" @click="openCreate">
            <AppIcon name="plus" :size="13" style="margin-right: 4px" />新建角色
          </el-button>
        </div>

        <div class="role-side__search local-search">
          <AppIcon name="search" :size="14" />
          <input
            v-model="roleKeyword"
            type="text"
            placeholder="搜索角色名称 / 角色码"
            aria-label="搜索角色"
            autocomplete="off"
          />
          <button
            v-if="roleKeyword"
            type="button"
            class="search-x"
            aria-label="清空角色搜索"
            @click="roleKeyword = ''"
          >
            <AppIcon name="x" :size="12" />
          </button>
        </div>

        <div v-if="roleFiltered.length" class="role-list-wrap">
          <ul class="role-list">
            <li
              v-for="r in roleFiltered"
              :key="r.id"
              class="role-item"
              :class="{ 'is-active': selectedId === r.id }"
            >
              <button
                type="button"
                class="role-item__pick"
                :aria-pressed="selectedId === r.id"
                :title="`${r.roleName}（${r.roleCode}）`"
                @click="selectRole(r)"
              >
                <span class="role-item__name">{{ r.roleName }}</span>
                <span class="role-item__meta">
                  <span class="mono">{{ r.roleCode }}</span>
                  <span v-if="r.builtIn" class="builtin-tag">内置</span>
                </span>
              </button>
              <div class="role-item__side">
                <RouterLink
                  class="role-members"
                  :to="{ path: '/system/admins', query: { roleCode: r.roleCode } }"
                  :title="`查看 ${r.roleName} 的成员`"
                >
                  <span class="num">{{ r.userCount ?? 0 }}</span> 人
                </RouterLink>
                <span class="role-perms"><span class="num">{{ knownPermCount(r) }}</span> 权限</span>
              </div>
            </li>
          </ul>
        </div>
        <div v-else class="role-side__empty">
          <template v-if="roleKeyword.trim()">没有匹配「{{ roleKeyword.trim() }}」的角色</template>
          <template v-else>暂无角色</template>
          <button v-if="roleKeyword" type="button" class="text-link" @click="roleKeyword = ''">清空搜索</button>
        </div>

        <p class="role-side__foot">权限只控制管理中台能看见的菜单与按钮，不影响用户官网。</p>
      </aside>

      <section class="sheet perm-main" aria-label="角色权限配置">
        <template v-if="selected">
          <header class="perm-head">
            <div class="perm-head__copy">
              <div class="perm-title">
                <h2>{{ selected.roleName }}</h2>
                <span class="perm-code mono">{{ selected.roleCode }}</span>
                <span v-if="dirty" class="perm-dirty"><span class="perm-dirty__dot" aria-hidden="true" />未保存</span>
              </div>
              <p class="perm-sub">
                <RouterLink
                  class="member-link"
                  :to="{ path: '/system/admins', query: { roleCode: selected.roleCode } }"
                >
                  <span class="num">{{ selected.userCount ?? 0 }}</span> 个成员
                  <AppIcon name="chevronRight" :size="12" />
                </RouterLink>
              </p>
            </div>
            <div class="perm-head__acts">
              <span v-if="selected.builtIn" class="builtin-tag">内置</span>
              <template v-if="canEdit">
                <el-button
                  v-if="!selected.builtIn"
                  type="primary"
                  :loading="savingPerms"
                  :disabled="!dirty || loading"
                  @click="savePerms"
                >
                  <AppIcon name="check" :size="14" style="margin-right: 5px" />保存权限
                </el-button>
                <el-button v-if="!selected.builtIn" :disabled="!dirty" @click="revertDraft">还原</el-button>
                <span
                  class="btn-tip"
                  :title="dirty ? '有未保存的权限修改，请先保存或还原' : '修改角色名称'"
                >
                  <el-button
                    :disabled="dirty"
                    :title="dirty ? '有未保存的权限修改，请先保存或还原' : '修改角色名称'"
                    @click="openRename(selected)"
                  >改名</el-button>
                </span>
                <span class="btn-tip" :title="deleteBlockedReason(selected) || '删除角色'">
                  <el-button
                    type="danger"
                    plain
                    :disabled="!!deleteBlockedReason(selected)"
                    :title="deleteBlockedReason(selected) || '删除角色'"
                    @click="removeRole(selected)"
                  >删除</el-button>
                </span>
              </template>
            </div>
          </header>

          <div class="perm-toolbar">
            <div class="local-search perm-search">
              <AppIcon name="search" :size="14" />
              <input
                v-model="permKeyword"
                type="text"
                placeholder="搜索权限名称 / 权限码"
                aria-label="搜索权限"
                autocomplete="off"
              />
              <button
                v-if="permKeyword"
                type="button"
                class="search-x"
                aria-label="清空权限搜索"
                @click="permKeyword = ''"
              >
                <AppIcon name="x" :size="12" />
              </button>
            </div>
            <span class="perm-count">
              <template v-if="permKeyword.trim()">匹配 <b class="num">{{ matchCount }}</b> 项 · </template>
              已选 <b class="num">{{ selectedCount }}</b> / 总 <b class="num">{{ totalPermCount }}</b>
            </span>
          </div>

          <div
            v-if="treeHint"
            class="perm-hint"
            :class="{ 'is-lock': selected.builtIn }"
            role="note"
          >
            <AppIcon :name="selected.builtIn ? 'shield' : 'info'" :size="14" />
            <span>{{ treeHint }}</span>
          </div>

          <div v-if="!permissions.length" class="perm-empty">
            <p class="sheet__empty">
              {{ loadError ? '权限点未能加载，请点击上方「重试」。' : '暂无可分配的权限点' }}
            </p>
          </div>
          <div v-else-if="!groups.length" class="perm-empty">
            <p class="sheet__empty">没有匹配「{{ permKeyword.trim() }}」的权限</p>
            <button type="button" class="text-link" @click="permKeyword = ''">清空搜索</button>
          </div>
          <div v-else class="perm-groups" role="group" aria-label="权限树">
            <section v-for="group in groups" :key="group.root.permCode" class="perm-group">
              <div class="pgroup__head">
                <el-checkbox
                  :model-value="isChecked(group.root)"
                  :indeterminate="isIndeterminate(group.root)"
                  :disabled="readonlyTree"
                  :title="group.root.permName"
                  @change="(val) => toggleNode(group.root, !!val)"
                >
                  <span class="pgroup__label" :title="group.root.permName">{{ group.label }}</span>
                </el-checkbox>
                <span class="pgroup__code mono">{{ group.root.permCode }}</span>
                <span class="pgroup__count">已选 <span class="num">{{ group.selected }}</span> / {{ group.total }}</span>
              </div>
              <div v-if="group.rows.length" class="pgroup__rows">
                <div
                  v-for="row in group.rows"
                  :key="row.node.permCode"
                  class="perm-row"
                  :style="rowIndent(row.depth)"
                >
                  <el-checkbox
                    :model-value="isChecked(row.node)"
                    :indeterminate="isIndeterminate(row.node)"
                    :disabled="readonlyTree"
                    @change="(val) => toggleNode(row.node, !!val)"
                  >
                    <span class="perm-name">
                      <template v-for="(seg, i) in highlight(row.node.permName)" :key="i"><mark v-if="seg.hit" class="perm-hit">{{ seg.text }}</mark><template v-else>{{ seg.text }}</template></template>
                    </span>
                    <span class="perm-node-code mono">
                      <template v-for="(seg, i) in highlight(row.node.permCode)" :key="i"><mark v-if="seg.hit" class="perm-hit">{{ seg.text }}</mark><template v-else>{{ seg.text }}</template></template>
                    </span>
                    <span v-if="row.node.permType === 'BUTTON'" class="perm-type">按钮</span>
                  </el-checkbox>
                </div>
              </div>
            </section>
          </div>
        </template>

        <div v-else class="perm-blank">
          <span class="perm-blank__icon" aria-hidden="true"><AppIcon name="shield" :size="22" /></span>
          <p class="perm-blank__title">{{ blankTitle }}</p>
          <p class="perm-blank__desc">{{ blankDesc }}</p>
        </div>
      </section>
    </div>

    <el-dialog
      v-model="createOpen"
      title="新建角色"
      width="min(480px, calc(100vw - 28px))"
      destroy-on-close
    >
      <el-form label-width="82px" @submit.prevent>
        <el-form-item label="角色码" required>
          <el-input
            v-model="createForm.roleCode"
            :disabled="createSaving"
            maxlength="32"
            placeholder="如 CS / AUDITOR"
            @input="onRoleCodeInput"
          />
          <p class="dlg-hint">大写字母开头，仅含大写字母、数字、下划线，2～32 位；创建后不可修改。</p>
        </el-form-item>
        <el-form-item label="角色名称" required>
          <el-input
            v-model="createForm.roleName"
            :disabled="createSaving"
            maxlength="64"
            placeholder="如 客服"
          />
        </el-form-item>
        <p class="dlg-hint">创建后自动选中该角色，可在右侧勾选并保存权限。</p>
      </el-form>
      <template #footer>
        <el-button @click="createOpen = false">取消</el-button>
        <el-button type="primary" :loading="createSaving" @click="saveCreate">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="renameOpen"
      title="修改角色名称"
      width="min(440px, calc(100vw - 28px))"
      destroy-on-close
    >
      <el-form label-width="82px" @submit.prevent>
        <el-form-item label="角色码">
          <el-input :model-value="renameTarget?.roleCode || ''" disabled />
        </el-form-item>
        <el-form-item label="角色名称" required>
          <el-input
            v-model="renameName"
            :disabled="renameSaving"
            maxlength="64"
            placeholder="角色显示名称"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="renameOpen = false">取消</el-button>
        <el-button type="primary" :loading="renameSaving" @click="saveRename">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.role-page {
  gap: 12px;
}
.load-inline {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border: 1px solid #eed7a9;
  border-radius: 9px;
  background: #fffaf0;
  color: #6b4d12;
  font-size: 12px;
  line-height: 1.6;
}
.load-inline :deep(.app-icon) {
  flex: none;
  color: #a06706;
}
.load-inline__text {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}
.load-panel {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 22px 18px;
  color: var(--zs-text-muted);
}
.load-panel :deep(.app-icon) {
  flex: none;
  color: #a06706;
}
.load-panel__copy {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  font-size: 12px;
  line-height: 1.6;
}
.load-panel__copy b {
  color: var(--zs-text);
  font-size: 13px;
  font-weight: 600;
}

.role-layout {
  display: grid;
  grid-template-columns: minmax(260px, 310px) minmax(0, 1fr);
  gap: 14px;
  align-items: start;
  min-height: 360px;
}

/* ---------- 左：角色列表 ---------- */
.role-side {
  position: sticky;
  top: 70px;
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.role-side__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 14px 14px 10px;
}
.role-side__title {
  display: flex;
  align-items: baseline;
  gap: 6px;
}
.role-side__title h2 {
  margin: 0;
  color: var(--zs-ink);
  font-size: 14px;
  font-weight: 600;
}
.role-side__n {
  color: var(--zs-text-muted);
  font-size: 12px;
}
.role-side__search {
  margin: 0 14px 10px;
  flex: none;
}
.role-side__search input {
  width: 100%;
}
.search-x {
  display: grid;
  place-items: center;
  flex: none;
  width: 20px;
  height: 20px;
  padding: 0;
  border: 0;
  border-radius: 5px;
  background: transparent;
  color: var(--zs-text-muted);
  cursor: pointer;
}
.search-x:hover {
  background: #edf5ff;
  color: var(--zs-accent-deep);
}
.role-list-wrap {
  border-top: 1px solid var(--zs-line-soft);
}
.role-list {
  margin: 0;
  padding: 0;
  list-style: none;
}
.role-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding-right: 12px;
  border-bottom: 1px solid var(--zs-line-soft);
  transition: background 0.15s ease;
}
.role-item:last-child {
  border-bottom: 0;
}
.role-item:hover {
  background: #f8fbff;
}
.role-item.is-active {
  background: #eef6ff;
  box-shadow: inset 2px 0 0 var(--zs-accent);
}
.role-item__pick {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  min-width: 0;
  padding: 10px 4px 10px 14px;
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
}
.role-item__name {
  max-width: 100%;
  overflow: hidden;
  color: var(--zs-ink);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.45;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.role-item__meta {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.role-item__meta .mono {
  overflow: hidden;
  color: var(--zs-text-muted);
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.role-item__side {
  display: flex;
  flex: none;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
}
.role-members {
  padding: 2px 0;
  color: var(--zs-accent-deep);
  font-size: 11.5px;
  line-height: 1.45;
  white-space: nowrap;
}
.role-members:hover {
  text-decoration: underline;
}
.role-perms {
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.45;
  white-space: nowrap;
}
.role-side__empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 26px 14px;
  border-top: 1px solid var(--zs-line-soft);
  color: var(--zs-text-muted);
  font-size: 12.5px;
  text-align: center;
}
.role-side__foot {
  margin: 0;
  padding: 10px 14px;
  border-top: 1px solid var(--zs-line-soft);
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.6;
}
.builtin-tag {
  display: inline-flex;
  align-items: center;
  flex: none;
  height: 19px;
  padding: 0 6px;
  border: 1px solid #c9ddf6;
  border-radius: 6px;
  background: #f2f8ff;
  color: #1c4f95;
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
  white-space: nowrap;
}

/* ---------- 右：权限配置 ---------- */
.perm-main {
  min-width: 0;
  min-height: 420px;
}
.perm-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px 16px;
  padding: 15px 18px 12px;
  border-bottom: 1px solid var(--zs-line-soft);
}
.perm-head__copy {
  min-width: 0;
  flex: 1 1 220px;
}
.perm-title {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 4px 10px;
}
.perm-title h2 {
  margin: 0;
  color: var(--zs-ink);
  font-size: 19px;
  font-weight: 700;
  letter-spacing: -0.01em;
  line-height: 1.35;
  overflow-wrap: anywhere;
}
.perm-code {
  color: var(--zs-text-muted);
  font-size: 11.5px;
}
.perm-dirty {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--zs-amber);
  font-size: 11px;
  white-space: nowrap;
}
.perm-dirty__dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #c08c31;
}
.perm-sub {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin: 4px 0 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.6;
}
.member-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  color: var(--zs-accent-deep);
  font-weight: 500;
}
.member-link:hover {
  text-decoration: underline;
}
.perm-head__acts {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
}
.btn-tip {
  display: inline-flex;
}
.perm-head__acts :deep(.el-button + .el-button) {
  margin-left: 0;
}
.perm-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 12px;
  padding: 12px 18px 10px;
}
.perm-search {
  flex: 1 1 220px;
  max-width: 330px;
}
.perm-count {
  color: var(--zs-text-muted);
  font-size: 12px;
  white-space: nowrap;
}
.perm-count b {
  color: var(--zs-ink);
  font-weight: 600;
}
.perm-hint {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  margin: 0 18px 10px;
  padding: 7px 10px;
  border: 1px solid #d9e6f5;
  border-radius: 8px;
  background: #f7fbff;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.55;
}
.perm-hint :deep(.app-icon) {
  flex: none;
  margin-top: 1px;
}
.perm-hint.is-lock {
  border-color: #eed7a9;
  background: #fffaf0;
  color: #6b4d12;
}
.perm-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 0 18px 26px;
}
.perm-empty .sheet__empty {
  padding-bottom: 0;
}
.perm-groups {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 0 18px 18px;
}
.perm-group {
  overflow: hidden;
  border: 1px solid var(--zs-line-soft);
  border-radius: 10px;
  background: #fff;
}
.pgroup__head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 8px;
  padding: 7px 12px;
  border-bottom: 1px solid var(--zs-line-soft);
  background: #f9fcff;
}
.pgroup__head :deep(.el-checkbox) {
  height: 24px;
  margin-right: 0;
}
.pgroup__head :deep(.el-checkbox__label) {
  padding-left: 8px;
  color: var(--zs-ink);
  font-size: 13px;
  font-weight: 600;
}
.pgroup__code {
  color: var(--zs-text-muted);
  font-size: 11px;
}
.pgroup__count {
  margin-left: auto;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  white-space: nowrap;
}
.pgroup__count .num {
  color: var(--zs-text);
  font-weight: 600;
}
.pgroup__rows {
  padding: 4px 8px 6px;
}
.perm-row {
  border-radius: 6px;
}
.perm-row:hover {
  background: #f8fbff;
}
.perm-row :deep(.el-checkbox) {
  display: flex;
  align-items: flex-start;
  width: 100%;
  height: auto;
  margin-right: 0;
  padding: 4px 4px;
  white-space: normal;
}
.perm-row :deep(.el-checkbox__input) {
  flex: none;
  margin-top: 3px;
}
.perm-row :deep(.el-checkbox__label) {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 1px 8px;
  min-width: 0;
  padding-left: 8px;
  color: var(--zs-text);
  font-size: 12.5px;
  font-weight: 400;
  line-height: 1.6;
  white-space: normal;
  overflow-wrap: anywhere;
}
.perm-name {
  min-width: 0;
}
.perm-node-code {
  color: var(--zs-text-muted);
  font-family: var(--zs-font-num);
  font-size: 11px;
  overflow-wrap: anywhere;
}
.perm-type {
  flex: none;
  padding: 0 4px;
  border: 1px solid #dfe9f4;
  border-radius: 4px;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 16px;
}
.perm-hit {
  padding: 0 1px;
  border-radius: 2px;
  background: #e4f0ff;
  color: var(--zs-accent-deep);
}
.perm-blank {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 420px;
  padding: 32px 24px;
  text-align: center;
}
.perm-blank__icon {
  display: grid;
  place-items: center;
  width: 56px;
  height: 56px;
  margin-bottom: 12px;
  border-radius: 16px;
  background: #f2f8ff;
  color: #5d83b0;
}
.perm-blank__title {
  margin: 0;
  color: var(--zs-ink);
  font-size: 15px;
  font-weight: 600;
}
.perm-blank__desc {
  max-width: 340px;
  margin: 6px 0 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.7;
}
.dlg-hint {
  margin: 4px 0 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.55;
}

@media (max-width: 900px) {
  .role-layout {
    grid-template-columns: minmax(0, 1fr);
  }
  .role-side {
    position: static;
  }
  .role-list-wrap {
    max-height: 300px;
    overflow-y: auto;
  }
  .perm-blank {
    min-height: 240px;
  }
}
@media (max-width: 480px) {
  .perm-head {
    padding: 14px 14px 10px;
  }
  .perm-toolbar {
    padding: 10px 14px 8px;
  }
  .perm-hint {
    margin: 0 14px 10px;
  }
  .perm-groups {
    padding: 0 12px 14px;
  }
  .perm-search {
    flex-basis: 100%;
    max-width: none;
  }
}
</style>
