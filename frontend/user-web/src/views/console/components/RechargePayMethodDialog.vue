<script setup>
import { onBeforeUnmount, useId, watch } from 'vue'
import { ChevronRight, X } from 'lucide-vue-next'
import AlipayIcon from '../../../components/AlipayIcon.vue'
import { lockBodyScroll, unlockBodyScroll } from '../drawer-scroll-lock.js'

const props = defineProps({
  open: { type: Boolean, default: false },
})

const emit = defineEmits(['close', 'select'])

const titleId = useId()
let locked = false

function onKeydown(event) {
  if (!props.open) return
  if (event.key === 'Escape') {
    event.preventDefault()
    event.stopPropagation()
    emit('close')
  }
}

watch(
  () => props.open,
  (open) => {
    if (open) {
      if (!locked) {
        locked = true
        lockBodyScroll()
        document.addEventListener('keydown', onKeydown, true)
      }
    } else if (locked) {
      locked = false
      unlockBodyScroll()
      document.removeEventListener('keydown', onKeydown, true)
    }
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  if (!locked) return
  locked = false
  unlockBodyScroll()
  document.removeEventListener('keydown', onKeydown, true)
})

function pick(method) {
  emit('select', method)
}
</script>

<template>
  <Teleport to="body">
    <Transition name="uc-pay">
      <div v-if="open" class="uc-pay-root uc-shell">
        <div class="uc-pay__scrim" aria-hidden="true" @click="emit('close')" />
        <div
          class="uc-pay"
          role="dialog"
          aria-modal="true"
          :aria-labelledby="titleId"
          tabindex="-1"
        >
          <header class="uc-pay__top">
            <div class="uc-pay__heading">
              <p class="uc-pay__eyebrow">账户</p>
              <h2 :id="titleId" class="uc-pay__title">选择支付方式</h2>
            </div>
            <button type="button" class="uc-pay__close" aria-label="关闭" @click="emit('close')">
              <X :size="18" :stroke-width="1.9" aria-hidden="true" />
            </button>
          </header>

          <div class="uc-pay__list" role="list">
            <button type="button" class="uc-pay__item" role="listitem" @click="pick('alipay')">
              <span class="uc-pay__icon uc-pay__icon--alipay" aria-hidden="true">
                <AlipayIcon :size="28" />
              </span>
              <span class="uc-pay__copy">
                <strong>支付宝</strong>
              </span>
              <ChevronRight class="uc-pay__chev" :size="16" :stroke-width="2" aria-hidden="true" />
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.uc-pay-root {
  position: fixed;
  inset: 0;
  z-index: 100;
  display: grid;
  place-items: center;
  padding: 20px;
  color: #334a68;
}

.uc-pay__scrim {
  position: absolute;
  inset: 0;
  background: rgba(7, 23, 46, 0.4);
  backdrop-filter: blur(3px);
}

.uc-pay {
  position: relative;
  width: min(400px, 100%);
  border: 1px solid rgba(255, 255, 255, 0.65);
  border-radius: 20px;
  background: linear-gradient(180deg, #ffffff 0%, #f7faff 100%);
  box-shadow: 0 28px 60px -28px rgba(9, 35, 80, 0.55);
  outline: none;
}

.uc-pay__top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 20px 20px 12px;
}

.uc-pay__eyebrow {
  margin: 0 0 4px;
  color: #6b8099;
  font-size: 11px;
  font-weight: 650;
  letter-spacing: 0.04em;
}

.uc-pay__title {
  margin: 0;
  color: #0b2547;
  font-size: 1.15rem;
  font-weight: 750;
  letter-spacing: -0.02em;
  line-height: 1.3;
}

.uc-pay__close {
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 34px;
  height: 34px;
  margin: -4px -4px 0 0;
  border: 0;
  border-radius: 10px;
  background: transparent;
  color: #536b86;
  cursor: pointer;
}

.uc-pay__close:hover {
  background: rgba(15, 23, 42, 0.05);
  color: #0b2547;
}

.uc-pay__list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 4px 16px 18px;
}

.uc-pay__item {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 14px 14px;
  border: 1px solid rgba(15, 23, 42, 0.08);
  border-radius: 14px;
  background: #fff;
  color: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease, box-shadow 0.15s ease;
}

.uc-pay__item:hover {
  border-color: rgba(37, 99, 235, 0.28);
  background: #f8fbff;
  box-shadow: 0 10px 24px -20px rgba(37, 99, 235, 0.55);
}

.uc-pay__icon {
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 40px;
  height: 40px;
  border-radius: 12px;
}

.uc-pay__icon--alipay {
  background: transparent;
  padding: 0;
}

.uc-pay__copy {
  display: flex;
  flex: 1;
  align-items: center;
  min-width: 0;
}

.uc-pay__copy strong {
  color: #0b2547;
  font-size: 14px;
  font-weight: 700;
}

.uc-pay__chev {
  flex: none;
  color: #94a3b8;
}

.uc-pay-enter-active,
.uc-pay-leave-active {
  transition: opacity 0.18s ease;
}

.uc-pay-enter-active .uc-pay,
.uc-pay-leave-active .uc-pay {
  transition: transform 0.18s ease, opacity 0.18s ease;
}

.uc-pay-enter-from,
.uc-pay-leave-to {
  opacity: 0;
}

.uc-pay-enter-from .uc-pay,
.uc-pay-leave-to .uc-pay {
  opacity: 0;
  transform: translateY(8px) scale(0.98);
}

@media (prefers-reduced-motion: reduce) {
  .uc-pay-enter-active,
  .uc-pay-leave-active,
  .uc-pay-enter-active .uc-pay,
  .uc-pay-leave-active .uc-pay {
    transition: none;
  }
}
</style>
