<script setup>
import { computed, ref, watch } from 'vue'
import { CalendarDays, Check } from 'lucide-vue-next'
import { PRESET_OPTIONS, isValidDateStr, rangeForPreset, todayStr } from '../date-range.js'

const props = defineProps({
  /** today | 7d | 30d | all | custom（由 URL 生效范围推导） */
  preset: { type: String, default: 'all' },
  from: { type: String, default: '' },
  to: { type: String, default: '' },
})
const emit = defineEmits(['change'])

const today = todayStr()
const customOpen = ref(props.preset === 'custom')
const customFrom = ref('')
const customTo = ref('')
const customError = ref('')

const applyDisabled = computed(() => {
  return !isValidDateStr(customFrom.value)
    || !isValidDateStr(customTo.value)
    || customFrom.value > customTo.value
})

function fillCustom() {
  if (isValidDateStr(props.from) && isValidDateStr(props.to)) {
    customFrom.value = props.from
    customTo.value = props.to
  } else {
    const base = rangeForPreset('30d', today)
    customFrom.value = base.from
    customTo.value = base.to
  }
}

if (customOpen.value) fillCustom()

watch(
  () => [props.preset, props.from, props.to],
  ([preset, from, to]) => {
    if (preset === 'custom' && isValidDateStr(from) && isValidDateStr(to)) {
      customFrom.value = from
      customTo.value = to
      customOpen.value = true
    }
  },
)

function onPick(preset) {
  if (preset === 'custom') {
    customOpen.value = true
    customError.value = ''
    fillCustom()
    return
  }
  customOpen.value = false
  customError.value = ''
  if (preset === 'all') {
    emit('change', { preset: 'all' })
    return
  }
  const range = rangeForPreset(preset, today)
  emit('change', { preset, from: range.from, to: range.to })
}

function onCustomInput() {
  customError.value = ''
  if (isValidDateStr(customFrom.value) && isValidDateStr(customTo.value) && customFrom.value > customTo.value) {
    customError.value = '起始日期不能晚于结束日期'
  }
}

function applyCustom() {
  if (applyDisabled.value) {
    customError.value = '请选择有效的起止日期（起始不晚于结束）'
    return
  }
  customError.value = ''
  emit('change', { preset: 'custom', from: customFrom.value, to: customTo.value })
}
</script>

<template>
  <div class="drf" :class="{ 'is-custom-open': customOpen }">
    <div class="drf__row">
      <span class="drf__icon" aria-hidden="true">
        <CalendarDays :size="15" :stroke-width="1.9" />
      </span>
      <div class="uc-seg" role="group" aria-label="时间范围">
        <button
          v-for="opt in PRESET_OPTIONS"
          :key="opt.value"
          type="button"
          class="uc-seg__btn"
          :class="{ 'is-active': preset === opt.value }"
          :aria-pressed="preset === opt.value"
          @click="onPick(opt.value)"
        >
          {{ opt.label }}
        </button>
      </div>
    </div>

    <div v-if="customOpen" class="drf__custom">
      <label class="drf__date">
        <span class="uc-label">起始日期</span>
        <input
          v-model="customFrom"
          type="date"
          class="uc-input"
          :max="customTo || undefined"
          aria-label="起始日期"
          @input="onCustomInput"
        >
      </label>
      <span class="drf__tilde" aria-hidden="true">至</span>
      <label class="drf__date">
        <span class="uc-label">结束日期</span>
        <input
          v-model="customTo"
          type="date"
          class="uc-input"
          :min="customFrom || undefined"
          aria-label="结束日期"
          @input="onCustomInput"
        >
      </label>
      <button type="button" class="uc-btn uc-btn--soft drf__apply" :disabled="applyDisabled" @click="applyCustom">
        <Check :size="14" :stroke-width="2" aria-hidden="true" />
        应用
      </button>
      <p v-if="customError" class="uc-form-error drf__error" role="alert">{{ customError }}</p>
    </div>
  </div>
</template>

<style scoped>
.drf {
  min-width: 0;
}

.drf.is-custom-open {
  flex: 1 1 100%;
  width: 100%;
}

.drf__row {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}

.drf__icon {
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 22px;
  height: 32px;
  color: #5c7ba1;
}

.drf__custom {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 8px 12px;
  margin-top: 9px;
  padding: 10px 12px;
  border: 1px dashed rgba(37, 99, 235, 0.18);
  border-radius: 12px;
  background: rgba(244, 249, 255, 0.72);
}

.drf__date {
  display: flex;
  flex-direction: column;
  gap: 5px;
  min-width: 0;
  flex: 0 1 168px;
}

.drf__date .uc-input {
  height: 36px;
  font-family: var(--zs-font-mono);
  font-size: 12.5px;
  padding: 0 9px;
}

.drf__tilde {
  padding-bottom: 10px;
  color: #5f748e;
  font-size: 12px;
}

.drf__apply {
  height: 36px;
}

.drf__error {
  flex-basis: 100%;
}

@media (max-width: 640px) {
  .drf {
    max-width: 100%;
  }

  .drf__icon {
    display: none;
  }

  .drf__date {
    flex: 1 1 128px;
  }
}
</style>
