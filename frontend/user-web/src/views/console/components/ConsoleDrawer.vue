<script setup>
import { nextTick, onBeforeUnmount, ref, useId, watch } from 'vue'
import { X } from 'lucide-vue-next'
import { lockBodyScroll, unlockBodyScroll } from '../drawer-scroll-lock.js'

const props = defineProps({
  open: { type: Boolean, default: false },
  title: { type: String, default: '' },
  eyebrow: { type: String, default: '' },
  /** sm | md | lg */
  size: { type: String, default: 'md' },
  /** 叠在其它浮层之上的场景（如密钥一次性展示） */
  top: { type: Boolean, default: false },
})
const emit = defineEmits(['close'])

const panel = ref(null)
const titleId = useId()
let locked = false
let lastFocus = null

const FOCUSABLE = [
  'a[href]',
  'button:not([disabled])',
  'input:not([disabled])',
  'select:not([disabled])',
  'textarea:not([disabled])',
  '[tabindex]:not([tabindex="-1"])',
].join(',')

function onKeydown(event) {
  if (!props.open) return
  if (event.key === 'Escape') {
    // 页内搜索选择器展开时，让它先关闭自己的浮层。
    if (document.querySelector('[data-uc-select-open="true"]')) return
    event.preventDefault()
    event.stopPropagation()
    emit('close')
    return
  }
  if (event.key !== 'Tab') return
  const root = panel.value
  if (!root) return
  const nodes = Array.from(root.querySelectorAll(FOCUSABLE)).filter(
    (el) => el.getClientRects().length > 0,
  )
  if (!nodes.length) {
    event.preventDefault()
    root.focus({ preventScroll: true })
    return
  }
  const first = nodes[0]
  const last = nodes[nodes.length - 1]
  const active = document.activeElement
  if (event.shiftKey && (active === first || active === root)) {
    event.preventDefault()
    last.focus()
  } else if (!event.shiftKey && active === last) {
    event.preventDefault()
    first.focus()
  }
}

async function activate() {
  if (locked) return
  locked = true
  lastFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null
  lockBodyScroll()
  document.addEventListener('keydown', onKeydown, true)
  await nextTick()
  panel.value?.focus({ preventScroll: true })
}

function deactivate() {
  if (!locked) return
  locked = false
  unlockBodyScroll()
  document.removeEventListener('keydown', onKeydown, true)
  const target = lastFocus
  lastFocus = null
  if (target && typeof target.focus === 'function' && document.contains(target)) {
    target.focus({ preventScroll: true })
  }
}

watch(
  () => props.open,
  (open) => {
    if (open) activate()
    else deactivate()
  },
  { immediate: true, flush: 'post' },
)

onBeforeUnmount(deactivate)
</script>

<template>
  <Teleport to="body">
    <Transition name="uc-drawer">
      <div
        v-if="open"
        class="uc-drawer-root uc-shell"
        :class="{ 'uc-drawer-root--top': top }"
      >
      <div class="uc-drawer__scrim" aria-hidden="true" @click="emit('close')" />
      <aside
        ref="panel"
        class="uc-drawer"
        :class="`uc-drawer--${size}`"
        role="dialog"
        aria-modal="true"
        :aria-labelledby="title ? titleId : undefined"
        :aria-label="title ? undefined : '详情'"
        tabindex="-1"
      >
        <header class="uc-drawer__top">
          <div class="uc-drawer__heading">
            <p v-if="eyebrow" class="uc-drawer__eyebrow">{{ eyebrow }}</p>
            <h2 :id="titleId" class="uc-drawer__title">{{ title }}</h2>
          </div>
          <button
            type="button"
            class="uc-drawer__close"
            aria-label="关闭"
            @click="emit('close')"
          >
            <X :size="18" :stroke-width="1.9" aria-hidden="true" />
          </button>
        </header>
        <div class="uc-drawer__body">
          <slot />
        </div>
        <footer v-if="$slots.footer" class="uc-drawer__foot">
          <slot name="footer" />
        </footer>
      </aside>
      </div>
    </Transition>
  </Teleport>
</template>

<style scoped>
.uc-drawer-root {
  --uc-ink: #0b2547;
  --uc-muted: #536b86;
  --uc-line: rgba(15, 23, 42, 0.075);
  --uc-line-strong: rgba(15, 23, 42, 0.12);
  --uc-blue: #2563eb;
  --uc-blue-mid: #1d4ed8;
  --uc-blue-soft: #eaf3ff;
  position: fixed;
  inset: 0;
  z-index: 100;
  display: flex;
  justify-content: flex-end;
  color: #334a68;
}

.uc-drawer-root--top {
  z-index: 110;
}

.uc-drawer__scrim {
  position: absolute;
  inset: 0;
  background: rgba(7, 23, 46, 0.36);
  backdrop-filter: blur(3px);
}

.uc-drawer {
  position: relative;
  display: flex;
  flex-direction: column;
  width: min(460px, 100vw);
  height: 100vh;
  height: 100dvh;
  border-left: 1px solid rgba(255, 255, 255, 0.6);
  background: linear-gradient(180deg, #ffffff 0%, #f8fbff 100%);
  box-shadow: -28px 0 70px -30px rgba(9, 25, 50, 0.45);
  outline: none;
}

.uc-drawer--sm {
  width: min(410px, 100vw);
}

.uc-drawer--lg {
  width: min(560px, 100vw);
}

.uc-drawer__top {
  flex: none;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 22px 22px 16px;
  border-bottom: 1px solid rgba(15, 23, 42, 0.06);
  background:
    radial-gradient(120% 150% at 100% 0%, rgba(219, 234, 254, 0.58), transparent 62%),
    linear-gradient(180deg, #fbfdff 0%, #f9fcff 100%);
}

.uc-drawer__heading {
  min-width: 0;
}

.uc-drawer__eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  margin: 0;
  color: #45698f;
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.045em;
  line-height: 1.4;
}

.uc-drawer__eyebrow::before {
  content: '';
  flex: none;
  width: 6px;
  height: 6px;
  border-radius: 2px;
  background: linear-gradient(135deg, #5ea3ff, #2563eb);
  transform: rotate(45deg);
}

.uc-drawer__title {
  margin: 6px 0 0;
  color: #071b37;
  font-family: var(--zs-font-display);
  font-size: 1.24rem;
  font-weight: 800;
  letter-spacing: -0.025em;
  line-height: 1.3;
  overflow-wrap: anywhere;
}

.uc-drawer__close {
  flex: none;
  display: inline-grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border: 1px solid transparent;
  border-radius: 10px;
  background: transparent;
  color: #5a7090;
  cursor: pointer;
  transition: background 0.16s ease, color 0.16s ease, border-color 0.16s ease;
}

.uc-drawer__close:hover {
  border-color: var(--uc-line);
  background: #ffffff;
  color: var(--uc-ink);
}

.uc-drawer__body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: 20px 22px 26px;
}

.uc-drawer__foot {
  flex: none;
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
  padding: 14px 22px calc(16px + env(safe-area-inset-bottom));
  border-top: 1px solid rgba(15, 23, 42, 0.06);
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: blur(8px);
}

.uc-drawer-enter-active,
.uc-drawer-leave-active {
  transition: opacity 0.22s ease;
}

.uc-drawer-enter-active .uc-drawer,
.uc-drawer-leave-active .uc-drawer {
  transition: transform 0.28s cubic-bezier(0.22, 0.8, 0.24, 1);
}

.uc-drawer-enter-from,
.uc-drawer-leave-to {
  opacity: 0;
}

.uc-drawer-enter-from .uc-drawer,
.uc-drawer-leave-to .uc-drawer {
  transform: translateX(32px);
}

@media (max-width: 640px) {
  .uc-drawer,
  .uc-drawer--sm,
  .uc-drawer--lg {
    width: 100vw;
    border-left: 0;
  }

  .uc-drawer__top {
    padding: 17px 16px 13px;
  }

  .uc-drawer__body {
    padding: 16px 16px 22px;
  }

  .uc-drawer__foot {
    padding: 12px 16px calc(13px + env(safe-area-inset-bottom));
  }
}

@media (prefers-reduced-motion: reduce) {
  .uc-drawer-enter-active,
  .uc-drawer-leave-active,
  .uc-drawer-enter-active .uc-drawer,
  .uc-drawer-leave-active .uc-drawer {
    transition-duration: 0.01ms;
  }
}
</style>
