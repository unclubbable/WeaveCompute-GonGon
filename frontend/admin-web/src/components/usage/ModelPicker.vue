<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import AppIcon from '../AppIcon.vue'
import ModelLogo from '../ModelLogo.vue'

/**
 * 调用流水页的模型选择器。
 * 目录由父页面加载（管理员 listCatalog，失败时 listPublicCatalog）；这里只负责本地搜索与选择。
 * modelValue 编码：id:<catalogId> 或 code:<modelCode>（深链 modelCode 预填）。
 */
const props = defineProps({
  modelValue: { type: [String, Number], default: '' },
  catalog: { type: Array, default: () => [] },
  catalogStatus: { type: String, default: 'loading' },
  placeholder: { type: String, default: '搜索模型名称或编码' },
  ariaLabel: { type: String, default: '按模型筛选' },
  disabled: { type: Boolean, default: false },
})
const emit = defineEmits(['update:modelValue', 'change'])

const rootEl = ref(null)
const inputEl = ref(null)
const keyword = ref('')
const open = ref(false)
const activeIndex = ref(0)

const parsed = computed(() => {
  const raw = String(props.modelValue ?? '')
  if (raw.startsWith('id:')) return { type: 'id', key: raw.slice(3) }
  if (raw.startsWith('code:')) return { type: 'code', key: raw.slice(5) }
  return null
})

const selectedModel = computed(() => {
  const p = parsed.value
  if (!p) return null
  const list = Array.isArray(props.catalog) ? props.catalog : []
  if (p.type === 'id') return list.find((m) => String(m.id) === p.key) || null
  return list.find((m) => String(m.modelCode) === p.key) || null
})

const unmatched = computed(() => !!parsed.value && !selectedModel.value)

const selectedLabel = computed(() => {
  const p = parsed.value
  if (!p) return ''
  if (selectedModel.value) {
    return selectedModel.value.displayName || selectedModel.value.modelCode || `模型 #${selectedModel.value.id}`
  }
  return p.type === 'id' ? `模型 #${p.key}` : p.key || '模型'
})

const selectedCode = computed(() => {
  if (selectedModel.value?.modelCode) return selectedModel.value.modelCode
  return parsed.value?.type === 'code' ? parsed.value.key : ''
})

function logoOf(model) {
  if (!model) return ''
  return model.logoUrl || model.providerLogo || ''
}

const filtered = computed(() => {
  const list = Array.isArray(props.catalog) ? props.catalog : []
  const kw = keyword.value.trim().toLowerCase()
  const matched = kw
    ? list.filter((m) =>
        [m.displayName, m.modelCode, m.providerName, m.series]
          .some((v) => String(v || '').toLowerCase().includes(kw)),
      )
    : list
  return matched.slice(0, 80)
})

const emptyText = computed(() => {
  if (props.catalogStatus === 'loading' && !props.catalog.length) return '模型目录加载中…'
  if (props.catalogStatus === 'error' && !props.catalog.length) return '模型目录未加载（无权限或接口失败）'
  if (keyword.value.trim()) return '没有匹配的模型'
  return '暂无可选模型'
})

const missingLabel = computed(() => {
  if (!unmatched.value) return ''
  if (props.catalogStatus === 'loading') return '目录加载中'
  if (props.catalogStatus === 'error') return '目录不可用'
  return '未匹配目录'
})

function toggleOpen() {
  if (props.disabled) return
  open.value = !open.value
  activeIndex.value = 0
}

function onFocus() {
  if (props.disabled) return
  open.value = true
}

function choose(model) {
  if (!model) return
  const p = model.id != null ? `id:${model.id}` : `code:${model.modelCode || ''}`
  keyword.value = ''
  open.value = false
  activeIndex.value = 0
  emit('update:modelValue', p)
  emit('change', model)
}

function clear() {
  keyword.value = ''
  open.value = false
  activeIndex.value = 0
  emit('update:modelValue', '')
  emit('change', null)
  nextTick(() => inputEl.value?.focus())
}

function moveActive(step) {
  if (!filtered.value.length) return
  activeIndex.value = (activeIndex.value + step + filtered.value.length) % filtered.value.length
}

function onKeydown(event) {
  if (event.key === 'Escape') {
    open.value = false
    return
  }
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    if (!open.value) open.value = true
    else moveActive(1)
    return
  }
  if (event.key === 'ArrowUp') {
    event.preventDefault()
    moveActive(-1)
    return
  }
  if (event.key === 'Enter') {
    event.preventDefault()
    if (open.value && filtered.value.length) choose(filtered.value[activeIndex.value] || filtered.value[0])
  }
}

function onDocMouseDown(event) {
  if (rootEl.value && !rootEl.value.contains(event.target)) open.value = false
}

watch(() => props.modelValue, () => {
  open.value = false
  keyword.value = ''
  activeIndex.value = 0
})

onMounted(() => document.addEventListener('mousedown', onDocMouseDown))
onBeforeUnmount(() => document.removeEventListener('mousedown', onDocMouseDown))
</script>

<template>
  <div
    ref="rootEl"
    class="model-picker"
    :class="{ 'is-open': open, 'is-disabled': disabled }"
  >
    <div v-if="parsed" class="model-picker__chip">
      <ModelLogo
        :src="logoOf(selectedModel)"
        :name="selectedLabel"
        :mark="selectedModel?.markLetter || ''"
        :code="selectedCode || selectedLabel"
        :category="selectedModel?.category || ''"
        :size="22"
      />
      <span class="model-picker__chip-copy">
        <b class="model-picker__chip-name">{{ selectedLabel }}</b>
        <span class="model-picker__chip-meta">
          <span v-if="selectedCode" class="mono">{{ selectedCode }}</span>
          <template v-if="missingLabel"> · {{ missingLabel }}</template>
          <template v-else-if="parsed.type === 'code'"> · 按模型编码筛选</template>
        </span>
      </span>
      <button
        type="button"
        class="model-picker__remove"
        :disabled="disabled"
        aria-label="清除模型筛选"
        title="清除模型筛选"
        @click="clear"
      >
        <AppIcon name="x" :size="13" />
      </button>
    </div>

    <div v-else class="model-picker__field">
      <span class="model-picker__search" aria-hidden="true"><AppIcon name="search" :size="14" /></span>
      <input
        ref="inputEl"
        v-model="keyword"
        type="text"
        :placeholder="placeholder"
        :aria-label="ariaLabel"
        :disabled="disabled"
        role="combobox"
        aria-autocomplete="list"
        :aria-expanded="open"
        autocomplete="off"
        @focus="onFocus"
        @input="open = true; activeIndex = 0"
        @keydown="onKeydown"
      >
      <button
        type="button"
        class="model-picker__chev"
        tabindex="-1"
        aria-label="展开或收起模型选项"
        @mousedown.prevent
        @click="toggleOpen"
      >
        <AppIcon name="chevronDown" :size="12" />
      </button>
    </div>

    <div v-if="open && !parsed && !disabled" class="model-picker__menu" role="listbox" :aria-label="ariaLabel">
      <template v-if="filtered.length">
        <button
          v-for="(m, index) in filtered"
          :key="m.id ?? m.modelCode"
          type="button"
          class="model-picker__option"
          :class="{ 'is-active': index === activeIndex }"
          role="option"
          :aria-selected="index === activeIndex"
          @mousedown.prevent="choose(m)"
          @mouseenter="activeIndex = index"
        >
          <ModelLogo
            :src="logoOf(m)"
            :name="m.displayName || m.modelCode || '模型'"
            :mark="m.markLetter || ''"
            :code="m.modelCode || ''"
            :category="m.category || ''"
            :size="26"
          />
          <span class="model-picker__option-main">
            <b>{{ m.displayName || m.modelCode || '未命名模型' }}</b>
            <span class="mono">{{ m.modelCode || '—' }}</span>
          </span>
          <span v-if="m.status === 0" class="model-picker__option-tag">下架</span>
        </button>
      </template>
      <div v-else class="model-picker__empty">{{ emptyText }}</div>
    </div>
  </div>
</template>

<style scoped>
.model-picker {
  position: relative;
  width: 236px;
  max-width: 100%;
  min-width: 0;
}
.model-picker.is-disabled {
  opacity: 0.65;
  pointer-events: none;
}
.model-picker__field {
  display: flex;
  align-items: center;
  height: 32px;
  border: 1px solid #cfdded;
  border-radius: var(--zs-radius);
  background: #fff;
  cursor: text;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}
.model-picker.is-open .model-picker__field,
.model-picker__field:focus-within {
  border-color: var(--zs-accent);
  box-shadow: 0 0 0 3px rgba(29, 99, 255, 0.1);
}
.model-picker__search {
  display: grid;
  place-items: center;
  width: 31px;
  height: 100%;
  flex: none;
  color: #6884a2;
}
.model-picker__chev {
  display: grid;
  place-items: center;
  width: 26px;
  height: 100%;
  flex: none;
  padding: 0;
  border: 0;
  background: transparent;
  color: #7b97b5;
  cursor: pointer;
}
.model-picker__field input {
  flex: 1;
  min-width: 0;
  height: 30px;
  padding: 0 2px;
  border: 0;
  outline: 0;
  background: transparent;
  color: var(--zs-text);
  font-size: 12.5px;
}
.model-picker__field input::placeholder {
  color: #58718d;
}
.model-picker__chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  max-width: 100%;
  min-height: 32px;
  padding: 2px 3px 2px 5px;
  border: 1px solid #bdd5f2;
  border-radius: var(--zs-radius);
  background: #f1f7ff;
}
.model-picker__chip-copy {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
}
.model-picker__chip-name {
  overflow: hidden;
  max-width: 160px;
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.35;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.model-picker__chip-meta {
  overflow: hidden;
  max-width: 176px;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.model-picker__remove {
  display: grid;
  place-items: center;
  flex: none;
  width: 24px;
  height: 24px;
  padding: 0;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #4f6c8a;
  cursor: pointer;
}
.model-picker__remove:hover {
  background: #dceafa;
  color: var(--zs-ink);
}
.model-picker__menu {
  position: absolute;
  top: calc(100% + 5px);
  left: 0;
  z-index: 60;
  width: min(330px, calc(100vw - 100px));
  min-width: 100%;
  max-height: 330px;
  overflow-y: auto;
  padding: 5px;
  border: 1px solid #cbdced;
  border-radius: 10px;
  background: #fff;
  box-shadow: 0 16px 34px -18px rgba(8, 32, 70, 0.32);
}
.model-picker__option {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 7px 8px;
  border: 0;
  border-radius: 7px;
  background: transparent;
  color: var(--zs-text);
  text-align: left;
  cursor: pointer;
}
.model-picker__option:hover,
.model-picker__option.is-active {
  background: #edf5ff;
}
.model-picker__option-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
}
.model-picker__option-main b {
  overflow: hidden;
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.model-picker__option-main > span {
  overflow: hidden;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.5;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.model-picker__option-tag {
  flex: none;
  color: var(--zs-text-muted);
  font-size: 11px;
}
.model-picker__empty {
  padding: 12px 8px;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.6;
  text-align: center;
}
@media (max-width: 760px) {
  .model-picker { width: min(236px, 100%); }
}
</style>
