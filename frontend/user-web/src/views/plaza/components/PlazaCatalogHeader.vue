<script setup>
import { ArrowUpDown } from 'lucide-vue-next'

defineProps({
  packCount: { type: Number, default: 0 },
  modelCount: { type: Number, default: 0 },
  sortOptions: { type: Array, default: () => [] },
  sortBy: { type: String, default: 'default' },
})
defineEmits(['update:sortBy'])
</script>

<template>
  <div class="pv-catalog__head">
    <div>
      <p class="pv-catalog__kicker">按能力收好的模型卡包</p>
      <h2 id="plaza-catalog-title">打开一包，挑一个模型</h2>
      <p class="pv-catalog__meta">{{ packCount }} 个卡包 · {{ modelCount }} 个在架模型</p>
    </div>
    <label class="pv-sort">
      <ArrowUpDown :size="14" :stroke-width="1.9" aria-hidden="true" />
      <select :value="sortBy" aria-label="排序方式" @change="$emit('update:sortBy', $event.target.value)">
        <option v-for="option in sortOptions" :key="option.value" :value="option.value">{{ option.label }}</option>
      </select>
    </label>
  </div>
</template>

<style scoped>
.pv-catalog__head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 10px;
}

.pv-catalog__kicker {
  margin: 0;
  color: #3b6db7;
  font-size: 12.5px;
  font-weight: 600;
  letter-spacing: 0.02em;
}

.pv-catalog__head h2 {
  margin: 2px 0 0;
  color: #082244;
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.025em;
  line-height: 1.2;
}

.pv-catalog__meta {
  margin: 4px 0 0;
  color: #4a6788;
  font-size: 12.5px;
}

.pv-sort {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 38px;
  padding: 0 8px;
  border-radius: 10px;
  color: #4e6787;
  font-size: 13px;
}

.pv-sort:hover {
  background: #ecf5ff;
}

.pv-sort select {
  height: 34px;
  max-width: 170px;
  padding: 0 3px;
  border: 0;
  outline: 0;
  background: transparent;
  color: #173c69;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

@media (max-width: 820px) {
  .pv-catalog__head {
        margin-bottom: 8px;
      }

  .pv-catalog__head h2 {
        font-size: 20px;
      }

  .pv-sort {
        display: none;
      }
}
</style>
