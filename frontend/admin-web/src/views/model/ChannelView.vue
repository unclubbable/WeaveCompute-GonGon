<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  listCatalog,
  listChannelKeys,
  listChannels,
  listProviders,
  setChannelKeyStatus,
  setChannelStatus,
} from '../../api/model.js'
import { useAuthStore } from '../../stores/auth.js'
import PageHeader from '../../components/PageHeader.vue'
import AppIcon from '../../components/AppIcon.vue'
import ChannelRelationPanel from '../../components/channel/ChannelRelationPanel.vue'
import ChannelFormDialog from '../../components/channel/ChannelFormDialog.vue'
import ChannelKeyDialog from '../../components/channel/ChannelKeyDialog.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const canEdit = computed(() => auth.hasPerm('btn:model:channel:edit'))

const loading = ref(false)
const channels = ref([])
const providers = ref([])
const catalog = ref([])
const keysByChannel = ref({})
const selectedId = ref(null)
const lastPlainKey = ref('')
const filter = reactive({ status: '', providerId: '' })

const channelFormOpen = ref(false)
const channelFormMode = ref('create')
const channelFormRow = ref(null)
const keyDialogOpen = ref(false)

const providerMap = computed(() => Object.fromEntries((providers.value || []).map((p) => [p.id, p])))
const catalogById = computed(() => Object.fromEntries((catalog.value || []).map((m) => [m.id, m])))
const channelMap = computed(() => Object.fromEntries((channels.value || []).map((c) => [c.id, c])))

const counts = computed(() => ({
  all: channels.value.length,
  on: channels.value.filter((c) => c.status === 1).length,
  off: channels.value.filter((c) => c.status !== 1).length,
}))

const filteredChannels = computed(() =>
  channels.value.filter((c) => {
    if (filter.status !== '' && String(c.status) !== String(filter.status)) return false
    if (filter.providerId !== '' && filter.providerId != null && String(c.providerId) !== String(filter.providerId)) return false
    return true
  })
)

const providerOptions = computed(() => {
  const map = new Map()
  for (const c of channels.value) {
    if (!map.has(c.providerId)) map.set(c.providerId, { id: c.providerId, name: providerNameOf(c.providerId, c.providerName) })
  }
  return [...map.values()]
})

const allKeys = computed(() => Object.values(keysByChannel.value || {}).flat())
const keySummary = computed(() => ({
  total: allKeys.value.length,
  enabled: allKeys.value.filter((k) => k.status === 1).length,
}))

const selectedChannel = computed(() => channelMap.value[selectedId.value] || null)
const selectedKeys = computed(() => (selectedId.value == null ? [] : (keysByChannel.value[selectedId.value] || [])))
const selectedModels = computed(() => {
  const ch = selectedChannel.value
  if (!ch) return []
  return (ch.catalogModels || []).map((entry) => {
    const full = catalogById.value[entry.id]
    const providerId = full?.providerId ?? ch.providerId
    return {
      id: entry.id,
      name: full?.displayName || entry.displayName || entry.modelCode || `模型 #${entry.id}`,
      code: full?.modelCode || entry.modelCode || '',
      status: full?.status ?? entry.status,
      priceIn: full?.priceIn ?? null,
      priceOut: full?.priceOut ?? null,
      logoUrl: full?.logoUrl || full?.providerLogo || providerMap.value[providerId]?.logoUrl || '',
      mark: full?.markLetter || '',
      category: full?.category || entry.category || '',
      series: full?.series || entry.series || '',
    }
  })
})

function providerNameOf(id, fallback = '') {
  return providerMap.value[id]?.name || fallback || `厂商 #${id}`
}

function keysOfChannel(id) {
  return (keysByChannel.value || {})[id] || []
}

function enabledKeyCount(id) {
  return keysOfChannel(id).filter((k) => k.status === 1).length
}

function ensureSelection(useQuery = true) {
  const visible = filteredChannels.value
  const qid = Number(route.query.channel || 0)
  if (useQuery && qid && visible.some((c) => c.id === qid)) {
    selectedId.value = qid
    return
  }
  if (selectedId.value != null && visible.some((c) => c.id === selectedId.value)) return
  const pref = visible.find((c) => c.id === 2) || visible[0] || null
  selectedId.value = pref?.id ?? null
}

function syncChannelQuery(id) {
  if (id == null) return
  if (String(route.query.channel ?? '') === String(id)) return
  router.replace({ path: route.path, query: { ...route.query, channel: String(id) } })
}

async function refreshKeys(id) {
  if (id == null) return
  try {
    const list = (await listChannelKeys(id)) || []
    keysByChannel.value = { ...keysByChannel.value, [id]: list }
  } catch (e) {
    ElMessage.error(e?.message || '加载上游 Key 失败')
  }
}

async function loadKeysAll(list) {
  const entries = await Promise.all((list || []).map(async (c) => {
    try {
      const keys = (await listChannelKeys(c.id)) || []
      return [c.id, keys]
    } catch {
      return [c.id, keysByChannel.value[c.id] || []]
    }
  }))
  keysByChannel.value = Object.fromEntries(entries)
}

async function loadAll(showLoading = true) {
  if (showLoading) loading.value = true
  try {
    const [chs, ps, cat] = await Promise.allSettled([
      listChannels({}),
      listProviders({}),
      listCatalog({}),
    ])
    if (chs.status === 'rejected') throw chs.reason
    channels.value = chs.value || []
    providers.value = ps.status === 'fulfilled' ? (ps.value || []) : []
    catalog.value = cat.status === 'fulfilled' ? (cat.value || []) : []
    await loadKeysAll(channels.value)
    ensureSelection(true)
  } catch (e) {
    ElMessage.error(e?.message || '加载渠道失败')
  } finally {
    loading.value = false
  }
}

function refresh() {
  loadAll(true)
}

function selectChannel(row) {
  selectedId.value = row.id
  syncChannelQuery(row.id)
}

function openCreateChannel() {
  if (!canEdit.value) return
  channelFormMode.value = 'create'
  channelFormRow.value = null
  channelFormOpen.value = true
}

function openEditChannel(row) {
  if (!canEdit.value) return
  channelFormMode.value = 'edit'
  channelFormRow.value = row
  channelFormOpen.value = true
}

async function onChannelSaved(payload) {
  await loadAll(false)
  if (payload?.mode === 'create' && payload.data?.id) {
    selectedId.value = payload.data.id
    syncChannelQuery(payload.data.id)
  }
}

async function toggleChannel(row) {
  if (!canEdit.value) return
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      next === 1 ? `确认启用渠道「${row.name}」？` : `确认停用渠道「${row.name}」？`,
      next === 1 ? '启用渠道' : '停用渠道',
      { type: 'warning', confirmButtonText: next === 1 ? '启用' : '停用', cancelButtonText: '取消' },
    )
    await setChannelStatus(row.id, next)
    ElMessage.success(next === 1 ? '渠道已启用' : '渠道已停用')
    await loadAll(false)
  } catch (e) {
    if (e !== 'cancel' && e !== 'close' && e?.message) ElMessage.error(e.message)
  }
}

function openCreateKey() {
  if (!canEdit.value || !selectedChannel.value) return
  keyDialogOpen.value = true
}

async function onKeySaved(plain) {
  lastPlainKey.value = plain
  await refreshKeys(selectedId.value)
}

async function toggleKey(row) {
  if (!canEdit.value) return
  const next = row.status === 1 ? 0 : 1
  try {
    await setChannelKeyStatus(row.id, next)
    ElMessage.success(next === 1 ? 'Key 已启用' : 'Key 已停用')
    await refreshKeys(selectedId.value)
  } catch (e) {
    ElMessage.error(e?.message || '更新 Key 失败')
  }
}

watch([() => filter.status, () => filter.providerId], () => {
  ensureSelection(false)
})

watch(() => route.query.channel, (value) => {
  const id = Number(value || 0)
  if (id && channels.value.some((c) => c.id === id) && selectedId.value !== id) selectedId.value = id
})

watch(selectedId, async (id, old) => {
  if (id !== old) lastPlainKey.value = ''
  if (id == null) return
  syncChannelQuery(id)
  if (!(id in (keysByChannel.value || {}))) await refreshKeys(id)
})

onMounted(async () => {
  await loadAll(true)
})
</script>

<template>
  <div class="page">
    <PageHeader
      title="渠道与 Key"
      :meta="`${counts.all} 条渠道 · ${counts.on} 启用 · ${counts.off} 停用 · 上游 Key ${keySummary.total} 把（${keySummary.enabled} 启用）`"
    >
      <el-button @click="refresh">
        <AppIcon name="refresh" :size="14" style="margin-right: 5px" />刷新
      </el-button>
      <el-button v-if="canEdit" type="primary" @click="openCreateChannel">
        <AppIcon name="plus" :size="14" style="margin-right: 5px" />新建渠道
      </el-button>
    </PageHeader>

    <div class="toolbar">
      <div class="seg" role="tablist" aria-label="渠道状态">
        <button type="button" class="seg-btn" :class="{ 'is-active': filter.status === '' }" role="tab" :aria-selected="filter.status === ''" @click="filter.status = ''">
          全部<span class="n">{{ counts.all }}</span>
        </button>
        <button type="button" class="seg-btn" :class="{ 'is-active': filter.status === 1 }" role="tab" :aria-selected="filter.status === 1" @click="filter.status = 1">
          启用<span class="n">{{ counts.on }}</span>
        </button>
        <button type="button" class="seg-btn" :class="{ 'is-active': filter.status === 0 }" role="tab" :aria-selected="filter.status === 0" @click="filter.status = 0">
          停用<span class="n">{{ counts.off }}</span>
        </button>
      </div>
      <el-select v-model="filter.providerId" clearable placeholder="全部厂商" style="width: 176px" aria-label="按厂商筛选">
        <el-option v-for="p in providerOptions" :key="p.id" :label="p.name" :value="p.id" />
      </el-select>
      <span class="toolbar__count">显示 {{ filteredChannels.length }} / {{ counts.all }} 条</span>
    </div>

    <div class="channel-layout">
      <div class="sheet" v-loading="loading">
        <div class="chan-cap">
          <span />
              <span>渠道 / 上游地址 / 详情</span>
          <span>状态</span>
        </div>
        <div v-if="filteredChannels.length" class="chan-list">
          <button
            v-for="c in filteredChannels"
            :key="c.id"
            type="button"
            class="chrow"
            :class="{ 'is-active': selectedId === c.id }"
            :aria-pressed="selectedId === c.id"
            @click="selectChannel(c)"
          >
            <span class="chrow__ico"><AppIcon :name="c.protocol === 'mock' ? 'pulse' : 'route'" :size="18" /></span>
            <span class="chrow__main">
              <span class="chrow__top">
                <b>{{ c.name }}</b>
                <span class="proto">{{ c.protocol || 'openai' }}</span>
                <span class="state" :class="c.status === 1 ? 'on' : 'off'">{{ c.status === 1 ? '启用' : '停用' }}</span>
              </span>
              <span class="chrow__url mono">{{ c.baseUrl }}</span>
              <span class="chrow__meta">
                <span><AppIcon name="building" :size="12" />{{ providerNameOf(c.providerId, c.providerName) }}</span>
                <span><AppIcon name="file" :size="12" />{{ c.hasActiveContract ? c.activeContractTitle : '无生效合同' }}</span>
                <span><AppIcon name="layers" :size="12" />{{ (c.catalogModels || []).length }} 个模型</span>
                <span><AppIcon name="key" :size="12" />{{ enabledKeyCount(c.id) }} / {{ keysOfChannel(c.id).length }} 把 Key</span>
              </span>
            </span>
            <span class="chrow__side">
              <span class="chrow__state">{{ c.status === 1 ? '服务中' : '已停用' }}</span>
              <AppIcon class="chrow__chev" name="chevronRight" :size="15" />
            </span>
          </button>
        </div>
        <div v-else-if="!loading" class="sheet__empty">没有符合当前筛选的渠道</div>
      </div>

      <ChannelRelationPanel
        :channel="selectedChannel"
        :models="selectedModels"
        :keys="selectedKeys"
        :providers="providers"
        :loading="loading"
        :can-edit="canEdit"
        :last-plain-key="lastPlainKey"
        @edit="openEditChannel"
        @toggle="toggleChannel"
        @create-key="openCreateKey"
        @toggle-key="toggleKey"
      />
    </div>

    <ChannelFormDialog
      v-model="channelFormOpen"
      :mode="channelFormMode"
      :channel="channelFormRow"
      :providers="providers"
      :default-provider-id="filter.providerId || null"
      @saved="onChannelSaved"
    />

    <ChannelKeyDialog v-model="keyDialogOpen" :channel="selectedChannel" @saved="onKeySaved" />
  </div>
</template>

<style scoped>
.channel-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 404px;
  gap: 16px;
  align-items: start;
}
.chan-cap {
  display: grid;
  grid-template-columns: 36px minmax(0, 1fr) 84px;
  gap: 10px;
  padding: 9px 16px;
  background: #f8fbff;
  border-bottom: 1px solid var(--zs-line-soft);
  color: var(--zs-text-muted);
  font-size: 12px;
}
.chan-cap span:nth-child(2) {
  padding-left: 1px;
}
.chan-cap span:last-child {
  text-align: right;
}
.chan-list {
  display: flex;
  flex-direction: column;
}
.chrow {
  display: grid;
  grid-template-columns: 36px minmax(0, 1fr) 84px;
  gap: 10px;
  align-items: start;
  width: 100%;
  padding: 12px 16px;
  border: 0;
  border-bottom: 1px solid var(--zs-line-soft);
  background: #fff;
  text-align: left;
  font: inherit;
  color: inherit;
  cursor: pointer;
  transition: background 0.15s ease;
}
.chrow:last-child {
  border-bottom: 0;
}
.chrow:hover {
  background: #f7fbff;
}
.chrow:focus-visible {
  outline: none;
  box-shadow: inset 0 0 0 2px rgba(29, 99, 255, 0.25);
}
.chrow.is-active {
  background: #f2f8ff;
  box-shadow: inset 3px 0 0 var(--zs-accent);
}
.chrow__ico {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 9px;
  background: #edf4fd;
  color: #3e6ca6;
  flex: none;
}
.chrow.is-active .chrow__ico {
  background: var(--zs-accent);
  color: #fff;
}
.chrow__main {
  display: block;
  min-width: 0;
}
.chrow__top {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 7px;
}
.chrow__top b {
  color: var(--zs-ink);
  font-size: 14px;
  font-weight: 600;
  line-height: 1.4;
}
.proto {
  display: inline-block;
  padding: 1px 5px;
  border-radius: 5px;
  background: #eef4fd;
  color: #1f5098;
  font-family: var(--zs-font-mono);
  font-size: 11.5px;
  line-height: 1.5;
}
.chrow__url {
  display: block;
  margin-top: 1px;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.5;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.chrow__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 2px 10px;
  margin-top: 5px;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.5;
}
.chrow__meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  white-space: nowrap;
}
.chrow__side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 5px;
  white-space: nowrap;
}
.chrow__state {
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.5;
}
.chrow__chev {
  color: #8ca7c2;
}
.chrow.is-active .chrow__chev {
  color: var(--zs-accent);
}
@media (max-width: 980px) {
  .channel-layout {
    grid-template-columns: 1fr;
  }
}
</style>
