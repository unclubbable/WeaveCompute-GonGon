<script setup>
import { computed } from 'vue'
import {
  ArrowDown,
  ArrowUp,
  Building2,
  Clock,
  Compass,
  SlidersHorizontal,
} from 'lucide-vue-next'
import { fmtCtx, formatModalities, splitCsv } from '../plaza-helpers.js'

const props = defineProps({
  model: { type: Object, required: true },
})

const routes = computed(() => (Array.isArray(props.model?.routes) ? props.model.routes : []))
const maxOut = computed(() => Math.max(0, ...routes.value.map((item) => Number(item.maxOut) || 0)))
const supportParamsList = computed(() => splitCsv(props.model?.supportParams))

const specItems = computed(() => {
  const m = props.model
  if (!m) return []
  return [
    { icon: Building2, label: '厂商', value: m.providerName || m.providerShort || '—' },
    { icon: Clock, label: '上下文', value: fmtCtx(m.ctxLength) },
    { icon: ArrowUp, label: '最大输出', value: maxOut.value ? fmtCtx(maxOut.value) : '—' },
    { icon: ArrowDown, label: '输入模态', value: formatModalities(m.inputModalities) },
    { icon: ArrowUp, label: '输出模态', value: formatModalities(m.outputModalities) },
    { icon: Compass, label: '应用场景', value: splitCsv(m.scenes).join(' / ') || '—' },
  ]
})
</script>

<template>
  <section class="dv-panel" aria-label="规格与能力">
    <header class="dv-panel__head">
      <h2>规格与能力</h2>
      <span v-if="model.providerName || model.providerShort">{{ model.providerName || model.providerShort }}</span>
    </header>
    <dl class="dv-specs">
      <div v-for="item in specItems" :key="item.label" class="dv-spec">
        <dt>
          <span class="dv-spec__ico">
            <component :is="item.icon" :size="16" :stroke-width="1.9" aria-hidden="true" />
          </span>
          <span>{{ item.label }}</span>
        </dt>
        <dd>{{ item.value }}</dd>
      </div>
    </dl>
    <div v-if="supportParamsList.length" class="dv-params">
      <span class="dv-params__label">
        <SlidersHorizontal :size="14" :stroke-width="1.9" aria-hidden="true" />
        <span>支持参数</span>
      </span>
      <code v-for="param in supportParamsList" :key="param">{{ param }}</code>
    </div>
  </section>
</template>

<style scoped>
.dv-panel {
  min-width: 0;
  padding: 18px 20px;
  border: 1px solid var(--dv-border);
  border-radius: 14px;
  background: #fff;
}

.dv-panel__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.dv-panel__head h2 {
  margin: 0;
  color: var(--zs-text);
  font-size: 16px;
  font-weight: 700;
  letter-spacing: -0.01em;
}

.dv-panel__head span {
  color: var(--zs-text-muted);
  font-size: 12px;
}

.dv-specs {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 1px;
  margin: 0;
  overflow: hidden;
  border: 1px solid #e9eef5;
  border-radius: 8px;
  background: #e9eef5;
}

.dv-spec {
  min-width: 0;
  padding: 10px 12px;
  background: #fff;
}

.dv-spec dt {
  display: flex;
  align-items: center;
  gap: 5px;
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  font-weight: 500;
}

.dv-spec dd {
  margin: 5px 0 0;
  color: var(--zs-text);
  font-size: 13px;
  font-weight: 500;
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.dv-panel {
  position: relative;
  isolation: isolate;
  overflow: hidden;
  padding: 20px 24px 22px;
  border: 1px solid rgba(213, 228, 245, 0.9);
  border-radius: 22px;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.98) 0%, rgba(248, 252, 255, 0.95) 100%);
  box-shadow: 0 22px 55px -42px rgba(15, 60, 130, 0.4);
}

.dv-panel::after {
  content: '';
  position: absolute;
  z-index: 0;
  top: -58px;
  right: -54px;
  width: 280px;
  height: 280px;
  background-image: var(--dv-texture, none);
  background-position: center;
  background-size: cover;
  opacity: 0.16;
  transform: rotate(10deg);
  -webkit-mask-image: radial-gradient(circle at center, #000 0%, transparent 72%);
  mask-image: radial-gradient(circle at center, #000 0%, transparent 72%);
  pointer-events: none;
}

.dv-panel > * {
  position: relative;
  z-index: 1;
}

.dv-panel__head {
  margin-bottom: 14px;
}

.dv-panel__head h2 {
  font-size: 18px;
  font-weight: 750;
  letter-spacing: -0.02em;
}

.dv-panel__head span {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 9px;
  border-radius: 99px;
  background: #eef5ff;
  color: #3f6ba5;
  font-size: 12px;
  font-weight: 500;
}

.dv-specs {
  gap: 1px;
  overflow: hidden;
  border: 1px solid #e1edf9;
  border-radius: 16px;
  background: #e7f1fb;
}

.dv-spec {
  padding: 12px 14px;
  background: linear-gradient(180deg, #fff 0%, #fbfdff 100%);
}

.dv-spec dt {
  gap: 7px;
  color: #567696;
  font-size: 11.5px;
  font-weight: 500;
}

.dv-spec__ico {
  display: grid;
  place-items: center;
  flex: none;
  width: 26px;
  height: 26px;
  border-radius: 8px;
  background: #edf5ff;
  color: #256de5;
}

.dv-spec dd {
  margin-top: 6px;
  color: #142f50;
  font-size: 14px;
  font-weight: 600;
}

.dv-params {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-top: 12px;
}

.dv-params__label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin-right: 2px;
  color: #55759a;
  font-size: 12px;
}

.dv-params code {
  padding: 3px 8px;
  border-radius: 7px;
  background: #eef5ff;
  color: #1d5bc6;
  font-family: var(--zs-font-mono);
  font-size: 11.5px;
}

@media (max-width: 820px) {
  .dv-panel {
      padding: 16px 16px;
    }

  .dv-specs {
      grid-template-columns: 1fr 1fr;
    }
}

</style>
