<script setup>
import { CircleAlert, LoaderCircle, Search } from 'lucide-vue-next'

defineProps({
  mode: { type: String, default: 'loading' },
  message: { type: String, default: '' },
  hasActiveFilter: { type: Boolean, default: false },
})
defineEmits(['retry', 'reset'])
</script>

<template>
  <div v-if="mode === 'loading'" class="pv-state" role="status">
    <LoaderCircle :size="22" class="pv-spin" aria-hidden="true" />
    <span>加载中…</span>
  </div>

  <div v-else-if="mode === 'error'" class="pv-state pv-state--error" role="alert">
    <CircleAlert :size="24" aria-hidden="true" />
    <p>{{ message }}</p>
    <button type="button" class="pv-btn pv-btn--primary" @click="$emit('retry')">重试</button>
  </div>

  <div v-else class="pv-state" role="status">
    <Search :size="22" :stroke-width="1.7" aria-hidden="true" />
    <strong>{{ hasActiveFilter ? '没有符合条件的模型' : '暂无在架模型' }}</strong>
    <p v-if="hasActiveFilter">调整或清空筛选条件后再试。</p>
    <button v-if="hasActiveFilter" type="button" class="pv-btn pv-btn--primary" @click="$emit('reset')">重置筛选</button>
  </div>
</template>

<style scoped>
.pv-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  min-height: 240px;
  margin-top: 14px;
  padding: 36px 20px;
  border: 1px solid var(--pv-border);
  border-radius: 14px;
  background: #fff;
  color: var(--zs-text-muted);
  font-size: 13px;
  text-align: center;
}

.pv-state p {
  margin: 0;
  font-size: 12.5px;
  color: var(--zs-text-muted);
}

.pv-state strong {
  color: var(--zs-text);
  font-size: 15px;
  font-weight: 600;
}

.pv-state--error {
  color: #b42318;
}

.pv-spin {
  color: var(--zs-accent);
  animation: pv-spin 0.9s linear infinite;
}

@keyframes pv-spin {
  to { transform: rotate(360deg); }
}

.pv-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 38px;
  padding: 0 14px;
  border: 1px solid transparent;
  border-radius: 9px;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
}

.pv-btn--primary {
  background: var(--zs-accent);
  color: #fff;
}

.pv-btn--primary:hover {
  background: var(--zs-accent-mid);
}

.pv-btn--ghost {
  border-color: #d7e0ec;
  background: #fff;
  color: var(--zs-text-secondary);
}

.pv-btn--ghost:hover {
  border-color: #b7c8dc;
  color: var(--zs-text);
}

@media (max-width: 820px) {
  .pv-state {
        min-height: 200px;
        margin-top: 12px;
      }
}

@media (prefers-reduced-motion: reduce) {
  .pv-spin {
        animation: none !important;
      }
}
</style>
