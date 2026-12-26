<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { listAdminKeyOptions } from '../../api/model.js'
import AppIcon from '../AppIcon.vue'

/**
 * 调用流水页的 API Key 搜索选择器。
 * 选项来自 listAdminKeyOptions：显示标题 / 脱敏前缀 / 归属用户；选中后是可移除的 chip。
 * v-model 是 apiKeyId（空字符串表示未选）。
 */
const props = defineProps({
  modelValue: { type: [String, Number], default: '' },
  userId: { type: [String, Number], default: '' },
  placeholder: { type: String, default: '搜索 API Key 标题或前缀' },
  ariaLabel: { type: String, default: '按 API Key 筛选' },
  disabled: { type: Boolean, default: false },
})
const emit = defineEmits(['update:modelValue', 'change'])

const rootEl = ref(null)
const inputEl = ref(null)
const selected = ref(null)
const keyword = ref('')
const open = ref(false)
const loading = ref(false)
const options = ref([])
const activeIndex = ref(-1)

let alive = true
let timer = null
let searchSeq = 0
let ensureSeq = 0

function normId(raw) {
  const s = String(raw ?? '').trim()
  return /^\d+$/.test(s) && Number(s) > 0 ? String(Number(s)) : ''
}

function uidParam() {
  const u = normId(props.userId)
  return u || undefined
}

function emitChange() {
  const cur = selected.value
  emit('change', cur && !cur._unmatched ? cur : null)
}

async function fetchOptions(q) {
  const mySeq = ++searchSeq
  loading.value = true
  try {
    const params = { limit: 30 }
    const kw = String(q || '').trim()
    if (kw) params.q = kw
    const uid = uidParam()
    if (uid) params.userId = Number(uid)
    const list = await listAdminKeyOptions(params)
    if (mySeq !== searchSeq || !alive) return
    options.value = Array.isArray(list) ? list : []
    activeIndex.value = options.value.length ? 0 : -1
  } catch {
    if (mySeq !== searchSeq || !alive) return
    options.value = []
    activeIndex.value = -1
  } finally {
    if (mySeq === searchSeq && alive) loading.value = false
  }
}

/** URL 深链带 apiKeyId 时，补一次选项查询以展示真实标题 / 前缀 / 归属用户。 */
async function ensureSelected() {
  const id = normId(props.modelValue)
  if (!id) {
    ensureSeq += 1
    if (selected.value) {
      selected.value = null
      emitChange()
    }
    return
  }
  if (selected.value && normId(selected.value.id) === id && !selected.value._loading) return

  const mySeq = ++ensureSeq
  selected.value = {
    id: Number(id),
    title: '',
    keyPrefix: '',
    nickname: '',
    userId: null,
    status: null,
    _unmatched: true,
    _loading: true,
  }
  try {
    const uid = uidParam()
    const params = { limit: 100 }
    if (uid) params.userId = Number(uid)
    let list = await listAdminKeyOptions(params)
    let hit = (Array.isArray(list) ? list : []).find((k) => normId(k.id) === id)
    if (!hit && uid) {
      // 已选 Key 可能不属于当前用户筛选：回到全局选项确认真实信息，仍如实显示未匹配。
      list = await listAdminKeyOptions({ limit: 100 })
      hit = (Array.isArray(list) ? list : []).find((k) => normId(k.id) === id)
    }
    if (!alive || mySeq !== ensureSeq || normId(props.modelValue) !== id) return
    selected.value = hit
      ? hit
      : {
          id: Number(id),
          title: '',
          keyPrefix: '',
          nickname: '',
          userId: null,
          status: null,
          _unmatched: true,
          _loading: false,
        }
  } catch {
    if (!alive || mySeq !== ensureSeq || normId(props.modelValue) !== id) return
    selected.value = {
      id: Number(id),
      title: '',
      keyPrefix: '',
      nickname: '',
      userId: null,
      status: null,
      _unmatched: true,
      _loading: false,
    }
  }
  if (mySeq === ensureSeq) emitChange()
}

function onInput() {
  open.value = true
  window.clearTimeout(timer)
  timer = window.setTimeout(() => {
    timer = null
    fetchOptions(keyword.value)
  }, 220)
}

function onFocus() {
  if (props.disabled || selected.value) return
  open.value = true
  if (!options.value.length && !loading.value) fetchOptions(keyword.value)
}

function choose(option) {
  if (!option) return
  selected.value = option
  keyword.value = ''
  options.value = []
  open.value = false
  activeIndex.value = -1
  emit('update:modelValue', String(option.id))
  emitChange()
}

function clear() {
  window.clearTimeout(timer)
  timer = null
  selected.value = null
  keyword.value = ''
  options.value = []
  activeIndex.value = -1
  open.value = false
  emit('update:modelValue', '')
  emitChange()
  nextTick(() => {
    inputEl.value?.focus()
    open.value = true
    fetchOptions('')
  })
}

function moveActive(step) {
  if (!options.value.length) return
  activeIndex.value = (activeIndex.value + step + options.value.length) % options.value.length
}

function onKeydown(event) {
  if (event.key === 'Escape') {
    open.value = false
    return
  }
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    if (!open.value) {
      open.value = true
      if (!options.value.length) fetchOptions(keyword.value)
    } else {
      moveActive(1)
    }
    return
  }
  if (event.key === 'ArrowUp') {
    event.preventDefault()
    moveActive(-1)
    return
  }
  if (event.key === 'Enter') {
    event.preventDefault()
    if (open.value && options.value.length) {
      choose(options.value[activeIndex.value] || options.value[0])
    } else if (keyword.value.trim()) {
      fetchOptions(keyword.value)
    }
  }
}

function onDocMouseDown(event) {
  if (rootEl.value && !rootEl.value.contains(event.target)) open.value = false
}

watch(() => props.modelValue, ensureSelected, { immediate: true })
watch(
  () => props.userId,
  () => {
    options.value = []
    if (open.value) fetchOptions(keyword.value)
  },
)

onMounted(() => document.addEventListener('mousedown', onDocMouseDown))
onBeforeUnmount(() => {
  alive = false
  ensureSeq += 1
  searchSeq += 1
  window.clearTimeout(timer)
  document.removeEventListener('mousedown', onDocMouseDown)
})
</script>

<template>
  <div ref="rootEl" class="key-picker" :class="{ 'is-open': open, 'is-disabled': disabled }">
    <div v-if="selected" class="key-picker__chip">
      <span class="key-picker__chip-icon" aria-hidden="true"><AppIcon name="key" :size="14" /></span>
      <span class="key-picker__chip-copy">
        <b class="key-picker__chip-name">{{ selected.title || (selected._loading ? 'API Key' : '未命名 Key') }}</b>
        <span class="key-picker__chip-meta">
          <template v-if="selected.keyPrefix"><span class="mono">{{ selected.keyPrefix }}…</span> · </template>
          <template v-else-if="selected._loading">加载中…</template>
          <template v-else>Key #{{ selected.id }} · </template>
          <template v-if="selected._unmatched && !selected._loading">未匹配</template>
          <template v-else-if="selected.userId != null">{{ selected.nickname || '未设昵称' }} #{{ selected.userId }}</template>
          <template v-if="selected.status === 0"> · 停用</template>
        </span>
      </span>
      <button
        type="button"
        class="key-picker__remove"
        :disabled="disabled"
        :aria-label="`清除 API Key 筛选`"
        title="清除 API Key 筛选"
        @click="clear"
      >
        <AppIcon name="x" :size="13" />
      </button>
    </div>

    <div v-else class="key-picker__field">
      <span class="key-picker__search" aria-hidden="true"><AppIcon name="key" :size="14" /></span>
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
        @input="onInput"
        @keydown="onKeydown"
      >
      <span v-if="loading" class="key-picker__spinner" aria-hidden="true" />
    </div>

    <div v-if="open && !selected && !disabled" class="key-picker__menu" role="listbox" :aria-label="ariaLabel">
      <div v-if="loading && !options.length" class="key-picker__empty">搜索中…</div>
      <template v-else>
        <button
          v-for="(item, index) in options"
          :key="item.id"
          type="button"
          class="key-picker__option"
          :class="{ 'is-active': index === activeIndex }"
          role="option"
          :aria-selected="index === activeIndex"
          @mousedown.prevent="choose(item)"
          @mouseenter="activeIndex = index"
        >
          <span class="key-picker__option-icon" aria-hidden="true"><AppIcon name="key" :size="14" /></span>
          <span class="key-picker__option-main">
            <b>{{ item.title || '未命名 Key' }}</b>
            <span>
              <span class="mono">{{ item.keyPrefix || '—' }}…</span>
              · {{ item.nickname || '未设昵称' }} #{{ item.userId }}
              <template v-if="item.status === 0"> · 停用</template>
            </span>
          </span>
        </button>
        <div v-if="!loading && !options.length" class="key-picker__empty">
          {{ keyword.trim() ? '没有匹配的 API Key' : '暂无可选 API Key' }}
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
.key-picker {
  position: relative;
  width: 236px;
  max-width: 100%;
  min-width: 0;
}
.key-picker.is-disabled {
  opacity: 0.65;
  pointer-events: none;
}
.key-picker__field {
  display: flex;
  align-items: center;
  height: 32px;
  border: 1px solid #cfdded;
  border-radius: var(--zs-radius);
  background: #fff;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}
.key-picker.is-open .key-picker__field,
.key-picker__field:focus-within {
  border-color: var(--zs-accent);
  box-shadow: 0 0 0 3px rgba(29, 99, 255, 0.1);
}
.key-picker__search {
  display: grid;
  place-items: center;
  width: 31px;
  height: 100%;
  flex: none;
  color: #6884a2;
}
.key-picker__field input {
  flex: 1;
  min-width: 0;
  height: 30px;
  padding: 0 9px 0 0;
  border: 0;
  outline: 0;
  background: transparent;
  color: var(--zs-text);
  font-size: 12.5px;
}
.key-picker__field input::placeholder {
  color: #58718d;
}
.key-picker__spinner {
  flex: none;
  width: 13px;
  height: 13px;
  margin-right: 9px;
  border: 2px solid #c8dbf4;
  border-top-color: var(--zs-accent);
  border-radius: 50%;
  animation: keyPickerSpin 0.8s linear infinite;
}
@keyframes keyPickerSpin {
  to { transform: rotate(360deg); }
}
.key-picker__chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  max-width: 100%;
  min-height: 32px;
  padding: 2px 3px 2px 6px;
  border: 1px solid #bdd5f2;
  border-radius: var(--zs-radius);
  background: #f1f7ff;
}
.key-picker__chip-icon {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  flex: none;
  border-radius: 7px;
  background: #e1eefc;
  color: #245b9f;
}
.key-picker__chip-copy {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
}
.key-picker__chip-name {
  overflow: hidden;
  max-width: 158px;
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.35;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.key-picker__chip-meta {
  overflow: hidden;
  max-width: 176px;
  color: var(--zs-text-muted);
  font-family: var(--zs-font-num);
  font-size: 11px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.key-picker__remove {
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
.key-picker__remove:hover {
  background: #dceafa;
  color: var(--zs-ink);
}
.key-picker__menu {
  position: absolute;
  top: calc(100% + 5px);
  left: 0;
  z-index: 60;
  width: min(330px, calc(100vw - 100px));
  min-width: 100%;
  max-height: 312px;
  overflow-y: auto;
  padding: 5px;
  border: 1px solid #cbdced;
  border-radius: 10px;
  background: #fff;
  box-shadow: 0 16px 34px -18px rgba(8, 32, 70, 0.32);
}
.key-picker__option {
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
.key-picker__option:hover,
.key-picker__option.is-active {
  background: #edf5ff;
}
.key-picker__option-icon {
  display: grid;
  place-items: center;
  flex: none;
  width: 26px;
  height: 26px;
  border-radius: 7px;
  background: #edf4fc;
  color: #3f6ea8;
}
.key-picker__option-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
}
.key-picker__option-main b {
  overflow: hidden;
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.key-picker__option-main > span {
  overflow: hidden;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.5;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.key-picker__option-main > span .mono {
  font-size: 11px;
}
.key-picker__empty {
  padding: 12px 8px;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.6;
  text-align: center;
}
@media (max-width: 760px) {
  .key-picker { width: min(236px, 100%); }
}
@media (prefers-reduced-motion: reduce) {
  .key-picker__spinner { animation: none; }
}
</style>
