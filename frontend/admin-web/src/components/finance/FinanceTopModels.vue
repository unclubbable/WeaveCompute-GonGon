<script setup>
import { computed } from 'vue'
import AppIcon from '../AppIcon.vue'
import ModelCover from '../ModelCover.vue'
import { countText, formatMoney, formatRate } from '../bill/billMeta.js'

/**
 * Top 模型：由 FinanceView 负责加载模型目录并传入 id/code 映射；
 * 行是原生 button，点击/Enter 由父页面跳转到带 modelCode 的调用流水。
 */
const props = defineProps({
  models: { type: Array, default: () => [] },
  byId: { type: Object, default: () => ({}) },
  byCode: { type: Object, default: () => ({}) },
  catalogState: { type: String, default: 'loading' }, // loading | ready | failed
})
const emit = defineEmits(['select'])

const rows = computed(() => (props.models || []).map((m) => {
  const id = m?.modelCatalogId
  const code = String(m?.modelCode || '')
  const matched = (id != null && props.byId[String(id)]) || (code && props.byCode[code]) || null
  const revenue = Number(m?.revenueCents) || 0
  const cost = Number(m?.costCents) || 0
  const profit = Number(m?.profitCents) || 0
  const marginRate = m?.marginRate == null || m?.marginRate === '' || !Number.isFinite(Number(m.marginRate))
    ? null
    : Number(m.marginRate)
  return {
    raw: m,
    key: `${id ?? ''}:${code}`,
    code,
    matched: !!matched,
    name: matched?.displayName || code || '未匹配模型',
    logo: matched?.logoUrl || matched?.providerLogo || '',
    mark: matched?.markLetter || '',
    category: matched?.category || '',
    calls: Number(m?.calls) || 0,
    revenue,
    cost,
    profit,
    marginRate,
    loss: profit < 0,
    marginNeg: marginRate != null && marginRate < 0,
  }
}))

function unmatchedText() {
  if (props.catalogState === 'loading') return '目录加载中…'
  if (props.catalogState === 'failed') return '目录未加载，按 modelCode 显示'
  return '未匹配目录'
}

function rowAria(row) {
  const loss = row.loss ? '，负毛利' : ''
  return `${row.name}，调用 ${countText(row.calls)} 次，用户扣费 ${formatMoney(row.revenue)}，上游成本 ${formatMoney(row.cost)}，中介费 ${formatMoney(row.profit)}${loss}，毛利率 ${formatRate(row.marginRate)}。查看该模型调用流水。`
}

function select(row) {
  emit('select', row.raw)
}
</script>

<template>
  <div class="rank">
    <template v-if="rows.length">
      <p v-if="catalogState === 'failed'" class="rank-catalog-note">
        <AppIcon name="info" :size="13" />
        模型目录未加载，名称按 <span class="mono">modelCode</span> 显示。
      </p>
      <div class="rank-scroll">
        <div class="rank-inner">
          <div class="rank-head" aria-hidden="true">
            <span>模型</span>
            <span class="right">调用</span>
            <span class="right">用户扣费</span>
            <span class="right">上游成本</span>
            <span class="right">中介费</span>
            <span class="right">毛利率</span>
            <span />
          </div>
          <div class="rank-list">
            <button
              v-for="row in rows"
              :key="row.key"
              type="button"
              class="rank-row"
              :class="{ 'is-loss': row.loss }"
              :aria-label="rowAria(row)"
              @click="select(row)"
            >
              <span class="rank-model">
                <ModelCover
                  :src="row.logo"
                  :name="row.name"
                  :mark="row.mark"
                  :code="row.code"
                  :category="row.category"
                  :size="34"
                />
                <span class="rank-model__copy">
                  <span class="rank-model__name" :title="row.name">{{ row.name }}</span>
                  <span v-if="row.matched && row.name !== row.code" class="rank-model__sub mono" :title="row.code">{{ row.code }}</span>
                  <span v-else-if="!row.matched" class="rank-model__sub rank-model__sub--unmatched">{{ unmatchedText() }}</span>
                </span>
              </span>

              <span class="rank-metric">
                <span class="rank-metric__label">调用</span>
                <span class="rank-metric__value num">{{ countText(row.calls) }}</span>
              </span>
              <span class="rank-metric">
                <span class="rank-metric__label">用户扣费</span>
                <span class="rank-metric__value num">{{ formatMoney(row.revenue) }}</span>
              </span>
              <span class="rank-metric">
                <span class="rank-metric__label">上游成本</span>
                <span class="rank-metric__value num">{{ formatMoney(row.cost) }}</span>
              </span>
              <span class="rank-metric rank-profit">
                <span class="rank-metric__label">中介费</span>
                <span class="rank-metric__value num" :class="{ 'is-loss-text': row.loss }">{{ formatMoney(row.profit) }}</span>
                <span v-if="row.loss" class="loss-note">负毛利</span>
              </span>
              <span class="rank-metric">
                <span class="rank-metric__label">毛利率</span>
                <span class="rank-metric__value num" :class="{ 'is-loss-text': row.marginNeg }">{{ formatRate(row.marginRate) }}</span>
              </span>
              <span class="rank-chev" aria-hidden="true"><AppIcon name="chevronRight" :size="14" /></span>
            </button>
          </div>
        </div>
      </div>
    </template>

    <div v-else class="rank-empty">
      <span class="rank-empty__icon" aria-hidden="true"><AppIcon name="cpu" :size="22" /></span>
      <p class="rank-empty__title">暂无模型消费</p>
      <p class="rank-empty__sub">当前筛选期间没有模型调用记录。</p>
    </div>
  </div>
</template>

<style scoped>
.rank {
  min-width: 0;
}

.rank-scroll {
  overflow-x: auto;
}

.rank-inner {
  min-width: 0;
}

.rank-catalog-note {
  display: flex;
  align-items: flex-start;
  gap: 5px;
  margin: 0;
  padding: 0 16px 8px;
  color: var(--zs-text-soft);
  font-size: 11.5px;
  line-height: 1.55;
}

.rank-catalog-note .app-icon {
  flex: none;
  margin-top: 1px;
}

.rank-head,
.rank-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 56px 102px 102px 112px 84px 16px;
  column-gap: 10px;
  align-items: center;
}

.rank-head {
  padding: 7px 16px;
  border-top: 1px solid var(--zs-line-soft);
  border-bottom: 1px solid var(--zs-line-soft);
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.4;
}

.rank-head .right {
  text-align: right;
}

.rank-row {
  width: 100%;
  margin: 0;
  padding: 10px 16px;
  border: 0;
  border-radius: 0;
  background: #fff;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: background 0.12s ease;
}

.rank-row + .rank-row {
  border-top: 1px solid var(--zs-line-soft);
}

.rank-row:hover {
  background: #f8fbff;
}

.rank-row:focus-visible {
  outline: 2px solid var(--zs-accent);
  outline-offset: -2px;
  background: #f8fbff;
}

.rank-model {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.rank-model__copy {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  flex: 1;
}

.rank-model__name {
  overflow: hidden;
  color: var(--zs-ink);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.45;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rank-model__sub {
  overflow: hidden;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rank-model__sub--unmatched {
  color: #8a6100;
  font-family: var(--zs-font-body);
  font-size: 11px;
}

.rank-metric {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 1px;
  min-width: 0;
}

.rank-metric__label {
  display: none;
  color: var(--zs-text-soft);
  font-size: 11px;
  line-height: 1.4;
  white-space: nowrap;
}

.rank-metric__value {
  color: var(--zs-text);
  font-size: 12.5px;
  line-height: 1.5;
  white-space: nowrap;
}

.rank-metric__value.is-loss-text {
  color: var(--zs-red);
  font-weight: 600;
}

.loss-note {
  color: var(--zs-red);
  font-size: 11px;
  font-weight: 600;
  line-height: 1.35;
  white-space: nowrap;
}

.rank-chev {
  display: inline-flex;
  justify-content: flex-end;
  color: #7c98b8;
}

.rank-row:hover .rank-chev {
  color: var(--zs-accent-deep);
}

.rank-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  min-height: 170px;
  margin: 0 12px 2px;
  padding: 20px 12px;
  border: 1px dashed #d3e1f1;
  border-radius: 10px;
  background: #fbfdff;
  text-align: center;
}

.rank-empty__icon {
  display: inline-flex;
  margin-bottom: 2px;
  color: #7b97b5;
}

.rank-empty__title {
  margin: 0;
  color: var(--zs-ink);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.5;
}

.rank-empty__sub {
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.6;
}

@media (max-width: 860px) {
  .rank-head {
    display: none;
  }

  .rank-list {
    border-top: 1px solid var(--zs-line-soft);
  }

  .rank-row {
    grid-template-columns: repeat(3, minmax(0, 1fr));
    row-gap: 10px;
    column-gap: 12px;
    padding: 12px 14px;
  }

  .rank-model {
    grid-column: 1 / -1;
    padding-bottom: 2px;
  }

  .rank-metric {
    align-items: flex-start;
    gap: 0;
  }

  .rank-metric__label {
    display: block;
  }

  .rank-chev {
    display: none;
  }
}

@media (max-width: 600px) {
  .rank-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
