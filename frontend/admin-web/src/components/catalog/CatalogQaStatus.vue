<script setup>
import { computed } from 'vue'
import { chatState } from '../../utils/catalogChat.js'

const props = defineProps({
  model: { type: Object, required: true },
  canEdit: { type: Boolean, default: false },
})
const emit = defineEmits(['edit'])

const state = computed(() => chatState(props.model))

function goEdit() {
  emit('edit', props.model)
}
</script>

<template>
  <div class="qa-cell">
    <span v-if="state.ok" class="state ok qa-cell__label">可问答</span>
    <template v-else>
      <span class="state warn qa-cell__label">{{ state.label }}</span>
      <div class="qa-cell__detail">
        <span class="qa-cell__reason">{{ state.reason }}</span>
        <template v-if="canEdit">
          <span class="qa-cell__sep" aria-hidden="true">·</span>
          <button type="button" class="link-btn qa-cell__edit" @click.stop="goEdit">去编辑</button>
        </template>
      </div>
    </template>
  </div>
</template>

<style scoped>
.qa-cell {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  min-width: 0;
}
.qa-cell__label {
  white-space: nowrap;
}
.qa-cell__detail {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 1px 4px;
  min-width: 0;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.5;
}
.qa-cell__reason {
  min-width: 0;
  overflow-wrap: anywhere;
}
.qa-cell__sep {
  color: #90a8c1;
}
.qa-cell__edit.link-btn {
  padding: 0;
  font-size: 11.5px;
  line-height: 1.5;
}
</style>
