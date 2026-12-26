<script setup>
import { computed, ref, watch } from 'vue'
import { BellRing, Info, RefreshCw } from 'lucide-vue-next'
import ConsoleDrawer from '../../console/components/ConsoleDrawer.vue'
import {
  fetchAlertThreshold,
  resetAlertThreshold,
  setAlertThreshold,
} from '../../../api/bill.js'
import { formatCents, yuanToCents } from '../../../utils/money.js'

const props = defineProps({
  open: { type: Boolean, default: false },
})
const emit = defineEmits(['close', 'updated'])

const loading = ref(false)
const error = ref('')
const data = ref(null)
const amount = ref('')
const saving = ref(false)
const resetting = ref(false)
const message = ref('')
const messageType = ref('ok')

const effectiveLabel = computed(() => (data.value ? formatCents(data.value.effectiveThresholdCents) : '—'))
const customLabel = computed(() => {
  if (!data.value?.usingCustom) return ''
  const cents = Number(data.value.customThresholdCents)
  return Number.isFinite(cents) ? formatCents(cents) : ''
})
const busy = computed(() => saving.value || resetting.value)

function fillAmount() {
  const source = data.value?.usingCustom
    ? data.value.customThresholdCents
    : data.value?.effectiveThresholdCents
  const cents = Number(source)
  amount.value = Number.isFinite(cents) ? (cents / 100).toFixed(2) : ''
}

async function load() {
  loading.value = true
  error.value = ''
  message.value = ''
  try {
    data.value = await fetchAlertThreshold()
    fillAmount()
  } catch (e) {
    error.value = e?.message || '阈值加载失败'
  } finally {
    loading.value = false
  }
}

async function save() {
  const cents = yuanToCents(amount.value)
  if (cents == null) {
    messageType.value = 'err'
    message.value = '请输入大于 0 的阈值金额（元）'
    return
  }
  saving.value = true
  message.value = ''
  try {
    data.value = await setAlertThreshold(cents)
    fillAmount()
    messageType.value = 'ok'
    message.value = `已保存，当前生效阈值 ${formatCents(data.value?.effectiveThresholdCents ?? cents)}`
    emit('updated')
  } catch (e) {
    messageType.value = 'err'
    message.value = e?.message || '保存失败'
  } finally {
    saving.value = false
  }
}

async function restore() {
  if (!window.confirm('恢复平台默认阈值后，将删除你的自设阈值，确认继续？')) return
  resetting.value = true
  message.value = ''
  try {
    data.value = await resetAlertThreshold()
    fillAmount()
    messageType.value = 'ok'
    message.value = `已恢复平台默认阈值 ${formatCents(data.value?.effectiveThresholdCents)}`
    emit('updated')
  } catch (e) {
    messageType.value = 'err'
    message.value = e?.message || '恢复默认失败'
  } finally {
    resetting.value = false
  }
}

watch(
  () => props.open,
  (open) => {
    if (open) load()
  },
  { immediate: true },
)
</script>

<template>
  <ConsoleDrawer
    :open="open"
    eyebrow="余额预警"
    title="预警阈值设置"
    size="sm"
    @close="emit('close')"
  >
    <div v-if="loading && !data" class="th__loading" aria-label="正在加载阈值">
      <span class="uc-skeleton uc-skeleton--block" />
      <span class="uc-skeleton uc-skeleton--text" style="width: 82%" />
      <span class="uc-skeleton uc-skeleton--text" style="width: 64%" />
      <span class="uc-skeleton uc-skeleton--block" style="height: 38px; margin-top: 10px" />
    </div>

    <div v-else-if="error && !data" class="uc-state uc-state--error uc-state--compact">
      <span class="uc-state__icon"><BellRing :size="20" /></span>
      <p class="uc-state__title">阈值加载失败</p>
      <p class="uc-state__desc">{{ error }}</p>
      <div class="uc-state__actions">
        <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="load">
          <RefreshCw :size="13" />
          重新加载
        </button>
      </div>
    </div>

    <template v-else-if="data">
      <div class="th__now">
        <span class="th__now-icon" aria-hidden="true"><BellRing :size="19" :stroke-width="1.8" /></span>
        <div class="th__now-copy">
          <span class="th__now-k">当前生效阈值</span>
          <strong class="th__now-v tabular">{{ effectiveLabel }}</strong>
          <span class="th__now-src">
            {{ data.usingCustom ? `自设阈值${customLabel ? ` ${customLabel}` : ''}` : '平台默认' }}
          </span>
        </div>
      </div>

      <p class="uc-help th__help">
        可用余额低于此阈值时，系统会生成一条余额预警。保存后立即生效，历史预警保留触发时的阈值快照。
      </p>

      <div class="uc-field th__field">
        <label class="uc-label" for="zs-threshold-amount">自设阈值（元）</label>
        <input
          id="zs-threshold-amount"
          v-model="amount"
          class="uc-input"
          type="number"
          inputmode="decimal"
          min="0.01"
          step="0.01"
          placeholder="例如 10.00"
          autocomplete="off"
          @keyup.enter="save"
        >
        <p class="uc-help">请输入大于 0 的金额，仅影响此后的余额预警判断。</p>
      </div>

      <p
        v-if="message"
        class="uc-notice th__message"
        :class="messageType === 'err' ? 'uc-notice--err' : 'uc-notice--ok'"
        role="status"
      >
        <Info :size="15" aria-hidden="true" />
        <span>{{ message }}</span>
      </p>

      <p class="th__policy">
        自设阈值会一直生效，直到你修改或恢复平台默认。恢复默认不会清空历史预警。
      </p>
    </template>

    <template #footer>
      <button
        type="button"
        class="uc-btn uc-btn--ghost uc-btn--sm"
        :disabled="busy || !data?.usingCustom"
        @click="restore"
      >
        {{ resetting ? '恢复中…' : '恢复平台默认' }}
      </button>
      <button
        type="button"
        class="uc-btn uc-btn--primary uc-btn--sm"
        :disabled="busy || !data"
        @click="save"
      >
        {{ saving ? '保存中…' : '保存阈值' }}
      </button>
    </template>
  </ConsoleDrawer>
</template>

<style scoped>
.th__loading {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.th__now {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 15px;
  border: 1px solid rgba(37, 99, 235, 0.12);
  border-radius: 14px;
  background:
    radial-gradient(90% 160% at 100% 0%, rgba(219, 234, 254, 0.7), transparent 64%),
    linear-gradient(180deg, #fbfdff 0%, #f5faff 100%);
}

.th__now-icon {
  display: grid;
  place-items: center;
  flex: none;
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: #e3efff;
  color: #2563eb;
}

.th__now-copy {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.th__now-k {
  color: #536b86;
  font-size: 11.5px;
  line-height: 1.4;
}

.th__now-v {
  color: #0c2b56;
  font-family: var(--zs-font-mono);
  font-size: 1.35rem;
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.3;
}

.th__now-src {
  color: #536b86;
  font-size: 11.5px;
  line-height: 1.4;
}

.th__help {
  margin: 14px 0 16px;
}

.th__field {
  margin-bottom: 14px;
}

.th__message {
  margin-bottom: 12px;
}

.th__policy {
  margin: 0;
  padding-top: 12px;
  border-top: 1px dashed rgba(15, 23, 42, 0.1);
  color: #5b7089;
  font-size: 11.5px;
  line-height: 1.65;
}
</style>
