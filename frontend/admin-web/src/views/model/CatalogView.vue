<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  listCatalog,
  listChannels,
  listContracts,
  listProviders,
  setCatalogStatus,
} from '../../api/model.js'
import { useAuthStore } from '../../stores/auth.js'
import { fmtSignedYuan, fmtYuan } from '../../utils/format.js'
import { isChatEligible } from '../../utils/catalogChat.js'
import PageHeader from '../../components/PageHeader.vue'
import AppIcon from '../../components/AppIcon.vue'
import ModelCover from '../../components/ModelCover.vue'
import CatalogRelationsDrawer from '../../components/catalog/CatalogRelationsDrawer.vue'
import CatalogEditDialog from '../../components/catalog/CatalogEditDialog.vue'
import CatalogQaFilter from '../../components/catalog/CatalogQaFilter.vue'
import CatalogQaStatus from '../../components/catalog/CatalogQaStatus.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const canEdit = computed(() => auth.hasPerm('btn:model:catalog:edit'))

const loading = ref(false)
const rows = ref([])
const channels = ref([])
const providers = ref([])
const contracts = ref([])
const filter = reactive({ status: '', providerId: '', qa: 'all' })
const hoverId = ref(null)
const drawerId = ref(null)

const editDialogOpen = ref(false)
const editDialogMode = ref('create')
const editDialogRow = ref(null)

const providerMap = computed(() => Object.fromEntries((providers.value || []).map((p) => [p.id, p])))
const channelMap = computed(() => Object.fromEntries((channels.value || []).map((c) => [c.id, c])))
const contractMap = computed(() => Object.fromEntries((contracts.value || []).map((c) => [c.id, c])))

const providerOptions = computed(() => {
  if (providers.value.length) return providers.value.map((p) => ({ id: p.id, name: p.name }))
  const map = new Map()
  for (const r of rows.value) {
    if (!map.has(r.providerId)) map.set(r.providerId, { id: r.providerId, name: r.providerName || `厂商 #${r.providerId}` })
  }
  return [...map.values()]
})

const counts = computed(() => ({
  all: rows.value.length,
  on: rows.value.filter((r) => r.status === 1).length,
  off: rows.value.filter((r) => r.status !== 1).length,
}))

const qaCounts = computed(() => {
  const yes = rows.value.filter((r) => isChatEligible(r)).length
  return { all: rows.value.length, yes, no: rows.value.length - yes }
})

const visibleRows = computed(() =>
  rows.value.filter((r) => {
    if (filter.status !== '' && String(r.status) !== String(filter.status)) return false
    if (filter.providerId !== '' && filter.providerId != null && String(r.providerId) !== String(filter.providerId)) return false
    if (filter.qa === 'yes' && !isChatEligible(r)) return false
    if (filter.qa === 'no' && isChatEligible(r)) return false
    return true
  })
)

const selectedRow = computed(() => rows.value.find((r) => r.id === drawerId.value) || null)

const relatedIds = computed(() => {
  const ids = new Set()
  if (hoverId.value == null) return ids
  const base = rows.value.find((r) => r.id === hoverId.value)
  if (!base) return ids
  const baseChannels = rowChannelIds(base)
  for (const r of rows.value) {
    if (r.id === base.id) continue
    const sameContract = base.contractId != null && r.contractId === base.contractId
    const shareChannel = rowChannelIds(r).some((id) => baseChannels.includes(id))
    if (sameContract || shareChannel) ids.add(r.id)
  }
  return ids
})

function providerNameOf(id, fallback = '') {
  return providerMap.value[id]?.name || fallback || `厂商 #${id}`
}

function rowChannelIds(row) {
  if (Array.isArray(row.channelIds) && row.channelIds.length) return row.channelIds
  if (row.channelId != null) return [row.channelId]
  return []
}

function rowChannels(row) {
  const fallbackStatus = row.status
  return rowChannelIds(row)
    .map((id) => channelMap.value[id] || {
      id,
      name: id === row.channelId ? (row.channelName || `渠道 #${id}`) : `渠道 #${id}`,
      status: fallbackStatus,
      providerId: row.providerId,
      providerName: row.providerName,
    })
    .filter(Boolean)
}

function rowContract(row) {
  if (row.contractId == null) return null
  const c = contractMap.value[row.contractId]
  return c || {
    id: row.contractId,
    title: row.contractTitle || `合同 #${row.contractId}`,
    versionNo: '',
    status: null,
    costIn: row.costIn,
    costOut: row.costOut,
    fileId: null,
  }
}

function providerLogoOf(id) {
  return providerMap.value[id]?.logoUrl || ''
}

function modelLogoSrc(row) {
  return row.logoUrl || row.providerLogo || providerLogoOf(row.providerId)
}

function priceDiff(row, field) {
  const cost = field === 'in' ? row.costIn : row.costOut
  if (cost == null) return null
  return Number(field === 'in' ? row.priceIn : row.priceOut) - Number(cost)
}

function diffClass(value) {
  if (value == null) return 'is-zero'
  if (value > 0) return 'is-plus'
  if (value < 0) return 'is-minus'
  return 'is-zero'
}

async function loadAll(showLoading = true) {
  if (showLoading) loading.value = true
  try {
    const [cat, chs, provs, cts] = await Promise.allSettled([
      listCatalog({}),
      listChannels({}),
      listProviders({}),
      listContracts({}),
    ])
    if (cat.status === 'rejected') throw cat.reason
    rows.value = cat.value || []
    channels.value = chs.status === 'fulfilled' ? (chs.value || []) : []
    providers.value = provs.status === 'fulfilled' ? (provs.value || []) : []
    contracts.value = cts.status === 'fulfilled' ? (cts.value || []) : []
  } catch (e) {
    ElMessage.error(e?.message || '加载模型目录失败')
  } finally {
    loading.value = false
  }
}

function refresh() {
  loadAll(true)
}

function setFocusQuery(id) {
  const current = route.query.focus == null ? '' : String(route.query.focus)
  if (id != null && current === String(id)) return
  if (id == null && current === '') return
  const query = { ...route.query }
  if (id != null) query.focus = String(id)
  else delete query.focus
  router.replace({ path: route.path, query })
}

function openDrawer(row) {
  drawerId.value = row.id
  setFocusQuery(row.id)
}

function closeDrawer() {
  drawerId.value = null
  setFocusQuery(null)
  hoverId.value = null
}

function onRowClick(row, event) {
  if (event.target.closest('a,button,input,select,textarea')) return
  openDrawer(row)
}

function onRowKeydown(row, event) {
  if (event.target !== event.currentTarget) return
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    openDrawer(row)
  }
}

function onRowFocusOut(row, event) {
  if (event.relatedTarget && event.currentTarget.contains(event.relatedTarget)) return
  if (hoverId.value === row.id) hoverId.value = null
}

function goChannel(channelId) {
  if (channelId == null) return
  router.push({ path: '/model/channels', query: { channel: String(channelId) } })
}

function goContract(contractId) {
  if (contractId == null) return
  router.push({ path: '/model/contracts', query: { contract: String(contractId) } })
}

function openCreate() {
  if (!canEdit.value) return
  editDialogMode.value = 'create'
  editDialogRow.value = null
  editDialogOpen.value = true
}

function openEdit(row) {
  if (!canEdit.value) return
  editDialogMode.value = 'edit'
  editDialogRow.value = row
  editDialogOpen.value = true
}

async function onCatalogSaved(payload) {
  await loadAll(false)
  if (payload?.mode === 'create' && payload.item?.id) {
    const row = rows.value.find((r) => r.id === payload.item.id)
    if (row) openDrawer(row)
  }
}

async function toggleStatus(row) {
  if (!canEdit.value) return
  const next = row.status === 1 ? 0 : 1
  const tip = next === 1
    ? `确认上架「${row.displayName}」？上架须绑定启用渠道、厂商有生效合同，且售价不低于合同底价。`
    : `确认下架「${row.displayName}」？`
  try {
    await ElMessageBox.confirm(tip, next === 1 ? '上架模型' : '下架模型', {
      type: 'warning',
      confirmButtonText: next === 1 ? '上架' : '下架',
      cancelButtonText: '取消',
    })
    await setCatalogStatus(row.id, next)
    ElMessage.success(next === 1 ? '已上架' : '已下架')
    await loadAll(false)
  } catch (e) {
    if (e !== 'cancel' && e !== 'close' && e?.message) ElMessage.error(e.message)
  }
}

onMounted(async () => {
  await loadAll(true)
  const id = Number(route.query.focus || 0)
  if (id && rows.value.some((r) => r.id === id)) drawerId.value = id
})

watch(() => route.query.focus, (value) => {
  const id = Number(value || 0)
  if (!id) {
    if (drawerId.value != null) drawerId.value = null
    return
  }
  if (rows.value.some((r) => r.id === id) && drawerId.value !== id) drawerId.value = id
})
</script>

<template>
  <div class="page">
    <PageHeader
      title="模型目录"
      :meta="`${counts.all} 条目录 · ${counts.on} 个在架 · ${counts.off} 个下架 · 单位：元 / 百万 token`"
    >
      <el-button @click="refresh">
        <AppIcon name="refresh" :size="14" style="margin-right: 5px" />刷新
      </el-button>
      <el-button v-if="canEdit" type="primary" @click="openCreate">
        <AppIcon name="plus" :size="14" style="margin-right: 5px" />新建模型
      </el-button>
    </PageHeader>

    <div class="toolbar">
      <div class="seg" role="tablist" aria-label="上架状态">
        <button type="button" class="seg-btn" :class="{ 'is-active': filter.status === '' }" role="tab" :aria-selected="filter.status === ''" @click="filter.status = ''">
          全部<span class="n">{{ counts.all }}</span>
        </button>
        <button type="button" class="seg-btn" :class="{ 'is-active': filter.status === 1 }" role="tab" :aria-selected="filter.status === 1" @click="filter.status = 1">
          已上架<span class="n">{{ counts.on }}</span>
        </button>
        <button type="button" class="seg-btn" :class="{ 'is-active': filter.status === 0 }" role="tab" :aria-selected="filter.status === 0" @click="filter.status = 0">
          已下架<span class="n">{{ counts.off }}</span>
        </button>
      </div>
      <CatalogQaFilter v-model="filter.qa" :counts="qaCounts" />
      <el-select v-model="filter.providerId" clearable placeholder="全部厂商" style="width: 176px" aria-label="按厂商筛选">
        <el-option v-for="p in providerOptions" :key="p.id" :label="p.name" :value="p.id" />
      </el-select>
      <span class="toolbar__count">显示 {{ visibleRows.length }} / {{ counts.all }} 条</span>
    </div>

    <div class="sheet" v-loading="loading">
      <div class="sheet__scroll">
        <table class="btable catalog-table">
          <colgroup>
            <col />
            <col style="width: 212px" />
            <col style="width: 156px" />
            <col style="width: 118px" />
            <col style="width: 62px" />
            <col style="width: 146px" />
            <col style="width: 104px" />
          </colgroup>
          <thead>
            <tr>
              <th class="left-pad">模型</th>
              <th>依赖渠道 / 合同</th>
              <th class="right">售价 / 底价</th>
              <th class="right">差价（入 / 出）</th>
              <th>状态</th>
              <th>问答</th>
              <th class="right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="row in visibleRows"
              :key="row.id"
              class="clickable"
              :class="{ 'is-related': relatedIds.has(row.id), 'is-selected': drawerId === row.id }"
              tabindex="0"
              :aria-label="`查看 ${row.displayName} 的关系摘要`"
              @click="onRowClick(row, $event)"
              @keydown="onRowKeydown(row, $event)"
              @mouseenter="hoverId = row.id"
              @mouseleave="hoverId === row.id && (hoverId = null)"
              @focusin="hoverId = row.id"
              @focusout="onRowFocusOut(row, $event)"
            >
              <td data-label="模型">
                <div class="modelcell">
                  <ModelCover :src="modelLogoSrc(row)" :name="row.displayName" :mark="row.markLetter" :code="row.modelCode" :category="row.category" :series="row.series" :size="44" />
                  <div class="modelcell__copy">
                    <div class="modelcell__name">
                      <span class="name-text">{{ row.displayName }}</span>
                      <span v-if="row.hotPick === 1" class="hot">热门</span>
                    </div>
                    <div class="modelcell__sub">
                      <span class="mono">{{ row.modelCode }}</span>
                      <span class="sep" />
                      <span>{{ providerNameOf(row.providerId, row.providerName) }}</span>
                    </div>
                  </div>
                </div>
              </td>
              <td data-label="依赖渠道 / 合同">
                <div class="rel-stack">
                  <div class="rel-line">
                    <AppIcon name="route" :size="13" />
                    <template v-if="rowChannels(row).length">
                      <button
                        type="button"
                        class="rel-link"
                        :title="rowChannels(row).map((c) => c.name).join('、')"
                        @click.stop="goChannel(rowChannels(row)[0].id)"
                      >
                        {{ rowChannels(row)[0].name }}
                      </button>
                      <span v-if="rowChannels(row).length > 1" class="rel-more" :title="rowChannels(row).map((c) => c.name).join('、')">+{{ rowChannels(row).length - 1 }}</span>
                    </template>
                    <span v-else class="rel-link is-muted">未绑定渠道</span>
                  </div>
                  <div class="rel-line">
                    <AppIcon name="file" :size="13" />
                    <button v-if="row.contractId != null" type="button" class="rel-link" @click.stop="goContract(row.contractId)">
                      {{ rowContract(row)?.title || '合同' }}
                    </button>
                    <span v-else class="rel-link is-muted">未绑定合同</span>
                  </div>
                </div>
              </td>
              <td class="right" data-label="售价 / 底价">
                <div class="price-stack">
                  <div class="price-line">
                    <i>入</i><b>{{ fmtYuan(row.priceIn) }}</b><i>出</i><b class="out">{{ fmtYuan(row.priceOut) }}</b>
                  </div>
                  <div class="price-floor">
                    {{ row.costIn != null ? `底价 ${fmtYuan(row.costIn)} / ${fmtYuan(row.costOut)}` : '底价 —' }}
                  </div>
                </div>
              </td>
              <td class="right" data-label="差价（入 / 出）">
                <div class="diff-stack">
                  <span class="diff-line" :class="diffClass(priceDiff(row, 'in'))"><span>入</span><b>{{ fmtSignedYuan(priceDiff(row, 'in')) }}</b></span>
                  <span class="diff-line" :class="diffClass(priceDiff(row, 'out'))"><span>出</span><b>{{ fmtSignedYuan(priceDiff(row, 'out')) }}</b></span>
                </div>
              </td>
              <td data-label="状态">
                <span class="state" :class="row.status === 1 ? 'on' : 'off'">{{ row.status === 1 ? '上架' : '下架' }}</span>
              </td>
              <td data-label="问答">
                <CatalogQaStatus :model="row" :can-edit="canEdit" @edit="openEdit" />
              </td>
              <td class="right" data-label="操作">
                <div class="row-actions">
                  <template v-if="canEdit">
                    <button type="button" class="link-btn" @click.stop="openEdit(row)">编辑</button>
                    <button type="button" class="link-btn" :class="row.status === 1 ? 'is-warn' : 'is-ok'" @click.stop="toggleStatus(row)">
                      {{ row.status === 1 ? '下架' : '上架' }}
                    </button>
                  </template>
                  <span v-else class="muted">只读</span>
                </div>
              </td>
            </tr>
            <tr v-if="!visibleRows.length && !loading">
              <td colspan="7"><div class="sheet__empty">没有符合当前筛选的模型</div></td>
            </tr>
          </tbody>
        </table>
      </div>
      <div class="sheet__foot">
        <span>共 {{ visibleRows.length }} 条目录 · 价格单位：元 / 百万 token</span>
        <span>差价 = 售价 − 合同底价</span>
      </div>
    </div>

    <CatalogRelationsDrawer
      :model="selectedRow"
      :channels="channels"
      :contracts="contracts"
      :providers="providers"
      :can-edit="canEdit"
      @close="closeDrawer"
      @edit="openEdit"
      @toggle-status="toggleStatus"
      @open-channel="goChannel"
      @open-contract="goContract"
    />

    <CatalogEditDialog
      v-model="editDialogOpen"
      :mode="editDialogMode"
      :model="editDialogRow"
      :models="rows"
      :channels="channels"
      :providers="providers"
      @saved="onCatalogSaved"
    />

  </div>
</template>

<style scoped>
.catalog-table {
  min-width: 1040px;
}
.name-text {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
}
.row-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 9px;
  white-space: nowrap;
}
@media (max-width: 1324px) and (min-width: 761px) {
  .catalog-table {
    min-width: 820px;
  }
  .catalog-table col:nth-child(4),
  .catalog-table th:nth-child(4),
  .catalog-table td:nth-child(4) {
    display: none;
  }
}
@media (max-width: 760px) {
  .catalog-table {
    min-width: 0;
  }
  .btable.catalog-table td:nth-child(3) {
    grid-column: 1;
    grid-row: 3;
  }
  .btable.catalog-table td:nth-child(4) {
    grid-column: 2;
    grid-row: 3;
  }
  .btable.catalog-table td:nth-child(5) {
    grid-column: 1;
    grid-row: 4;
  }
  .btable.catalog-table td:nth-child(7) {
    grid-column: 2;
    grid-row: 4;
  }
  .btable.catalog-table td:nth-child(6) {
    grid-column: 1 / -1;
    grid-row: 5;
  }
}
</style>
