<script setup>
import { categoryIcon } from '../plaza-helpers.js'

defineProps({
  categories: { type: Array, default: () => [] },
  activeCategory: { type: String, default: 'ALL' },
})
defineEmits(['select-category'])
</script>

<template>
  <div v-if="categories.length" class="pv-cate-wrap">
    <div class="pv-cats" role="group" aria-label="模型品类">
      <button
        v-for="tab in categories"
        :key="tab.id"
        type="button"
        class="pv-cat"
        :class="{ 'is-on': activeCategory === tab.id, 'is-zero': tab.count === 0 }"
        :aria-pressed="activeCategory === tab.id"
        @click="$emit('select-category', tab.id)"
      >
        <span class="pv-cat__icon"><component :is="categoryIcon(tab.id)" :size="18" :stroke-width="1.9" aria-hidden="true" /></span>
        <span class="pv-cat__txt">
          <b>{{ tab.label }}</b>
          <span class="pv-cat__count"><b>{{ tab.count }}</b> 个在架</span>
        </span>
      </button>
    </div>
  </div>
</template>

<style scoped>
.pv-cate-wrap {
  position: relative;
  z-index: 5;
  width: calc(100% - 72px);
  max-width: 1180px;
  margin: -24px auto 0;
}

.pv-cats {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, 0.95);
  border-radius: 22px;
  background: rgba(255, 255, 255, 0.93);
  box-shadow: 0 22px 55px -22px rgba(17, 66, 136, 0.28);
  backdrop-filter: blur(16px);
}

.pv-cat {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  height: 63px;
  padding: 0 15px;
  border: 0;
  background: transparent;
  color: #071d3c;
  text-align: left;
  cursor: pointer;
  transition: background 0.2s;
}

.pv-cat + .pv-cat::before {
  content: '';
  position: absolute;
  top: 15px;
  bottom: 15px;
  left: 0;
  width: 1px;
  background: #e3edf8;
}

.pv-cat:hover {
  background: #f7fbff;
}

.pv-cat__icon {
  display: grid;
  place-items: center;
  flex: none;
  width: 33px;
  height: 33px;
  border-radius: 11px;
  background: #eaf3ff;
  color: #2368e0;
  transition: background 0.22s, color 0.22s, transform 0.22s, box-shadow 0.22s;
}

.pv-cat__txt {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.pv-cat__txt b {
  overflow: hidden;
  color: #071d3c;
  font-size: 13.5px;
  font-weight: 600;
  letter-spacing: -0.01em;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pv-cat__count {
  color: #4b698b;
  font-size: 12px;
  white-space: nowrap;
}

.pv-cat__count b {
  margin-right: 2px;
  color: #1d3f6b;
  font-size: 15px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.pv-cat.is-on {
  background: linear-gradient(180deg, rgba(234, 244, 255, 0.85), rgba(255, 255, 255, 0));
}

.pv-cat.is-on .pv-cat__icon {
  background: #1f6bff;
  box-shadow: 0 10px 22px -8px rgba(31, 107, 255, 0.55);
  color: #ffffff;
  transform: translateY(-1px);
}

.pv-cat.is-on .pv-cat__txt b {
  color: #0e4fcb;
}

.pv-cat.is-zero .pv-cat__icon {
  background: #f1f6fc;
  color: #6885a4;
}

.pv-cat.is-zero .pv-cat__txt b {
  color: #4d6b8d;
}

@media (max-width: 820px) {
  .pv-cate-wrap {
        width: 100%;
        margin: -14px auto 0;
      }

  .pv-cats {
        display: grid;
        grid-auto-flow: column;
        grid-template-columns: none;
        grid-auto-columns: minmax(142px, 1fr);
        overflow-x: auto;
        border-radius: 18px;
        scrollbar-width: none;
      }

  .pv-cats::-webkit-scrollbar {
        display: none;
      }

  .pv-cat {
        gap: 9px;
        height: 60px;
        padding: 0 12px;
      }

  .pv-cat__icon {
        width: 31px;
        height: 31px;
        border-radius: 10px;
      }

  .pv-cat__txt b {
        font-size: 13px;
      }
}
</style>
