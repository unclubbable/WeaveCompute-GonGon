<script setup>
import { computed } from 'vue'
import EntityDrawer from '../EntityDrawer.vue'
import ModelCover from '../ModelCover.vue'
import AppIcon from '../AppIcon.vue'
import { fmtSignedYuan, fmtYuan } from '../../utils/format.js'
import { isChatEligible } from '../../utils/catalogChat.js'

const props = defineProps({
  model: { type: Object, default: null },
  channels: { type: Array, default: () => [] },
  contracts: { type: Array, default: () => [] },
  providers: { type: Array, default: () => [] },
  canEdit: { type: Boolean, default: false },
})
const emit = defineEmits(['close', 'edit', 'toggle-status', 'open-channel', 'open-contract'])

const providerMap = computed(() => Object.fromEntries((props.providers || []).map((p) => [p.id, p])))
const contractMap = computed(() => Object.fromEntries((props.contracts || []).map((c) => [c.id, c])))
const channelMap = computed(() => Object.fromEntries((props.channels || []).map((c) => [c.id, c])))

function rowChannelIds(row) {
  if (Array.isArray(row.channelIds) && row.channelIds.length) return row.channelIds
  if (row.channelId != null) return [row.channelId]
  return []
}

const relChannels = computed(() => {
  const row = props.model
  if (!row) return []
  return rowChannelIds(row)
    .map((id) => channelMap.value[id] || {
      id,
      name: id === row.channelId ? (row.channelName || `渠道 #${id}`) : `渠道 #${id}`,
      status: row.status,
      providerId: row.providerId,
      providerName: row.providerName,
    })
    .filter(Boolean)
})

const relContract = computed(() => {
  const row = props.model
  if (!row || row.contractId == null) return null
  return contractMap.value[row.contractId] || {
    id: row.contractId,
    title: row.contractTitle || `合同 #${row.contractId}`,
    versionNo: '',
    status: null,
    costIn: row.costIn,
    costOut: row.costOut,
    fileId: null,
  }
})

function providerNameOf(id, fallback = '') {
  return providerMap.value[id]?.name || fallback || `厂商 #${id}`
}

function modelLogoSrc(row) {
  return row.logoUrl || row.providerLogo || providerMap.value[row.providerId]?.logoUrl || ''
}

function priceDiff(row, field) {
  const cost = field === 'in' ? row.costIn : row.costOut
  if (cost == null) return null
  return Number(field === 'in' ? row.priceIn : row.priceOut) - Number(cost)
}

function flagsOf(row) {
  return [
    { label: 'C 端可见', on: row.visibleC === 1 },
    { label: 'B 端调用', on: row.visibleB === 1 },
    { label: '可问答', on: isChatEligible(row) },
    { label: '热门', on: row.hotPick === 1 },
    { label: row.status === 1 ? '已上架' : '已下架', on: row.status === 1 },
  ]
}

function closeDrawer() {
  emit('close')
}

function editModel() {
  if (props.model) emit('edit', props.model)
}

function toggleStatus() {
  if (props.model) emit('toggle-status', props.model)
}

function goChannel(channelId) {
  if (channelId != null) emit('open-channel', channelId)
}

function goContract(contractId) {
  if (contractId != null) emit('open-contract', contractId)
}
</script>

<template>
  <EntityDrawer :open="!!model" label="模型关系摘要" @close="closeDrawer">
    <template v-if="model">
      <div class="ed__head">
        <div class="ed__head-main">
          <p class="ed__eyebrow">模型目录</p>
          <div class="ed__hero">
            <ModelCover :src="modelLogoSrc(model)" :name="model.displayName" :mark="model.markLetter" :code="model.modelCode" :category="model.category" :series="model.series" :size="54" />
            <div class="ed__hero-copy">
              <div class="ed__hero-name">
                <span>{{ model.displayName }}</span>
                <span class="state" :class="model.status === 1 ? 'on' : 'off'">{{ model.status === 1 ? '上架' : '下架' }}</span>
              </div>
              <div class="ed__hero-sub"><span class="mono">{{ model.modelCode }}</span> · {{ providerNameOf(model.providerId, model.providerName) }}</div>
            </div>
          </div>
        </div>
        <button type="button" class="ed__close" data-autofocus aria-label="关闭关系摘要" @click="closeDrawer">
          <AppIcon name="x" :size="16" />
        </button>
      </div>

      <div class="ed__body">
        <section class="ed__section">
          <h3>依赖关系 <span class="count">合同、渠道与厂商</span></h3>
          <div class="rel-list">
            <button v-if="relContract" type="button" class="rel-tile" @click="goContract(model.contractId)">
              <span class="rel-tile__ico"><AppIcon name="file" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">合同</span>
                <span class="rel-tile__v">{{ relContract.title }}</span>
                <span class="rel-tile__s">
                  {{ relContract.versionNo ? `${relContract.versionNo} · ` : '' }}{{ relContract.status === 1 ? '生效' : relContract.status === 0 ? '失效' : '合同' }} · 采购 {{ fmtYuan(relContract.costIn) }} / {{ fmtYuan(relContract.costOut) }}{{ relContract.fileId ? ' · 已上传附件' : '' }}
                </span>
              </span>
              <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
            </button>
            <div v-else class="rel-tile is-static">
              <span class="rel-tile__ico"><AppIcon name="file" :size="17" /></span>
              <span class="rel-tile__body"><span class="rel-tile__k">合同</span><span class="rel-tile__v">未绑定合同</span><span class="rel-tile__s">上架前须绑定生效合同</span></span>
            </div>

            <button v-for="ch in relChannels" :key="ch.id" type="button" class="rel-tile" @click="goChannel(ch.id)">
              <span class="rel-tile__ico"><AppIcon name="route" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">渠道</span>
                <span class="rel-tile__v">{{ ch.name }}</span>
                <span class="rel-tile__s">{{ ch.status === 1 ? '启用' : ch.status === 0 ? '停用' : '渠道' }} · {{ providerNameOf(ch.providerId, ch.providerName) }}{{ ch.protocol ? ` · ${ch.protocol}` : '' }}</span>
              </span>
              <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
            </button>
            <div v-if="!relChannels.length" class="rel-tile is-static">
              <span class="rel-tile__ico"><AppIcon name="route" :size="17" /></span>
              <span class="rel-tile__body"><span class="rel-tile__k">渠道</span><span class="rel-tile__v">未绑定渠道</span><span class="rel-tile__s">从启用渠道中选择</span></span>
            </div>

            <div class="rel-tile is-static">
              <span class="rel-tile__ico"><AppIcon name="building" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">厂商</span>
                <span class="rel-tile__v">{{ providerNameOf(model.providerId, model.providerName) }}</span>
                <span class="rel-tile__s">{{ providerMap[model.providerId]?.status === 1 ? '启用' : providerMap[model.providerId]?.status === 0 ? '停用' : '厂商' }}</span>
              </span>
            </div>
          </div>
        </section>

        <section class="ed__section">
          <h3>价格结构 <span class="count">元 / 百万 token</span></h3>
          <div class="ed-price-row"><span>用户售价 · 输入 / 输出</span><span><b>{{ fmtYuan(model.priceIn) }}</b> / <b>{{ fmtYuan(model.priceOut) }}</b></span></div>
          <div class="ed-price-row"><span>合同底价 · 输入 / 输出</span><span><b>{{ model.costIn != null ? `${fmtYuan(model.costIn)} / ${fmtYuan(model.costOut)}` : '—' }}</b></span></div>
          <div class="ed-price-row">
            <span>差价 · 输入 / 输出</span>
            <span>
              <b :class="priceDiff(model, 'in') > 0 ? 'is-plus' : priceDiff(model, 'in') < 0 ? 'is-minus' : ''">{{ fmtSignedYuan(priceDiff(model, 'in')) }}</b>
              /
              <b :class="priceDiff(model, 'out') > 0 ? 'is-plus' : priceDiff(model, 'out') < 0 ? 'is-minus' : ''">{{ fmtSignedYuan(priceDiff(model, 'out')) }}</b>
            </span>
          </div>
        </section>

        <section class="ed__section">
          <h3>可见性 <span class="count">目录行字段</span></h3>
          <div class="flag-list">
            <span v-for="f in flagsOf(model)" :key="f.label" class="flag" :class="f.on ? 'on' : 'off'">
              <AppIcon :name="f.on ? 'check' : 'x'" :size="13" />{{ f.label }}
            </span>
          </div>
        </section>

        <div v-if="canEdit" class="ed__actions">
          <el-button @click="editModel">编辑模型</el-button>
          <el-button @click="toggleStatus">{{ model.status === 1 ? '下架' : '上架' }}</el-button>
          <el-button v-if="relChannels.length" text @click="goChannel(relChannels[0].id)">打开渠道</el-button>
        </div>
      </div>
    </template>
  </EntityDrawer>
</template>
