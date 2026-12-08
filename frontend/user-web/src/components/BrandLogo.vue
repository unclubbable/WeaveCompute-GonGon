<script setup>
defineProps({
  size: { type: Number, default: 28 },
  animated: { type: Boolean, default: false },
})
</script>

<template>
  <!-- 克制标：浅底描边方块 + 细织线，不抢字号 -->
  <span class="logo" :style="{ '--s': size + 'px' }" aria-hidden="true">
    <svg :width="size" :height="size" viewBox="0 0 64 64" fill="none">
      <rect x="8" y="8" width="48" height="48" rx="10" fill="#F4F8FD" stroke="#1A5BB8" stroke-width="2.5" />
      <path
        d="M20 40 C27 28 37 28 44 40"
        stroke="#1A5BB8"
        stroke-width="3"
        stroke-linecap="round"
        fill="none"
      />
      <path
        d="M22 33 C28 25 36 25 42 33"
        stroke="#3B82F6"
        stroke-width="2.5"
        stroke-linecap="round"
        fill="none"
        opacity="0.85"
      />
      <circle cx="32" cy="29" r="2.8" fill="#1A5BB8" />
    </svg>
  </span>
</template>

<style scoped>
.logo {
  display: inline-flex;
  width: var(--s);
  height: var(--s);
  flex-shrink: 0;
}

.logo svg {
  display: block;
}
</style>
