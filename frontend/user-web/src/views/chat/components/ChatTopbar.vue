<script setup>
import { computed } from 'vue'
import { PanelLeft, SlidersHorizontal, Wallet } from 'lucide-vue-next'

const props = defineProps({
  title: { type: String, default: '新对话' },
  wsStatus: { type: String, default: 'closed' },
  balanceLabel: { type: String, default: '—' },
  lowBalance: { type: Boolean, default: false },
  sidebarExpanded: { type: Boolean, default: true },
  paramsOpen: { type: Boolean, default: false },
})
defineEmits(['toggle-sidebar', 'reconnect', 'open-params'])

const connText = computed(() => {
  if (props.wsStatus === 'open') return '已连接'
  if (props.wsStatus === 'connecting') return '重连中'
  return '未连接'
})

const connTitle = computed(() =>
  props.wsStatus === 'open' ? 'WebSocket 已连接' : 'WebSocket 未连接，点击重连'
)
</script>

<template>
  <header class="chat-top">
    <button
      type="button"
      class="icon-button chat-top__menu"
      :aria-label="sidebarExpanded ? '收起会话列表' : '展开会话列表'"
      :aria-expanded="sidebarExpanded"
      :title="sidebarExpanded ? '收起会话列表' : '展开会话列表'"
      @click="$emit('toggle-sidebar')"
    >
      <PanelLeft :size="19" :stroke-width="1.8" aria-hidden="true" />
    </button>

    <div class="chat-top__title">
      <h1>{{ title || '新对话' }}</h1>
    </div>

    <div class="chat-top__tools">
      <button
        type="button"
        class="conn-chip topbar__conn"
        :class="{ 'is-warn': wsStatus !== 'open' }"
        :aria-label="`连接状态：${connText}，点击${wsStatus === 'open' ? '查看' : '重连'}`"
        :title="connTitle"
        @click="$emit('reconnect')"
      >
        <span class="conn-chip__dot" aria-hidden="true"></span>
        <span>{{ connText }}</span>
      </button>

      <span class="balance-chip topbar__balance" :class="{ 'is-low': lowBalance }" title="统一余额">
        <Wallet :size="14" :stroke-width="1.8" aria-hidden="true" />
        <span class="tabular">{{ balanceLabel }}</span>
      </span>

      <button
        type="button"
        class="params-button topbar__params"
        aria-label="打开对话参数"
        aria-haspopup="dialog"
        aria-controls="wb-chat-params-drawer"
        :aria-expanded="paramsOpen"
        title="对话参数"
        @click="$emit('open-params')"
      >
        <SlidersHorizontal :size="16" :stroke-width="1.8" aria-hidden="true" />
        <span class="topbar__params-text">参数</span>
      </button>
    </div>
  </header>
</template>
