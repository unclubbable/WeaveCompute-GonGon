<script setup>
import { computed } from 'vue'
import { ArrowRight, Compass, Copy, KeyRound, MessageSquare } from 'lucide-vue-next'
import { categoryLabel, formatYuanPerMillion } from '../../../api/catalog.js'
import { categoryIcon, primaryBadge } from '../plaza-helpers.js'
import ModelLogo from './ModelLogo.vue'

const props = defineProps({
  model: { type: Object, required: true },
})
defineEmits(['copy'])

const badge = computed(() => primaryBadge(props.model))
const categoryName = computed(() => categoryLabel(props.model?.category))
const categoryGlyph = computed(() => categoryIcon(props.model?.category))
</script>

<template>
  <section class="dv-hero" aria-labelledby="dv-model-title">
    <div class="dv-hero__mesh" aria-hidden="true">
      <svg viewBox="0 0 1368 290" preserveAspectRatio="none">
        <defs>
          <linearGradient id="dvWeaveA" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#3B8CFF" stop-opacity="0"/><stop offset=".35" stop-color="#2D7DFF" stop-opacity=".9"/><stop offset=".7" stop-color="#63AEFF" stop-opacity=".8"/><stop offset="1" stop-color="#2D7DFF" stop-opacity="0"/></linearGradient>
          <linearGradient id="dvWeaveB" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#8EC5FF" stop-opacity="0"/><stop offset=".5" stop-color="#4C9AFF" stop-opacity=".7"/><stop offset="1" stop-color="#8EC5FF" stop-opacity="0"/></linearGradient>
        </defs>
        <path class="dv-weave dv-weave--a" d="M-60 236 C 160 80 310 318 540 182 S 890 34 1090 152 S 1290 244 1460 96" stroke="url(#dvWeaveA)"/>
        <path class="dv-weave dv-weave--b" d="M-40 138 C 150 30 350 252 566 126 S 946 16 1146 118 S 1320 208 1450 70" stroke="url(#dvWeaveB)"/>
        <path class="dv-weave dv-weave--c" d="M-30 88 C 200 14 420 204 686 88 S 1006 142 1206 64 S 1370 196 1470 128"/>
        <path class="dv-weave dv-weave--b" d="M120 -20 C 210 82 340 152 476 196 S 728 276 968 212 S 1250 110 1430 170" stroke="url(#dvWeaveB)"/>
        <circle class="dv-hero__dot" cx="304" cy="172" r="2.6"/>
        <circle class="dv-hero__dot" cx="890" cy="84" r="2.6"/>
        <circle class="dv-hero__dot" cx="1280" cy="208" r="2.6"/>
      </svg>
    </div>
    <div class="dv-hero__copy">
      <div class="dv-tags">
        <span class="dv-tag dv-tag--cat">
          <component :is="categoryGlyph" :size="14" :stroke-width="1.9" aria-hidden="true" />
          {{ categoryName }}
        </span>
        <span v-if="badge" class="dv-tag dv-tag--badge">{{ badge }}</span>
      </div>
      <h2 id="dv-model-title">{{ model.displayName }}</h2>
      <div class="dv-code">
        <span class="dv-mono">{{ model.modelCode }}</span>
        <button type="button" class="dv-copy" aria-label="复制模型编码" @click="$emit('copy')">
          <Copy :size="14" :stroke-width="1.9" aria-hidden="true" />
        </button>
      </div>
      <p class="dv-brief">{{ model.brief || '暂无描述' }}</p>
      <p v-if="model.routeBlurb" class="dv-route">
        <Compass :size="15" :stroke-width="1.9" aria-hidden="true" />
        <span>{{ model.routeBlurb }}</span>
      </p>
      <div class="dv-cta">
        <RouterLink
          v-if="model.chatEnabled === 1"
          class="dv-btn dv-btn--ghost"
          :to="{ path: '/chat', query: { model: model.modelCode } }"
        >
          <MessageSquare :size="15" :stroke-width="1.9" aria-hidden="true" />
          去体验
        </RouterLink>
        <RouterLink class="dv-btn dv-btn--primary" to="/console">
          <KeyRound :size="15" :stroke-width="1.9" aria-hidden="true" />
          获取 Key
          <ArrowRight :size="14" :stroke-width="2" aria-hidden="true" />
        </RouterLink>
      </div>
    </div>
    <div class="dv-hero__art">
      <div class="dv-artframe">
        <span class="dv-artframe__halo" aria-hidden="true"></span>
        <ModelLogo :model="model" size="detail" />
      </div>
      <div class="dv-artbadge">
        <span class="dv-artbadge__mark">
          <component :is="categoryGlyph" :size="15" :stroke-width="2" aria-hidden="true" />
        </span>
        <span>{{ model.series || model.providerShort || '模型' }} 系列</span>
      </div>
      <div class="dv-artprice">
        <span>输入</span>
        <b class="tabular">{{ formatYuanPerMillion(model.priceIn) }}</b>
        <span>/M</span>
      </div>
    </div>
  </section>
</template>

<style scoped>
.dv-mono {
  font-family: var(--zs-font-mono);
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.01em;
}

.dv-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 38px;
  padding: 0 14px;
  border: 1px solid transparent;
  border-radius: 9px;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
}

.dv-btn--primary {
  background: var(--zs-accent);
  color: #fff;
}

.dv-btn--primary:hover {
  background: var(--zs-accent-mid);
}

.dv-btn--ghost {
  border-color: #d7e0ec;
  background: #fff;
  color: var(--zs-text-secondary);
}

.dv-btn--ghost:hover {
  border-color: #b7c8dc;
  color: var(--zs-text);
}

.dv-hero {
  position: relative;
  isolation: isolate;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 430px;
  align-items: center;
  gap: 24px;
  overflow: hidden;
  padding: 28px 30px 44px 34px;
  border: 0;
  border-radius: 28px;
  background:
    radial-gradient(90% 120% at 90% 5%, #ffffff 0%, rgba(255, 255, 255, 0) 50%),
    linear-gradient(130deg, #f4faff 0%, #e6f2ff 55%, #d5e9ff 100%);
  box-shadow: 0 26px 70px -30px rgba(26, 84, 161, 0.32), inset 0 1px 0 rgba(255, 255, 255, 0.8);
}

.dv-hero__mesh {
  position: absolute;
  inset: 0;
  z-index: -1;
  overflow: hidden;
  pointer-events: none;
}

.dv-hero__mesh svg {
  display: block;
  width: 100%;
  height: 100%;
}

.dv-weave {
  fill: none;
  stroke-linecap: round;
  stroke-dasharray: 280 1900;
  stroke-dashoffset: 0;
  animation: dvWeaveFlow 22s linear infinite;
}

.dv-weave--a {
  stroke: #2d7dff;
  stroke-width: 1.2;
  opacity: 0.5;
}

.dv-weave--b {
  stroke: #76b5ff;
  stroke-width: 1;
  opacity: 0.6;
}

.dv-weave--c {
  stroke: #0f56d8;
  stroke-width: 0.8;
  opacity: 0.24;
}

.dv-hero__dot {
  fill: #2e7aff;
  filter: drop-shadow(0 0 5px rgba(46, 122, 255, 0.8));
  animation: dvDotPulse 5s ease-in-out infinite;
}

@keyframes dvWeaveFlow {
  from { stroke-dashoffset: 1200; }
  to { stroke-dashoffset: -1200; }
}

@keyframes dvDotPulse {
  0%, 100% { opacity: 0.35; r: 2; }
  50% { opacity: 1; r: 3; }
}

.dv-hero__copy {
  position: relative;
  min-width: 0;
}

.dv-tags {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.dv-tag {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 28px;
  padding: 0 9px;
  border-radius: 9px;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.dv-tag--cat {
  background: rgba(255, 255, 255, 0.85);
  color: #1a4c94;
  backdrop-filter: blur(8px);
}

.dv-tag--badge {
  background: rgba(31, 107, 255, 0.93);
  color: #fff;
  box-shadow: 0 8px 16px -8px rgba(31, 107, 255, 0.5);
}

.dv-hero h2 {
  margin: 10px 0 0;
  color: #071d3c;
  font-size: clamp(32px, 3.4vw, 44px);
  font-weight: 800;
  letter-spacing: -0.03em;
  line-height: 1.14;
  overflow-wrap: anywhere;
}

.dv-code {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 5px;
  color: #547699;
  font-size: 13px;
}

.dv-copy {
  display: inline-grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border: 0;
  border-radius: 7px;
  background: rgba(255, 255, 255, 0.7);
  color: #2b62ac;
  cursor: pointer;
}

.dv-copy:hover {
  background: #fff;
  color: var(--zs-accent);
}

.dv-brief {
  max-width: 610px;
  margin: 12px 0 0;
  color: #28496e;
  font-size: 15.5px;
  line-height: 1.65;
  overflow-wrap: anywhere;
}

.dv-route {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  max-width: 640px;
  margin: 10px 0 0;
  color: #4b6a8c;
  font-size: 12.5px;
  line-height: 1.65;
  overflow-wrap: anywhere;
}

.dv-route > svg {
  flex: none;
  margin-top: 3px;
  color: #2c6edd;
}

.dv-cta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 18px;
}

.dv-hero__art {
  position: relative;
  align-self: center;
  justify-self: end;
  width: 100%;
  max-width: 460px;
  min-width: 0;
  padding: 0;
  border: 0;
  background: transparent;
}

.dv-artframe {
  position: relative;
  display: grid;
  place-items: center;
  overflow: hidden;
  aspect-ratio: 3 / 2;
  border-radius: 24px;
  background: #ddebff;
  box-shadow: 0 32px 60px -22px rgba(10, 48, 110, 0.48), 0 0 0 6px rgba(255, 255, 255, 0.62);
  transform: rotate(1.5deg);
  transition: transform 0.4s cubic-bezier(0.2, 0.8, 0.2, 1);
}

.dv-hero__art:hover .dv-artframe {
  transform: rotate(0deg) translateY(-3px);
}

.dv-artframe img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.dv-artframe.is-fallback::before {
  content: '';
  position: absolute;
  inset: 0;
  background:
    radial-gradient(circle at 70% 25%, #fff, rgba(255, 255, 255, 0) 50%),
    repeating-linear-gradient(120deg, rgba(31, 107, 255, 0.16) 0 1px, transparent 1px 20px),
    linear-gradient(135deg, #d4e8ff, #eef7ff);
}

.dv-artframe.is-fallback :deep(.mlogo--fan) {
  position: relative;
  z-index: 1;
}

.dv-artbadge {
  position: absolute;
  bottom: 20px;
  left: -12px;
  z-index: 2;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 52px;
  padding: 0 14px 0 6px;
  border-radius: 14px;
  background: #fff;
  color: #0b2347;
  box-shadow: 0 14px 30px -12px rgba(8, 40, 90, 0.35);
  font-size: 13px;
  font-weight: 700;
}

.dv-artbadge :deep(.mlogo--md) {
  width: 38px;
  height: 38px;
  border-radius: 10px;
}

.dv-artprice {
  position: absolute;
  top: 18px;
  right: -8px;
  z-index: 2;
  display: inline-flex;
  align-items: baseline;
  gap: 3px;
  padding: 7px 11px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.95);
  color: #4b6a8c;
  box-shadow: 0 14px 30px -12px rgba(8, 40, 90, 0.3);
  font-size: 12px;
  backdrop-filter: blur(8px);
}

.dv-artprice b {
  color: #0b2347;
  font-family: var(--zs-font-display);
  font-size: 18px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.dv-hero {
  grid-template-columns: minmax(0, 1fr) 390px;
  gap: 28px;
  min-height: 330px;
  padding: 30px 34px 46px 38px;
}

.dv-hero__art {
  justify-self: end;
  max-width: 346px;
}

.dv-artframe {
  position: relative;
  isolation: isolate;
  display: grid;
  place-items: center;
  width: 100%;
  aspect-ratio: 1;
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, 0.9);
  border-radius: 32px;
  background:
    radial-gradient(circle at 28% 20%, rgba(255, 255, 255, 0.95), rgba(255, 255, 255, 0) 44%),
    repeating-linear-gradient(125deg, rgba(255, 255, 255, 0.35) 0 1px, transparent 1px 18px),
    linear-gradient(145deg, #eef7ff 0%, #cee4ff 52%, #dfeeff 100%);
  box-shadow: 0 30px 60px -24px rgba(10, 48, 110, 0.38), 0 0 0 6px rgba(255, 255, 255, 0.55);
  transform: rotate(0.8deg);
  transition: transform 0.4s cubic-bezier(0.2, 0.8, 0.2, 1), box-shadow 0.4s;
}

.dv-hero__art:hover .dv-artframe {
  box-shadow: 0 36px 70px -24px rgba(10, 48, 110, 0.46), 0 0 0 6px rgba(255, 255, 255, 0.66);
  transform: rotate(0deg) translateY(-3px);
}

.dv-artframe__halo {
  position: absolute;
  z-index: 0;
  width: 82%;
  aspect-ratio: 1;
  border-radius: 50%;
  background: conic-gradient(from 0deg, rgba(31, 107, 255, 0.32), rgba(255, 255, 255, 0), rgba(86, 184, 255, 0.36), rgba(255, 255, 255, 0), rgba(31, 107, 255, 0.32));
  filter: blur(20px);
  animation: dvHaloSpin 16s linear infinite;
  pointer-events: none;
}

.dv-artframe::after {
  content: '';
  position: absolute;
  z-index: 0;
  right: 18px;
  bottom: 18px;
  width: 64px;
  height: 64px;
  border-right: 1px solid rgba(255, 255, 255, 0.75);
  border-bottom: 1px solid rgba(255, 255, 255, 0.75);
  border-radius: 0 0 16px 0;
  pointer-events: none;
}

.dv-artframe :deep(.mlogo--detail) {
  position: relative;
  z-index: 1;
  border: 4px solid rgba(255, 255, 255, 0.9);
  box-shadow: 0 18px 38px -18px rgba(9, 40, 90, 0.4);
  animation: dvLogoFloat 6s ease-in-out infinite alternate;
}

.dv-artbadge {
  bottom: 18px;
  left: -10px;
  height: 44px;
  padding: 0 12px 0 7px;
  gap: 7px;
  border-radius: 12px;
  font-size: 13px;
  font-weight: 700;
}

.dv-artbadge__mark {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border-radius: 9px;
  background: #0b2347;
  color: #fff;
}

.dv-artprice {
  top: 16px;
  right: -8px;
}

@keyframes dvHaloSpin {
  to { transform: rotate(360deg); }
}

@keyframes dvLogoFloat {
  from { transform: translateY(0); }
  to { transform: translateY(-6px); }
}

@media (max-width: 1080px) {
  .dv-hero {
      grid-template-columns: minmax(0, 1fr) 350px;
      gap: 20px;
      padding: 24px 26px 42px 30px;
    }
}

@media (max-width: 820px) {
  .dv-hero {
      grid-template-columns: 1fr;
      gap: 16px;
      border-radius: 22px;
      padding: 20px 18px 46px;
    }

  .dv-hero h2 {
      font-size: 32px;
    }

  .dv-hero__art {
      order: -1;
      justify-self: center;
      width: 100%;
      max-width: 300px;
      padding: 0 0 16px;
    }

  .dv-artframe {
      aspect-ratio: 1;
      border-radius: 24px;
      transform: none;
    }

  .dv-artbadge {
      bottom: 10px;
      left: 8px;
    }

  .dv-artprice {
      top: 10px;
      right: 10px;
    }

  .dv-brief {
      font-size: 13.5px;
    }
}

@media (max-width: 420px) {
  .dv-hero {
      padding: 16px 14px 42px;
    }

  .dv-hero h2 {
      font-size: 28px;
    }

  .dv-artbadge {
      height: 46px;
      padding-right: 10px;
      font-size: 12px;
    }

  .dv-artbadge :deep(.mlogo--md) {
      width: 32px;
      height: 32px;
    }

  .dv-cta .dv-btn {
      flex: 1;
    }
}

@media (prefers-reduced-motion: reduce) {
  .dv-weave,
  .dv-hero__dot,
  .dv-artframe__halo,
  .dv-artframe :deep(.mlogo--detail) {
      animation: none !important;
    }

  .dv-artframe {
      transition: none !important;
    }
}

</style>
