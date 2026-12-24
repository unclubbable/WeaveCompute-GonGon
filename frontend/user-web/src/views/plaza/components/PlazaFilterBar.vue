<script setup>
import { reactive, ref } from 'vue'
import { ArrowUpDown, Check, ChevronDown, SlidersHorizontal, Sparkles, X } from 'lucide-vue-next'

const props = defineProps({
  filters: { type: Object, required: true },
  groupOptions: { type: Object, required: true },
  filterGroups: { type: Object, required: true },
  primaryFilters: { type: Array, required: true },
  secondaryFilters: { type: Array, required: true },
  moreOpen: { type: Boolean, default: false },
  openPop: { type: String, default: '' },
  hasActiveFilter: { type: Boolean, default: false },
  activeFieldCount: { type: Number, default: 0 },
  appliedTags: { type: Array, default: () => [] },
  sortOptions: { type: Array, default: () => [] },
  sortBy: { type: String, default: 'default' },
  sheetOpen: { type: Boolean, default: false },
})
const emit = defineEmits([
  'update:openPop',
  'update:moreOpen',
  'update:sortBy',
  'select-option',
  'clear-group',
  'toggle-hot',
  'reset',
  'remove-applied',
  'open-sheet',
])

const filterBarEl = ref(null)
const openFilterBtn = ref(null)
const popoverStyle = reactive({ left: '0px', width: '376px' })

function hasValue(key) {
  const value = props.filters[key]
  return value !== '' && value != null
}

function isSelected(key, value) {
  return String(props.filters[key] ?? '') === String(value)
}

function groupLabel(key) {
  const value = props.filters[key]
  if (value === '' || value == null) return '全部'
  const match = (props.groupOptions[key] || []).find((option) => String(option.value) === String(value))
  return match ? match.label : String(value)
}

function closePop() {
  if (props.openPop) emit('update:openPop', '')
}

function togglePop(key, event) {
  if (props.openPop === key) {
    closePop()
    return
  }
  const bar = filterBarEl.value
  const anchor = event?.currentTarget
  if (!bar || !anchor) return
  const barRect = bar.getBoundingClientRect()
  const anchorRect = anchor.getBoundingClientRect()
  const width = Math.min(376, Math.max(220, barRect.width - 16))
  const left = Math.max(8, Math.min(anchorRect.left - barRect.left, barRect.width - width - 8))
  popoverStyle.left = `${left}px`
  popoverStyle.width = `${width}px`
  emit('update:openPop', key)
}

function toggleMore() {
  if (props.openPop) emit('update:openPop', '')
  emit('update:moreOpen', !props.moreOpen)
}

function openSheet() {
  emit('open-sheet')
}

defineExpose({
  focusOpenFilter: () => openFilterBtn.value?.focus?.(),
})
</script>

<template>
  <div ref="filterBarEl" class="pv-filterbar">
    <span class="pv-filterbar__lead">
      <SlidersHorizontal :size="15" :stroke-width="1.9" aria-hidden="true" />
      筛选
    </span>
    <div class="pv-filterbar__row">
      <button
        v-for="key in primaryFilters"
        :key="key"
        type="button"
        class="pv-fgroup"
        :class="{ 'has-value': hasValue(key), 'is-open': openPop === key }"
        :aria-expanded="openPop === key"
        aria-haspopup="dialog"
        data-filter-trigger
        @click="togglePop(key, $event)"
      >
        <span class="pv-fgroup__icon"><component :is="filterGroups[key].icon" :size="16" :stroke-width="1.9" aria-hidden="true" /></span>
        <span class="pv-fgroup__text">
          <span class="pv-fgroup__label">{{ filterGroups[key].label }}</span>
          <span class="pv-fgroup__val">{{ groupLabel(key) }}</span>
        </span>
        <ChevronDown :size="14" class="pv-fgroup__chev" aria-hidden="true" />
      </button>
      <button type="button" class="pv-fgroup pv-filter-more" :aria-expanded="moreOpen" @click="toggleMore">
        <span>{{ moreOpen ? '收起筛选' : '更多筛选' }}</span>
        <span class="pv-filter-more__count">{{ secondaryFilters.length }}</span>
        <ChevronDown :size="14" class="pv-fgroup__chev pv-filter-more__chev" aria-hidden="true" />
      </button>
    </div>
    <div class="pv-filterbar__right">
      <button type="button" class="pv-hot" :aria-pressed="filters.hotPick" @click="$emit('toggle-hot')">
        <Sparkles :size="14" :stroke-width="1.9" aria-hidden="true" />热门精选
      </button>
      <button type="button" class="pv-reset" :disabled="!hasActiveFilter" @click="$emit('reset')">重置</button>
    </div>
    <div v-if="moreOpen" class="pv-filterbar__row pv-filterbar__row--more">
      <button
        v-for="key in secondaryFilters"
        :key="key"
        type="button"
        class="pv-fgroup"
        :class="{ 'has-value': hasValue(key), 'is-open': openPop === key }"
        :aria-expanded="openPop === key"
        aria-haspopup="dialog"
        data-filter-trigger
        @click="togglePop(key, $event)"
      >
        <span class="pv-fgroup__icon"><component :is="filterGroups[key].icon" :size="16" :stroke-width="1.9" aria-hidden="true" /></span>
        <span class="pv-fgroup__text">
          <span class="pv-fgroup__label">{{ filterGroups[key].label }}</span>
          <span class="pv-fgroup__val">{{ groupLabel(key) }}</span>
        </span>
        <ChevronDown :size="14" class="pv-fgroup__chev" aria-hidden="true" />
      </button>
    </div>

    <div
      v-if="openPop"
      class="pv-filter-pop"
      role="dialog"
      :aria-label="`${filterGroups[openPop].label}筛选`"
      :style="popoverStyle"
    >
      <div class="pv-filter-pop__head">
        <strong>{{ filterGroups[openPop].label }}</strong>
        <button type="button" class="pv-icon-btn" aria-label="关闭筛选" @click="closePop">
          <X :size="16" aria-hidden="true" />
        </button>
      </div>
      <div class="pv-filter-pop__opts">
        <button
          v-for="option in groupOptions[openPop]"
          :key="option.value"
          type="button"
          class="pv-fpop-option"
          :class="{ 'is-on': isSelected(openPop, option.value) }"
          :aria-pressed="isSelected(openPop, option.value)"
          @click="$emit('select-option', openPop, option.value)"
        >
          <span class="pv-fpop-option__name">{{ option.label }}</span>
          <span class="pv-fpop-option__count">{{ option.count }}</span>
          <Check v-if="isSelected(openPop, option.value)" :size="14" class="pv-fpop-option__check" aria-hidden="true" />
        </button>
      </div>
      <div class="pv-filter-pop__foot">
        <button type="button" class="pv-filter-pop__clear" @click="$emit('clear-group', openPop)">清空本组</button>
      </div>
    </div>
  </div>

  <div class="pv-mobile-tools">
    <button
      ref="openFilterBtn"
      type="button"
      class="pv-mbtn"
      :aria-expanded="sheetOpen"
      aria-controls="plaza-filter-sheet"
      @click="openSheet"
    >
      <SlidersHorizontal :size="15" :stroke-width="1.9" aria-hidden="true" />
      筛选
      <span v-if="activeFieldCount" class="pv-mbtn__count">{{ activeFieldCount }}</span>
    </button>
    <button type="button" class="pv-mbtn" :aria-pressed="filters.hotPick" @click="$emit('toggle-hot')">
      <Sparkles :size="14" :stroke-width="1.9" aria-hidden="true" />热门
    </button>
    <label class="pv-msort">
      <ArrowUpDown :size="14" :stroke-width="1.9" aria-hidden="true" />
      <select :value="sortBy" @change="$emit('update:sortBy', $event.target.value)" aria-label="排序方式">
        <option v-for="option in sortOptions" :key="option.value" :value="option.value">{{ option.label }}</option>
      </select>
    </label>
  </div>

  <div v-if="hasActiveFilter" class="pv-applied" aria-live="polite">
    <span class="pv-applied__label">已选条件</span>
    <button
      v-for="tag in appliedTags"
      :key="tag.key"
      type="button"
      class="pv-tag"
      :aria-label="`移除条件 ${tag.text}`"
      @click="$emit('remove-applied', tag.key)"
    >
      {{ tag.text }}
      <X :size="12" aria-hidden="true" />
    </button>
    <button type="button" class="pv-applied__clear" @click="$emit('reset')">清空全部</button>
  </div>
</template>

<style scoped>
.pv-filterbar {
  position: relative;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 1px 2px;
  padding: 3px 6px 3px 8px;
  border: 1px solid rgba(214, 229, 246, 0.85);
  border-radius: 17px;
  background: rgba(255, 255, 255, 0.74);
  box-shadow: 0 8px 24px -18px rgba(17, 60, 122, 0.25);
}

.pv-filterbar__lead {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 34px;
  padding: 0 8px 0 4px;
  color: var(--zs-text-muted);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.pv-filterbar__row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0 2px;
  min-width: 0;
}

.pv-filterbar__row--more {
  flex-basis: 100%;
  margin-top: 1px;
  padding-top: 3px;
  border-top: 1px solid #eef1f5;
}

.pv-filterbar__right {
  display: flex;
  align-items: center;
  gap: 2px;
  margin-left: auto;
}

.pv-fgroup {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 41px;
  padding: 0 9px 0 4px;
  border: 0;
  border-radius: 12px;
  background: transparent;
  color: var(--zs-text-secondary);
  text-align: left;
  white-space: nowrap;
  cursor: pointer;
  transition: background 0.18s;
}

.pv-fgroup:hover,
.pv-fgroup.is-open {
  background: #eef6ff;
}

.pv-fgroup__icon {
  display: grid;
  place-items: center;
  flex: none;
  width: 28px;
  height: 28px;
  border-radius: 9px;
  background: #eaf3ff;
  color: #256de5;
  transition: background 0.18s, color 0.18s;
}

.pv-fgroup__text {
  display: flex;
  flex-direction: column;
  gap: 1px;
  line-height: 1.15;
}

.pv-fgroup__label {
  color: #4c6c8e;
  font-size: 12px;
  font-weight: 500;
}

.pv-fgroup__val {
  color: #173d6b;
  font-size: 13px;
  font-weight: 600;
}

.pv-fgroup.has-value .pv-fgroup__val {
  color: #0b4fe0;
}

.pv-fgroup.has-value .pv-fgroup__icon {
  background: #1f6bff;
  color: #ffffff;
}

.pv-fgroup__chev {
  flex: none;
  margin-left: 1px;
  color: #6a87a9;
}

.pv-fgroup.is-open .pv-fgroup__chev {
  transform: rotate(180deg);
}

.pv-filter-more {
  color: var(--zs-accent);
  font-size: 12.5px;
  font-weight: 600;
}

.pv-filter-more__count {
  display: inline-grid;
  place-items: center;
  min-width: 19px;
  height: 19px;
  padding: 0 5px;
  border-radius: 99px;
  background: #e4f0ff;
  color: #1e5dcb;
  font-size: 12px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.pv-filter-more__chev {
  margin-left: 2px;
}

.pv-hot {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 34px;
  padding: 0 9px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--zs-text-muted);
  font-size: 12.5px;
  font-weight: 500;
  white-space: nowrap;
  cursor: pointer;
}

.pv-hot:hover {
  background: #f3f6fa;
  color: var(--zs-text);
}

.pv-hot[aria-pressed="true"] {
  background: #eef4ff;
  color: var(--zs-accent);
}

.pv-reset {
  height: 32px;
  padding: 0 8px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--zs-text-muted);
  font-size: 12.5px;
  white-space: nowrap;
  cursor: pointer;
}

.pv-reset:hover:not(:disabled) {
  background: #f3f6fa;
  color: var(--zs-text);
}

.pv-reset:disabled {
  opacity: 0.45;
  cursor: default;
}

.pv-filter-pop {
  position: absolute;
  top: calc(100% + 6px);
  left: 0;
  z-index: 40;
  padding: 12px;
  border: 1px solid #dfe6ef;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 12px 28px rgba(15, 23, 42, 0.12);
}

.pv-filter-pop__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 6px;
}

.pv-filter-pop__head strong {
  color: var(--zs-text);
  font-size: 13.5px;
  font-weight: 700;
}

.pv-icon-btn {
  display: inline-grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--zs-text-muted);
  cursor: pointer;
}

.pv-icon-btn:hover {
  background: #f3f6fa;
  color: var(--zs-text);
}

.pv-filter-pop__opts {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 2px 4px;
  max-height: 300px;
  overflow: auto;
}

.pv-fpop-option {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  height: 36px;
  padding: 0 8px;
  border: 0;
  border-radius: 7px;
  background: transparent;
  color: var(--zs-text-secondary);
  font-size: 12.5px;
  text-align: left;
  cursor: pointer;
}

.pv-fpop-option:hover {
  background: #f5f7fa;
}

.pv-fpop-option.is-on {
  background: #eef4ff;
  color: var(--zs-accent);
  font-weight: 600;
}

.pv-fpop-option__name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pv-fpop-option__count {
  color: var(--zs-text-muted);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.pv-fpop-option.is-on .pv-fpop-option__count {
  color: var(--zs-accent);
}

.pv-fpop-option__check {
  flex: none;
  color: var(--zs-accent);
}

.pv-filter-pop__foot {
  display: flex;
  justify-content: flex-end;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid #eef1f5;
}

.pv-filter-pop__clear {
  padding: 2px 4px;
  border: 0;
  background: transparent;
  color: var(--zs-accent);
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
}

.pv-mobile-tools {
  display: none;
}

.pv-applied {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-top: 9px;
  color: var(--zs-text-muted);
  font-size: 12px;
}

.pv-applied__label {
  font-weight: 500;
}

.pv-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 26px;
  padding: 0 6px 0 8px;
  border: 1px solid #dce6f2;
  border-radius: 6px;
  background: #f8fafc;
  color: var(--zs-text-secondary);
  font-size: 12px;
  cursor: pointer;
}

.pv-tag:hover {
  border-color: #c6d7ed;
  color: var(--zs-text);
}

.pv-tag svg {
  color: var(--zs-text-muted);
}

.pv-applied__clear {
  padding: 2px 4px;
  border: 0;
  background: transparent;
  color: var(--zs-accent);
  font-size: 12px;
  cursor: pointer;
}

.pv-opt-count {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  font-variant-numeric: tabular-nums;
}

@media (max-width: 820px) {
  .pv-filterbar {
      display: none;
    }

  .pv-mobile-tools {
      display: flex;
      align-items: center;
      flex-wrap: wrap;
      gap: 8px;
      margin-bottom: 2px;
    }

  .pv-mbtn {
      display: inline-flex;
      align-items: center;
      gap: 5px;
      height: 36px;
      padding: 0 10px;
      border: 1px solid #d7e1ee;
      border-radius: 9px;
      background: #fff;
      color: var(--zs-text-secondary);
      font-size: 12.5px;
      font-weight: 600;
      white-space: nowrap;
      cursor: pointer;
    }

  .pv-mbtn[aria-pressed="true"] {
      border-color: var(--zs-accent);
      background: #eef4ff;
      color: var(--zs-accent-mid);
    }

  .pv-mbtn__count {
      display: inline-grid;
      place-items: center;
      min-width: 18px;
      height: 18px;
      padding: 0 5px;
      border-radius: 99px;
      background: var(--zs-accent);
      color: #fff;
      font-size: 11px;
      font-weight: 600;
      font-variant-numeric: tabular-nums;
    }

  .pv-msort {
      display: inline-flex;
      align-items: center;
      gap: 4px;
      margin-left: auto;
      color: var(--zs-text-muted);
    }

  .pv-msort select {
      max-width: 132px;
      height: 36px;
      padding: 0 6px;
      border: 1px solid #d7e1ee;
      border-radius: 9px;
      background: #fff;
      color: var(--zs-text-secondary);
      font-size: 16px;
      font-weight: 600;
    }

  .pv-applied {
      margin-top: 8px;
      gap: 5px;
    }
}

@media (max-width: 420px) {
  .pv-msort select {
      max-width: 112px;
    }
}

</style>
