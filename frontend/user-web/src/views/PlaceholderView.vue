<script setup>
defineProps({
  title: { type: String, default: '页面' },
})
</script>

<template>
  <div class="placeholder">
    <div class="wrap">
      <h1>{{ title }}</h1>
      <p>占位页。Step 9 只锚定首页气质，业务页后续再做。</p>
      <RouterLink class="back" to="/">返回首页</RouterLink>
    </div>
  </div>
</template>

<style scoped>
.placeholder {
  padding: 72px 0;
}

.wrap {
  max-width: var(--zs-max);
  margin: 0 auto;
  padding: 0 24px;
}

h1 {
  margin: 0 0 10px;
  font-family: var(--zs-font-display);
  letter-spacing: -0.03em;
}

p {
  margin: 0 0 18px;
  color: var(--zs-text-muted);
}

.back {
  color: var(--zs-accent-mid);
  font-weight: 600;
}
</style>
