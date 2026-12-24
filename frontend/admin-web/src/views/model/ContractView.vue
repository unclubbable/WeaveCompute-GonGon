<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  downloadAdminFile,
  listCatalog,
  listChannels,
  listContracts,
  listProviders,
  setContractStatus,
} from '../../api/model.js'
import { useAuthStore } from '../../stores/auth.js'
import { fmtDate, fmtYuan } from '../../utils/format.js'
import PageHeader from '../../components/PageHeader.vue'
import AppIcon from '../../components/AppIcon.vue'
import ContractRelationsDrawer from '../../components/contract/ContractRelationsDrawer.vue'
import ContractFormDialog from '../../components/contract/ContractFormDialog.vue'
import ProviderManagerDialog from '../../components/contract/ProviderManagerDialog.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const canEdit = computed(() => auth.hasPerm('btn:model:contract:edit'))

const loading = ref(false)
const contracts = ref([])
const providers = ref([])
const channels = ref([])
const catalog = ref([])
const filter = reactive({ status: '', providerId: '' })
const drawerId = ref(null)

const providerManagerOpen = ref(false)
const contractFormOpen = ref(false)
const contractFormMode = ref('create')
const contractFormRow = ref(null)

const preview = reactive({
  open: false,
  loading: false,
  title: '',
  url: '',
  kind: '',
  name: '',
  fileId: null,
})

const providerMap = computed(() => Object.fromEntries((providers.value || []).map((p) => [p.id, p])))
const channelMap = computed(() => Object.fromEntries((channels.value || []).map((c) => [c.id, c])))

const counts = computed(() => {
  const on = contracts.value.filter((c) => c.status === 1).length
  return {
    all: contracts.value.length,
    on,
    off: contracts.value.length - on,
  }
})

const providerOptions = computed(() => {
  if (providers.value.length) return providers.value.map((p) => ({ id: p.id, name: p.name }))
  const map = new Map()
  for (const c of contracts.value) {
    if (!map.has(c.providerId)) map.set(c.providerId, { id: c.providerId, name: `厂商 #${c.providerId}` })
  }
  return [...map.values()]
})

const filteredContracts = computed(() =>
  contracts.value.filter((c) => {
    if (filter.status !== '' && String(c.status) !== String(filter.status)) return false
    if (filter.providerId === '' || filter.providerId == null) return true
    return String(c.providerId) === String(filter.providerId)
  })
)

const selectedContract = computed(() => contracts.value.find((c) => c.id === drawerId.value) || null)

function providerNameOf(id) {
  return providerMap.value[id]?.name || `厂商 #${id}`
}

function channelsOfContract(contract) {
  if (!contract) return []
  return channels.value.filter((c) => c.activeContractId === contract.id)
}

function modelsOfContract(contract) {
  if (!contract) return []
  return catalog.value.filter((m) => m.contractId === contract.id)
}

async function loadAll(showLoading = true) {
  if (showLoading) loading.value = true
  try {
    const [cts, provs, chs, cat] = await Promise.allSettled([
      listContracts({}),
      listProviders({}),
      listChannels({}),
      listCatalog({}),
    ])
    if (cts.status === 'rejected') throw cts.reason
    contracts.value = cts.value || []
    providers.value = provs.status === 'fulfilled' ? (provs.value || []) : []
    channels.value = chs.status === 'fulfilled' ? (chs.value || []) : []
    catalog.value = cat.status === 'fulfilled' ? (cat.value || []) : []
  } catch (e) {
    ElMessage.error(e?.message || '加载合同失败')
  } finally {
    loading.value = false
  }
}

function refresh() {
  loadAll(true)
}

function setContractQuery(id) {
  const current = route.query.contract == null ? '' : String(route.query.contract)
  if (id != null && current === String(id)) return
  if (id == null && current === '') return
  const query = { ...route.query }
  if (id != null) query.contract = String(id)
  else delete query.contract
  router.replace({ path: route.path, query })
}

function openDrawer(row) {
  drawerId.value = row.id
  setContractQuery(row.id)
}

function closeDrawer() {
  drawerId.value = null
  setContractQuery(null)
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

function openCreateContract() {
  if (!canEdit.value) return
  contractFormMode.value = 'create'
  contractFormRow.value = null
  contractFormOpen.value = true
}

function openEditContract(row) {
  if (!canEdit.value) return
  contractFormMode.value = 'edit'
  contractFormRow.value = row
  contractFormOpen.value = true
}

async function onContractSaved() {
  await loadAll(false)
}

async function toggleContract(row) {
  if (!canEdit.value) return
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      next === 1 ? `确认让合同「${row.title}」生效？` : `确认让合同「${row.title}」失效？`,
      next === 1 ? '生效合同' : '失效合同',
      { type: 'warning', confirmButtonText: next === 1 ? '生效' : '失效', cancelButtonText: '取消' },
    )
    await setContractStatus(row.id, next)
    ElMessage.success(next === 1 ? '合同已生效' : '合同已失效')
    await loadAll(false)
  } catch (e) {
    if (e !== 'cancel' && e !== 'close' && e?.message) ElMessage.error(e.message)
  }
}

function openProviderManager() {
  providerManagerOpen.value = true
  loadAll(false)
}

// ------------------------------------------------------ attachment preview / download
function revokePreviewUrl() {
  if (preview.url) {
    URL.revokeObjectURL(preview.url)
    preview.url = ''
  }
}

async function openPreview(row) {
  if (!row?.fileId) {
    ElMessage.warning('该合同尚未上传附件')
    return
  }
  revokePreviewUrl()
  preview.open = true
  preview.loading = true
  preview.title = `${row.title}（#${row.id}）`
  preview.name = ''
  preview.kind = ''
  preview.fileId = row.fileId
  try {
    const { blob, name, contentType } = await downloadAdminFile(row.fileId)
    preview.name = name
    const type = (contentType || blob.type || '').toLowerCase()
    if (type.includes('pdf') || /\.pdf$/i.test(name)) preview.kind = 'pdf'
    else if (type.startsWith('image/') || /\.(png|jpe?g|gif|webp|bmp)$/i.test(name)) preview.kind = 'image'
    else preview.kind = 'other'
    preview.url = URL.createObjectURL(blob)
  } catch (e) {
    ElMessage.error(e?.message || '预览失败')
    preview.open = false
  } finally {
    preview.loading = false
  }
}

async function downloadFile(row) {
  if (!row?.fileId) {
    ElMessage.warning('该合同尚未上传附件')
    return
  }
  try {
    const { blob, name } = await downloadAdminFile(row.fileId)
    triggerBlobDownload(URL.createObjectURL(blob), name)
  } catch (e) {
    ElMessage.error(e?.message || '下载失败')
  }
}

function triggerBlobDownload(url, name) {
  const a = document.createElement('a')
  a.href = url
  a.download = name || 'contract-attachment'
  document.body.appendChild(a)
  a.click()
  a.remove()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}

function downloadPreviewFile() {
  if (!preview.url) return
  triggerBlobDownload(preview.url, preview.name || 'contract-attachment')
}

onMounted(async () => {
  await loadAll(true)
  const id = Number(route.query.contract || 0)
  if (id && contracts.value.some((c) => c.id === id)) drawerId.value = id
})

watch(() => route.query.contract, (value) => {
  const id = Number(value || 0)
  if (!id) {
    if (drawerId.value != null) drawerId.value = null
    return
  }
  if (contracts.value.some((c) => c.id === id) && drawerId.value !== id) drawerId.value = id
})

onBeforeUnmount(revokePreviewUrl)
</script>

<template>
  <div class="page">
    <PageHeader
      title="厂商合同"
      :meta="`${counts.all} 份合同 · ${counts.on} 份生效 · 单位：元 / 百万 token`"
    >
      <el-button @click="refresh">
        <AppIcon name="refresh" :size="14" style="margin-right: 5px" />刷新
      </el-button>
      <el-button @click="openProviderManager">
        <AppIcon name="building" :size="14" style="margin-right: 5px" />厂商管理
      </el-button>
      <el-button v-if="canEdit" type="primary" @click="openCreateContract">
        <AppIcon name="plus" :size="14" style="margin-right: 5px" />新建合同
      </el-button>
    </PageHeader>

    <div class="toolbar">
      <div class="seg" role="tablist" aria-label="合同状态">
        <button type="button" class="seg-btn" :class="{ 'is-active': filter.status === '' }" role="tab" :aria-selected="filter.status === ''" @click="filter.status = ''">
          全部<span class="n">{{ counts.all }}</span>
        </button>
        <button type="button" class="seg-btn" :class="{ 'is-active': filter.status === 1 }" role="tab" :aria-selected="filter.status === 1" @click="filter.status = 1">
          生效<span class="n">{{ counts.on }}</span>
        </button>
        <button type="button" class="seg-btn" :class="{ 'is-active': filter.status === 0 }" role="tab" :aria-selected="filter.status === 0" @click="filter.status = 0">
          失效<span class="n">{{ counts.off }}</span>
        </button>
      </div>
      <el-select v-model="filter.providerId" clearable placeholder="全部厂商" style="width: 176px" aria-label="按厂商筛选">
        <el-option v-for="p in providerOptions" :key="p.id" :label="p.name" :value="p.id" />
      </el-select>
      <span class="toolbar__count">显示 {{ filteredContracts.length }} / {{ counts.all }} 条</span>
    </div>

    <div class="sheet" v-loading="loading">
      <div class="sheet__scroll">
        <table class="btable contract-table">
          <colgroup>
            <col />
            <col style="width: 116px" />
            <col style="width: 62px" />
            <col style="width: 156px" />
            <col style="width: 108px" />
            <col style="width: 88px" />
            <col style="width: 66px" />
            <col style="width: 100px" />
          </colgroup>
          <thead>
            <tr>
              <th class="left-pad">合同</th>
              <th>厂商</th>
              <th>版本</th>
              <th class="right">采购进价（入 / 出）</th>
              <th>关联</th>
              <th>附件</th>
              <th>状态</th>
              <th class="right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="row in filteredContracts"
              :key="row.id"
              class="clickable"
              :class="{ 'is-selected': drawerId === row.id }"
              tabindex="0"
              :aria-label="`查看合同 ${row.title} 的关系摘要`"
              @click="onRowClick(row, $event)"
              @keydown="onRowKeydown(row, $event)"
            >
              <td>
                <div class="modelcell">
                  <span class="doc-icon"><AppIcon name="file" :size="17" /></span>
                  <div class="modelcell__copy">
                    <div class="modelcell__name">{{ row.title }}</div>
                    <div class="modelcell__sub">
                      <span class="mono">contract #{{ row.id }}</span>
                      <span class="sep" />
                      <span>{{ row.startAt ? `${fmtDate(row.startAt)} 起` : '长期有效' }}</span>
                    </div>
                  </div>
                </div>
              </td>
              <td>{{ providerNameOf(row.providerId) }}</td>
              <td><span class="num">{{ row.versionNo }}</span></td>
              <td class="right">
                <div class="price-stack">
                  <div class="price-line"><i>入</i><b>{{ fmtYuan(row.costIn) }}</b><i>出</i><b class="out">{{ fmtYuan(row.costOut) }}</b></div>
                  <div class="price-floor">平台采购成本</div>
                </div>
              </td>
              <td>
                <div class="rel-stack">
                  <div class="rel-line"><AppIcon name="route" :size="13" /><span class="rel-line__text">渠道 {{ channelsOfContract(row).length }}</span></div>
                  <div class="rel-line"><AppIcon name="layers" :size="13" /><span class="rel-line__text">模型 {{ modelsOfContract(row).length }}</span></div>
                </div>
              </td>
              <td>
                <span v-if="row.fileId" class="file-tag">附件 #{{ row.fileId }}</span>
                <span v-else class="muted">未上传</span>
              </td>
              <td><span class="state" :class="row.status === 1 ? 'on' : 'off'">{{ row.status === 1 ? '生效' : '失效' }}</span></td>
              <td class="right">
                <div class="row-actions">
                  <template v-if="canEdit">
                    <button type="button" class="link-btn" @click.stop="openEditContract(row)">编辑</button>
                    <button type="button" class="link-btn" :class="row.status === 1 ? 'is-warn' : 'is-ok'" @click.stop="toggleContract(row)">
                      {{ row.status === 1 ? '失效' : '生效' }}
                    </button>
                  </template>
                  <span v-else class="muted">只读</span>
                </div>
              </td>
            </tr>
            <tr v-if="!filteredContracts.length && !loading">
              <td colspan="8"><div class="sheet__empty">没有符合筛选的合同</div></td>
            </tr>
          </tbody>
        </table>
      </div>
      <div class="sheet__foot">
        <span>共 {{ filteredContracts.length }} 份合同 · 价格单位：元 / 百万 token</span>
      </div>
    </div>

    <ContractRelationsDrawer
      :contract="selectedContract"
      :channels="channels"
      :catalog="catalog"
      :providers="providers"
      :can-edit="canEdit"
      @close="closeDrawer"
      @edit="openEditContract"
      @toggle="toggleContract"
      @preview="openPreview"
      @download="downloadFile"
    />

    <ContractFormDialog
      v-model="contractFormOpen"
      :mode="contractFormMode"
      :contract="contractFormRow"
      :providers="providers"
      :default-provider-id="filter.providerId || null"
      @saved="onContractSaved"
    />

    <!-- 附件预览 -->
    <el-dialog v-model="preview.open" :title="preview.title" width="860px" destroy-on-close @closed="revokePreviewUrl">
      <div v-loading="preview.loading" class="preview-box">
        <iframe v-if="preview.kind === 'pdf' && preview.url" class="preview-frame" :src="preview.url" title="合同预览" />
        <img v-else-if="preview.kind === 'image' && preview.url" class="preview-img" :src="preview.url" :alt="preview.name" />
        <div v-else-if="preview.url" class="preview-other">
          <p>该附件类型不支持内嵌预览：{{ preview.name || '附件' }}</p>
          <el-button type="primary" @click="downloadPreviewFile">下载查看</el-button>
        </div>
      </div>
    </el-dialog>

    <ProviderManagerDialog
      v-model="providerManagerOpen"
      :providers="providers"
      :can-edit="canEdit"
      @changed="loadAll(false)"
    />
  </div>
</template>

<style scoped>
.contract-table {
  min-width: 920px;
}
.doc-icon {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  flex: none;
  border-radius: 8px;
  background: #edf4fd;
  color: #3e6ca6;
}
.file-tag {
  color: var(--zs-text);
  font-size: 12px;
  white-space: nowrap;
}
.row-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  white-space: nowrap;
}
.preview-box {
  min-height: 420px;
}
.preview-frame {
  width: 100%;
  height: 70vh;
  border: 0;
  border-radius: 8px;
  background: #f8fafc;
}
.preview-img {
  max-width: 100%;
  max-height: 70vh;
  display: block;
  margin: 0 auto;
  border-radius: 8px;
}
.preview-other {
  padding: 48px 16px;
  text-align: center;
  color: var(--zs-text-muted);
}
@media (max-width: 1120px) {
  .contract-table {
    min-width: 880px;
  }
}
</style>
