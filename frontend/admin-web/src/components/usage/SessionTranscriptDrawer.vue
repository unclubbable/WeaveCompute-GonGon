<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import EntityDrawer from '../EntityDrawer.vue'
import AppIcon from '../AppIcon.vue'
import { getAdminChatSession } from '../../api/model.js'
import { fmtTime } from '../../utils/format.js'

/**
 * 只读会话深链（/user/usage?sessionId=1）：按需加载 user / assistant 全文。
 * 正文仅用文本节点 <pre>{{ }}</pre> 展示，不使用 v-html；system 不在接口返回范围。
 */
const props = defineProps({
  open: { type: Boolean, default: false },
  sessionId: { type: [String, Number], default: '' },
})
const emit = defineEmits(['close'])
const router = useRouter()
const loading = ref(false)
const error = ref('')
const data = ref(null)
let seq = 0

const messages = computed(() => {
  const list = Array.isArray(data.value?.messages) ? data.value.messages : []
  return list.filter((m) => m && (m.role === 'user' || m.role === 'assistant'))
})
const session = computed(() => data.value?.session || null)

async function load() {
  const my = ++seq
  error.value = ''
  data.value = null
  if (!props.open || !props.sessionId) {
    loading.value = false
    return
  }
  loading.value = true
  try {
    const res = await getAdminChatSession(props.sessionId)
    if (my !== seq) return
    data.value = res || null
  } catch (e) {
    if (my !== seq) return
    error.value = e?.message || '加载会话失败'
  } finally {
    if (my === seq) loading.value = false
  }
}

watch(() => [props.open, props.sessionId], load, { immediate: true })

function messageMeta(msg) {
  return [msg.modelCode, fmtTime(msg.createdAt)].filter(Boolean).join(' · ')
}

function go(path, query) {
  emit('close')
  router.push({ path, query })
}

function goUserUsage() {
  if (session.value?.userId == null) return
  go('/user/usage', { userId: String(session.value.userId) })
}

function goUser() {
  if (session.value?.userId == null) return
  go('/user/clients', { userId: String(session.value.userId) })
}
</script>

<template>
  <EntityDrawer :open="open" label="会话只读全文" @close="emit('close')">
    <div class="ed__head">
      <div class="ed__head-main">
        <p class="ed__eyebrow">会话只读全文</p>
        <div class="st-head">
          <span class="st-head__icon" aria-hidden="true"><AppIcon name="chat" :size="19" /></span>
          <div class="st-head__copy">
            <div class="ed__hero-name">{{ session?.title || (sessionId ? `会话 #${sessionId}` : '会话') }}</div>
            <div class="ed__hero-sub mono">
              会话 #{{ sessionId }}<template v-if="session?.modelCode"> · {{ session.modelCode }}</template>
            </div>
          </div>
        </div>
      </div>
      <button type="button" class="ed__close" data-autofocus aria-label="关闭会话全文" @click="emit('close')">
        <AppIcon name="x" :size="16" />
      </button>
    </div>

    <div class="ed__body">
      <div v-if="loading" class="st-state" role="status">
        <span class="st-spinner" aria-hidden="true" />
        正在加载会话原文…
      </div>
      <div v-else-if="error" class="relation-empty">
        会话加载失败：{{ error }}
        <button type="button" class="link-btn" @click="load">重试</button>
      </div>
      <template v-else-if="messages.length">
        <p class="relation-note st-note">
          该会话已保存的 user / assistant 共 {{ messages.length }} 条（最多显示最近 500 条）；仅管理员只读可见。
        </p>
        <section class="ed__section">
          <h3>会话消息 <span class="count">纯文本渲染 · 保留换行</span></h3>
          <div class="st-thread">
            <article
              v-for="(msg, index) in messages"
              :key="msg.id ?? `${msg.role}-${index}`"
              class="st-msg"
              :class="msg.role === 'user' ? 'is-user' : 'is-assistant'"
            >
              <header class="st-msg__head">
                <span class="st-msg__role">{{ msg.role === 'user' ? '用户消息' : '助手回答' }}</span>
                <span class="st-msg__meta">{{ messageMeta(msg) }}</span>
              </header>
              <pre class="st-msg__body">{{ msg.content || '' }}</pre>
            </article>
          </div>
        </section>
      </template>
      <div v-else class="relation-empty">
        <template v-if="session">该会话暂无已保存的问答正文。</template>
        <template v-else>会话 #{{ sessionId }} 不存在或已不可用。</template>
      </div>
      <div class="ed__actions">
        <el-button v-if="session?.userId != null" type="primary" @click="goUserUsage">打开该用户的调用流水</el-button>
        <el-button v-if="session?.userId != null" @click="goUser">查看用户</el-button>
      </div>
    </div>
  </EntityDrawer>
</template>

<style scoped>
.st-head {
  display: flex;
  align-items: center;
  gap: 11px;
  min-width: 0;
}
.st-head__icon {
  display: grid;
  place-items: center;
  flex: none;
  width: 44px;
  height: 44px;
  border: 1px solid #d6e5f6;
  border-radius: 11px;
  background: #f3f8ff;
  color: #245d9f;
}
.st-head__copy {
  min-width: 0;
}
.st-note {
  margin: 0 0 12px;
  padding-bottom: 11px;
  border-bottom: 1px solid var(--zs-line-soft);
}
.st-state {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 24px 3px;
  color: var(--zs-text-muted);
  font-size: 12.5px;
}
.st-spinner {
  width: 14px;
  height: 14px;
  border: 2px solid #c8dbf4;
  border-top-color: var(--zs-accent);
  border-radius: 50%;
  animation: stSpin 0.8s linear infinite;
}
.st-thread {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.st-msg {
  min-width: 0;
  overflow: hidden;
  border: 1px solid #d8e6f6;
  border-radius: 10px;
  background: #f8fbff;
}
.st-msg.is-assistant {
  border-color: #dce8f3;
  background: #fcfdff;
}
.st-msg__head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 4px 10px;
  padding: 7px 10px 6px;
  border-bottom: 1px solid #e6eff9;
}
.st-msg__role {
  color: #1f456c;
  font-size: 11.5px;
  font-weight: 600;
}
.st-msg__meta {
  color: var(--zs-text-muted);
  font-family: var(--zs-font-num);
  font-size: 11px;
}
.st-msg__body {
  margin: 0;
  padding: 9px 10px 10px;
  color: var(--zs-text);
  font-family: var(--zs-font-body);
  font-size: 12.5px;
  line-height: 1.7;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  word-break: break-word;
  tab-size: 2;
}
@keyframes stSpin {
  to { transform: rotate(360deg); }
}
@media (prefers-reduced-motion: reduce) {
  .st-spinner { animation: none; }
}
</style>
