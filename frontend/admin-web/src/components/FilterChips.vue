<script setup>
import AppIcon from './AppIcon.vue'

defineProps({
  chips: { type: Array, default: () => [] },
})
const emit = defineEmits(['remove', 'clear'])
</script>

<template>
  <div v-if="chips.length" class="filter-chips" aria-label="已选筛选条件">
    <span class="filter-chips__label">已选</span>
    <button
      v-for="chip in chips"
      :key="chip.key"
      type="button"
      class="filter-chip"
      :aria-label="`移除筛选 ${chip.label}`"
      @click="emit('remove', chip.key)"
    >
      <span>{{ chip.label }}</span>
      <AppIcon name="x" :size="11" />
    </button>
    <button type="button" class="filter-chips__clear" @click="emit('clear')">清空</button>
  </div>
</template>
