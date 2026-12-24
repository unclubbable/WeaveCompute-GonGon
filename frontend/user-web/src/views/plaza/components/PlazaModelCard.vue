<script setup>
import { computed } from 'vue'
import { ArrowRight, Check, Clock, Layers, Plus, Sparkles, TrendingDown } from 'lucide-vue-next'
import { categoryLabel, formatYuanPerMillion } from '../../../api/catalog.js'
import { categoryIcon, fmtCtx, formatModalities, modelPath, primaryBadge } from '../plaza-helpers.js'
import ModelLogo from './ModelLogo.vue'

const props = defineProps({
  model: { type: Object, required: true },
  compared: { type: Boolean, default: false },
})
defineEmits(['toggle-compare'])

const m = computed(() => props.model)

const CARD_TONES = {
  TEXT: { a: '#edf6ff', b: '#d6e9ff', accent: '#1f6bff' },
  IMAGE: { a: '#f2f1ff', b: '#dfdcff', accent: '#5b5bd6' },
  VIDEO: { a: '#ecf8ff', b: '#d4edff', accent: '#0e87c7' },
  AUDIO: { a: '#fff1fb', b: '#f2dcf4', accent: '#8e3db3' },
  EMBEDDING: { a: '#eefaf7', b: '#d3f0e8', accent: '#0f766e' },
}

function cardToneStyle(model) {
  const tone = CARD_TONES[model?.category] || { a: '#f3f7fd', b: '#e3edf9', accent: '#31669f' }
  return {
    '--card-tone-a': tone.a,
    '--card-tone-b': tone.b,
    '--card-tone-accent': tone.accent,
  }
}

function badgeIcon(model) {
  return /折/.test(String(primaryBadge(model) || '')) ? TrendingDown : Sparkles
}
</script>

<template>
  <article class="pv-card">
    <div class="pv-card__cover" :style="cardToneStyle(m)">
      <span class="pv-card__halo" aria-hidden="true"></span>
      <span class="pv-card__glyph"><ModelLogo :model="m" size="card" /></span>
      <span class="pv-card__brand">
        <ModelLogo :model="m" size="xs" />
        <span>{{ m.series || m.providerShort || m.providerName || '模型' }} 系列</span>
      </span>
      <span class="pv-card__cat">
        <component :is="categoryIcon(m.category)" :size="14" :stroke-width="1.9" aria-hidden="true" />
        {{ categoryLabel(m.category).replace('模型', '') }}
      </span>
      <span v-if="primaryBadge(m)" class="pv-card__badge">
        <component :is="badgeIcon(m)" :size="13" :stroke-width="2" aria-hidden="true" />
        {{ primaryBadge(m) }}
      </span>
      <span class="pv-card__peek"><b>简介</b> · {{ m.brief || '暂无描述' }}</span>
    </div>

    <div class="pv-card__body">
      <RouterLink class="pv-card__name" :to="modelPath(m.modelCode)" :title="`${m.displayName} · ${m.modelCode}`">{{ m.displayName }}</RouterLink>

      <div class="pv-card__stats">
        <span class="pv-card__stat" title="上下文窗口">
          <Clock :size="13" :stroke-width="1.9" aria-hidden="true" />
          <b class="tabular">{{ fmtCtx(m.ctxLength) }}</b>
          <small>上下文</small>
        </span>
        <span class="pv-card__stat" title="输入模态 → 输出模态">
          <Layers :size="13" :stroke-width="1.9" aria-hidden="true" />
          <b>{{ formatModalities(m.inputModalities) }} <i aria-hidden="true">→</i> {{ formatModalities(m.outputModalities) }}</b>
        </span>
      </div>

      <div class="pv-card__prices">
        <div class="pv-price pv-price--in">
          <span class="pv-price__k">输入</span>
          <strong class="tabular">{{ formatYuanPerMillion(m.priceIn) }}</strong>
          <span class="pv-price__u">/M</span>
          <s v-if="m.officialPriceIn != null && Number(m.officialPriceIn) > Number(m.priceIn)" class="tabular">{{ formatYuanPerMillion(m.officialPriceIn) }}</s>
        </div>
        <div class="pv-price pv-price--out">
          <span>输出</span>
          <b class="tabular">{{ formatYuanPerMillion(m.priceOut) }}</b>
          <span>/M</span>
          <s v-if="m.officialPriceOut != null && Number(m.officialPriceOut) > Number(m.priceOut)" class="tabular">{{ formatYuanPerMillion(m.officialPriceOut) }}</s>
        </div>
      </div>

      <div class="pv-card__foot">
        <RouterLink class="pv-detail-link" :to="modelPath(m.modelCode)">
          查看详情
          <ArrowRight :size="14" :stroke-width="2" aria-hidden="true" />
        </RouterLink>
        <button
          type="button"
          class="pv-compare"
          :class="{ 'is-on': compared }"
          :aria-pressed="compared"
          @click="$emit('toggle-compare', m.modelCode)"
        >
          <Check v-if="compared" :size="13" :stroke-width="2.2" aria-hidden="true" />
          <Plus v-else :size="13" :stroke-width="2.2" aria-hidden="true" />
          {{ compared ? '已加入比价' : '加入比价' }}
        </button>
      </div>
    </div>
  </article>
</template>

<style scoped>
.pv-card {
  --tilt: 0deg;
  position: relative;
  display: flex;
  flex-direction: column;
  min-width: 0;
  overflow: hidden;
  border-radius: 20px;
  background: #fff;
  box-shadow: 0 22px 42px -24px rgba(15, 60, 130, 0.34), 0 0 0 1px rgba(209, 226, 245, 0.7);
  transform: rotate(var(--tilt));
  transform-origin: 50% 100%;
  transition: transform 0.26s cubic-bezier(0.2, 0.8, 0.2, 1), box-shadow 0.26s;
}

.pv-card:nth-child(3n + 1) {
  --tilt: -1.1deg;
  margin-top: 5px;
}

.pv-card:nth-child(3n + 3) {
  --tilt: 1.1deg;
  margin-top: 5px;
}

.pv-card:hover,
.pv-card:focus-within {
  z-index: 3;
  box-shadow: 0 30px 54px -20px rgba(15, 60, 130, 0.4), 0 0 0 1px rgba(31, 107, 255, 0.25);
  transform: translateY(-7px) rotate(0deg);
}

.pv-card__cover {
  position: relative;
  display: grid;
  place-items: center;
  flex: none;
  height: 132px;
  overflow: hidden;
  background:
    radial-gradient(90% 120% at 85% 0%, rgba(255, 255, 255, 0.95) 0%, transparent 55%),
    repeating-linear-gradient(125deg, rgba(255, 255, 255, 0.28) 0 1px, transparent 1px 16px),
    linear-gradient(140deg, var(--card-tone-a, #eef6ff), var(--card-tone-b, #d6e9ff));
  color: #0b2347;
}

.pv-card__cover::before {
  content: '';
  position: absolute;
  inset: 0;
  background: radial-gradient(ellipse at 50% 55%, var(--card-tone-accent, #1f6bff), transparent 62%);
  opacity: 0.13;
  pointer-events: none;
}

.pv-card__halo {
  position: absolute;
  top: 50%;
  left: 50%;
  z-index: 0;
  width: 160px;
  height: 160px;
  margin: -80px 0 0 -80px;
  border-radius: 50%;
  background: conic-gradient(from 0deg, var(--card-tone-accent, #1f6bff), rgba(255, 255, 255, 0) 32%, rgba(255, 255, 255, 0.85) 52%, rgba(255, 255, 255, 0) 74%, var(--card-tone-accent, #1f6bff));
  opacity: 0.42;
  filter: blur(18px);
  animation: pvCardHaloSpin 16s linear infinite;
  pointer-events: none;
}

.pv-card__glyph {
  position: relative;
  z-index: 1;
  display: grid;
  place-items: center;
  animation: pvCardLogoFloat 6s ease-in-out infinite alternate;
}

.pv-card__glyph :deep(.mlogo--card) {
  box-shadow: 0 0 0 3px rgba(255, 255, 255, 0.82), 0 16px 28px -16px rgba(8, 40, 90, 0.45);
  transition: transform 0.25s ease;
}

.pv-card:hover .pv-card__glyph :deep(.mlogo--card),
.pv-card:focus-within .pv-card__glyph :deep(.mlogo--card) {
  transform: scale(1.04);
}

@keyframes pvCardHaloSpin {
  to { transform: rotate(360deg); }
}

@keyframes pvCardLogoFloat {
  from { transform: translateY(0); }
  to { transform: translateY(-4px); }
}

.pv-card__brand {
  position: absolute;
  top: 10px;
  left: 10px;
  z-index: 2;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 30px;
  padding: 0 9px 0 4px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.94);
  color: #0a2347;
  box-shadow: 0 4px 12px -4px rgba(8, 36, 80, 0.25);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.01em;
  backdrop-filter: blur(8px);
}

.pv-card__cat {
  position: absolute;
  top: 10px;
  right: 10px;
  z-index: 2;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 28px;
  padding: 0 8px;
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.92);
  color: #1b4c95;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
  backdrop-filter: blur(8px);
}

.pv-card__badge {
  position: absolute;
  bottom: 10px;
  left: 10px;
  z-index: 2;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 24px;
  padding: 0 8px;
  border-radius: 8px;
  background: #1250d8;
  color: #fff;
  box-shadow: 0 6px 14px -6px rgba(31, 107, 255, 0.5);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
  transition: opacity 0.18s;
}

.pv-card__peek {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  z-index: 3;
  padding: 34px 12px 10px;
  background: linear-gradient(180deg, rgba(5, 24, 52, 0) 0%, rgba(5, 24, 52, 0.86) 55%);
  color: #f2f8ff;
  font-size: 12px;
  line-height: 1.5;
  opacity: 0;
  pointer-events: none;
  transform: translateY(8px);
  transition: opacity 0.2s, transform 0.25s;
}

.pv-card:hover .pv-card__peek,
.pv-card:focus-within .pv-card__peek {
  opacity: 1;
  transform: translateY(0);
}

.pv-card:hover .pv-card__badge,
.pv-card:focus-within .pv-card__badge {
  opacity: 0;
}

.pv-card__peek b {
  color: #fff;
  font-weight: 600;
}

.pv-card__body {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  padding: 8px 14px 10px;
}

.pv-card__name {
  display: block;
  margin: 0;
  overflow: hidden;
  color: #0a2347;
  font-size: 18px;
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.3;
  text-decoration: none;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pv-card__name:hover {
  color: var(--zs-accent);
}

.pv-card__stats {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 9px;
}

.pv-card__stat {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-width: 0;
  max-width: 100%;
  height: 28px;
  padding: 0 8px 0 6px;
  border: 1px solid #e1edfc;
  border-radius: 9px;
  background: #f0f6ff;
  color: #305a88;
  font-size: 12px;
  line-height: 1;
  white-space: nowrap;
}

.pv-card__stat svg {
  flex: none;
  color: #2368e0;
}

.pv-card__stat b {
  overflow: hidden;
  color: #173d6b;
  font-weight: 600;
  text-overflow: ellipsis;
}

.pv-card__stat small {
  color: #3f6088;
  font-size: 11.5px;
}

.pv-card__stat i {
  padding: 0 1px;
  color: #7a97b8;
  font-style: normal;
}

.pv-card__prices {
  margin-top: auto;
  padding-top: 7px;
}

.pv-price--in {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 4px;
}

.pv-price__k {
  margin-right: 1px;
  color: var(--zs-text-muted);
  font-size: 12px;
}

.pv-price--in strong {
  color: #0b2347;
  font-size: 26px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.02em;
  line-height: 1.1;
}

.pv-price__u {
  color: var(--zs-text-muted);
  font-size: 12px;
}

.pv-price--in s,
.pv-price--out s {
  color: var(--zs-text-muted);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  text-decoration: line-through;
}

.pv-price--out {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 4px;
  margin-top: 3px;
  color: var(--zs-text-muted);
  font-size: 12px;
}

.pv-price--out b {
  color: #223f62;
  font-size: 12.5px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.pv-card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 6px;
  padding-top: 7px;
  border-top: 1px solid #ecf2fa;
}

.pv-detail-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--zs-accent);
  font-size: 13px;
  font-weight: 600;
  text-decoration: none;
}

.pv-detail-link:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}

.pv-compare {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 30px;
  padding: 0 10px;
  border: 1px solid #d8e5f5;
  border-radius: 9px;
  background: #f9fcff;
  color: #2b5d9e;
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
  transition: all 0.18s;
}

.pv-compare:hover {
  border-color: #9cc5ff;
  background: #eff7ff;
  color: var(--zs-accent);
}

.pv-compare.is-on {
  border-color: var(--zs-accent);
  background: var(--zs-accent);
  color: #fff;
  box-shadow: 0 8px 18px -8px rgba(31, 107, 255, 0.45);
}

@media (max-width: 920px) {
  .pv-card:nth-child(n) {
      --tilt: 0deg;
      margin-top: 0;
    }
}

@media (max-width: 820px) {
  .pv-card {
      padding: 0;
    }

  .pv-card__foot {
      padding-top: 7px;
    }
}

@media (prefers-reduced-motion: reduce) {
  .pv-card__halo,
  .pv-card__glyph {
      animation: none !important;
    }

  .pv-card {
      transition: none !important;
    }

  .pv-card:hover,
  .pv-card:focus-within {
      transform: none !important;
    }
}

</style>
