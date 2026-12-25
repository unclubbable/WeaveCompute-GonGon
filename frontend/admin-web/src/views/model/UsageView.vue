<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listAdminUsage } from '../../api/bill.js'
import {
  listAdminKeys,
  listCatalog,
  listChannels,
  listContracts,
  listProviders,
} from '../../api/model.js'
import { formatCents as fmtCents } from '../../api/http.js'
import { fmtTime, fmtTokens } from '../../utils/format.js'
import PageHeader from '../../components/PageHeader.vue'
import AppIcon from '../../components/AppIcon.vue'
import ModelCover from '../../components/ModelCover.vue'
import EntityDrawer from '../../components/EntityDrawer.vue'

const router = useRouter()
const loading = ref(false)
const rows = ref([])
const filter = reactive({ userId: '', limit: 80 })

const catalog = ref([])
const contracts = ref([])
const channels = ref([])
const providers = ref([])
const userKeys = ref([])
const selectedId = ref(null)

const catalogById = computed(() => Object.fromEntries((catalog.value || []).map((m) => [m.id, m])))
const contractMap = computed(() => Object.fromEntries((contracts.value || []).map((c) => [c.id, c])))
const channelMap = computed(() => Object.fromEntries((channels.value || []).map((c) => [c.id, c])))
const providerMap = computed(() => Object.fromEntries((providers.value || []).map((p) => [p.id, p])))
const keyMap = computed(() => Object.fromEntries((userKeys.value || []).map((k) => [k.id, k])))

const totals = computed(() => {
  let user = 0
  let cost = 0
  let fee = 0
  for (const r of rows.value) {
    user += Number(r.userAmount || 0)
    cost += Number(r.upstreamAmount || 0)
    fee += Number(r.feeAmount || 0)
  }
  return { user, cost, fee }
})

const costPct = computed(() => (totals.value.user > 0 ? ((totals.value.cost / totals.value.user) * 100).toFixed(1) : '0.0'))
const feePct = computed(() => (totals.value.user > 0 ? ((totals.value.fee / totals.value.user) * 100).toFixed(1) : '0.0'))

const selectedRow = computed(() => rows.value.find((r) => r.id === selectedId.value) || null)
const selModel = computed(() => (selectedRow.value?.modelCatalogId != null ? catalogById.value[selectedRow.value.modelCatalogId] || null : null))
const selContract = computed(() => (selectedRow.value?.contractId != null ? contractMap.value[selectedRow.value.contractId] || null : null))
const selChannel = computed(() => (selectedRow.value?.channelId != null ? channelMap.value[selectedRow.value.channelId] || null : null))
const selKey = computed(() => (selectedRow.value?.apiKeyId != null ? keyMap.value[selectedRow.value.apiKeyId] || null : null))

function modelName(row) {
  if (row.modelCatalogId != null && catalogById.value[row.modelCatalogId]) return catalogById.value[row.modelCatalogId].displayName
  return row.modelCode || '未匹配模型'
}

function modelIsMatched(row) {
  return row.modelCatalogId != null && !!catalogById.value[row.modelCatalogId]
}

function modelIsUnmatched(row) {
  return !modelIsMatched(row)
}

function modelLogoForRow(row) {
  if (row.modelCatalogId == null) return ''
  const model = catalogById.value[row.modelCatalogId]
  if (!model) return ''
  return model.logoUrl || model.providerLogo || providerMap.value[model.providerId]?.logoUrl || ''
}

function selModelLogo() {
  if (!selModel.value) return ''
  return selModel.value.logoUrl || selModel.value.providerLogo || providerMap.value[selModel.value.providerId]?.logoUrl || ''
}

function selModelName() {
  if (selModel.value) return selModel.value.displayName
  return selectedRow.value?.modelCode || '未匹配目录'
}

/** apiKeyId 为空视为网页端问答；有 Key 为 API 调用。 */
function isWebCall(row) {
  return row == null || row.apiKeyId == null
}

function sourceLabel(row) {
  return isWebCall(row) ? '网页端' : 'API'
}

function userLabel(row) {
  if (!row) return '—'
  if (row.nickname) return row.nickname
  return row.userId != null ? `用户${row.userId}` : '—'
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

function go(path, query) {
  closeDrawer()
  router.push({ path, query })
}

async function loadUsage() {
  loading.value = true
  try {
    rows.value = (await listAdminUsage({
      userId: filter.userId?.trim() || undefined,
      limit: filter.limit || 80,
    })) || []
    if (selectedId.value != null && !rows.value.some((r) => r.id === selectedId.value)) selectedId.value = null
  } catch (e) {
    ElMessage.error(e?.message || '加载调用流水失败')
  } finally {
    loading.value = false
  }
}

async function loadRelations() {
  const [cat, cts, chs, provs, keys] = await Promise.allSettled([
    listCatalog({}),
    listContracts({}),
    listChannels({}),
    listProviders({}),
    listAdminKeys({ limit: 200 }),
  ])
  catalog.value = cat.status === 'fulfilled' ? (cat.value || []) : []
  contracts.value = cts.status === 'fulfilled' ? (cts.value || []) : []
  channels.value = chs.status === 'fulfilled' ? (chs.value || []) : []
  providers.value = provs.status === 'fulfilled' ? (provs.value || []) : []
  userKeys.value = keys.status === 'fulfilled' ? (keys.value || []) : []
}

onMounted(async () => {
  await Promise.all([loadUsage(), loadRelations()])
})
</script>

<template>
  <div class="page">
    <PageHeader
      title="调用流水"
      :meta="`${rows.length} 条调用 · 当前筛选汇总 · 金额单位：元`"
    />

    <div class="toolbar">
      <el-input
        v-model="filter.userId"
        clearable
        placeholder="按用户 ID 筛选"
        style="width: 170px"
        aria-label="按用户 ID 筛选"
        @keyup.enter="loadUsage"
      >
        <template #prefix><AppIcon name="user" :size="14" /></template>
      </el-input>
      <el-input-number
        v-model="filter.limit"
        :min="1"
        :max="200"
        :controls="false"
        style="width: 88px"
        aria-label="显示条数"
        @keyup.enter="loadUsage"
      />
      <el-button type="primary" :loading="loading" @click="loadUsage">查询</el-button>
      <span class="toolbar__count">当前 {{ rows.length }} 条</span>
    </div>

    <div class="kpi-grid">
      <div class="kpi-card">
        <div class="kpi-card__label">用户扣费</div>
        <div class="kpi-card__value">
          <span>{{ fmtCents(totals.user) }}</span>
          <span class="kpi-card__meta">{{ rows.length }} 笔</span>
        </div>
        <div class="kpi-card__foot">用户实际消耗余额</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-card__label">上游成本</div>
        <div class="kpi-card__value">
          <span>{{ fmtCents(totals.cost) }}</span>
          <span class="kpi-card__meta">占 {{ costPct }}%</span>
        </div>
        <div class="kpi-card__foot">按合同采购价计算</div>
      </div>
      <div class="kpi-card">
        <div class="kpi-card__label">中介费</div>
        <div class="kpi-card__value is-fee">
          <span>{{ fmtCents(totals.fee) }}</span>
          <span class="kpi-card__meta">占 {{ feePct }}%</span>
        </div>
        <div class="kpi-card__foot">用户扣费 − 上游成本</div>
      </div>
    </div>

    <div class="usage-bar" aria-hidden="true">
      <span class="cost" :style="{ width: `${totals.user > 0 ? (totals.cost / totals.user) * 100 : 0}%` }" />
      <span class="fee" :style="{ width: `${totals.user > 0 ? (totals.fee / totals.user) * 100 : 0}%` }" />
    </div>

    <div class="sheet" v-loading="loading">
      <div class="sheet__scroll">
        <table class="btable usage-table">
          <colgroup>
            <col style="width: 92px" />
            <col style="width: 52px" />
            <col />
            <col style="width: 152px" />
            <col style="width: 84px" />
            <col style="width: 84px" />
            <col style="width: 76px" />
            <col style="width: 54px" />
            <col style="width: 78px" />
          </colgroup>
          <thead>
            <tr>
              <th class="left-pad">时间</th>
              <th>用户</th>
              <th>模型</th>
              <th class="right">Token 入 / 出</th>
              <th class="right">用户扣费</th>
              <th class="right">上游成本</th>
              <th class="right">中介费</th>
              <th>来源</th>
              <th class="right">关联</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="row in rows"
              :key="row.id"
              class="clickable"
              :class="{ 'is-selected': selectedId === row.id }"
              tabindex="0"
              :aria-label="`查看 ${modelName(row)} 的调用关系`"
              @click="openRow(row)"
              @keydown="onRowKeydown(row, $event)"
            >
              <td class="mono time-cell">{{ fmtTime(row.createdAt) }}</td>
              <td>{{ userLabel(row) }}</td>
              <td>
                <div class="modelcell">
                  <ModelCover v-if="modelIsMatched(row)" :src="modelLogoForRow(row)" :name="modelName(row)" :mark="catalogById[row.modelCatalogId]?.markLetter" :code="catalogById[row.modelCatalogId]?.modelCode || row.modelCode" :category="catalogById[row.modelCatalogId]?.category" :series="catalogById[row.modelCatalogId]?.series || ''" :size="32" />
                  <div class="modelcell__copy">
                    <div class="modelcell__name">{{ modelName(row) }}</div>
                    <div class="modelcell__sub">
                      <span class="mono">{{ row.modelCode || '—' }}</span>
                      <template v-if="modelIsUnmatched(row)">
                        <span class="sep" />
                        <span>未匹配目录</span>
                      </template>
                    </div>
                  </div>
                </div>
              </td>
              <td class="right num">{{ fmtTokens(row.promptTokens) }} <span class="tok-sep">/</span> {{ fmtTokens(row.completionTokens) }}</td>
              <td class="right num money main-money">{{ fmtCents(row.userAmount) }}</td>
              <td class="right num money">{{ fmtCents(row.upstreamAmount) }}</td>
              <td class="right num money fee-money">{{ fmtCents(row.feeAmount) }}</td>
              <td class="source-cell">{{ sourceLabel(row) }}</td>
              <td class="right"><span class="rel-cue">查看关联 <AppIcon name="chevronRight" :size="12" /></span></td>
            </tr>
            <tr v-if="!rows.length && !loading">
              <td colspan="9"><div class="sheet__empty">没有符合条件的调用流水</div></td>
            </tr>
          </tbody>
        </table>
      </div>
      <div class="sheet__foot">
        <span>本次查询显示 {{ rows.length }} 条 · 三栏金额逐笔独立记账</span>
        <span>上游成本来自该调用绑定合同的采购价</span>
      </div>
    </div>

    <EntityDrawer :open="!!selectedRow" label="调用关系摘要" @close="closeDrawer">
      <template v-if="selectedRow">
        <div class="ed__head">
          <div class="ed__head-main">
            <p class="ed__eyebrow">调用流水</p>
            <div class="ed__hero">
              <ModelCover :src="selModelLogo()" :name="selModelName()" :mark="selModel?.markLetter" :code="selModel?.modelCode || selectedRow?.modelCode" :category="selModel?.category" :series="selModel?.series || ''" :size="50" />
              <div class="ed__hero-copy">
                <div class="ed__hero-name">
                  <span>{{ selModelName() }}</span>
                  <span v-if="!selModel" class="unmatched-tag">未匹配目录</span>
                </div>
                <div class="ed__hero-sub mono">request {{ selectedRow.requestId || '—' }}</div>
              </div>
            </div>
          </div>
          <button type="button" class="ed__close" data-autofocus aria-label="关闭调用关系" @click="closeDrawer">
            <AppIcon name="x" :size="16" />
          </button>
        </div>

        <div class="ed__body">
          <section class="ed__section">
            <h3>三栏金额 <span class="count">{{ fmtTime(selectedRow.createdAt) }} · {{ sourceLabel(selectedRow) }}</span></h3>
            <div class="ed-price-row"><span>用户扣费</span><b>{{ fmtCents(selectedRow.userAmount) }}</b></div>
            <div class="ed-price-row"><span>上游成本</span><b>{{ fmtCents(selectedRow.upstreamAmount) }}</b></div>
            <div class="ed-price-row"><span>中介费（用户扣费 − 上游成本）</span><b class="is-plus">{{ fmtCents(selectedRow.feeAmount) }}</b></div>
            <div class="ed-price-row"><span>Token 入 / 出</span><span>{{ fmtTokens(selectedRow.promptTokens) }} / {{ fmtTokens(selectedRow.completionTokens) }}</span></div>
            <div class="ed-price-row"><span>来源</span><span>{{ sourceLabel(selectedRow) }}</span></div>
          </section>

          <section class="ed__section">
            <h3>关联实体</h3>
            <div class="rel-list">
              <button v-if="selModel" type="button" class="rel-tile" @click="go('/model/catalog', { focus: String(selModel.id) })">
                <span class="rel-tile__ico"><AppIcon name="layers" :size="17" /></span>
                <span class="rel-tile__body">
                  <span class="rel-tile__k">模型</span>
                  <span class="rel-tile__v">{{ selModel.displayName }}</span>
                  <span class="rel-tile__s"><span class="mono">{{ selModel.modelCode }}</span> · {{ selModel.status === 1 ? '上架' : '下架' }} · {{ fmtCents(selModel.priceIn) }} / {{ fmtCents(selModel.priceOut) }}</span>
                </span>
                <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
              </button>
              <div v-else class="rel-tile is-static">
                <span class="rel-tile__ico"><AppIcon name="layers" :size="17" /></span>
                <span class="rel-tile__body">
                  <span class="rel-tile__k">模型</span>
                  <span class="rel-tile__v">{{ selectedRow.modelCode || '—' }}</span>
                  <span class="rel-tile__s">未匹配目录（目录中已无对应模型）</span>
                </span>
              </div>

              <button v-if="selContract" type="button" class="rel-tile" @click="go('/model/contracts', { contract: String(selContract.id) })">
                <span class="rel-tile__ico"><AppIcon name="file" :size="17" /></span>
                <span class="rel-tile__body">
                  <span class="rel-tile__k">合同</span>
                  <span class="rel-tile__v">{{ selContract.title }}</span>
                  <span class="rel-tile__s">{{ selContract.versionNo }} · {{ selContract.status === 1 ? '生效' : '失效' }} · 采购 {{ fmtCents(selContract.costIn) }} / {{ fmtCents(selContract.costOut) }}</span>
                </span>
                <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
              </button>
              <div v-else class="rel-tile is-static">
                <span class="rel-tile__ico"><AppIcon name="file" :size="17" /></span>
                <span class="rel-tile__body">
                  <span class="rel-tile__k">合同</span>
                  <span class="rel-tile__v">{{ selectedRow.contractId != null ? `合同 #${selectedRow.contractId}` : '未记录' }}</span>
                  <span class="rel-tile__s">{{ selectedRow.contractId != null ? '合同信息未加载或无权限' : '该笔调用没有关联合同' }}</span>
                </span>
              </div>

              <button v-if="selChannel" type="button" class="rel-tile" @click="go('/model/channels', { channel: String(selChannel.id) })">
                <span class="rel-tile__ico"><AppIcon name="route" :size="17" /></span>
                <span class="rel-tile__body">
                  <span class="rel-tile__k">渠道</span>
                  <span class="rel-tile__v">{{ selChannel.name }}</span>
                  <span class="rel-tile__s">{{ selChannel.status === 1 ? '启用' : '停用' }} · {{ selChannel.protocol || 'openai' }} · {{ providerMap[selChannel.providerId]?.name || selChannel.providerName || '' }}</span>
                </span>
                <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
              </button>
              <div v-else class="rel-tile is-static">
                <span class="rel-tile__ico"><AppIcon name="route" :size="17" /></span>
                <span class="rel-tile__body">
                  <span class="rel-tile__k">渠道</span>
                  <span class="rel-tile__v">{{ selectedRow.channelId != null ? `渠道 #${selectedRow.channelId}` : '未记录' }}</span>
                  <span class="rel-tile__s">{{ selectedRow.channelId != null ? '渠道信息未加载或无权限' : '该笔调用没有关联渠道' }}</span>
                </span>
              </div>

              <div class="rel-tile is-static">
                <span class="rel-tile__ico"><AppIcon name="user" :size="17" /></span>
                <span class="rel-tile__body">
                  <span class="rel-tile__k">用户</span>
                  <span class="rel-tile__v">{{ userLabel(selectedRow) }}</span>
                  <span class="rel-tile__s">只读</span>
                </span>
              </div>

              <div v-if="selKey" class="rel-tile is-static">
                <span class="rel-tile__ico"><AppIcon name="key" :size="17" /></span>
                <span class="rel-tile__body">
                  <span class="rel-tile__k">用户 API Key</span>
                  <span class="rel-tile__v">{{ selKey.title || '未命名 Key' }}</span>
                  <span class="rel-tile__s"><span class="mono">{{ selKey.keyPrefix }}…</span> · {{ selKey.status === 1 ? '启用' : '停用' }}</span>
                </span>
              </div>
              <div v-else-if="isWebCall(selectedRow)" class="rel-tile is-static">
                <span class="rel-tile__ico"><AppIcon name="key" :size="17" /></span>
                <span class="rel-tile__body">
                  <span class="rel-tile__k">调用入口</span>
                  <span class="rel-tile__v">网页端</span>
                  <span class="rel-tile__s">问答页发起，无关联 API Key</span>
                </span>
              </div>
              <div v-else class="rel-tile is-static">
                <span class="rel-tile__ico"><AppIcon name="key" :size="17" /></span>
                <span class="rel-tile__body">
                  <span class="rel-tile__k">用户 API Key</span>
                  <span class="rel-tile__v">Key 信息未加载</span>
                  <span class="rel-tile__s">有关联 Key，但当前未取到详情</span>
                </span>
              </div>
            </div>
          </section>

          <div v-if="selModel || selContract || selChannel" class="ed__actions">
            <el-button v-if="selModel" type="primary" @click="go('/model/catalog', { focus: String(selModel.id) })">打开模型目录</el-button>
            <el-button v-if="selContract" @click="go('/model/contracts', { contract: String(selContract.id) })">打开合同</el-button>
            <el-button v-if="selChannel" @click="go('/model/channels', { channel: String(selChannel.id) })">打开渠道</el-button>
          </div>
        </div>
      </template>
    </EntityDrawer>
  </div>
</template>

<style scoped>
.usage-table {
  min-width: 1060px;
}
.time-cell {
  font-size: 11.5px;
  color: var(--zs-text-muted);
  white-space: nowrap;
}
.tok-sep {
  color: #93abc4;
}
.money {
  white-space: nowrap;
  color: var(--zs-text);
  font-size: 12.5px;
}
.main-money {
  font-weight: 600;
  color: var(--zs-ink);
}
.fee-money {
  font-weight: 600;
  color: #1350ac;
}
.source-cell {
  color: var(--zs-text-muted);
  font-size: 12px;
}
.rel-cue {
  display: inline-flex;
  align-items: center;
  gap: 1px;
  color: var(--zs-accent-deep);
  font-size: 12px;
  white-space: nowrap;
}
.unmatched-tag {
  border-radius: 5px;
  background: #fff6e5;
  color: #7f5200;
  padding: 1px 6px;
  font-size: 11.5px;
  font-weight: 500;
}
</style>
