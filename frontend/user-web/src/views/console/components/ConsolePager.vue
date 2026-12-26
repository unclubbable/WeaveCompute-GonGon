<script setup>
import { computed } from 'vue'
import { ChevronLeft, ChevronRight } from 'lucide-vue-next'

const props = defineProps({
  total: { type: Number, default: 0 },
  page: { type: Number, default: 1 },
  pageSize: { type: Number, default: 20 },
  unit: { type: String, default: '条' },
})
const emit = defineEmits(['change'])

const pages = computed(() => Math.max(1, Math.ceil((Number(props.total) || 0) / (Number(props.pageSize) || 20))))
const current = computed(() => Math.min(Math.max(1, Number(props.page) || 1), pages.value))

const items = computed(() => {
  const n = pages.value
  const c = current.value
  const picked = new Set([1, n])
  for (let i = c - 1; i <= c + 1; i += 1) {
    if (i >= 1 && i <= n) picked.add(i)
  }
  const sorted = [...picked].sort((a, b) => a - b)
  const out = []
  let prev = 0
  for (const p of sorted) {
    if (p - prev > 1) out.push({ ellipsis: true, key: `gap-${p}` })
    out.push({ ellipsis: false, key: `p-${p}`, page: p })
    prev = p
  }
  return out
})

function go(page) {
  const next = Math.min(Math.max(1, page), pages.value)
  if (next !== current.value) emit('change', next)
}
</script>

<template>
  <nav class="pager" aria-label="分页">
    <span class="pager__total">共 <strong class="tabular">{{ Number(total) || 0 }}</strong> {{ unit }}</span>
    <div class="pager__ctrl">
      <button
        type="button"
        class="pager__btn"
        :disabled="current <= 1"
        aria-label="上一页"
        @click="go(current - 1)"
      >
        <ChevronLeft :size="15" :stroke-width="2" aria-hidden="true" />
      </button>
      <div class="pager__nums">
        <template v-for="it in items" :key="it.key">
          <span v-if="it.ellipsis" class="pager__gap" aria-hidden="true">…</span>
          <button
            v-else
            type="button"
            class="pager__num"
            :class="{ 'is-active': it.page === current }"
            :aria-current="it.page === current ? 'page' : undefined"
            :aria-label="`第 ${it.page} 页`"
            @click="go(it.page)"
          >
            {{ it.page }}
          </button>
        </template>
      </div>
      <span class="pager__now tabular">{{ current }} / {{ pages }}</span>
      <button
        type="button"
        class="pager__btn"
        :disabled="current >= pages"
        aria-label="下一页"
        @click="go(current + 1)"
      >
        <ChevronRight :size="15" :stroke-width="2" aria-hidden="true" />
      </button>
    </div>
  </nav>
</template>

<style scoped>
.pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 14px;
  margin-top: 14px;
  padding: 2px 2px 0;
}

.pager__total {
  color: #536b86;
  font-size: 12px;
  line-height: 1.4;
}

.pager__total strong {
  color: #24405f;
  font-weight: 700;
}

.pager__ctrl {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  margin-left: auto;
}

.pager__btn {
  display: inline-grid;
  place-items: center;
  width: 32px;
  height: 32px;
  padding: 0;
  border: 1px solid rgba(15, 23, 42, 0.1);
  border-radius: 9px;
  background: #ffffff;
  color: #405a7b;
  cursor: pointer;
  transition: border-color 0.15s ease, color 0.15s ease, background 0.15s ease;
}

.pager__btn:hover:not(:disabled) {
  border-color: rgba(37, 99, 235, 0.3);
  background: #f7fbff;
  color: #1d4ed8;
}

.pager__btn:disabled {
  opacity: 0.42;
  cursor: not-allowed;
}

.pager__nums {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  margin: 0 4px;
}

.pager__num {
  min-width: 30px;
  height: 30px;
  padding: 0 6px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: #516987;
  font: inherit;
  font-size: 12.5px;
  font-weight: 650;
  cursor: pointer;
  font-variant-numeric: tabular-nums;
}

.pager__num:hover {
  background: #eef5fe;
  color: #1d4ed8;
}

.pager__num.is-active {
  background: #eaf3ff;
  color: #1d4ed8;
  font-weight: 750;
}

.pager__gap {
  display: inline-grid;
  place-items: center;
  width: 20px;
  color: #5b7089;
  font-size: 12px;
}

.pager__now {
  display: none;
  padding: 0 6px;
  color: #5b6f8b;
  font-size: 12px;
  font-weight: 650;
}

@media (max-width: 640px) {
  .pager__nums {
    display: none;
  }

  .pager__now {
    display: inline-block;
  }
}
</style>
