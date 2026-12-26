<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Check, ChevronDown, Search, X } from 'lucide-vue-next'
import ModelLogo from '../../plaza/components/ModelLogo.vue'

const props = defineProps({
  modelValue: { type: [String, Number, null], default: '' },
  /** [{ value, label, sub?, model?, icon? }] */
  options: { type: Array, default: () => [] },
  placeholder: { type: String, default: '请选择' },
  searchPlaceholder: { type: String, default: '搜索…' },
  icon: { type: [Object, Function], default: null },
  allowClear: { type: Boolean, default: true },
  searchable: { type: Boolean, default: true },
  emptyText: { type: String, default: '没有匹配项' },
  ariaLabel: { type: String, default: '' },
})
const emit = defineEmits(['update:modelValue', 'change'])

const open = ref(false)
const keyword = ref('')
const root = ref(null)
const trigger = ref(null)
const searchInput = ref(null)

const selected = computed(
  () => props.options.find((opt) => String(opt.value ?? '') === String(props.modelValue ?? '')) || null,
)
const showClear = computed(
  () => props.allowClear && selected.value && String(selected.value.value ?? '') !== '',
)
const filtered = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  if (!k) return props.options
  return props.options.filter((opt) =>
    `${opt.label || ''} ${opt.sub || ''}`.toLowerCase().includes(k),
  )
})

function isSelected(opt) {
  return String(opt.value ?? '') === String(props.modelValue ?? '')
}

function openPopup() {
  if (open.value) return
  open.value = true
  keyword.value = ''
  nextTick(() => searchInput.value?.focus())
}

function close(focusTrigger = false) {
  if (!open.value) return
  open.value = false
  keyword.value = ''
  if (focusTrigger) nextTick(() => trigger.value?.focus())
}

function toggle() {
  if (open.value) close()
  else openPopup()
}

function choose(opt) {
  emit('update:modelValue', String(opt.value ?? ''))
  emit('change', opt)
  close(true)
}

function clear() {
  emit('update:modelValue', '')
  emit('change', null)
  keyword.value = ''
  close(true)
}

function chooseFirst() {
  if (filtered.value.length) choose(filtered.value[0])
}

function onDocPointer(event) {
  if (!open.value) return
  if (root.value && !root.value.contains(event.target)) close()
}

function onWindowKeydown(event) {
  if (event.key !== 'Escape' || !open.value) return
  event.preventDefault()
  event.stopPropagation()
  close(true)
}

watch(
  () => props.modelValue,
  () => {
    if (open.value) keyword.value = ''
  },
)

onMounted(() => {
  document.addEventListener('pointerdown', onDocPointer, true)
  window.addEventListener('keydown', onWindowKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', onDocPointer, true)
  window.removeEventListener('keydown', onWindowKeydown)
})
</script>

<template>
  <div
    ref="root"
    class="cs"
    :class="{ 'is-open': open }"
    :data-uc-select-open="open ? 'true' : 'false'"
  >
    <div class="cs__control" :class="{ 'has-clear': showClear }">
      <button
        ref="trigger"
        type="button"
        class="cs__trigger"
        :class="{ 'is-placeholder': !selected }"
        aria-haspopup="listbox"
        :aria-expanded="open"
        :aria-label="ariaLabel || placeholder"
        @click="toggle"
      >
        <ModelLogo v-if="selected?.model" :model="selected.model" size="xs" />
        <component
          :is="icon"
          v-else-if="icon"
          :size="14"
          :stroke-width="1.9"
          class="cs__lead-icon"
          aria-hidden="true"
        />
        <span class="cs__value">{{ selected ? selected.label : placeholder }}</span>
        <ChevronDown :size="14" :stroke-width="1.9" class="cs__chev" aria-hidden="true" />
      </button>
      <button
        v-if="showClear"
        type="button"
        class="cs__clear"
        aria-label="清除选择"
        title="清除选择"
        @click="clear"
      >
        <X :size="12" :stroke-width="2.2" aria-hidden="true" />
      </button>
    </div>

    <Transition name="cs-pop">
      <div v-if="open" class="cs__pop" role="listbox" :aria-label="ariaLabel || placeholder">
        <div v-if="searchable" class="cs__search">
          <Search :size="14" :stroke-width="1.9" aria-hidden="true" />
          <input
            ref="searchInput"
            v-model="keyword"
            type="text"
            class="cs__search-input"
            :placeholder="searchPlaceholder"
            autocomplete="off"
            spellcheck="false"
            @keydown.esc.stop.prevent="close(true)"
            @keydown.enter.prevent="chooseFirst"
            @keydown.down.prevent="searchInput?.blur()"
          >
        </div>
        <div class="cs__options">
          <button
            v-for="opt in filtered"
            :key="String(opt.value ?? '')"
            type="button"
            role="option"
            class="cs__opt"
            :class="{ 'is-selected': isSelected(opt) }"
            :aria-selected="isSelected(opt)"
            @click="choose(opt)"
          >
            <ModelLogo v-if="opt.model" :model="opt.model" size="sm" />
            <span v-else class="cs__glyph" aria-hidden="true">
              <component :is="opt.icon" v-if="opt.icon" :size="14" :stroke-width="1.8" />
            </span>
            <span class="cs__opt-main">
              <span class="cs__opt-label">{{ opt.label }}</span>
              <span v-if="opt.sub" class="cs__opt-sub">{{ opt.sub }}</span>
            </span>
            <Check v-if="isSelected(opt)" :size="15" :stroke-width="2.1" class="cs__check" aria-hidden="true" />
          </button>
          <p v-if="!filtered.length" class="cs__empty">{{ emptyText }}</p>
        </div>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.cs {
  position: relative;
  min-width: 0;
  width: 100%;
}

.cs__control {
  position: relative;
}

.cs__trigger {
  display: flex;
  align-items: center;
  gap: 7px;
  width: 100%;
  height: 38px;
  padding: 0 32px 0 11px;
  border: 1px solid rgba(15, 23, 42, 0.13);
  border-radius: 10px;
  background: #ffffff;
  color: #24405f;
  font: inherit;
  font-size: 13px;
  font-weight: 650;
  line-height: 1;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.16s ease, box-shadow 0.16s ease, background 0.16s ease;
}

.cs__control.has-clear .cs__trigger {
  padding-right: 56px;
}

.cs__trigger:hover {
  border-color: rgba(37, 99, 235, 0.3);
}

.cs.is-open .cs__trigger {
  border-color: rgba(37, 99, 235, 0.55);
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.1);
  background: #fcfdff;
}

.cs__trigger.is-placeholder {
  color: #536b86;
  font-weight: 600;
}

.cs__lead-icon {
  flex: none;
  color: #617c9e;
}

.cs__value {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cs__chev {
  position: absolute;
  right: 10px;
  top: 50%;
  transform: translateY(-50%);
  color: #7a8fa8;
  transition: transform 0.18s ease;
}

.cs.is-open .cs__chev {
  transform: translateY(-50%) rotate(180deg);
}

.cs__clear {
  position: absolute;
  right: 31px;
  top: 50%;
  transform: translateY(-50%);
  display: inline-grid;
  place-items: center;
  width: 22px;
  height: 22px;
  padding: 0;
  border: 0;
  border-radius: 50%;
  background: #edf4fd;
  color: #516987;
  cursor: pointer;
}

.cs__clear:hover {
  background: #dbeafe;
  color: #1d4ed8;
}

.cs__pop {
  position: absolute;
  z-index: 30;
  top: calc(100% + 6px);
  left: 0;
  width: 320px;
  max-width: min(340px, calc(100vw - 32px));
  overflow: hidden;
  border: 1px solid rgba(15, 23, 42, 0.09);
  border-radius: 14px;
  background: #ffffff;
  box-shadow: 0 22px 50px -20px rgba(9, 25, 50, 0.32), 0 2px 6px rgba(9, 25, 50, 0.05);
}

.cs__search {
  display: flex;
  align-items: center;
  gap: 7px;
  margin: 9px 9px 2px;
  padding: 0 10px;
  height: 36px;
  border: 1px solid rgba(37, 99, 235, 0.16);
  border-radius: 9px;
  background: #f7faff;
  color: #6b84a2;
}

.cs__search:focus-within {
  border-color: rgba(37, 99, 235, 0.45);
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.08);
}

.cs__search-input {
  flex: 1;
  min-width: 0;
  border: 0;
  outline: none;
  background: transparent;
  color: #10294a;
  font: inherit;
  font-size: 13px;
}

.cs__search-input::placeholder {
  color: #5f748e;
}

.cs__options {
  max-height: 272px;
  overflow-y: auto;
  padding: 5px;
  overscroll-behavior: contain;
}

.cs__opt {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  min-height: 42px;
  padding: 6px 8px;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: #2b4565;
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: background 0.13s ease;
}

.cs__opt:hover,
.cs__opt:focus-visible {
  background: #f1f7ff;
}

.cs__opt.is-selected {
  background: #eaf3ff;
}

.cs__glyph {
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 28px;
  height: 28px;
  border-radius: 8px;
  background: #eef4fb;
  color: #4e6f9d;
}

.cs__opt-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.cs__opt-label {
  overflow: hidden;
  color: #173456;
  font-size: 13px;
  font-weight: 650;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cs__opt-sub {
  overflow: hidden;
  color: #788da6;
  font-family: var(--zs-font-mono);
  font-size: 11px;
  line-height: 1.35;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cs__check {
  flex: none;
  color: #2563eb;
}

.cs__empty {
  margin: 0;
  padding: 18px 10px 20px;
  color: #536b86;
  font-size: 12.5px;
  text-align: center;
}

.cs-pop-enter-active,
.cs-pop-leave-active {
  transition: opacity 0.14s ease, transform 0.14s ease;
}

.cs-pop-enter-from,
.cs-pop-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

@media (max-width: 640px) {
  .cs__pop {
    width: min(320px, calc(100vw - 32px));
  }
}

@media (prefers-reduced-motion: reduce) {
  .cs-pop-enter-active,
  .cs-pop-leave-active {
    transition-duration: 0.01ms;
  }
}
</style>
