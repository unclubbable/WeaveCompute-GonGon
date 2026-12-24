<script setup>
import { nextTick, reactive, ref, watch } from 'vue'
import { ChevronDown, X } from 'lucide-vue-next'

const props = defineProps({
  open: { type: Boolean, default: false },
  filters: { type: Object, required: true },
  groupOptions: { type: Object, required: true },
  filterGroups: { type: Object, required: true },
  filterKeys: { type: Array, required: true },
  resultCount: { type: Number, default: 0 },
})
defineEmits(['close', 'reset', 'select-option'])

const sheetOpen = reactive({
  series: true,
  inputModality: false,
  ctxMin: false,
  priceInMax: false,
  outputModality: false,
  scene: false,
  supportParam: false,
  providerId: false,
})
const closeBtn = ref(null)

watch(
  () => props.open,
  async (isOpen) => {
    if (!isOpen) return
    await nextTick()
    closeBtn.value?.focus?.()
  },
)

function toggleSheetGroup(key) {
  sheetOpen[key] = !sheetOpen[key]
}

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
</script>

<template>
  <div
    v-if="open"
    class="pv-sheet-bg"
    aria-hidden="true"
    @click="$emit('close')"
  />
  <section
    v-if="open"
    id="plaza-filter-sheet"
    class="pv-sheet"
    role="dialog"
    aria-modal="true"
    aria-labelledby="plaza-filter-sheet-title"
  >
    <header class="pv-sheet__head">
      <div class="pv-sheet__handle" aria-hidden="true" />
      <div class="pv-sheet__title-row">
        <strong id="plaza-filter-sheet-title">筛选模型</strong>
        <button ref="closeBtn" type="button" class="pv-icon-btn" aria-label="关闭筛选" @click="$emit('close')">
          <X :size="18" aria-hidden="true" />
        </button>
      </div>
    </header>
    <div class="pv-sheet__body">
      <section v-for="key in filterKeys" :key="key" class="pv-sheet-group">
        <button
          type="button"
          class="pv-sheet-group__head"
          :aria-expanded="sheetOpen[key]"
          @click="toggleSheetGroup(key)"
        >
          <span class="pv-sheet-group__icon">
            <component :is="filterGroups[key].icon" :size="16" :stroke-width="1.9" aria-hidden="true" />
          </span>
          <span class="pv-sheet-group__name">{{ filterGroups[key].label }}</span>
          <span v-if="hasValue(key)" class="pv-sheet-group__picked">{{ groupLabel(key) }}</span>
          <ChevronDown :size="16" class="pv-sheet-group__chev" :class="{ 'is-open': sheetOpen[key] }" aria-hidden="true" />
        </button>
        <div v-if="sheetOpen[key]" class="pv-sheet-group__opts">
          <button
            v-for="option in groupOptions[key]"
            :key="option.value"
            type="button"
            class="pv-sheet-opt"
            :class="{ 'is-on': isSelected(key, option.value) }"
            :aria-pressed="isSelected(key, option.value)"
            @click="$emit('select-option', key, option.value)"
          >
            <span>{{ option.label }}</span>
            <span class="pv-opt-count">{{ option.count }}</span>
          </button>
        </div>
      </section>
    </div>
    <footer class="pv-sheet__foot">
      <button type="button" class="pv-btn pv-btn--ghost" @click="$emit('reset')">重置</button>
      <button type="button" class="pv-btn pv-btn--primary" @click="$emit('close')">查看 {{ resultCount }} 个模型</button>
    </footer>
  </section>
</template>

<style scoped>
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

.pv-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 38px;
  padding: 0 14px;
  border: 1px solid transparent;
  border-radius: 9px;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
}

.pv-btn--primary {
  background: var(--zs-accent);
  color: #fff;
}

.pv-btn--primary:hover {
  background: var(--zs-accent-mid);
}

.pv-btn--ghost {
  border-color: #d7e0ec;
  background: #fff;
  color: var(--zs-text-secondary);
}

.pv-btn--ghost:hover {
  border-color: #b7c8dc;
  color: var(--zs-text);
}

.pv-sheet-bg {
  position: fixed;
  inset: 0;
  z-index: 100;
  background: rgba(15, 23, 42, 0.42);
}

.pv-sheet {
  position: fixed;
  right: 0;
  bottom: 0;
  left: 0;
  z-index: 110;
  display: flex;
  flex-direction: column;
  max-height: 88vh;
  border-radius: 16px 16px 0 0;
  background: #fff;
  box-shadow: 0 -8px 30px rgba(15, 23, 42, 0.15);
}

.pv-sheet__head {
  flex: none;
  padding: 10px 16px;
  border-bottom: 1px solid #edf1f5;
}

.pv-sheet__handle {
  width: 32px;
  height: 4px;
  margin: 0 auto 10px;
  border-radius: 99px;
  background: #d5deea;
}

.pv-sheet__title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.pv-sheet__title-row strong {
  color: var(--zs-text);
  font-size: 15px;
  font-weight: 700;
}

.pv-sheet__body {
  flex: 1;
  min-height: 0;
  padding: 0 16px 8px;
  overflow-y: auto;
  -webkit-overflow-scrolling: touch;
}

.pv-sheet-group {
  border-bottom: 1px solid #eef1f5;
}

.pv-sheet-group__head {
  display: flex;
  align-items: center;
  gap: 7px;
  width: 100%;
  padding: 11px 0;
  border: 0;
  background: transparent;
  color: var(--zs-text-secondary);
  text-align: left;
  cursor: pointer;
}

.pv-sheet-group__icon {
  display: inline-flex;
  color: var(--zs-text-muted);
}

.pv-sheet-group__name {
  color: var(--zs-text);
  font-size: 13.5px;
  font-weight: 600;
}

.pv-sheet-group__picked {
  max-width: 110px;
  margin-left: 2px;
  overflow: hidden;
  color: var(--zs-accent);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pv-sheet-group__chev {
  margin-left: auto;
  color: #8b9bb0;
  flex: none;
}

.pv-sheet-group__chev.is-open {
  transform: rotate(180deg);
}

.pv-sheet-group__opts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 0 0 12px 23px;
}

.pv-sheet-opt {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-height: 34px;
  padding: 0 10px;
  border: 1px solid #dce5f0;
  border-radius: 8px;
  background: #fff;
  color: var(--zs-text-secondary);
  font-size: 12.5px;
  cursor: pointer;
}

.pv-sheet-opt.is-on {
  border-color: var(--zs-accent);
  background: #eef4ff;
  color: var(--zs-accent-mid);
  font-weight: 600;
}

.pv-sheet-opt.is-on .pv-opt-count {
  color: var(--zs-accent);
}

.pv-sheet__foot {
  display: flex;
  flex: none;
  gap: 10px;
  padding: 10px 16px calc(10px + env(safe-area-inset-bottom));
  border-top: 1px solid #edf1f5;
  background: #fff;
}

.pv-sheet__foot .pv-btn {
  flex: 1;
  height: 40px;
}

</style>
