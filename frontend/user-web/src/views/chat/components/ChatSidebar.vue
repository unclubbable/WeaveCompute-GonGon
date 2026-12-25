<script setup>
import { computed } from 'vue'
import { PanelLeft, SquarePen, Wallet } from 'lucide-vue-next'
import ModelLogo from '../../plaza/components/ModelLogo.vue'
import { groupSessions, sessionTimeLabel } from '../chat-helpers.js'

const props = defineProps({
  sessions: { type: Array, default: () => [] },
  models: { type: Array, default: () => [] },
  activeId: { type: [Number, String], default: null },
  loading: { type: Boolean, default: false },
  balanceLabel: { type: String, default: '—' },
})
defineEmits(['select', 'new', 'close'])

const groups = computed(() => groupSessions(props.sessions))

function catalogModel(session) {
  return props.models.find((m) => m.modelCode === session.modelCode || m.id === session.modelCatalogId) || null
}

function logoModel(session) {
  return catalogModel(session) || {
    displayName: session.modelCode || '模型',
    modelCode: session.modelCode || `session-${session.id}`,
    category: 'TEXT',
  }
}

function modelName(session) {
  return catalogModel(session)?.displayName || session.modelCode || '模型'
}
</script>

<template>
  <aside class="chat-side" aria-label="会话侧栏">
    <div class="side__top">
      <div class="side__kicker">模型体验</div>
      <button type="button" class="icon-button" aria-label="收起会话列表" title="收起会话列表" @click="$emit('close')">
        <PanelLeft :size="18" :stroke-width="1.8" aria-hidden="true" />
      </button>
    </div>

    <button type="button" class="new-chat" @click="$emit('new')">
      <SquarePen :size="18" :stroke-width="1.8" aria-hidden="true" />
      <span>新建对话</span>
    </button>

    <div class="side__scroll" aria-label="会话列表">
      <p v-if="loading && !sessions.length" class="side__empty">正在加载会话…</p>
      <p v-else-if="!sessions.length" class="side__empty">还没有会话，点击上方按钮开始。</p>
      <template v-else>
        <section
          v-for="group in groups"
          :key="group.label || 'undated'"
          class="session-group"
          :aria-label="group.label ? `${group.label}的会话` : '会话'"
        >
          <div v-if="group.label" class="session-group__label">{{ group.label }}</div>
          <button
            v-for="session in group.items"
            :key="session.id"
            type="button"
            class="session-item"
            :class="{ 'is-active': session.id === activeId }"
            :data-session-id="session.id"
            :aria-current="session.id === activeId ? 'true' : undefined"
            :title="session.title || '未命名'"
            @click="$emit('select', session.id)"
          >
            <span class="session-item__logo" aria-hidden="true">
              <ModelLogo :model="logoModel(session)" size="xs" />
            </span>
            <span class="session-item__body">
              <span class="session-item__title">{{ session.title || '未命名' }}</span>
              <span class="session-item__meta">
                <span class="session-item__model">{{ modelName(session) }}</span>
                <template v-if="sessionTimeLabel(session)">
                  <span class="session-item__dot" aria-hidden="true"></span>
                  <span class="session-item__time">{{ sessionTimeLabel(session) }}</span>
                </template>
              </span>
            </span>
          </button>
        </section>
      </template>
    </div>

    <div class="side__footer">
      <div class="balance-mini">
        <span class="balance-mini__icon" aria-hidden="true"><Wallet :size="17" :stroke-width="1.8" /></span>
        <span class="balance-mini__copy">
          <span class="balance-mini__label">统一余额</span>
          <span class="balance-mini__value tabular">{{ balanceLabel }}</span>
        </span>
        <span class="balance-mini__note">按用量扣费</span>
      </div>
    </div>
  </aside>
</template>
