<script setup>
import { ref } from 'vue'
import { ArrowRight, Search } from 'lucide-vue-next'
import PlazaCategoryRail from './PlazaCategoryRail.vue'
import PlazaHeroFan from './PlazaHeroFan.vue'

defineProps({
  loading: { type: Boolean, default: false },
  modelCount: { type: Number, default: 0 },
  query: { type: String, default: '' },
  categories: { type: Array, default: () => [] },
  activeCategory: { type: String, default: 'ALL' },
})
const emit = defineEmits(['update:query', 'select-category'])

const HERO_HINTS = [
  { label: 'GLM', q: 'GLM' },
  { label: '长上下文', q: '长上下文' },
  { label: '生图', q: '生图' },
  { label: '检索', q: '检索' },
]
const searchInputEl = ref(null)

function updateQuery(value) {
  emit('update:query', value)
}

function submitSearch() {
  searchInputEl.value?.blur()
}

function applyHeroHint(value) {
  emit('update:query', value)
}
</script>

<template>
  <section class="pv-hero" aria-labelledby="plaza-title">
    <div class="pv-hero__mesh" aria-hidden="true">
      <svg viewBox="0 0 1368 290" preserveAspectRatio="none">
        <defs>
          <linearGradient id="pvWeaveA" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#3B8CFF" stop-opacity="0"/><stop offset=".35" stop-color="#2D7DFF" stop-opacity=".9"/><stop offset=".7" stop-color="#63AEFF" stop-opacity=".8"/><stop offset="1" stop-color="#2D7DFF" stop-opacity="0"/></linearGradient>
          <linearGradient id="pvWeaveB" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#8EC5FF" stop-opacity="0"/><stop offset=".5" stop-color="#4C9AFF" stop-opacity=".7"/><stop offset="1" stop-color="#8EC5FF" stop-opacity="0"/></linearGradient>
        </defs>
        <path class="pv-weave pv-weave--a" style="animation-duration:22s" d="M-60 236 C 160 80 310 318 540 182 S 890 34 1090 152 S 1290 244 1460 96" stroke="url(#pvWeaveA)"/>
        <path class="pv-weave pv-weave--b" style="animation-duration:28s;animation-delay:-8s" d="M-40 138 C 150 30 350 252 566 126 S 946 16 1146 118 S 1320 208 1450 70" stroke="url(#pvWeaveB)"/>
        <path class="pv-weave pv-weave--c" style="animation-duration:34s;animation-delay:-14s" d="M-30 88 C 200 14 420 204 686 88 S 1006 142 1206 64 S 1370 196 1470 128"/>
        <path class="pv-weave pv-weave--b" style="animation-duration:30s;animation-delay:-19s" d="M120 -20 C 210 82 340 152 476 196 S 728 276 968 212 S 1250 110 1430 170" stroke="url(#pvWeaveB)"/>
        <path class="pv-weave pv-weave--c" style="animation-duration:26s;animation-delay:-4s" d="M-20 190 C 220 120 420 300 710 214 S 1080 150 1390 222"/>
        <path class="pv-weave pv-weave--a" style="animation-duration:31s;animation-delay:-11s" d="M720 -10 C 800 70 880 110 980 156 S 1180 240 1400 192" stroke="url(#pvWeaveA)"/>
        <circle class="pv-hero__dot" cx="304" cy="172" r="2.6"/>
        <circle class="pv-hero__dot" cx="540" cy="182" r="2.6" style="animation-delay:-1.2s"/>
        <circle class="pv-hero__dot" cx="890" cy="84" r="2.6" style="animation-delay:-2.4s"/>
        <circle class="pv-hero__dot" cx="1090" cy="152" r="2.6" style="animation-delay:-3.1s"/>
        <circle class="pv-hero__dot" cx="1280" cy="208" r="2.6" style="animation-delay:-1.8s"/>
        <circle class="pv-hero__knot" cx="676" cy="104" r="3"/>
        <circle class="pv-hero__knot" cx="986" cy="206" r="3"/>
        <circle class="pv-hero__knot" cx="1150" cy="88" r="3"/>
      </svg>
    </div>
    <div class="pv-hero__glow" aria-hidden="true"></div>
    <div class="pv-hero__inner">
      <div class="pv-hero__copy">
        <p class="pv-hero__eyebrow"><span class="dot" aria-hidden="true"></span>模型广场 · {{ modelCount }} 个在架模型</p>
        <h1 id="plaza-title">今天，用哪个模型？</h1>
        <p class="pv-hero__sub">一个 Key，调用所有在架模型。价格、能力与线路，都摊开在日光下。</p>
        <form class="pv-search" role="search" @submit.prevent="submitSearch">
          <Search :size="20" :stroke-width="1.9" aria-hidden="true" />
          <input
            ref="searchInputEl"
            :value="query"
            type="search"
            placeholder="搜索模型、能力或系列，比如「代码」「长上下文」「生图」"
            aria-label="搜索模型"
            :disabled="loading"
            @input="updateQuery($event.target.value)"
          >
          <button type="submit" class="pv-search__btn" :disabled="loading">找模型<ArrowRight :size="15" :stroke-width="2" aria-hidden="true" /></button>
        </form>
        <div class="pv-hero__hints" aria-label="搜索建议">
          <span>试试</span>
          <button v-for="hint in HERO_HINTS" :key="hint.q" type="button" class="pv-hero__hint" @click="applyHeroHint(hint.q)">{{ hint.label }}</button>
        </div>
      </div>
      <PlazaHeroFan :loading="loading" :model-count="modelCount" />
    </div>
  </section>

  <PlazaCategoryRail
    :categories="categories"
    :active-category="activeCategory"
    @select-category="$emit('select-category', $event)"
  />
</template>

<style scoped>
.pv-hero {
  position: relative;
  isolation: isolate;
  overflow: hidden;
  border-radius: 28px;
  background:
    radial-gradient(90% 140% at 88% 20%, #ffffff 0%, rgba(255, 255, 255, 0) 45%),
    radial-gradient(70% 110% at 10% 0%, #f8fcff 0%, rgba(248, 252, 255, 0) 60%),
    linear-gradient(128deg, #f2faff 0%, #e5f2ff 52%, #d7eaff 100%);
  box-shadow: 0 26px 70px -30px rgba(26, 84, 161, 0.35), inset 0 1px 0 rgba(255, 255, 255, 0.8);
}

.pv-hero__mesh {
  position: absolute;
  inset: 0;
  z-index: -1;
  overflow: hidden;
  pointer-events: none;
}

.pv-hero__mesh svg {
  display: block;
  width: 100%;
  height: 100%;
}

.pv-weave {
  fill: none;
  stroke-linecap: round;
  stroke-dasharray: 280 1900;
  stroke-dashoffset: 0;
  animation: pvWeaveFlow 22s linear infinite;
}

.pv-weave--a {
  stroke: #2d7dff;
  stroke-width: 1.2;
  opacity: 0.5;
}

.pv-weave--b {
  stroke: #76b5ff;
  stroke-width: 1;
  opacity: 0.6;
}

.pv-weave--c {
  stroke: #0f56d8;
  stroke-width: 0.8;
  opacity: 0.24;
}

.pv-hero__dot {
  fill: #2e7aff;
  filter: drop-shadow(0 0 5px rgba(46, 122, 255, 0.8));
  animation: pvDotPulse 5s ease-in-out infinite;
}

.pv-hero__knot {
  fill: #ffffff;
  stroke: #2e7aff;
  stroke-width: 1.4;
  opacity: 0.85;
}

.pv-hero__glow {
  position: absolute;
  top: -40%;
  right: 8%;
  z-index: -1;
  width: 560px;
  height: 560px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(134, 193, 255, 0.5) 0%, rgba(134, 193, 255, 0) 66%);
  filter: blur(4px);
  pointer-events: none;
  animation: pvGlowDrift 13s ease-in-out infinite alternate;
}

.pv-hero__inner {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 20px;
  max-width: 1340px;
  margin: 0 auto;
  padding: 18px 44px 28px;
}

.pv-hero__copy {
  flex: 1;
  min-width: 0;
}

.pv-hero__eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin: 0 0 8px;
  color: #2b5fa6;
  font-size: 12.5px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.pv-hero__eyebrow .dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #1f6bff;
  box-shadow: 0 0 0 4px rgba(31, 107, 255, 0.12);
}

.pv-hero h1 {
  margin: 0;
  color: #071d3c;
  font-size: clamp(36px, 3.8vw, 50px);
  font-weight: 800;
  letter-spacing: -0.035em;
  line-height: 1.06;
}

.pv-hero__sub {
  max-width: 600px;
  margin: 7px 0 0;
  color: #3d5d85;
  font-size: 14px;
  line-height: 1.55;
}

.pv-search {
  display: flex;
  align-items: center;
  gap: 10px;
  width: min(610px, 100%);
  height: 50px;
  margin-top: 12px;
  padding: 4px 4px 4px 16px;
  border: 1px solid rgba(31, 107, 255, 0.16);
  border-radius: 17px;
  background: #ffffff;
  box-shadow: 0 16px 40px -18px rgba(21, 77, 158, 0.32), 0 2px 6px rgba(21, 77, 158, 0.05);
  color: #2368e6;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.pv-search:focus-within {
  border-color: rgba(31, 107, 255, 0.55);
  box-shadow: 0 16px 40px -14px rgba(21, 77, 158, 0.36), 0 0 0 4px rgba(31, 107, 255, 0.1);
}

.pv-search input {
  flex: 1;
  min-width: 0;
  height: 100%;
  border: 0;
  outline: 0;
  background: transparent;
  color: #071d3c;
  font-size: 14.5px;
}

.pv-search input::placeholder {
  color: #4f6b8c;
}

.pv-search input:disabled,
.pv-search__btn:disabled {
  opacity: 0.55;
  cursor: default;
}

.pv-search__btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 42px;
  padding: 0 17px;
  border: 0;
  border-radius: 12px;
  background: linear-gradient(135deg, #2c7bff, #1760f2);
  box-shadow: 0 10px 20px -8px rgba(23, 96, 242, 0.55);
  color: #ffffff;
  font-size: 14px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
  transition: transform 0.15s, box-shadow 0.2s, background 0.2s;
}

.pv-search__btn:hover:not(:disabled) {
  background: linear-gradient(135deg, #2272ff, #0b4fe0);
  transform: translateY(-1px);
}

.pv-search__btn:active:not(:disabled) {
  transform: translateY(1px) scale(0.99);
}

.pv-hero__hints {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 3px 9px;
  margin-top: 7px;
  color: #4b6a8c;
  font-size: 12.5px;
}

.pv-hero__hint {
  padding: 2px 3px;
  border: 0;
  border-bottom: 1px dashed rgba(27, 93, 203, 0.35);
  background: transparent;
  color: #1b5dcb;
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
}

.pv-hero__hint:hover {
  color: #0b48c8;
  border-bottom-style: solid;
}

@keyframes pvWeaveFlow {
  from { stroke-dashoffset: 1200; }
  to { stroke-dashoffset: -1200; }
}

@keyframes pvDotPulse {
  0%, 100% { opacity: 0.35; r: 2; }
  50% { opacity: 1; r: 3; }
}

@keyframes pvGlowDrift {
  0% { transform: translate3d(-12px, 8px, 0) scale(1); }
  100% { transform: translate3d(16px, 18px, 0) scale(1.08); }
}

@media (max-width: 1080px) {
  .pv-hero__inner {
        gap: 12px;
        padding: 20px 28px 28px;
      }

  .pv-hero h1 {
        font-size: 42px;
      }
}

@media (max-width: 820px) {
  .pv-hero {
        border-radius: 22px;
      }

  .pv-hero__inner {
        flex-direction: column;
        align-items: stretch;
        gap: 16px;
        padding: 18px 16px 44px;
      }

  .pv-hero h1 {
        font-size: 31px;
      }

  .pv-hero__sub {
        font-size: 13.5px;
      }

  .pv-hero__hints {
        gap: 3px 8px;
        font-size: 12px;
      }

  .pv-search {
        width: 100%;
        max-width: none;
        height: 50px;
        margin-top: 12px;
        padding: 4px 4px 4px 13px;
      }

  .pv-search input {
        font-size: 16px;
      }

  .pv-search__btn {
        height: 42px;
        padding: 0 13px;
        font-size: 13px;
      }
}

@media (max-width: 420px) {
  .pv-hero__inner {
        padding: 16px 14px 42px;
      }

  .pv-hero h1 {
        font-size: 28px;
      }
}

@media (prefers-reduced-motion: reduce) {
  .pv-weave,
  .pv-hero__dot,
  .pv-hero__glow {
        animation: none !important;
      }
}
</style>
