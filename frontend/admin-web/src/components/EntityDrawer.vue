<script setup>
import { nextTick, onBeforeUnmount, ref, watch } from 'vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  label: { type: String, default: '关系摘要' },
})
const emit = defineEmits(['close'])
const aside = ref(null)
let lastActive = null
let listening = false

function focusables() {
  if (!aside.value) return []
  return [...aside.value.querySelectorAll('a[href],button:not([disabled]),input:not([disabled]),select:not([disabled]),textarea:not([disabled]),[tabindex]:not([tabindex="-1"])')]
    .filter((el) => el.getClientRects().length > 0)
}

function onKeydown(e) {
  if (e.key === 'Escape') {
    e.preventDefault()
    emit('close')
    return
  }
  if (e.key !== 'Tab') return
  const list = focusables()
  if (!list.length) return
  const first = list[0]
  const last = list[list.length - 1]
  if (e.shiftKey && document.activeElement === first) {
    e.preventDefault()
    last.focus()
  } else if (!e.shiftKey && document.activeElement === last) {
    e.preventDefault()
    first.focus()
  }
}

function bind() {
  if (listening) return
  window.addEventListener('keydown', onKeydown)
  listening = true
}

function unbind() {
  if (!listening) return
  window.removeEventListener('keydown', onKeydown)
  listening = false
}

watch(() => props.open, async (open) => {
  if (open) {
    lastActive = document.activeElement
    document.body.style.overflow = 'hidden'
    bind()
    await nextTick()
    const target = aside.value?.querySelector('[data-autofocus]') || aside.value?.querySelector('.ed__close')
    if (target) target.focus({ preventScroll: true })
  } else {
    unbind()
    document.body.style.overflow = ''
    if (lastActive && typeof lastActive.focus === 'function' && document.contains(lastActive)) {
      lastActive.focus({ preventScroll: true })
    }
    lastActive = null
  }
})

onBeforeUnmount(() => {
  if (listening) {
    unbind()
    document.body.style.overflow = ''
  }
})
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="drawer-layer">
      <div class="drawer-scrim" aria-hidden="true" @click="emit('close')" />
      <aside ref="aside" class="entity-drawer" role="dialog" aria-modal="true" :aria-label="label">
        <slot />
      </aside>
    </div>
  </Teleport>
</template>
