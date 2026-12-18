<script setup>
defineProps({
  size: { type: Number, default: 26 },
  variant: { type: String, default: 'light' },
  showText: { type: Boolean, default: true },
})
</script>

<template>
  <span class="wc-brand" :class="`wc-brand--${variant}`">
    <svg
      class="wc-brand__glyph"
      :width="size"
      :height="size"
      viewBox="0 0 36 32"
      fill="none"
      aria-hidden="true"
    >
      <defs>
        <linearGradient id="wc-ribbon-a" x1="2" y1="4" x2="34" y2="28" gradientUnits="userSpaceOnUse">
          <stop offset="0%" :stop-color="variant === 'dark' ? '#60A5FA' : '#2563EB'" />
          <stop offset="100%" :stop-color="variant === 'dark' ? '#22D3EE' : '#0EA5E9'" />
        </linearGradient>
        <linearGradient id="wc-ribbon-b" x1="34" y1="4" x2="6" y2="28" gradientUnits="userSpaceOnUse">
          <stop offset="0%" :stop-color="variant === 'dark' ? '#E2E8F0' : '#0A192F'" />
          <stop offset="100%" :stop-color="variant === 'dark' ? '#93C5FD' : '#1E40AF'" />
        </linearGradient>
      </defs>
      <path
        d="M3.5 7.5L10.5 24.5L16.5 11L22.5 24.5L29.5 7.5"
        stroke="url(#wc-ribbon-b)"
        stroke-width="3.2"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
      <path
        d="M9 7.5L15 21.5L21 9L27 21.5L32.5 7.5"
        stroke="url(#wc-ribbon-a)"
        stroke-width="2.4"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
    </svg>
    <span v-if="showText" class="wc-brand__wordmark">
      <span class="wc-brand__weave">Weave</span><span class="wc-brand__compute">Compute</span>
    </span>
  </span>
</template>

<style scoped>
.wc-brand {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  user-select: none;
  flex-shrink: 0;
}

.wc-brand__glyph {
  display: block;
  flex-shrink: 0;
}

.wc-brand__wordmark {
  font-family: var(--zs-font-display);
  font-size: 1.12rem;
  font-weight: 800;
  letter-spacing: -0.04em;
  line-height: 1;
}

.wc-brand--light .wc-brand__weave {
  color: #091326;
}

.wc-brand--light .wc-brand__compute {
  color: #2563eb;
}

.wc-brand--dark .wc-brand__weave {
  color: #ffffff;
}

.wc-brand--dark .wc-brand__compute {
  color: #60a5fa;
}
</style>
