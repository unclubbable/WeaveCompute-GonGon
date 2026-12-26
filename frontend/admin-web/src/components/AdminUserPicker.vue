<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { searchUserOptions } from '../api/user.js'
import AppIcon from './AppIcon.vue'

/**
 * 远程人员选择器：输入昵称 / 手机号 / 用户 ID 近似匹配，结果显示
 * 昵称 + ID + 手机号后四位；选中后变成可移除的人员 chip。v-model 是 userId
 * （空字符串表示未选）。
 */
const props = defineProps({
  modelValue: { type: [String, Number], default: '' },
  placeholder: { type: String, default: '搜索昵称 / 手机号 / 用户 ID' },
  disabled: { type: Boolean, default: false },
  ariaLabel: { type: String, default: '选择人员' },
  /** all | client | admin；列表页按自身范围传入，避免选中另一类人员后查不到 */
  kind: { type: String, default: 'all' },
})
const emit = defineEmits(['update:modelValue', 'change'])

const rootEl = ref(null)
const inputEl = ref(null)
const selected = ref(null)
const keyword = ref('')
const open = ref(false)
const loading = ref(false)
const results = ref([])
let searchTimer = null
let searchSeq = 0
let alive = true

function normalizedId(raw) {
  const s = String(raw ?? '').trim()
  return /^\d+$/.test(s) && Number(s) > 0 ? Number(s) : null
}

function makeUnmatched(id) {
  return { userId: id, nickname: `用户 #${id}`, phoneLast4: '', status: null, _unmatched: true }
}

async function ensureSelected() {
  const id = normalizedId(props.modelValue)
  if (id == null) {
    selected.value = null
    return
  }
  if (Number(selected.value?.userId) === id) return
  selected.value = { ...makeUnmatched(id), nickname: `用户 #${id}`, _loading: true }
  try {
    const rows = (await searchUserOptions(String(id), 10, props.kind)) || []
    if (!alive || normalizedId(props.modelValue) !== id) return
    const hit = rows.find((r) => Number(r.userId) === id)
    selected.value = hit || makeUnmatched(id)
  } catch {
    if (normalizedId(props.modelValue) === id) selected.value = makeUnmatched(id)
  }
}

async function search() {
  const q = keyword.value.trim()
  const seq = ++searchSeq
  if (!q) {
    results.value = []
    loading.value = false
    return
  }
  loading.value = true
  try {
    const rows = (await searchUserOptions(q, 20, props.kind)) || []
    if (seq !== searchSeq || !alive) return
    results.value = rows
  } catch {
    if (seq === searchSeq) results.value = []
  } finally {
    if (seq === searchSeq && alive) loading.value = false
  }
}

function onInput() {
  open.value = true
  window.clearTimeout(searchTimer)
  if (!keyword.value.trim()) {
    searchSeq += 1
    results.value = []
    loading.value = false
    return
  }
  searchTimer = window.setTimeout(search, 220)
}

function onFocus() {
  if (props.disabled) return
  open.value = true
  if (keyword.value.trim() && !results.value.length) search()
}

function choose(option) {
  if (!option) return
  selected.value = option
  keyword.value = ''
  results.value = []
  open.value = false
  emit('update:modelValue', Number(option.userId))
  emit('change', option)
}

function clear() {
  selected.value = null
  keyword.value = ''
  results.value = []
  open.value = false
  emit('update:modelValue', '')
  emit('change', null)
  nextTick(() => inputEl.value?.focus())
}

function onKeydown(event) {
  if (event.key === 'Escape') {
    open.value = false
    return
  }
  if (event.key === 'Enter') {
    event.preventDefault()
    if (open.value && results.value.length) choose(results.value[0])
    else if (keyword.value.trim()) search()
  }
}

function onDocMouseDown(event) {
  if (rootEl.value && !rootEl.value.contains(event.target)) open.value = false
}

function initialOf(option) {
  return String(option?.nickname || '用').trim().slice(0, 1) || '用'
}

watch(() => props.modelValue, ensureSelected, { immediate: true })

onMounted(() => document.addEventListener('mousedown', onDocMouseDown))
onBeforeUnmount(() => {
  alive = false
  window.clearTimeout(searchTimer)
  document.removeEventListener('mousedown', onDocMouseDown)
})
</script>

<template>
  <div ref="rootEl" class="user-picker" :class="{ 'is-open': open, 'is-disabled': disabled }">
    <div v-if="selected" class="user-picker__chip">
      <span class="user-picker__avatar" aria-hidden="true">{{ initialOf(selected) }}</span>
      <span class="user-picker__chip-copy">
        <b class="user-picker__chip-name">{{ selected.nickname }}</b>
        <span class="user-picker__chip-meta">
          ID {{ selected.userId }}<template v-if="selected.phoneLast4"> · 尾号 {{ selected.phoneLast4 }}</template>
          <template v-if="selected._unmatched"> · 未匹配</template>
        </span>
      </span>
      <button
        type="button"
        class="user-picker__remove"
        :disabled="disabled"
        :aria-label="`移除人员 ${selected.nickname}`"
        title="移除人员"
        @click="clear"
      >
        <AppIcon name="x" :size="13" />
      </button>
    </div>

    <div v-else class="user-picker__field">
      <span class="user-picker__search" aria-hidden="true"><AppIcon name="search" :size="14" /></span>
      <input
        ref="inputEl"
        v-model="keyword"
        type="text"
        :placeholder="placeholder"
        :aria-label="ariaLabel"
        :disabled="disabled"
        autocomplete="off"
        role="combobox"
        aria-autocomplete="list"
        :aria-expanded="open"
        @focus="onFocus"
        @input="onInput"
        @keydown="onKeydown"
      >
      <span v-if="loading" class="user-picker__spinner" aria-hidden="true" />
    </div>

    <div v-if="open && !selected && !disabled" class="user-picker__menu" role="listbox" :aria-label="ariaLabel">
      <div v-if="loading && !results.length" class="user-picker__empty">搜索中…</div>
      <button
        v-for="item in results"
        :key="item.userId"
        type="button"
        class="user-picker__option"
        role="option"
        @mousedown.prevent="choose(item)"
      >
        <span class="user-picker__avatar" aria-hidden="true">{{ initialOf(item) }}</span>
        <span class="user-picker__option-main">
          <b>{{ item.nickname || '未设昵称' }}</b>
          <span>ID {{ item.userId }} · 尾号 {{ item.phoneLast4 || '—' }}</span>
        </span>
        <span v-if="item.status === 0" class="user-picker__disabled-tag">停用</span>
      </button>
      <div v-if="!loading && keyword.trim() && !results.length" class="user-picker__empty">没有匹配的人员</div>
      <div v-if="!keyword.trim()" class="user-picker__empty">输入昵称、手机号或用户 ID 搜索</div>
    </div>
  </div>
</template>
