<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { ArrowUp, ChevronDown, LoaderCircle, Paperclip } from 'lucide-vue-next'
import ModelLogo from '../../plaza/components/ModelLogo.vue'
import ChatAttachment from './ChatAttachment.vue'
import { modelName } from '../chat-helpers.js'

const props = defineProps({
  model: { type: Object, default: null },
  draft: { type: String, default: '' },
  streaming: { type: Boolean, default: false },
  canSend: { type: Boolean, default: false },
  inputDisabled: { type: Boolean, default: false },
  modelsOpen: { type: Boolean, default: false },
  noModels: { type: Boolean, default: false },
  modelUnavailable: { type: Boolean, default: false },
  attachments: { type: Array, default: () => [] },
  uploading: { type: Number, default: 0 },
  canUpload: { type: Boolean, default: false },
  accept: { type: String, default: '' },
})
const emit = defineEmits(['update:draft', 'send', 'open-models', 'files', 'remove-attachment', 'notify'])

const textareaEl = ref(null)
const fileInputEl = ref(null)
const ID = 'wbChatInput'

const placeholderText = computed(() => {
  if (props.noModels) return '当前暂无可用的问答模型'
  if (props.modelUnavailable) return '当前模型已暂停网页问答'
  return '输入消息，描述你希望完成的任务…'
})

const inputAriaLabel = computed(() => {
  if (props.streaming) return '输入消息（正在生成上一条回答）'
  if (props.modelUnavailable) return '当前模型已暂停网页问答，无法输入消息'
  if (props.noModels) return '当前暂无可用的问答模型，无法输入消息'
  return '输入消息'
})

function autoGrow() {
  const el = textareaEl.value
  if (!el) return
  el.style.height = 'auto'
  const max = window.matchMedia('(max-width: 760px)').matches ? 120 : 168
  el.style.height = `${Math.max(26, Math.min(el.scrollHeight, max))}px`
}

function onInput(event) {
  emit('update:draft', event.target.value)
  autoGrow()
}

function onKeydown(event) {
  if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
    event.preventDefault()
    if (props.canSend) emit('send')
  }
}

function onSubmit() {
  if (props.canSend) emit('send')
}

const uploadTitle = computed(() => {
  if (props.noModels) return '当前暂无可用模型'
  if (props.modelUnavailable) return '当前模型已暂停网页问答'
  if (!props.canUpload) return '当前模型仅支持文本输入'
  return '上传图片或文件（单个不超过 10 MB，最多 4 个）'
})

function chooseFiles() {
  if (!props.canUpload) return
  const input = fileInputEl.value
  if (!input) return
  input.value = ''
  input.click()
}

function onFilesChange(event) {
  const files = Array.from(event.target.files || [])
  event.target.value = ''
  if (files.length) emit('files', files)
}

function focus() {
  const el = textareaEl.value
  if (!el) return
  el.focus()
  const length = el.value.length
  try { el.setSelectionRange(length, length) } catch { /* ignore */ }
}

watch(() => props.draft, () => { nextTick(autoGrow) })
onMounted(() => nextTick(autoGrow))
defineExpose({ focus })
</script>

<template>
  <div class="composer-wrap">
    <slot name="notice"></slot>
    <form class="composer" :class="{ 'is-disabled': inputDisabled }" autocomplete="off" novalidate @submit.prevent="onSubmit">
      <div v-if="attachments.length || uploading > 0" class="composer__attachments" aria-label="待发送附件">
        <ChatAttachment
          v-for="attachment in attachments"
          :key="attachment.id"
          :attachment="attachment"
          context="composer"
          removable
          @remove="emit('remove-attachment', $event)"
          @notify="emit('notify', $event)"
        />
        <span v-if="uploading > 0" class="composer__uploading" role="status">
          <LoaderCircle :size="14" :stroke-width="1.9" class="upload-spin" aria-hidden="true" />
          上传中{{ uploading > 1 ? `（${uploading}）` : '' }}…
        </span>
      </div>
      <label class="sr-only" :for="ID">输入消息</label>
      <textarea
        :id="ID"
        ref="textareaEl"
        class="composer__input"
        name="message"
        rows="1"
        maxlength="4000"
        :value="draft"
        :placeholder="placeholderText"
        :disabled="inputDisabled"
        :aria-label="inputAriaLabel"
        @input="onInput"
        @keydown="onKeydown"
      ></textarea>
      <div class="composer__meta">
        <button
          type="button"
          class="composer__tool composer__tool--model"
          :class="{ 'is-open': modelsOpen }"
          aria-haspopup="listbox"
          aria-controls="wb-chat-model-picker"
          :aria-expanded="modelsOpen"
          :title="model ? `当前模型 ${modelName(model)}，点击切换` : '选择模型'"
          @click="emit('open-models')"
        >
          <ModelLogo v-if="model" :model="model" size="xs" />
          <span>{{ modelName(model || null, '选择模型') }}</span>
          <ChevronDown :size="14" :stroke-width="1.8" aria-hidden="true" />
        </button>
        <input
          ref="fileInputEl"
          class="sr-only"
          type="file"
          multiple
          :accept="accept"
          tabindex="-1"
          aria-hidden="true"
          @change="onFilesChange"
        >
        <button
          type="button"
          class="composer__tool composer__tool--upload"
          :disabled="!canUpload || uploading > 0"
          :title="uploadTitle"
          :aria-label="uploadTitle"
          @click="chooseFiles"
        >
          <LoaderCircle v-if="uploading > 0" :size="15" :stroke-width="1.8" class="upload-spin" aria-hidden="true" />
          <Paperclip v-else :size="15" :stroke-width="1.8" aria-hidden="true" />
          <span>图片 / 文件</span>
        </button>
        <button type="submit" class="send-button" :disabled="!canSend">
          <span>发送</span>
          <ArrowUp :size="15" :stroke-width="1.8" aria-hidden="true" />
        </button>
      </div>
    </form>
  </div>
</template>
