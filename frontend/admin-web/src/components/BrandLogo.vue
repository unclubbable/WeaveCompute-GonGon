<template>
  <span class="brand-logo" aria-label="WeaveCompute">
    <svg width="26" height="24" viewBox="0 0 36 32" fill="none" aria-hidden="true">
      <defs>
        <linearGradient id="zs-brand-a" x1="2" y1="4" x2="34" y2="28" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stop-color="#2563EB" />
          <stop offset="100%" stop-color="#0EA5E9" />
        </linearGradient>
        <linearGradient id="zs-brand-b" x1="34" y1="4" x2="6" y2="28" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stop-color="#0A192F" />
          <stop offset="100%" stop-color="#1E40AF" />
        </linearGradient>
      </defs>
      <path
        d="M3.5 7.5 10.5 24.5 16.5 11 22.5 24.5 29.5 7.5"
        stroke="url(#zs-brand-b)"
        stroke-width="3.2"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
      <path
        d="M9 7.5 15 21.5 21 9 27 21.5 32.5 7.5"
        stroke="url(#zs-brand-a)"
        stroke-width="2.4"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
    </svg>
    <span class="brand-logo__text"><span class="brand-logo__weave">Weave</span><span class="brand-logo__compute">Compute</span></span>
  </span>
</template>

<style scoped>
.brand-logo {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  white-space: nowrap;
  min-width: 0;
}
.brand-logo svg {
  display: block;
  flex: none;
}
.brand-logo__text {
  font-family: var(--zs-font-display);
  font-size: 19px;
  font-weight: 800;
  letter-spacing: -0.045em;
  line-height: 1;
}
.brand-logo__weave {
  color: #0b2447;
}
.brand-logo__compute {
  color: var(--zs-accent);
}
</style>
