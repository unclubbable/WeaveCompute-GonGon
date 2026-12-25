<script setup>
import { computed } from 'vue'
import AppIcon from '../AppIcon.vue'

const props = defineProps({
  modelValue: { type: String, default: 'all' },
  counts: { type: Object, default: () => ({ all: 0, yes: 0, no: 0 }) },
})
const emit = defineEmits(['update:modelValue'])

const options = computed(() => [
  { value: 'all', label: '全部', count: props.counts.all ?? 0, tone: 'all' },
  { value: 'yes', label: '可问答', count: props.counts.yes ?? 0, tone: 'ok' },
  { value: 'no', label: '不可用', count: props.counts.no ?? 0, tone: 'warn' },
])
const current = computed(() => options.value.find((o) => o.value === props.modelValue) || options.value[0])

function select(value) {
  if (value !== props.modelValue) emit('update:modelValue', value)
}
</script>

<template>
  <el-dropdown trigger="click" placement="bottom-start" popper-class="qa-filter-menu" @command="select">
    <button
      type="button"
      class="qa-filter"
      :class="{ 'is-active': modelValue !== 'all' }"
      aria-haspopup="menu"
      :aria-label="`按问答可用性筛选：${current.label}，${current.count} 条`"
    >
      <span class="qa-filter__label">问答</span>
      <span class="qa-filter__value">{{ current.label }}</span>
      <span class="qa-filter__count">{{ current.count }}</span>
      <AppIcon class="qa-filter__chev" name="chevronDown" :size="13" />
    </button>
    <template #dropdown>
      <el-dropdown-menu class="qa-filter__menu">
        <el-dropdown-item
          v-for="opt in options"
          :key="opt.value"
          :command="opt.value"
          class="qa-filter__item"
          :class="{ 'is-current': modelValue === opt.value }"
        >
          <span class="qa-filter__dot" :class="`is-${opt.tone}`" aria-hidden="true" />
          <span class="qa-filter__item-label">{{ opt.label }}</span>
          <span class="qa-filter__item-count">{{ opt.count }}</span>
          <AppIcon v-if="modelValue === opt.value" class="qa-filter__check" name="check" :size="13" />
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<style scoped>
.qa-filter {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 10px 0 11px;
  border: 1px solid #cddbed;
  border-radius: 10px;
  background: #fff;
  color: var(--zs-text);
  font: inherit;
  font-size: 12.5px;
  line-height: 1;
  white-space: nowrap;
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease, box-shadow 0.15s ease;
}
.qa-filter:hover {
  border-color: #a9c3e6;
  background: #fbfdff;
  color: var(--zs-ink);
}
.qa-filter:focus-visible {
  outline: none;
  border-color: var(--zs-accent);
  box-shadow: 0 0 0 3px rgba(29, 99, 255, 0.14);
}
.qa-filter.is-active {
  border-color: #9dbdf5;
  background: #f5f9ff;
}
.qa-filter__label {
  color: var(--zs-text-muted);
  font-size: 12px;
  font-weight: 500;
}
.qa-filter.is-active .qa-filter__label {
  color: var(--zs-accent-deep);
}
.qa-filter__value {
  color: var(--zs-ink);
  font-weight: 600;
}
.qa-filter.is-active .qa-filter__value {
  color: var(--zs-accent-deep);
}
.qa-filter__count {
  color: #567392;
  font-family: var(--zs-font-num);
  font-size: 12px;
  font-weight: 400;
}
.qa-filter__chev {
  margin-left: 1px;
  color: #6d88a6;
}

:global(.qa-filter-menu.el-popper) {
  min-width: 148px;
  padding: 4px;
  border-color: var(--zs-line);
  border-radius: 10px;
  box-shadow: 0 12px 30px -16px rgba(12, 38, 78, 0.3), 0 1px 2px rgba(12, 38, 78, 0.04);
}
:global(.qa-filter-menu .el-dropdown-menu) {
  padding: 0;
  background: transparent;
}
:global(.qa-filter-menu .qa-filter__item) {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 32px;
  padding: 0 8px;
  border-radius: 7px;
  color: var(--zs-text);
  font-size: 12.5px;
  line-height: 1;
}
:global(.qa-filter-menu .qa-filter__item:hover),
:global(.qa-filter-menu .qa-filter__item:focus) {
  background: #f3f8ff;
  color: var(--zs-ink);
}
:global(.qa-filter-menu .qa-filter__item.is-current) {
  background: #eff5ff;
  color: var(--zs-ink);
  font-weight: 600;
}
:global(.qa-filter-menu .qa-filter__dot) {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex: none;
  background: #a9bfd5;
}
:global(.qa-filter-menu .qa-filter__dot.is-ok) {
  background: var(--zs-green);
}
:global(.qa-filter-menu .qa-filter__dot.is-warn) {
  background: #b98321;
}
:global(.qa-filter-menu .qa-filter__item-label) {
  flex: 1;
  white-space: nowrap;
}
:global(.qa-filter-menu .qa-filter__item-count) {
  color: #567392;
  font-family: var(--zs-font-num);
  font-size: 11.5px;
  font-weight: 400;
}
:global(.qa-filter-menu .qa-filter__check) {
  color: var(--zs-accent-deep);
}
</style>
