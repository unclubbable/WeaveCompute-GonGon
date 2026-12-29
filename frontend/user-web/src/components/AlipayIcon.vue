<script setup>
defineProps({
  /** 图标边长（px） */
  size: { type: [Number, String], default: 20 },
})
</script>

<template>
  <svg
    class="alipay-icon"
    :width="size"
    :height="size"
    viewBox="0 0 48 48"
    xmlns="http://www.w3.org/2000/svg"
    aria-hidden="true"
    focusable="false"
  >
    <rect width="48" height="48" rx="12" fill="#1677FF" />
    <!-- 支 -->
    <path
      fill="#fff"
      d="M15.2 13.6h17.6a1.4 1.4 0 0 1 0 2.8H26.2v3.4h6.8a1.2 1.2 0 0 1 0 2.4h-6.8v11.2a1.4 1.4 0 0 1-2.8 0V22.2h-5a1.2 1.2 0 0 1 0-2.4h5v-3.4H15.2a1.4 1.4 0 0 1 0-2.8Z"
    />
    <!-- 底部弧线（品牌习惯元素） -->
    <path
      fill="#fff"
      d="M10.4 31.6c4.2 3.4 9.6 5.4 15.5 5.4 4.4 0 8.5-1.1 12.1-3.1-.7-1.8-1.9-3.6-3.5-5.2-2.6 1.4-5.6 2.2-8.8 2.2-5.2 0-9.9-1.9-13.5-5-.5 1.8-.9 3.7-1.8 5.7Z"
    />
  </svg>
</template>

<style scoped>
.alipay-icon {
  display: block;
  flex: none;
  border-radius: 8px;
}
</style>
