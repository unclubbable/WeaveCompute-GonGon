<script setup>
import { computed, ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'

const props = defineProps({
  src: { type: String, default: '' },
  name: { type: String, default: '' },
  mark: { type: String, default: '' },
  code: { type: String, default: '' },
  category: { type: String, default: '' },
  size: { type: [Number, String], default: 32 },
})

const FALLBACK_PALETTES = [
  { bg: '#edf3ff', fg: '#1d4ed8' },
  { bg: '#eef7f4', fg: '#0f766e' },
  { bg: '#f3f1fb', fg: '#5b21b6' },
  { bg: '#eef6fb', fg: '#0369a1' },
  { bg: '#fdf4e9', fg: '#9a5b13' },
  { bg: '#f1f3f7', fg: '#334155' },
]
const CATEGORY_ICONS = { TEXT: 'chat', IMAGE: 'image', VIDEO: 'video', AUDIO: 'audio', EMBEDDING: 'layers' }

function hashCode(value) {
  const text = String(value || '')
  let hash = 0
  for (let i = 0; i < text.length; i += 1) hash = ((hash * 31) + text.charCodeAt(i)) >>> 0
  return hash
}

const failed = ref(false)
watch(() => props.src, () => { failed.value = false })
watch(() => props.code, () => { failed.value = false })

const px = computed(() => (typeof props.size === 'number' ? props.size : parseInt(String(props.size), 10) || 32))
const showImage = computed(() => !!props.src && !failed.value)
const initial = computed(() => {
  const text = (props.mark || props.name || '?').trim()
  return Array.from(text)[0]?.toUpperCase() || '?'
})
const palette = computed(() => FALLBACK_PALETTES[hashCode(props.code || props.name || props.mark) % FALLBACK_PALETTES.length])
const fontSize = computed(() => `${Math.max(11, Math.round(px.value * 0.4))}px`)
const glyphSize = computed(() => Math.max(8, Math.round(px.value * 0.3)))
const style = computed(() => ({
  width: `${px.value}px`,
  height: `${px.value}px`,
  fontSize: fontSize.value,
  borderRadius: `${Math.max(6, Math.round(px.value * 0.24))}px`,
  ...(showImage.value ? {} : { background: palette.value.bg, color: palette.value.fg }),
}))
</script>

<template>
  <span class="mlogo" :class="{ 'is-image': showImage }" :style="style" aria-hidden="true">
    <img v-if="showImage" :src="src" alt="" draggable="false" @error="failed = true">
    <template v-else>
      <span class="mlogo__mono">{{ initial }}</span>
      <AppIcon class="mlogo__cat" :name="CATEGORY_ICONS[category] || 'grid'" :size="glyphSize" :stroke-width="1.8" />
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
  background: #ffffff;
  line-height: 1;
  user-select: none;
  vertical-align: middle;
}
.mlogo__img,
.mlogo img {
  display: block;
  width: 100%;
  height: 100%;
  padding: 12%;
  object-fit: contain;
  background: #ffffff;
}
.mlogo__mono {
  font-family: var(--zs-font-display, "Plus Jakarta Sans", "Segoe UI", sans-serif);
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1;
}
.mlogo__cat {
  position: absolute;
  right: 13%;
  bottom: 13%;
  opacity: 0.6;
}
</style>
