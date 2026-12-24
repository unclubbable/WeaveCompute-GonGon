<script setup>
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import EntityDrawer from '../EntityDrawer.vue'
import ModelLogo from '../ModelLogo.vue'
import ModelCover from '../ModelCover.vue'
import AppIcon from '../AppIcon.vue'
import { fmtDate, fmtYuan } from '../../utils/format.js'

const props = defineProps({
  contract: { type: Object, default: null },
  channels: { type: Array, default: () => [] },
  catalog: { type: Array, default: () => [] },
  providers: { type: Array, default: () => [] },
  canEdit: { type: Boolean, default: false },
})
const emit = defineEmits(['close', 'edit', 'toggle', 'preview', 'download'])

const providerMap = computed(() => Object.fromEntries((props.providers || []).map((p) => [p.id, p])))
const relChannels = computed(() => {
  const contract = props.contract
  if (!contract) return []
  return (props.channels || []).filter((c) => c.activeContractId === contract.id)
})
const relModels = computed(() => {
  const contract = props.contract
  if (!contract) return []
  return (props.catalog || []).filter((m) => m.contractId === contract.id)
})

function providerNameOf(id) {
  return providerMap.value[id]?.name || `厂商 #${id}`
}

function providerLogoOf(providerId) {
  return providerMap.value[providerId]?.logoUrl || ''
}

function modelLogoSrc(model) {
  return model.logoUrl || model.providerLogo || providerLogoOf(model.providerId)
}

function contractProviderLogo(contract) {
  return providerLogoOf(contract?.providerId)
}

function providerNameForContract(contract) {
  return providerNameOf(contract?.providerId)
}

function closeDrawer() {
  emit('close')
}

function editContract() {
  if (props.contract) emit('edit', props.contract)
}

function toggleContract() {
  if (props.contract) emit('toggle', props.contract)
}

function previewContract() {
  if (props.contract) emit('preview', props.contract)
}

function downloadContract() {
  if (props.contract) emit('download', props.contract)
}
</script>

<template>
    <EntityDrawer :open="!!contract" label="合同关系摘要" @close="closeDrawer">
      <template v-if="contract">
        <div class="ed__head">
          <div class="ed__head-main">
            <p class="ed__eyebrow">厂商合同</p>
            <div class="ed__hero">
              <ModelLogo :src="contractProviderLogo(contract)" :name="providerNameForContract(contract)" :size="42" />
              <div class="ed__hero-copy">
                <div class="ed__hero-name">
                  <span>{{ contract.title }}</span>
                  <span class="state" :class="contract.status === 1 ? 'on' : 'off'">{{ contract.status === 1 ? '生效' : '失效' }}</span>
                </div>
                <div class="ed__hero-sub"><span class="mono">contract #{{ contract.id }}</span> · {{ contract.versionNo }} · {{ providerNameForContract(contract) }}</div>
              </div>
            </div>
          </div>
          <button type="button" class="ed__close" data-autofocus aria-label="关闭关系摘要" @click="closeDrawer">
            <AppIcon name="x" :size="16" />
          </button>
        </div>

        <div class="ed__body">
          <section class="ed__section">
            <h3>关联渠道 <span class="count">{{ relChannels.length }} 条</span></h3>
            <div v-if="relChannels.length" class="drawer-list">
              <RouterLink
                v-for="ch in relChannels"
                :key="ch.id"
                class="drawer-row"
                :to="{ path: '/model/channels', query: { channel: String(ch.id) } }"
              >
                <AppIcon name="route" :size="17" style="color: #3d6ca9; margin: 0 3px" />
                <span class="drawer-row__body">
                  <span class="drawer-row__name">{{ ch.name }}</span>
                  <span class="drawer-row__sub">{{ ch.status === 1 ? '启用' : '停用' }} · {{ providerNameOf(ch.providerId) }} · {{ (ch.catalogModels || []).length }} 个模型</span>
                </span>
                <AppIcon class="drawer-row__chev" name="chevronRight" :size="13" />
              </RouterLink>
            </div>
            <p v-else class="ed__empty">暂无渠道引用这份合同。</p>
          </section>

          <section class="ed__section">
            <h3>
              依赖模型 <span class="count">{{ relModels.length }} 个</span>
              <RouterLink class="more" :to="{ path: '/model/catalog' }">在目录中查看 →</RouterLink>
            </h3>
            <div v-if="relModels.length" class="drawer-list">
              <RouterLink
                v-for="m in relModels"
                :key="m.id"
                class="drawer-row"
                :to="{ path: '/model/catalog', query: { focus: String(m.id) } }"
              >
                <ModelCover :src="modelLogoSrc(m)" :name="m.displayName" :mark="m.markLetter" :code="m.modelCode" :category="m.category" :series="m.series" :size="32" />
                <span class="drawer-row__body">
                  <span class="drawer-row__name">{{ m.displayName }}</span>
                  <span class="drawer-row__sub"><span class="mono">{{ m.modelCode }}</span> · {{ m.status === 1 ? '上架' : '下架' }}</span>
                </span>
                <span class="drawer-row__meta">{{ fmtYuan(m.priceIn) }} / {{ fmtYuan(m.priceOut) }}</span>
                <AppIcon class="drawer-row__chev" name="chevronRight" :size="13" />
              </RouterLink>
            </div>
            <p v-else class="ed__empty">暂无模型依赖这份合同。</p>
          </section>

          <section class="ed__section">
            <h3>采购条款 <span class="count">元 / 百万 token</span></h3>
            <div class="ed-price-row"><span>采购进价 · 输入 / 输出</span><span><b>{{ fmtYuan(contract.costIn) }}</b> / <b>{{ fmtYuan(contract.costOut) }}</b></span></div>
            <div class="ed-price-row"><span>版本 · 状态</span><span><b>{{ contract.versionNo }}</b> · {{ contract.status === 1 ? '生效' : '失效' }}</span></div>
            <div class="ed-price-row"><span>有效期</span><span>{{ contract.startAt ? fmtDate(contract.startAt) : '长期' }} → {{ contract.endAt ? fmtDate(contract.endAt) : '长期' }}</span></div>
          </section>

          <section class="ed__section">
            <h3>合同附件 <span class="count">{{ contract.fileId ? `附件 #${contract.fileId}` : '未上传' }}</span></h3>
            <p v-if="!contract.fileId" class="ed__empty">尚未上传合同附件。</p>
            <div v-if="contract.fileId" class="ed__actions">
              <el-button size="small" @click="previewContract">
                <AppIcon name="eye" :size="14" style="margin-right: 5px" />预览附件
              </el-button>
              <el-button size="small" @click="downloadContract">
                <AppIcon name="download" :size="14" style="margin-right: 5px" />下载附件
              </el-button>
            </div>
          </section>

          <div v-if="canEdit" class="ed__actions">
            <el-button @click="editContract">编辑合同</el-button>
            <el-button @click="toggleContract">{{ contract.status === 1 ? '失效合同' : '使合同生效' }}</el-button>
          </div>
        </div>
      </template>
    </EntityDrawer>
</template>
