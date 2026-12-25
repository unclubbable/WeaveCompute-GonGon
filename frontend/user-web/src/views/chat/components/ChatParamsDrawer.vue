<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { Info, RotateCcw, X } from 'lucide-vue-next'
import ModelLogo from '../../plaza/components/ModelLogo.vue'
import {
  DEFAULT_TEMPERATURE,
  formatCtx,
  modelName,
  modelPriceIn,
  modelPriceOut,
} from '../chat-helpers.js'

const props = defineProps({
  open: { type: Boolean, default: false },
  model: { type: Object, default: null },
  temperature: { type: Number, default: DEFAULT_TEMPERATURE },
  maxTokens: { type: [Number, String], default: '' },
})
const emit = defineEmits(['close', 'apply'])

const drawerEl = ref(null)
const draftTemp = ref(DEFAULT_TEMPERATURE)
const draftTokens = ref('')
const formError = ref('')

const temperatureLabel = computed(() => Number(draftTemp.value).toFixed(1))
const tokensHint = computed(() => (String(draftTokens.value).trim() === '' ? '默认' : '自定义'))

watch(
  () => props.open,
  async (open) => {
    if (!open) return
    draftTemp.value = Number(props.temperature)
    draftTokens.value = props.maxTokens === null || props.maxTokens === undefined ? '' : String(props.maxTokens)
    formError.value = ''
    await nextTick()
    drawerEl.value?.focus({ preventScroll: true })
  }
)

function resetDraft() {
  draftTemp.value = DEFAULT_TEMPERATURE
  draftTokens.value = ''
  formError.value = ''
}

function apply() {
  const raw = String(draftTokens.value ?? '').trim()
  if (raw !== '' && (!/^\d+$/.test(raw) || Number(raw) <= 0)) {
    formError.value = 'maxTokens 需要是正整数'
    return
  }
  const temp = Number(draftTemp.value)
  emit('apply', {
    temperature: Number.isFinite(temp) ? Math.min(2, Math.max(0, temp)) : DEFAULT_TEMPERATURE,
    maxTokens: raw === '' ? '' : Number(raw),
  })
}

function onOverlayDown(event) {
  if (event.target === event.currentTarget) emit('close')
}
</script>

<template>
  <div v-if="open" class="overlay overlay--drawer" role="presentation" @mousedown="onOverlayDown">
    <aside
      id="wb-chat-params-drawer"
      ref="drawerEl"
      class="params-drawer"
      role="dialog"
      aria-modal="true"
      aria-labelledby="wbChatParamsTitle"
      tabindex="-1"
    >
      <header class="params-drawer__head">
        <div>
          <h2 id="wbChatParamsTitle">对话参数</h2>
          <p>控制接下来发送的生成行为。</p>
        </div>
        <button type="button" class="icon-button" aria-label="关闭对话参数" @click="emit('close')">
          <X :size="18" :stroke-width="1.8" aria-hidden="true" />
        </button>
      </header>

      <form class="params-drawer__body" novalidate @submit.prevent="apply">
        <div class="params-model">
          <template v-if="model">
            <ModelLogo :model="model" size="md" />
            <span class="params-model__copy">
              <span class="params-model__name">{{ modelName(model) }}</span>
              <span class="params-model__meta">{{ formatCtx(model.ctxLength) }} 上下文 · {{ model.providerName || '—' }}</span>
            </span>
            <span class="params-model__price">输入 {{ modelPriceIn(model) }}/M<br>输出 {{ modelPriceOut(model) }}/M</span>
          </template>
          <span v-else class="params-model__meta">未选择模型</span>
        </div>

        <div class="params-field">
          <div class="params-field__head">
            <label class="params-field__label" for="wbChatTemperature">温度 temperature</label>
            <output class="params-field__value" for="wbChatTemperature">{{ temperatureLabel }}</output>
          </div>
          <div class="range-wrap">
            <input id="wbChatTemperature" v-model.number="draftTemp" class="range-input" type="range" min="0" max="2" step="0.1">
            <div class="range-scale" aria-hidden="true"><span>0</span><span>更稳定</span><span>更发散</span><span>2</span></div>
          </div>
          <p class="params-field__hint">越低越稳定，越高越发散。</p>
        </div>

        <div class="params-field">
          <div class="params-field__head">
            <label class="params-field__label" for="wbChatMaxTokens">最大输出 maxTokens</label>
            <span class="params-field__value">{{ tokensHint }}</span>
          </div>
          <div class="tokens-row">
            <input
              id="wbChatMaxTokens"
              v-model="draftTokens"
              class="tokens-input"
              type="number"
              min="1"
              max="200000"
              step="1"
              inputmode="numeric"
              placeholder="留空，由上游决定"
              aria-describedby="wbChatMaxTokensHelp"
              @input="formError = ''"
            >
            <span class="tokens-suffix">tokens</span>
          </div>
          <p id="wbChatMaxTokensHelp" class="params-field__hint">留空表示不限制，由上游默认策略决定。</p>
          <p v-if="formError" class="params-form-error" role="alert">{{ formError }}</p>
        </div>

        <div class="params-note">
          <Info :size="15" :stroke-width="1.8" aria-hidden="true" />
          <span>参数仅对之后的发送生效；当前模型与余额按实际用量扣费。</span>
        </div>

        <button type="submit" class="sr-only" tabindex="-1">应用参数</button>
      </form>

      <footer class="params-drawer__foot">
        <button type="button" class="button button--ghost" @click="resetDraft">
          <RotateCcw :size="15" :stroke-width="1.8" aria-hidden="true" />
          重置
        </button>
        <button type="button" class="button button--primary" @click="apply">应用参数</button>
      </footer>
    </aside>
  </div>
</template>
