<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import QRCode from 'qrcode'
import {
  CheckCircle2,
  Info,
  QrCode,
  RefreshCw,
} from 'lucide-vue-next'
import {
  alipayLocalSimulate,
  alipayOrderStatus,
  alipayPrecreate,
} from '../../../api/bill.js'
import { formatCents, yuanToCents } from '../../../utils/money.js'
import AlipayIcon from '../../../components/AlipayIcon.vue'
import ConsoleDrawer from './ConsoleDrawer.vue'

const props = defineProps({
  open: { type: Boolean, default: false },
})

const emit = defineEmits(['close', 'paid'])

const STATUS_PENDING = 0
const STATUS_PAID = 1
const POLL_MS = 2500
const QUICK = ['10', '50', '100']
const isDev = import.meta.env.DEV

const step = ref('amount') // amount | pay | done
const yuan = ref('10')
const busy = ref(false)
const error = ref('')
const order = ref(null)
const qrDataUrl = ref('')
const simulateHidden = ref(false)
const pollHint = ref('')

let pollTimer = 0

const amountLabel = computed(() => {
  const cents = Number(order.value?.amountCents)
  return Number.isFinite(cents) ? formatCents(cents) : '—'
})

const canClose = computed(() => !busy.value)

function reset() {
  stopPoll()
  step.value = 'amount'
  yuan.value = '10'
  busy.value = false
  error.value = ''
  order.value = null
  qrDataUrl.value = ''
  simulateHidden.value = false
  pollHint.value = ''
}

function stopPoll() {
  window.clearInterval(pollTimer)
  pollTimer = 0
}

function startPoll() {
  stopPoll()
  pollTimer = window.setInterval(() => {
    void refreshStatus({ silent: true })
  }, POLL_MS)
}

watch(
  () => props.open,
  (open) => {
    if (open) reset()
    else {
      stopPoll()
      busy.value = false
    }
  },
)

onBeforeUnmount(stopPoll)

function requestClose() {
  if (!canClose.value) return
  emit('close')
}

async function onCreate() {
  const cents = yuanToCents(yuan.value)
  if (cents == null) {
    error.value = '请输入大于 0 的金额'
    return
  }
  busy.value = true
  error.value = ''
  try {
    const data = await alipayPrecreate(cents)
    if (!data?.qrCode || !data?.outTradeNo) {
      throw new Error('暂时无法发起支付')
    }
    qrDataUrl.value = await QRCode.toDataURL(String(data.qrCode), {
      errorCorrectionLevel: 'M',
      margin: 1,
      width: 220,
      color: { dark: '#0b2547', light: '#ffffff' },
    })
    order.value = data
    step.value = 'pay'
    pollHint.value = '请使用支付宝扫码'
    startPoll()
  } catch (e) {
    error.value = e?.message || '暂时无法发起支付'
  } finally {
    busy.value = false
  }
}

async function refreshStatus({ silent = false } = {}) {
  const outTradeNo = order.value?.outTradeNo
  if (!outTradeNo || busy.value) return
  if (!silent) {
    busy.value = true
    error.value = ''
  }
  try {
    const data = await alipayOrderStatus(outTradeNo)
    order.value = { ...order.value, ...data }
    const status = Number(data?.status)
    if (status === STATUS_PAID) {
      markPaid()
    } else if (!silent) {
      pollHint.value = status === STATUS_PENDING ? '尚未到账' : '支付未完成'
    }
  } catch (e) {
    if (!silent) error.value = e?.message || '查询失败'
  } finally {
    if (!silent) busy.value = false
  }
}

async function onSimulate() {
  const outTradeNo = order.value?.outTradeNo
  if (!outTradeNo || busy.value || !isDev) return
  busy.value = true
  error.value = ''
  try {
    const data = await alipayLocalSimulate(outTradeNo)
    order.value = { ...order.value, ...data }
    if (Number(data?.status) === STATUS_PAID) {
      markPaid()
    } else {
      error.value = '未到账'
    }
  } catch (e) {
    if (e?.code === 4030 || /未开启本地模拟|FORBIDDEN/i.test(String(e?.message || ''))) {
      simulateHidden.value = true
      error.value = '当前不可用'
    } else {
      error.value = e?.message || '操作失败'
    }
  } finally {
    busy.value = false
  }
}

function markPaid() {
  stopPoll()
  step.value = 'done'
  pollHint.value = ''
  error.value = ''
  emit('paid', {
    outTradeNo: order.value?.outTradeNo,
    amountCents: order.value?.amountCents,
  })
}

function backToAmount() {
  if (busy.value) return
  stopPoll()
  step.value = 'amount'
  order.value = null
  qrDataUrl.value = ''
  error.value = ''
  pollHint.value = ''
  simulateHidden.value = false
}
</script>

<template>
  <ConsoleDrawer
    :open="open"
    eyebrow="支付宝"
    title="充值"
    size="sm"
    @close="requestClose"
  >
    <div v-if="step === 'amount'" class="ar">
      <div class="ar__brand" aria-hidden="true">
        <AlipayIcon :size="36" />
        <span>支付宝</span>
      </div>

      <div class="uc-field">
        <label class="uc-label" for="ar-amount">金额（元）</label>
        <input
          id="ar-amount"
          v-model="yuan"
          class="uc-input ar__input"
          type="number"
          inputmode="decimal"
          min="0.01"
          step="0.01"
          autocomplete="off"
          placeholder="0.00"
          :disabled="busy"
          @keyup.enter="onCreate"
        >
      </div>

      <div class="ar__quick">
        <button
          v-for="amt in QUICK"
          :key="amt"
          type="button"
          class="uc-btn uc-btn--sm"
          :class="Number(yuan) === Number(amt) ? 'uc-btn--soft' : 'uc-btn--ghost'"
          :disabled="busy"
          @click="yuan = amt"
        >
          {{ amt }} 元
        </button>
      </div>

      <p v-if="error" class="uc-notice uc-notice--err ar__error" role="alert">
        <Info :size="15" :stroke-width="1.9" aria-hidden="true" />
        <span>{{ error }}</span>
      </p>
    </div>

    <div v-else-if="step === 'pay'" class="ar">
      <div class="ar__payhead">
        <span class="ar__pay-amt tabular">{{ amountLabel }}</span>
        <span class="ar__pay-sub">待支付</span>
      </div>

      <div class="ar__qr-wrap">
        <img
          v-if="qrDataUrl"
          class="ar__qr"
          :src="qrDataUrl"
          width="220"
          height="220"
          alt="收款二维码"
        >
        <div v-else class="ar__qr ar__qr--empty" aria-hidden="true">
          <QrCode :size="36" :stroke-width="1.6" />
        </div>
      </div>

      <p class="ar__hint">
        <span class="ar__pulse" aria-hidden="true" />
        {{ pollHint || '等待支付…' }}
      </p>

      <p v-if="error" class="uc-notice uc-notice--err ar__error" role="alert">
        <Info :size="15" :stroke-width="1.9" aria-hidden="true" />
        <span>{{ error }}</span>
      </p>
    </div>

    <div v-else class="ar ar--done">
      <span class="ar__done-icon" aria-hidden="true">
        <CheckCircle2 :size="28" :stroke-width="1.8" />
      </span>
      <strong class="ar__done-title">充值成功</strong>
      <p class="ar__done-amt tabular">{{ amountLabel }}</p>
    </div>

    <template #footer>
      <template v-if="step === 'amount'">
        <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" :disabled="busy" @click="requestClose">
          取消
        </button>
        <button type="button" class="uc-btn uc-btn--primary uc-btn--sm" :disabled="busy" @click="onCreate">
          {{ busy ? '请稍候…' : '去支付' }}
        </button>
      </template>

      <template v-else-if="step === 'pay'">
        <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" :disabled="busy" @click="backToAmount">
          返回
        </button>
        <button
          v-if="isDev && !simulateHidden"
          type="button"
          class="uc-btn uc-btn--subtle uc-btn--sm"
          :disabled="busy"
          @click="onSimulate"
        >
          模拟到账
        </button>
        <button type="button" class="uc-btn uc-btn--primary uc-btn--sm" :disabled="busy" @click="refreshStatus()">
          <RefreshCw :size="14" :stroke-width="1.9" :class="{ 'uc-spin': busy }" aria-hidden="true" />
          {{ busy ? '查询中…' : '我已支付' }}
        </button>
      </template>

      <template v-else>
        <button type="button" class="uc-btn uc-btn--primary uc-btn--sm" @click="requestClose">
          完成
        </button>
      </template>
    </template>
  </ConsoleDrawer>
</template>

<style scoped>
.ar {
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.ar__brand {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #0b2547;
  font-size: 14px;
  font-weight: 700;
}

.ar__input {
  height: 44px;
  font-family: var(--zs-font-mono);
  font-size: 1.05rem;
  font-weight: 650;
}

.ar__quick {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
}

.ar__error {
  margin: 0;
}

.ar__payhead {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}

.ar__pay-amt {
  color: #0b2547;
  font-size: 1.55rem;
  font-weight: 750;
  letter-spacing: -0.02em;
  line-height: 1.2;
}

.ar__pay-sub {
  color: #6b8099;
  font-size: 12px;
}

.ar__qr-wrap {
  display: grid;
  place-items: center;
  margin: 2px auto 0;
  padding: 14px;
  border: 1px solid rgba(15, 23, 42, 0.08);
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 10px 28px -22px rgba(15, 35, 70, 0.55);
}

.ar__qr {
  display: block;
  width: 220px;
  height: 220px;
  border-radius: 8px;
}

.ar__qr--empty {
  display: grid;
  place-items: center;
  color: #94a3b8;
  background: #f8fafc;
}

.ar__hint {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  margin: 0;
  color: #3b5678;
  font-size: 12.5px;
  line-height: 1.5;
  text-align: center;
}

.ar__pulse {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #2563eb;
  box-shadow: 0 0 0 0 rgba(37, 99, 235, 0.45);
  animation: ar-pulse 1.6s ease-out infinite;
}

.ar--done {
  align-items: center;
  padding: 28px 8px 12px;
  text-align: center;
}

.ar__done-icon {
  display: inline-grid;
  place-items: center;
  width: 52px;
  height: 52px;
  margin-bottom: 6px;
  border-radius: 16px;
  background: #ecfdf5;
  color: #059669;
}

.ar__done-title {
  color: #0b2547;
  font-size: 1.05rem;
  font-weight: 700;
}

.ar__done-amt {
  margin: 4px 0 0;
  color: #0b2547;
  font-size: 1.45rem;
  font-weight: 750;
  letter-spacing: -0.02em;
}

@keyframes ar-pulse {
  0% {
    box-shadow: 0 0 0 0 rgba(37, 99, 235, 0.45);
  }
  70% {
    box-shadow: 0 0 0 8px rgba(37, 99, 235, 0);
  }
  100% {
    box-shadow: 0 0 0 0 rgba(37, 99, 235, 0);
  }
}

@media (prefers-reduced-motion: reduce) {
  .ar__pulse {
    animation: none;
  }
}
</style>
