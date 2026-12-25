<script setup>
import { computed, nextTick, onUnmounted, ref, watch } from 'vue'
import { Check, TriangleAlert, X } from 'lucide-vue-next'
import ModelLogo from '../../plaza/components/ModelLogo.vue'
import { modelMetaLine, modelTags, modelName, priceLine } from '../chat-helpers.js'

const props = defineProps({
  open: { type: Boolean, default: false },
  models: { type: Array, default: () => [] },
  current: { type: Object, default: null },
  hasActiveSession: { type: Boolean, default: false },
  activeModelName: { type: String, default: '' },
  loading: { type: Boolean, default: false },
  error: { type: String, default: '' },
})
const emit = defineEmits(['close', 'select'])

const popEl = ref(null)
const listEl = ref(null)
const popStyle = ref(null)
const useSheet = ref(false)

const hintModelName = computed(() => props.activeModelName || (props.hasActiveSession ? '此模型' : ''))

function isMobileSheet() {
  return window.matchMedia('(max-width: 760px)').matches
}

function placePop() {
  if (!props.open) return
  const anchor = document.querySelector('.wb-chat .composer__tool--model')
  if (isMobileSheet()) {
    useSheet.value = true
    popStyle.value = null
    document.documentElement.classList.remove('wb-chat-model-anchored')
    return
  }
  useSheet.value = false
  if (!anchor) {
    popStyle.value = null
    return
  }

  const r = anchor.getBoundingClientRect()
  // 与按钮左缘对齐，宽度至少盖住按钮，并略宽便于列表阅读
  const width = Math.min(
    Math.max(320, Math.ceil(r.width) + 8, 360),
    window.innerWidth - 24
  )
  let left = r.left
  if (left + width > window.innerWidth - 12) left = window.innerWidth - 12 - width
  if (left < 12) left = 12

  // 贴住按钮顶边（重叠 1px），视觉上连成一体
  const overlap = 1
  const spaceAbove = Math.max(200, r.top - 10)
  const maxHeight = Math.min(spaceAbove, Math.floor(window.innerHeight * 0.68))

  popStyle.value = {
    left: `${Math.round(left)}px`,
    bottom: `${Math.round(window.innerHeight - r.top - overlap)}px`,
    width: `${Math.round(width)}px`,
    maxHeight: `${Math.round(maxHeight)}px`,
  }
  document.documentElement.classList.add('wb-chat-model-anchored')
}

function onViewportChange() {
  placePop()
}

watch(
  () => props.open,
  async (open) => {
    if (!open) {
      popStyle.value = null
      useSheet.value = false
      document.documentElement.classList.remove('wb-chat-model-anchored')
      window.removeEventListener('resize', onViewportChange)
      window.removeEventListener('scroll', onViewportChange, true)
      return
    }
    await nextTick()
    placePop()
    window.addEventListener('resize', onViewportChange)
    window.addEventListener('scroll', onViewportChange, true)
    await nextTick()
    const selected = listEl.value?.querySelector('[role="radio"][aria-checked="true"]')
    const first = listEl.value?.querySelector('[role="radio"]')
    const fallback = popEl.value?.querySelector('.icon-button')
    ;(selected || first || fallback)?.focus({ preventScroll: true })
  }
)

onUnmounted(() => {
  document.documentElement.classList.remove('wb-chat-model-anchored')
  window.removeEventListener('resize', onViewportChange)
  window.removeEventListener('scroll', onViewportChange, true)
})

function onOverlayDown(event) {
  if (event.target === event.currentTarget) emit('close')
}

function pick(model) {
  emit('select', model)
}
</script>

<template>
  <div
    v-if="open"
    class="overlay overlay--model"
    :class="{ 'is-sheet': useSheet, 'is-anchored': Boolean(popStyle) }"
    role="presentation"
    @mousedown="onOverlayDown"
  >
    <section
      id="wb-chat-model-picker"
      ref="popEl"
      class="model-pop"
      :class="{ 'is-anchored': Boolean(popStyle) }"
      :style="popStyle || undefined"
      role="listbox"
      aria-labelledby="wbChatModelTitle"
    >
      <header class="pop-head">
        <div class="pop-head__copy">
          <h2 id="wbChatModelTitle">选择模型</h2>
          <p class="pop-hint">
            <template v-if="hasActiveSession">
              切换后，之后的消息用新模型；当前：{{ hintModelName }}
            </template>
            <template v-else>发送第一条消息时创建会话</template>
          </p>
          <p v-if="error && models.length" class="pop-hint pop-hint__warn">模型列表刷新失败，显示上次获取的结果。</p>
        </div>
        <button type="button" class="icon-button" aria-label="关闭模型选择" @click="emit('close')">
          <X :size="18" :stroke-width="1.8" aria-hidden="true" />
        </button>
      </header>

      <div ref="listEl" class="model-pop__list" role="radiogroup" aria-label="可问答模型">
        <div v-if="loading && !models.length" class="model-empty">
          <div class="model-empty__icon" aria-hidden="true"><ModelLogo :model="{ displayName: '模型', modelCode: 'loading', category: 'TEXT', markLetter: '…' }" size="sm" /></div>
          <h3>正在加载可问答模型…</h3>
          <p>正在从模型目录读取当前已开放的模型。</p>
        </div>

        <div v-else-if="error && !models.length" class="model-empty" role="alert">
          <div class="model-empty__icon" aria-hidden="true"><TriangleAlert :size="20" :stroke-width="1.8" /></div>
          <h3>模型列表加载失败</h3>
          <p>{{ error }}</p>
        </div>

        <div v-else-if="!models.length" class="model-empty">
          <div class="model-empty__icon" aria-hidden="true"><ModelLogo :model="{ displayName: '模型', modelCode: 'empty', category: 'TEXT', markLetter: '?' }" size="sm" /></div>
          <h3>暂无可用的问答模型</h3>
          <p>当前模型目录还没有开放可问答的模型，请稍后再试。</p>
        </div>

        <template v-else>
          <button
            v-for="model in models"
            :key="model.id"
            type="button"
            class="model-option"
            :class="{ 'is-current': current && model.id === current.id }"
            :data-model-id="model.id"
            :data-model-code="model.modelCode"
            role="radio"
            :aria-checked="current && model.id === current.id ? 'true' : 'false'"
            :title="`选择 ${modelName(model)}`"
            @click="pick(model)"
          >
            <ModelLogo :model="model" size="md" />
            <span class="model-option__copy">
              <span class="model-option__name">{{ modelName(model) }}</span>
              <span class="model-option__meta">{{ modelMetaLine(model) }}<br>{{ priceLine(model) }}</span>
              <span class="model-option__tags">
                <span v-for="tag in modelTags(model)" :key="tag" class="model-option__tag">{{ tag }}</span>
              </span>
            </span>
            <span class="model-option__check" aria-hidden="true">
              <Check :size="17" :stroke-width="2" />
            </span>
          </button>
        </template>
      </div>

      <footer class="model-pop__foot">
        <span>共 {{ models.length }} 个可问答模型</span>
        <span>{{ hasActiveSession ? '对本会话之后的消息生效' : '发送后创建会话' }}</span>
      </footer>
    </section>
  </div>
</template>
