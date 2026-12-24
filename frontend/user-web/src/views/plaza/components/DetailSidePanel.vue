<script setup>
import { ChevronRight, KeyRound } from 'lucide-vue-next'
import { modelPath } from '../plaza-helpers.js'
import { modelCover } from '../plaza-covers.js'
import ModelLogo from './ModelLogo.vue'

defineProps({
  related: { type: Array, default: () => [] },
})
</script>

<template>
  <section class="dv-key">
    <h2>
      <KeyRound :size="17" :stroke-width="1.9" aria-hidden="true" />
      统一 API Key
    </h2>
    <p>API 调用与网页体验共用同一余额，按实际用量扣费。</p>
  </section>

  <section v-if="related.length" class="dv-panel dv-related">
    <h2>同组模型</h2>
    <RouterLink
      v-for="m in related"
      :key="m.modelCode"
      class="dv-rel-item"
      :to="modelPath(m.modelCode)"
    >
      <span class="dv-rel-thumb" :class="{ 'is-fallback': !modelCover(m) }">
        <img v-if="modelCover(m)" :src="modelCover(m)" alt="" loading="lazy">
        <ModelLogo :model="m" :size="modelCover(m) ? 'xs' : 'sm'" />
      </span>
      <span class="dv-rel-item__text">
        <strong>{{ m.displayName }}</strong>
        <small>{{ m.brief || '—' }}</small>
      </span>
      <ChevronRight :size="15" :stroke-width="1.9" aria-hidden="true" />
    </RouterLink>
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

.dv-key {
  padding: 14px 16px;
  border-radius: 12px;
  border: 1px solid var(--dv-border);
  background: var(--zs-surface);
  color: var(--zs-text);
}

.dv-key h2 {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  color: var(--zs-text);
  font-size: 14px;
  font-weight: 600;
  letter-spacing: -0.01em;
}

.dv-key p {
  margin: 6px 0 0;
  color: var(--zs-text-muted);
  font-size: 12.5px;
  line-height: 1.65;
}

.dv-related {
  padding: 15px 18px 10px;
}

.dv-related > h2 {
  margin: 0 0 8px;
  color: var(--zs-text);
  font-size: 15px;
  font-weight: 700;
  letter-spacing: -0.01em;
}

.dv-rel-item {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 8px 0;
  border-top: 1px solid #edf1f5;
  color: inherit;
  text-decoration: none;
}

.dv-rel-item:first-of-type {
  border-top: 0;
}

.dv-rel-item:hover strong {
  color: var(--zs-accent);
}

.dv-rel-item__text {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.dv-rel-item__text strong {
  overflow: hidden;
  color: var(--zs-text);
  font-size: 12.5px;
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dv-rel-item__text small {
  overflow: hidden;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dv-rel-item > svg {
  flex: none;
  color: #90a2b7;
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

.dv-key {
  position: relative;
  isolation: isolate;
  overflow: hidden;
  padding: 16px 18px;
  border: 1px solid rgba(174, 205, 245, 0.65);
  border-radius: 18px;
  background:
    radial-gradient(120% 160% at 100% 0%, rgba(255, 255, 255, 0.85), transparent 55%),
    linear-gradient(135deg, #eef6ff 0%, #dcebff 100%);
  box-shadow: 0 18px 45px -32px rgba(15, 60, 130, 0.4);
}

.dv-key::after {
  content: '';
  position: absolute;
  z-index: 0;
  right: -32px;
  bottom: -42px;
  width: 140px;
  height: 140px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(31, 107, 255, 0.2), transparent 66%);
  pointer-events: none;
}

.dv-key > * {
  position: relative;
  z-index: 1;
}

.dv-key h2 {
  font-size: 15px;
  font-weight: 700;
}

.dv-key p {
  color: #385b85;
}

.dv-related {
  padding: 18px 18px 12px;
}

.dv-related > h2 {
  margin-bottom: 10px;
  font-size: 16px;
  font-weight: 750;
}

.dv-rel-item {
  gap: 10px;
  padding: 9px 0;
  border-top-color: #eaf0f8;
}

.dv-rel-thumb {
  position: relative;
  display: grid;
  place-items: center;
  flex: none;
  width: 42px;
  height: 42px;
  overflow: hidden;
  border-radius: 11px;
  background:
    repeating-linear-gradient(125deg, rgba(255, 255, 255, 0.42) 0 1px, transparent 1px 10px),
    linear-gradient(145deg, #edf6ff, #d7e8ff);
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.6);
}

.dv-rel-thumb img {
  position: absolute;
  inset: 0;
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.dv-rel-thumb::after {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(8, 30, 64, 0.02), rgba(8, 30, 64, 0.25));
  pointer-events: none;
}

.dv-rel-thumb :deep(.mlogo) {
  position: relative;
  z-index: 1;
  box-shadow: 0 4px 10px -5px rgba(2, 16, 38, 0.5);
}

.dv-rel-item__text strong {
  font-size: 13px;
  font-weight: 600;
}

@media (max-width: 820px) {
  .dv-panel {
      padding: 16px 16px;
    }

  .dv-related {
      padding: 15px 14px 10px;
    }
}

</style>
