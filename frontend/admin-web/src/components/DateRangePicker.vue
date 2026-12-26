<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import AppIcon from './AppIcon.vue'
import { RANGE_PRESETS, rangeForPreset, rangeLabel, isValidDateStr, todayStr } from '../utils/filterRange.js'

/**
 * 时间范围：今日 / 近 7 日 / 近 30 日 / 自定义。
 * v-model:from / v-model:to 由父页面通过 URL query 持有；这里只负责发范围。
 */
const props = defineProps({
  from: { type: String, default: '' },
  to: { type: String, default: '' },
  disabled: { type: Boolean, default: false },
})
const emit = defineEmits(['change'])

const rootEl = ref(null)
const open = ref(false)
const draftFrom = ref('')
const draftTo = ref('')
const error = ref('')

const label = computed(() => rangeLabel(props.from, props.to))
const preset = computed(() => {
  for (const p of RANGE_PRESETS) {
    const r = rangeForPreset(p.value)
    if (r.from === props.from && r.to === props.to) return p.value
  }
  return 'custom'
})

function toggle() {
  if (props.disabled) return
  open.value = !open.value
  if (open.value) {
    draftFrom.value = props.from || rangeForPreset('7d').from
    draftTo.value = props.to || rangeForPreset('7d').to
    error.value = ''
  }
}

function applyPreset(value) {
  const range = rangeForPreset(value)
  open.value = false
  emit('change', { from: range.from, to: range.to, preset: value })
}

function applyCustom() {
  if (!isValidDateStr(draftFrom.value) || !isValidDateStr(draftTo.value)) {
    error.value = '请选择完整的起止日期'
    return
  }
  if (draftFrom.value > draftTo.value) {
    error.value = '开始日期不能晚于结束日期'
    return
  }
  open.value = false
  emit('change', { from: draftFrom.value, to: draftTo.value, preset: 'custom' })
}

function clearRange() {
  open.value = false
  emit('change', { from: '', to: '', preset: 'all' })
}

function onDocMouseDown(event) {
  if (open.value && rootEl.value && !rootEl.value.contains(event.target)) open.value = false
}

function onKeydown(event) {
  if (event.key === 'Escape') open.value = false
}

watch(() => [props.from, props.to], () => {
  if (!open.value) return
  draftFrom.value = props.from || todayStr()
  draftTo.value = props.to || todayStr()
})

onMounted(() => {
  document.addEventListener('mousedown', onDocMouseDown)
  document.addEventListener('keydown', onKeydown)
})
onBeforeUnmount(() => {
  document.removeEventListener('mousedown', onDocMouseDown)
  document.removeEventListener('keydown', onKeydown)
})
</script>

<template>
  <div ref="rootEl" class="range-picker" :class="{ 'is-open': open, 'is-disabled': disabled }">
    <button type="button" class="range-picker__trigger" :disabled="disabled" :aria-expanded="open" aria-haspopup="dialog" @click="toggle">
      <AppIcon name="calendar" :size="14" />
      <span>{{ label }}</span>
      <AppIcon name="chevronDown" :size="12" />
    </button>
    <div v-if="open" class="range-picker__panel" role="dialog" aria-label="时间范围">
      <div class="range-picker__presets" role="group" aria-label="快捷时间">
        <button
          v-for="p in RANGE_PRESETS"
          :key="p.value"
          type="button"
          class="range-picker__preset"
          :class="{ 'is-active': preset === p.value }"
          @click="applyPreset(p.value)"
        >{{ p.label }}</button>
      </div>
      <div class="range-picker__custom">
        <span class="range-picker__custom-title">自定义</span>
        <div class="range-picker__dates">
          <input v-model="draftFrom" type="date" aria-label="开始日期">
          <span>至</span>
          <input v-model="draftTo" type="date" aria-label="结束日期">
        </div>
        <p v-if="error" class="range-picker__error">{{ error }}</p>
        <div class="range-picker__foot">
          <button type="button" class="range-picker__link" @click="clearRange">不限时间</button>
          <button type="button" class="range-picker__apply" @click="applyCustom">应用范围</button>
        </div>
      </div>
    </div>
  </div>
</template>
