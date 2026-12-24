<script setup>
import { Clock, Tag } from 'lucide-vue-next'
import { formatYuanPerMillion } from '../../../api/catalog.js'
import { fmtCtx } from '../plaza-helpers.js'
import ModelLogo from './ModelLogo.vue'

defineProps({
  packs: { type: Array, default: () => [] },
  activePackId: { type: String, default: '' },
})
defineEmits(['select-pack'])

const PACK_TONES = { chat: 'blue', vision: 'indigo', vector: 'teal', audio: 'violet', other: 'slate' }

function packTone(packId) {
  return PACK_TONES[packId] || 'blue'
}

function packMaxCtx(pack) {
  const values = (pack?.models || []).map((m) => Number(m.ctxLength)).filter((n) => Number.isFinite(n) && n > 0)
  return values.length ? Math.max(...values) : 0
}

function packMinPrice(pack) {
  const values = (pack?.models || []).map((m) => Number(m.priceIn)).filter((n) => Number.isFinite(n))
  return values.length ? Math.min(...values) : null
}
</script>

<template>
  <div class="pv-packs" role="group" aria-label="能力分组">
    <button
      v-for="pack in packs"
      :key="pack.id"
      type="button"
      class="pv-pack"
      :class="[`pv-pack--${packTone(pack.id)}`, { 'is-active': activePackId === pack.id }]"
      :aria-pressed="activePackId === pack.id"
      :title="pack.models.map((m) => m.displayName).join('、')"
      @click="$emit('select-pack', pack.id)"
    >
      <span class="pv-pack__top">
        <span class="pv-pack__icon">
          <component :is="pack.icon" :size="15" :stroke-width="1.9" aria-hidden="true" />
        </span>
        <span class="pv-pack__name">{{ pack.name }}</span>
        <span class="pv-pack__count">{{ pack.models.length }} 张</span>
      </span>
      <span class="pv-pack__stats">
        <span class="pv-pack__stat">
          <Clock :size="13" :stroke-width="1.9" aria-hidden="true" />
          {{ fmtCtx(packMaxCtx(pack)) }} 上下文
        </span>
        <span v-if="packMinPrice(pack) != null" class="pv-pack__stat">
          <Tag :size="13" :stroke-width="1.9" aria-hidden="true" />
          {{ formatYuanPerMillion(packMinPrice(pack)) }}/M 起
        </span>
      </span>
      <span class="pv-pack__logos" aria-hidden="true">
        <span
          v-for="(pm, idx) in pack.models.slice(0, 4)"
          :key="pm.modelCode || pm.id"
          class="pv-pack__pin"
          :style="{ '--i': idx }"
        >
          <ModelLogo :model="pm" size="sm" />
        </span>
        <span v-if="pack.models.length > 4" class="pv-pack__more">+{{ pack.models.length - 4 }}</span>
      </span>
    </button>
  </div>
</template>

<style scoped>
.pv-packs {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-width: 0;
}

.pv-pack {
  --pk-bg1: #f1f8ff;
  --pk-bg2: #d9eaff;
  --pk-accent: #1f6bff;
  --pk-ink: #0d3265;
  position: relative;
  display: block;
  flex: none;
  width: 100%;
  padding: 11px 12px 11px;
  overflow: hidden;
  border: 1px solid rgba(164, 196, 236, 0.55);
  border-radius: 18px;
  background: linear-gradient(138deg, var(--pk-bg1), var(--pk-bg2));
  box-shadow: 0 12px 28px -22px rgba(15, 60, 130, 0.35);
  color: var(--pk-ink);
  text-align: left;
  cursor: pointer;
  transition: transform 0.22s ease, box-shadow 0.22s ease, border-color 0.22s ease;
}

.pv-pack--indigo {
  --pk-bg1: #f3f5ff;
  --pk-bg2: #e0e5ff;
  --pk-accent: #4f46e5;
  --pk-ink: #242766;
}

.pv-pack--teal {
  --pk-bg1: #effbf8;
  --pk-bg2: #d3f1e9;
  --pk-accent: #0f766e;
  --pk-ink: #11494a;
}

.pv-pack--violet {
  --pk-bg1: #fbf4ff;
  --pk-bg2: #ebdcff;
  --pk-accent: #7e22ce;
  --pk-ink: #3d1b62;
}

.pv-pack--slate {
  --pk-bg1: #f4f8fc;
  --pk-bg2: #e3edf7;
  --pk-accent: #46678e;
  --pk-ink: #1d3855;
}

.pv-pack::before {
  content: '';
  position: absolute;
  top: -36px;
  right: -30px;
  width: 152px;
  height: 152px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(255, 255, 255, 0.9), rgba(255, 255, 255, 0) 68%);
  opacity: 0.8;
  pointer-events: none;
}

.pv-pack::after {
  content: '';
  position: absolute;
  inset: 0;
  border-radius: inherit;
  background: repeating-linear-gradient(125deg, rgba(255, 255, 255, 0.24) 0 1px, transparent 1px 15px);
  opacity: 0.7;
  pointer-events: none;
}

.pv-pack > * {
  position: relative;
  z-index: 1;
}

.pv-pack:hover {
  border-color: rgba(31, 107, 255, 0.35);
  box-shadow: 0 18px 34px -22px rgba(15, 60, 130, 0.45);
  transform: translateY(-2px);
}

.pv-pack.is-active {
  border-color: var(--pk-accent);
  box-shadow: 0 0 0 2px rgba(31, 107, 255, 0.14), 0 18px 34px -22px rgba(15, 60, 130, 0.4);
}

.pv-pack__top {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}

.pv-pack__icon {
  display: grid;
  place-items: center;
  flex: none;
  width: 28px;
  height: 28px;
  border-radius: 9px;
  background: #fff;
  box-shadow: 0 4px 12px -8px rgba(15, 60, 130, 0.4);
  color: var(--pk-accent);
  transition: background 0.2s, color 0.2s;
}

.pv-pack.is-active .pv-pack__icon {
  background: var(--pk-accent);
  color: #fff;
}

.pv-pack__name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  color: var(--pk-ink);
  font-size: 13.5px;
  font-weight: 700;
  letter-spacing: -0.01em;
  line-height: 1.3;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pv-pack__count {
  display: inline-flex;
  align-items: center;
  flex: none;
  height: 22px;
  padding: 0 8px;
  border-radius: 99px;
  background: rgba(255, 255, 255, 0.8);
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.55);
  color: var(--pk-ink);
  font-size: 12px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.pv-pack.is-active .pv-pack__count {
  background: var(--pk-accent);
  color: #fff;
}

.pv-pack__logos {
  display: flex;
  align-items: center;
  height: 28px;
  margin-top: 8px;
  padding-left: 2px;
}

.pv-pack__pin {
  display: inline-grid;
  place-items: center;
  flex: none;
  margin-left: -6px;
  border-radius: 8px;
  box-shadow: 0 0 0 2px rgba(255, 255, 255, 0.85), 0 3px 8px -5px rgba(9, 35, 78, 0.35);
  transform: rotate(calc((var(--i) - 1.5) * 3deg));
  transition: transform 0.22s ease, margin 0.22s ease;
}

.pv-pack__pin:first-child {
  margin-left: 0;
}

.pv-pack:hover .pv-pack__pin {
  margin-left: -2px;
  transform: rotate(0deg);
}

.pv-pack__more {
  margin-left: 4px;
  color: var(--pk-ink);
  font-size: 11.5px;
  font-weight: 600;
  opacity: 0.7;
}

.pv-pack__stats {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 3px 9px;
  margin-top: 7px;
  color: #315981;
  font-size: 11.5px;
  font-weight: 500;
  line-height: 1.4;
  white-space: nowrap;
}

.pv-pack__stat {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.pv-pack__stat svg {
  flex: none;
  color: var(--pk-accent);
}

@media (max-width: 1080px) {
  .pv-packs {
      flex-direction: row;
      padding-bottom: 2px;
      overflow-x: auto;
      scrollbar-width: none;
    }

  .pv-packs::-webkit-scrollbar {
      display: none;
    }

  .pv-pack {
      flex: 0 0 184px;
      width: 184px;
    }
}

@media (max-width: 820px) {
  .pv-packs {
      gap: 8px;
    }

  .pv-pack {
      flex: 0 0 186px;
      width: 186px;
      padding: 11px 12px;
    }

  .pv-pack__name {
      font-size: 13px;
    }
}

@media (max-width: 420px) {
  .pv-pack {
      flex-basis: 176px;
      width: 176px;
    }
}

@media (prefers-reduced-motion: reduce) {
  .pv-pack__surface {
      transition: none !important;
    }
}

</style>
