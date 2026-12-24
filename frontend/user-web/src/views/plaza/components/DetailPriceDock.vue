<script setup>
import { computed } from 'vue'
import { formatYuanPerMillion } from '../../../api/catalog.js'
import { savePercent } from '../plaza-helpers.js'

const props = defineProps({
  model: { type: Object, required: true },
})

const savePct = computed(() => savePercent(props.model))
const hasOfficialIn = computed(() => (
  props.model?.officialPriceIn != null && Number(props.model.officialPriceIn) > Number(props.model.priceIn)
))
const hasOfficialOut = computed(() => (
  props.model?.officialPriceOut != null && Number(props.model.officialPriceOut) > Number(props.model.priceOut)
))
</script>

<template>
  <section class="dv-price" aria-label="价格">
    <div class="dv-price__item">
      <span class="dv-price__label">输入 / 百万 tokens</span>
      <div class="dv-price__line">
        <strong class="tabular">{{ formatYuanPerMillion(model.priceIn) }}</strong>
        <s v-if="hasOfficialIn" class="tabular">{{ formatYuanPerMillion(model.officialPriceIn) }}</s>
      </div>
    </div>
    <div class="dv-price__item">
      <span class="dv-price__label">输出 / 百万 tokens</span>
      <div class="dv-price__line">
        <strong class="tabular">{{ formatYuanPerMillion(model.priceOut) }}</strong>
        <s v-if="hasOfficialOut" class="tabular">{{ formatYuanPerMillion(model.officialPriceOut) }}</s>
      </div>
    </div>
    <div class="dv-price__item dv-price__item--save">
      <span class="dv-price__label">相对官方</span>
      <div class="dv-price__line">
        <strong class="tabular">{{ savePct > 0 ? `省 ${savePct}%` : '—' }}</strong>
      </div>
    </div>
  </section>
</template>

<style scoped>
.dv-price {
  position: relative;
  z-index: 4;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  margin: -26px 22px 0;
  overflow: hidden;
  border: 1px solid rgba(211, 227, 246, 0.7);
  border-radius: 20px;
  background: #fff;
  box-shadow: 0 24px 60px -26px rgba(15, 60, 125, 0.35), 0 0 0 1px rgba(211, 227, 246, 0.7);
}

.dv-price__item {
  min-width: 0;
  padding: 16px 22px;
  border-left: 1px solid #edf1f5;
}

.dv-price__item:first-child {
  border-left: 0;
}

.dv-price__label {
  display: block;
  margin-bottom: 5px;
  color: var(--zs-text-muted);
  font-size: 12px;
}

.dv-price__line {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 4px 8px;
  min-width: 0;
}

.dv-price__line strong {
  color: #0b2347;
  font-size: 28px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.02em;
  line-height: 1.1;
}

.dv-price__line s {
  color: var(--zs-text-muted);
  font-size: 12.5px;
  font-variant-numeric: tabular-nums;
  text-decoration: line-through;
}

.dv-price__item--save .dv-price__line {
  color: var(--zs-accent);
}

.dv-price__item--save strong {
  color: var(--zs-accent);
}

.dv-price {
  margin: -26px 28px 0;
}

@media (max-width: 820px) {
  .dv-price {
      grid-template-columns: 1fr 1fr;
      margin: -18px 10px 0;
      border-radius: 18px;
    }

  .dv-price__item {
      padding: 12px 14px;
    }

  .dv-price__item:nth-child(2) {
      border-left: 1px solid #edf1f5;
    }

  .dv-price__item--save {
      grid-column: 1 / -1;
      border-top: 1px solid #edf1f5;
      border-left: 0;
    }

  .dv-price__line strong {
      font-size: 23px;
    }
}

@media (max-width: 420px) {
  .dv-price__item {
      padding: 11px 12px;
    }

  .dv-price__line strong {
      font-size: 22px;
    }
}

</style>
