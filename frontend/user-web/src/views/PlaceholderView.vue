<script setup>
import { ArrowLeft } from 'lucide-vue-next'

defineProps({
  title: { type: String, default: '页面' },
})
</script>

<template>
  <section class="placeholder">
    <div class="wrap">
      <div class="card">
        <h1>{{ title }}</h1>
        <p>该模块功能正在按阶段联调开发，当前阶段已完成全站视觉基调与导航架构定型。</p>
        <RouterLink class="back" to="/">
          <ArrowLeft :size="16" :stroke-width="2" />
          <span>返回首页</span>
        </RouterLink>
      </div>
    </div>
  </section>
</template>

<style scoped>
.placeholder {
  padding: 72px 0;
}

.wrap {
  max-width: var(--zs-max);
  margin: 0 auto;
  padding: 0 28px;
}

.card {
  max-width: 34rem;
  padding: 28px;
  border-radius: var(--zs-radius-lg);
  background: var(--zs-surface);
  border: 1px solid var(--zs-border);
}

h1 {
  margin: 0 0 10px;
  font-family: var(--zs-font-display);
  font-size: 1.6rem;
  font-weight: 800;
  letter-spacing: -0.02em;
  color: var(--zs-deep);
}

p {
  margin: 0 0 20px;
  font-size: 0.94rem;
  line-height: 1.65;
  color: var(--zs-text-muted);
}

.back {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--zs-accent);
  font-size: 0.92rem;
  font-weight: 600;
}

.back:hover {
  color: var(--zs-accent-mid);
}
</style>
