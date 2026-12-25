<script setup>
import { computed } from 'vue'
import { ArrowRight, ChevronDown, SquarePen } from 'lucide-vue-next'
import ModelLogo from '../../plaza/components/ModelLogo.vue'
import ChatMessage from './ChatMessage.vue'
import { CHAT_SAMPLE_PROMPTS, formatCtx, messageModel, modelMetaLine, modelName } from '../chat-helpers.js'

const props = defineProps({
  messages: { type: Array, default: () => [] },
  models: { type: Array, default: () => [] },
  streaming: { type: Boolean, default: false },
  streamBuf: { type: String, default: '' },
  loading: { type: Boolean, default: false },
  model: { type: Object, default: null },
  noModels: { type: Boolean, default: false },
  modelUnavailable: { type: Boolean, default: false },
  modelsLoading: { type: Boolean, default: false },
  modelsError: { type: String, default: '' },
})
const emit = defineEmits(['copy', 'notify', 'pick-example', 'open-models', 'new-chat'])

const examples = CHAT_SAMPLE_PROMPTS
const streamMessage = computed(() => ({
  id: 'wb-chat-streaming',
  role: 'assistant',
  content: props.streamBuf || '',
  streaming: true,
  modelCatalogId: props.model?.id ?? null,
  modelCode: props.model?.modelCode || '',
  createdAt: '',
}))

function resolveMessageModel(message) {
  return messageModel(message, props.models) || props.model
}
</script>

<template>
  <template v-if="loading">
    <div class="skeleton-thread" aria-label="正在加载历史消息">
      <div class="skeleton-line"></div>
      <div class="skeleton-line"></div>
      <div class="skeleton-line"></div>
      <div class="skeleton-line"></div>
      <div class="skeleton-line"></div>
    </div>
    <p class="loading-note">正在加载历史消息…</p>
  </template>

  <template v-else-if="!messages.length">
    <section v-if="modelUnavailable" class="empty-state empty-state--blank" aria-label="模型已暂停网页问答">
      <div class="empty-state__logo-wrap">
        <ModelLogo v-if="model" :model="model" size="lg" class="empty-state__logo" />
      </div>
      <h2>这个模型已暂停网页问答</h2>
      <p class="empty-state__lead">请切换到其他可用模型后再发送。</p>
      <button type="button" class="button button--primary" style="margin-top: 18px" @click="emit('open-models')">
        <SquarePen :size="16" :stroke-width="1.8" aria-hidden="true" />
        切换模型
      </button>
    </section>

    <section v-else-if="noModels" class="empty-state empty-state--blank" aria-label="暂无可用模型">
      <h2>暂无可用的问答模型</h2>
      <p class="empty-state__lead">当前模型目录还没有开放可问答的模型，请稍后再试。</p>
    </section>

    <section v-else-if="modelsLoading && !model" class="empty-state empty-state--blank" aria-label="正在加载模型">
      <h2>正在加载模型…</h2>
    </section>

    <section v-else-if="modelsError && !model" class="empty-state empty-state--blank" aria-label="模型列表暂时不可用">
      <h2>模型列表暂时不可用</h2>
      <p class="empty-state__lead">{{ modelsError }}</p>
    </section>

    <section v-else-if="!model" class="empty-state empty-state--blank" aria-label="先选择模型">
      <h2>先选择一个模型</h2>
      <p class="empty-state__lead">选择可用的模型后开始新对话。</p>
    </section>

    <section v-else class="empty-state" aria-label="开始新对话">
      <div class="empty-state__logo-wrap">
        <ModelLogo :model="model" size="lg" class="empty-state__logo" />
      </div>
      <p class="empty-state__kicker">模型体验</p>
      <h2>从一个问题开始</h2>
      <p class="empty-state__lead">当前模型 {{ modelName(model) }}，{{ formatCtx(model.ctxLength) }} 上下文。输入问题即可开始对话。</p>
      <button
        type="button"
        class="empty-state__model"
        aria-haspopup="dialog"
        :aria-label="`当前模型 ${modelName(model)}，点击切换模型`"
        @click="emit('open-models')"
      >
        <ModelLogo :model="model" size="sm" />
        <span class="empty-state__model-copy">
          <span class="empty-state__model-name">{{ modelName(model) }}</span>
          <span class="empty-state__model-meta">{{ modelMetaLine(model) }}</span>
        </span>
        <ChevronDown :size="15" :stroke-width="1.8" aria-hidden="true" />
      </button>
      <div class="empty-state__examples">
        <p class="empty-state__examples-label">可以这样问</p>
        <div class="example-list">
          <button
            v-for="prompt in examples"
            :key="prompt"
            type="button"
            class="example-item"
            @click="emit('pick-example', prompt)"
          >
            <span>{{ prompt }}</span>
            <span class="example-arrow" aria-hidden="true"><ArrowRight :size="15" :stroke-width="1.8" /></span>
          </button>
        </div>
      </div>
    </section>
  </template>

  <template v-else>
    <ChatMessage
      v-for="(message, index) in messages"
      :key="message.id || `message-${index}`"
      :message="message"
      :model="resolveMessageModel(message)"
      @copy="emit('copy', $event)"
      @notify="emit('notify', $event)"
    />
    <ChatMessage
      v-if="streaming"
      :key="'streaming-message'"
      :message="streamMessage"
      :model="model"
      @copy="emit('copy', $event)"
      @notify="emit('notify', $event)"
    />
  </template>
</template>
