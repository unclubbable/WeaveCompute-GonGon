<script setup>
import { computed } from 'vue'
import ModelLogo from './ModelLogo.vue'

const props = defineProps({
  src: { type: String, default: '' },
  name: { type: String, default: '' },
  mark: { type: String, default: '' },
  code: { type: String, default: '' },
  category: { type: String, default: '' },
  // Kept for call-site compatibility; the tile is now driven by the model's
  // own logo plus its category tone, not by a series cover image.
  series: { type: String, default: '' },
  size: { type: [Number, String], default: 44 },
  logoSize: { type: [Number, String], default: null },
})

const sizePx = computed(() => {
  if (typeof props.size === 'number') return props.size
  return parseInt(String(props.size), 10) || 44
})

const logoSizePx = computed(() => {
  if (props.logoSize != null && props.logoSize !== '') {
    const n = typeof props.logoSize === 'number' ? props.logoSize : parseInt(String(props.logoSize), 10)
    if (Number.isFinite(n) && n > 0) return n
  }
  return Math.max(18, Math.round(sizePx.value * 0.72))
})

const categoryClass = computed(() => {
  const key = String(props.category || '').trim().toLowerCase()
  return ['text', 'image', 'video', 'audio', 'embedding'].includes(key) ? `cat-${key}` : 'cat-other'
})

const coverStyle = computed(() => ({
  width: `${sizePx.value}px`,
  height: `${sizePx.value}px`,
  borderRadius: `${Math.max(8, Math.round(sizePx.value * 0.24))}px`,
}))
</script>

<template>
  <span class="model-cover" :class="categoryClass" :style="coverStyle" aria-hidden="true">
    <span class="model-cover__halo" />
    <ModelLogo
      class="model-cover__logo"
      :src="src"
      :name="name"
      :mark="mark"
      :code="code"
      :category="category"
      :size="logoSizePx"
    />
  </span>
</template>

<style scoped>
/* Media thumbnails mirror the user-facing model card: category tone + real logo only. */
.model-cover {
  --mc-a: #f2f8ff;
  --mc-b: #d9ebff;
  --mc-halo: rgba(31, 107, 255, 0.26);
  position: relative;
  display: inline-grid;
  place-items: center;
  flex: none;
  overflow: hidden;
  vertical-align: middle;
  isolation: isolate;
  background: linear-gradient(145deg, var(--mc-a), var(--mc-b));
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.7), 0 5px 12px -9px rgba(9, 35, 78, 0.35);
}

.model-cover::before {
  content: '';
  position: absolute;
  inset: 0;
  background:
    repeating-linear-gradient(125deg, rgba(255, 255, 255, 0.34) 0 1px, transparent 1px 10px),
    radial-gradient(circle at 80% 10%, rgba(255, 255, 255, 0.8), transparent 48%);
  opacity: 0.72;
  pointer-events: none;
}

.model-cover.cat-image {
  --mc-a: #f4f2ff;
  --mc-b: #dedbff;
  --mc-halo: rgba(91, 91, 214, 0.28);
}

.model-cover.cat-video {
  --mc-a: #eff9ff;
  --mc-b: #d4edff;
  --mc-halo: rgba(14, 135, 199, 0.26);
}

.model-cover.cat-audio {
  --mc-a: #fff3fb;
  --mc-b: #efdcf6;
  --mc-halo: rgba(142, 61, 179, 0.24);
}

.model-cover.cat-embedding {
  --mc-a: #f0fbf7;
  --mc-b: #d4f0e8;
  --mc-halo: rgba(15, 118, 110, 0.26);
}

.model-cover.cat-other {
  --mc-a: #f5f8fc;
  --mc-b: #e1ecf7;
  --mc-halo: rgba(70, 103, 142, 0.22);
}

.model-cover__halo {
  position: absolute;
  width: 84%;
  aspect-ratio: 1;
  border-radius: 50%;
  background: radial-gradient(circle, var(--mc-halo), transparent 68%);
  filter: blur(4px);
  pointer-events: none;
}

.model-cover__logo {
  position: relative;
  z-index: 1;
  box-shadow: 0 0 0 2px rgba(255, 255, 255, 0.86), 0 5px 12px -5px rgba(2, 16, 38, 0.45);
}
</style>
