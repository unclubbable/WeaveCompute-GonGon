<script setup>
import { computed } from 'vue'
import { ArrowUpRight } from 'lucide-vue-next'
import ModelLogo from '../../plaza/components/ModelLogo.vue'
import { formatCents } from '../../../utils/money.js'
import { formatTokenCount } from '../console-agg.js'

const props = defineProps({
  /** 服务端 byModel：[{modelCatalogId,modelCode,calls,totalTokens,userAmount}] */
  rows: { type: Array, default: () => [] },
  catalog: { type: Array, default: () => [] },
  from: { type: String, default: '' },
  to: { type: String, default: '' },
})

const byId = computed(() => {
  const map = new Map()
  for (const m of props.catalog || []) {
    if (m?.id != null) map.set(String(m.id), m)
  }
  return map
})

const byCode = computed(() => {
  const map = new Map()
  for (const m of props.catalog || []) {
    if (m?.modelCode) map.set(String(m.modelCode), m)
  }
  return map
})

const maxAmount = computed(() => Math.max(1, ...props.rows.map((r) => Math.max(0, Number(r.userAmount) || 0))))

function matchModel(row) {
  if (row?.modelCatalogId != null && byId.value.has(String(row.modelCatalogId))) {
    return byId.value.get(String(row.modelCatalogId))
  }
  return byCode.value.get(String(row?.modelCode || '')) || null
}

function logoModel(row) {
  return matchModel(row) || {
    displayName: row?.modelCode || '未知模型',
    modelCode: row?.modelCode || 'unknown',
    category: 'TEXT',
  }
}

function modelName(row) {
  return matchModel(row)?.displayName || row?.modelCode || '未知模型'
}

function subCode(row) {
  const name = modelName(row)
  const code = row?.modelCode || ''
  return code && code !== name ? code : ''
}

function barWidth(row) {
  const amount = Math.max(0, Number(row.userAmount) || 0)
  if (amount <= 0) return '0%'
  return `${Math.max(3, (amount / maxAmount.value) * 100)}%`
}

function linkFor(row) {
  const query = { tab: 'usage' }
  if (props.from) query.from = props.from
  if (props.to) query.to = props.to
  if (row?.modelCode) query.modelCode = row.modelCode
  else if (row?.modelCatalogId != null) query.modelCatalogId = String(row.modelCatalogId)
  return { path: '/account/usage', query }
}
</script>

<template>
  <div class="bars" role="list" aria-label="分模型消费">
    <RouterLink
      v-for="row in rows"
      :key="row.modelCode || row.modelCatalogId"
      :to="linkFor(row)"
      class="bars__row"
      role="listitem"
      :title="`查看 ${modelName(row)} 的用量`"
    >
      <ModelLogo :model="logoModel(row)" size="sm" />
      <div class="bars__body">
        <div class="bars__top">
          <div class="bars__id">
            <span class="bars__name">{{ modelName(row) }}</span>
            <span v-if="subCode(row)" class="bars__code">{{ subCode(row) }}</span>
          </div>
          <span class="bars__amt tabular">{{ formatCents(row.userAmount) }}</span>
        </div>
        <div class="bars__track" aria-hidden="true">
          <span class="bars__fill" :style="{ width: barWidth(row) }" />
        </div>
        <div class="bars__sub">
          <span>{{ Number(row.calls) || 0 }} 次调用</span>
          <span class="bars__dot" aria-hidden="true" />
          <span>{{ formatTokenCount(row.totalTokens) }} tokens</span>
          <ArrowUpRight :size="12" :stroke-width="1.9" class="bars__arrow" aria-hidden="true" />
        </div>
      </div>
    </RouterLink>
  </div>
</template>

<style scoped>
.bars {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0 -8px;
}

.bars__row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  min-width: 0;
  padding: 9px 8px 10px;
  border-radius: 12px;
  color: inherit;
  text-decoration: none;
  transition: background 0.15s ease;
}

.bars__row:hover {
  background: #f4f9ff;
}

.bars__row :deep(.mlogo) {
  margin-top: 1px;
}

.bars__body {
  flex: 1;
  min-width: 0;
}

.bars__top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 7px;
}

.bars__id {
  display: flex;
  align-items: baseline;
  gap: 6px;
  min-width: 0;
}

.bars__name {
  overflow: hidden;
  color: #173456;
  font-size: 13px;
  font-weight: 650;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bars__code {
  flex: 0 1 auto;
  overflow: hidden;
  color: #5b7089;
  font-family: var(--zs-font-mono);
  font-size: 11px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bars__amt {
  flex: none;
  color: #1d4ed8;
  font-family: var(--zs-font-mono);
  font-size: 12.5px;
  font-weight: 700;
  letter-spacing: -0.01em;
  line-height: 1.4;
}

.bars__track {
  height: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: rgba(37, 99, 235, 0.08);
}

.bars__fill {
  display: block;
  height: 100%;
  min-width: 0;
  border-radius: inherit;
  background: linear-gradient(90deg, #2563eb 0%, #56a4ff 100%);
  transition: width 0.35s ease;
}

.bars__sub {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 5px;
  color: #5b7089;
  font-size: 11px;
  line-height: 1.4;
}

.bars__dot {
  width: 2px;
  height: 2px;
  border-radius: 50%;
  background: #a3b3c7;
}

.bars__arrow {
  margin-left: auto;
  color: #6b809a;
  transition: color 0.15s ease, transform 0.15s ease;
}

.bars__row:hover .bars__arrow {
  color: #2563eb;
  transform: translate(1px, -1px);
}

.bars__row:hover .bars__name {
  color: #1d4ed8;
}
</style>
