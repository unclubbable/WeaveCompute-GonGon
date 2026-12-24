<script setup>
import { computed } from 'vue'

const props = defineProps({
  title: { type: String, required: true },
  meta: { type: String, default: '' },
  desc: { type: String, default: '' },
})
const text = computed(() => props.meta || props.desc)
</script>

<template>
  <header class="ph">
    <div class="ph__copy">
      <h1>{{ title }}</h1>
      <p v-if="text" class="ph__meta">{{ text }}</p>
    </div>
    <div class="ph__actions">
      <slot />
    </div>
  </header>
</template>

<style scoped>
.ph {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 14px;
}
.ph__copy {
  min-width: 0;
}
h1 {
  margin: 0;
  font-family: var(--zs-font-body);
  font-size: 25px;
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.25;
  color: var(--zs-ink);
}
.ph__meta {
  margin: 5px 0 0;
  font-size: 12.5px;
  line-height: 1.6;
  color: var(--zs-text-muted);
}
.ph__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 7px;
  align-items: center;
}
@media (max-width: 900px) {
  .ph {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
