<script setup>
import { X } from 'lucide-vue-next'

defineProps({
  chips: { type: Array, default: () => [] },
  canClear: { type: Boolean, default: false },
})
defineEmits(['remove', 'clear'])
</script>

<template>
  <div v-if="chips.length" class="uc-chipbar" aria-label="已选筛选条件">
    <span v-for="chip in chips" :key="chip.key" class="uc-chip">
      <span>{{ chip.label }}</span>
      <button
        type="button"
        class="uc-chip__x"
        :aria-label="`移除筛选：${chip.label}`"
        @click="$emit('remove', chip.key)"
      >
        <X :size="12" :stroke-width="2.1" aria-hidden="true" />
      </button>
    </span>
    <button
      type="button"
      class="uc-chip__clear"
      :disabled="!canClear"
      @click="$emit('clear')"
    >
      清空筛选
    </button>
  </div>
</template>
