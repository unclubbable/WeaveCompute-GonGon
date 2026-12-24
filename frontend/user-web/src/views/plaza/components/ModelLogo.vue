<script setup>
import { computed, ref, watch } from 'vue'
import { categoryIcon } from '../plaza-helpers.js'

const props = defineProps({
  model: { type: Object, default: () => ({}) },
  size: { type: String, default: 'md' }, // xs | sm | md | lg | card | hero | detail | fan
})

const FALLBACK_PALETTES = [
  { bg: '#edf3ff', fg: '#1d4ed8' },
  { bg: '#eef7f4', fg: '#0f766e' },
  { bg: '#f3f1fb', fg: '#5b21b6' },
  { bg: '#eef6fb', fg: '#0369a1' },
  { bg: '#fdf4e9', fg: '#9a5b13' },
  { bg: '#f1f3f7', fg: '#334155' },
]

function acceptsSrc(value) {
  if (typeof value !== 'string') return false
  const src = value.trim()
  if (!src) return false
  return src.startsWith('data:image/')
    || src.startsWith('https://')
    || src.startsWith('http://')
    || (src.startsWith('/') && !src.startsWith('//'))
}

function hashString(value) {
  const text = String(value || '')
  let hash = 0
  for (let i = 0; i < text.length; i += 1) {
    hash = ((hash * 31) + text.charCodeAt(i)) >>> 0
  }
  return hash
}

const sources = computed(() => {
  const model = props.model || {}
  const list = []
  for (const value of [model.logoUrl, model.providerLogo]) {
    if (acceptsSrc(value)) {
      const src = value.trim()
      if (!list.includes(src)) list.push(src)
    }
  }
  return list
})

const sourceIndex = ref(0)
watch(sources, () => { sourceIndex.value = 0 })
watch(() => props.model?.modelCode, () => { sourceIndex.value = 0 })

const currentSrc = computed(() => sources.value[sourceIndex.value] || '')

function onImageError() {
  if (sourceIndex.value < sources.value.length) sourceIndex.value += 1
}

const fallbackLetter = computed(() => {
  const model = props.model || {}
  const raw = model.markLetter
    || Array.from(String(model.displayName || model.modelCode || '?').trim())[0]
    || '?'
  return String(raw).slice(0, 1).toUpperCase()
})

const palette = computed(() => {
  const model = props.model || {}
  const seed = model.modelCode || model.displayName || model.id || ''
  return FALLBACK_PALETTES[hashString(seed) % FALLBACK_PALETTES.length]
})

const fallbackStyle = computed(() => {
  if (currentSrc.value) return undefined
  return {
    '--mlogo-bg': palette.value.bg,
    '--mlogo-fg': palette.value.fg,
  }
})

const categoryGlyph = computed(() => categoryIcon(props.model?.category))

const accessibleName = computed(() => `${props.model?.displayName || props.model?.modelCode || '模型'}标识`)
</script>

<template>
  <span
    class="mlogo"
    :class="[`mlogo--${size}`, currentSrc ? 'is-image' : 'is-fallback']"
    :style="fallbackStyle"
    role="img"
    :aria-label="accessibleName"
  >
    <img
      v-if="currentSrc"
      class="mlogo__img"
      :src="currentSrc"
      alt=""
      decoding="async"
      draggable="false"
      @error="onImageError"
    >
    <template v-else>
      <span class="mlogo__mono" aria-hidden="true">{{ fallbackLetter }}</span>
      <component :is="categoryGlyph" class="mlogo__cat" :stroke-width="1.8" aria-hidden="true" />
    </template>
  </span>
</template>

<style scoped>
.mlogo {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: none;
  overflow: hidden;
  border: 1px solid rgba(15, 23, 42, 0.08);
  border-radius: 9px;
  background: var(--mlogo-bg, #ffffff);
  color: var(--mlogo-fg, #1d4ed8);
  line-height: 1;
  vertical-align: middle;
}

.mlogo.is-image {
  background: #ffffff;
}

.mlogo__img {
  width: 100%;
  height: 100%;
  padding: 12%;
  object-fit: contain;
}

.mlogo__mono {
  font-family: var(--zs-font-display);
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1;
  user-select: none;
}

.mlogo__cat {
  position: absolute;
  right: 13%;
  bottom: 13%;
  width: 12px;
  height: 12px;
  opacity: 0.6;
}

.mlogo--xs {
  width: 22px;
  height: 22px;
  border-radius: 6px;
}

.mlogo--xs .mlogo__mono {
  font-size: 11px;
}

.mlogo--xs .mlogo__cat {
  width: 8px;
  height: 8px;
  right: 8%;
  bottom: 8%;
}

.mlogo--sm {
  width: 28px;
  height: 28px;
  border-radius: 7px;
}

.mlogo--sm .mlogo__mono {
  font-size: 12px;
}

.mlogo--sm .mlogo__cat {
  width: 9px;
  height: 9px;
}

.mlogo--md {
  width: 40px;
  height: 40px;
}

.mlogo--md .mlogo__mono {
  font-size: 16px;
}

.mlogo--lg {
  width: 56px;
  height: 56px;
  border-radius: 11px;
}

.mlogo--lg .mlogo__mono {
  font-size: 22px;
}

.mlogo--lg .mlogo__cat {
  width: 15px;
  height: 15px;
}

.mlogo--card {
  width: 72px;
  height: 72px;
  border-radius: 19px;
}

.mlogo--card .mlogo__mono {
  font-size: 30px;
}

.mlogo--card .mlogo__cat {
  width: 14px;
  height: 14px;
}

.mlogo--hero {
  width: 168px;
  height: 168px;
  border-radius: 16px;
}

.mlogo--detail {
  width: 208px;
  height: 208px;
  border-radius: 32px;
}

.mlogo--detail .mlogo__mono {
  font-size: 82px;
}

.mlogo--detail .mlogo__cat {
  width: 30px;
  height: 30px;
  right: 12%;
  bottom: 12%;
}

.mlogo--fan {
  width: 108px;
  height: 108px;
  border-radius: 20px;
}

.mlogo--fan .mlogo__mono {
  font-size: 42px;
}

.mlogo--fan .mlogo__cat {
  width: 18px;
  height: 18px;
}

.mlogo--hero .mlogo__mono {
  font-size: 64px;
}

.mlogo--hero .mlogo__cat {
  width: 24px;
  height: 24px;
  right: 12%;
  bottom: 12%;
}

@media (max-width: 820px) {
  .mlogo--hero {
    width: 132px;
    height: 132px;
    border-radius: 14px;
  }

  .mlogo--hero .mlogo__mono {
    font-size: 48px;
  }

  .mlogo--hero .mlogo__cat {
    width: 18px;
    height: 18px;
  }

  .mlogo--detail {
    width: 154px;
    height: 154px;
    border-radius: 26px;
  }

  .mlogo--detail .mlogo__mono {
    font-size: 60px;
  }

  .mlogo--detail .mlogo__cat {
    width: 22px;
    height: 22px;
  }
}
</style>
