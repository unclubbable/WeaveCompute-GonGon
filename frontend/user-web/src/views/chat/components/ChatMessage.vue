<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { Copy, LoaderCircle } from 'lucide-vue-next'
import ModelLogo from '../../plaza/components/ModelLogo.vue'
import ChatAttachment from './ChatAttachment.vue'
import { mdToHtml } from '../chat-markdown.js'
import { formatMessageTime, modelName } from '../chat-helpers.js'

const props = defineProps({
  message: { type: Object, required: true },
  model: { type: Object, default: null },
})
const emit = defineEmits(['copy', 'notify'])

const mdEl = ref(null)
const isUser = computed(() => props.message.role === 'user')
const userAttachments = computed(() => (isUser.value && Array.isArray(props.message.attachments) ? props.message.attachments : []))
const html = computed(() => mdToHtml(props.message.content || ''))
const time = computed(() => formatMessageTime(props.message.createdAt))
const displayModel = computed(() => props.model || {
  displayName: props.message.modelName || '助手',
  modelCode: 'assistant',
  category: 'TEXT',
})

const usageLabel = computed(() => {
  if (props.message.streaming) return ''
  const parts = []
  if (props.message.tokenIn != null) parts.push(`输入 ${props.message.tokenIn}`)
  if (props.message.tokenOut != null) parts.push(`输出 ${props.message.tokenOut}`)
  return parts.length ? `${parts.join(' · ')} tokens` : ''
})

function decorateCaret() {
  const root = mdEl.value
  if (!root) return
  root.querySelectorAll('.stream-caret').forEach((el) => el.remove())
  if (!props.message.streaming) return
  const caret = document.createElement('span')
  caret.className = 'stream-caret'
  caret.setAttribute('aria-hidden', 'true')
  const blocks = root.children
  const last = blocks[blocks.length - 1]
  if (last) last.appendChild(caret)
  else root.appendChild(caret)
}

watch(
  () => [props.message.content, props.message.streaming],
  async () => {
    await nextTick()
    decorateCaret()
  },
  { immediate: true }
)

function onMdClick(event) {
  const target = event.target
  const btn = target && typeof target.closest === 'function' ? target.closest('[data-copy-code]') : null
  if (!btn) return
  const code = btn.closest('.codeblock')?.querySelector('pre code')?.textContent || ''
  emit('copy', code)
}

function copyUser() {
  emit('copy', props.message.content || '')
}

function copyAssistant() {
  emit('copy', props.message.content || '')
}
</script>

<template>
  <div v-if="isUser" class="message message--user">
    <div class="message__user-wrap">
      <div class="message__user-content">
        <div v-if="userAttachments.length" class="message__attachments" aria-label="附件">
          <ChatAttachment
            v-for="attachment in userAttachments"
            :key="attachment.id"
            :attachment="attachment"
            context="message"
            @notify="emit('notify', $event)"
          />
        </div>
        <div v-if="message.content" class="user-bubble">{{ message.content }}</div>
      </div>
      <button v-if="message.content" type="button" class="msg-action" aria-label="复制我的问题" title="复制" @click="copyUser">
        <Copy :size="14" :stroke-width="1.8" aria-hidden="true" />
      </button>
    </div>
  </div>

  <article v-else class="message message--assistant">
    <span class="message__assistant-avatar" aria-hidden="true">
      <ModelLogo :model="displayModel" size="sm" />
    </span>
    <div class="assistant-main">
      <div class="assistant-head">
        <span class="assistant-head__name">{{ modelName(displayModel, '助手') }}</span>
        <span v-if="time" class="assistant-head__time">{{ time }}</span>
        <span v-if="message.streaming" class="assistant-head__state">
          <LoaderCircle :size="13" :stroke-width="1.9" aria-hidden="true" />
          生成中
        </span>
      </div>
      <div class="assistant-body">
        <!-- Safe: html comes only from mdToHtml(), which HTML-escapes the source before formatting. -->
        <div ref="mdEl" class="md" @click="onMdClick" v-html="html"></div>
      </div>
      <div v-if="!message.streaming" class="assistant-actions">
        <template v-if="usageLabel">
          <span class="assistant-actions__usage">{{ usageLabel }}</span>
          <span class="assistant-actions__sep" aria-hidden="true"></span>
        </template>
        <button
          type="button"
          class="msg-action"
          aria-label="复制模型回答"
          title="复制回答"
          @click="copyAssistant"
        >
          <Copy :size="14" :stroke-width="1.8" aria-hidden="true" />
        </button>
      </div>
    </div>
  </article>
</template>
