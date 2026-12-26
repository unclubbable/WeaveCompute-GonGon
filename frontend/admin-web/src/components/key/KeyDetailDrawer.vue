<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { queryAdminUsage } from '../../api/bill.js'
import { fmtTime, fmtTokens, fmtYuan, sourceLabel } from '../usage/usageFormat.js'
import EntityDrawer from '../EntityDrawer.vue'
import AppIcon from '../AppIcon.vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  row: { type: Object, default: null },
  canEdit: { type: Boolean, default: false },
})
const emit = defineEmits(['close', 'toggle-status', 'reset', 'delete'])
const router = useRouter()

const ZERO_USAGE = {
  calls: 0,
  promptTokens: 0,
  completionTokens: 0,
  totalTokens: 0,
  userAmount: 0,
  lastUsedAt: null,
}

const usage = computed(() => ({ ...ZERO_USAGE, ...(props.row?.usage || {}) }))
const calls = computed(() => Number(usage.value.calls || 0))
const hasCalls = computed(() => calls.value > 0)
const usageState = computed(() => props.row?.usageState || (hasCalls.value ? 'USED' : 'NEVER'))
const usageStateLabel = computed(() => (hasCalls.value ? '有调用' : '从未使用'))

/* ---------------- 最近调用：打开抽屉时按需请求（pageSize=5） ---------------- */
const recent = ref([])
const recentLoading = ref(false)
const recentError = ref('')
let recentSeq = 0

async function loadRecent() {
  const row = props.row
  const mySeq = ++recentSeq
  recentError.value = ''
  if (!row?.id) {
    recent.value = []
    recentLoading.value = false
    return
  }
  recentLoading.value = true
  try {
    const data = await queryAdminUsage({ apiKeyId: row.id, pageSize: 5 })
    if (mySeq !== recentSeq) return
    recent.value = Array.isArray(data?.items) ? data.items : []
  } catch (e) {
    if (mySeq !== recentSeq) return
    recent.value = []
    recentError.value = e?.message || '加载最近调用失败'
  } finally {
    if (mySeq === recentSeq) recentLoading.value = false
  }
}

watch(
  () => (props.open ? `open:${props.row?.id ?? ''}` : 'closed'),
  (lifecycle) => {
    if (lifecycle !== 'closed') {
      loadRecent()
    } else {
      recentSeq += 1
      recentLoading.value = false
      recentError.value = ''
      recent.value = []
    }
  },
  { immediate: true },
)

/* ---------------- 关系跳转 ---------------- */
function go(path, query) {
  emit('close')
  router.push({ path, query })
}
function goUser() {
  if (props.row?.userId != null) go('/user/clients', { userId: String(props.row.userId) })
}
function goUsage() {
  const row = props.row
  if (!row?.id) return
  const query = { apiKeyId: String(row.id) }
  if (row.userId != null) query.userId = String(row.userId)
  go('/user/usage', query)
}
function goUsageId(call) {
  if (call?.id != null) go('/user/usage', { usageId: String(call.id) })
}
</script>

<template>
  <EntityDrawer :open="open" label="Key 详情" @close="emit('close')">
    <template v-if="row">
      <div class="ed__head">
        <div class="ed__head-main">
          <p class="ed__eyebrow">用户 Key · #{{ row.id }}</p>
          <h2 class="ed__title">{{ row.title || '未命名 Key' }}</h2>
          <div class="ed__sub">
            <span class="mono">{{ row.keyPrefix || '—' }}…</span>
            <span> · {{ row.status === 1 ? '启用' : '停用' }} · 仅展示脱敏前缀</span>
          </div>
        </div>
        <button type="button" class="ed__close" data-autofocus aria-label="关闭 Key 详情" @click="emit('close')">
          <AppIcon name="x" :size="16" />
        </button>
      </div>

      <div class="ed__body">
        <section class="ed__section">
          <h3>归属用户</h3>
          <div class="rel-list">
            <button v-if="row.userId != null" type="button" class="rel-tile" @click="goUser">
              <span class="rel-tile__ico"><AppIcon name="user" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">用户</span>
                <span class="rel-tile__v">
                  {{ row.nickname || '未设昵称' }}
                  <span class="mono kd-uid">#{{ row.userId }}</span>
                </span>
              <span class="rel-tile__s">查看用户详情 →</span>
              </span>
              <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
            </button>
            <div v-else class="relation-empty">未记录归属用户</div>
          </div>
        </section>

        <section class="ed__section">
          <h3>Key 信息 <span class="count">无明文密钥</span></h3>
          <div class="ed-price-row">
            <span>脱敏前缀</span>
            <span class="mono">{{ row.keyPrefix || '—' }}…</span>
          </div>
          <div class="ed-price-row">
            <span>状态</span>
            <span>
              <span class="state" :class="row.status === 1 ? 'ok' : 'off'">{{ row.status === 1 ? '启用' : '停用' }}</span>
            </span>
          </div>
          <div class="ed-price-row">
            <span>创建时间</span>
            <span class="num">{{ fmtTime(row.createdAt) }}</span>
          </div>
          <div class="ed-price-row">
            <span>最近更新</span>
            <span class="num">{{ fmtTime(row.updatedAt) }}</span>
          </div>
          <div v-if="row.remark" class="ed-price-row">
            <span>备注</span>
            <span class="kd-remark">{{ row.remark }}</span>
          </div>
        </section>

        <section class="ed__section">
          <h3>
            用量汇总
            <span class="count">{{ usageStateLabel }}<template v-if="usageState === 'USED'"> · 由调用流水汇总</template></span>
          </h3>
          <div v-if="!hasCalls" class="relation-empty kd-never">
            从未使用：暂无调用记录，Token 与消费均为 0。
          </div>
          <div class="ed-price-row">
            <span>调用次数</span>
            <span class="num"><b>{{ fmtTokens(calls) }}</b> 次</span>
          </div>
          <div class="ed-price-row">
            <span>输入 Token</span>
            <span class="num">{{ fmtTokens(usage.promptTokens) }}</span>
          </div>
          <div class="ed-price-row">
            <span>输出 Token</span>
            <span class="num">{{ fmtTokens(usage.completionTokens) }}</span>
          </div>
          <div class="ed-price-row">
            <span>Token 合计</span>
            <span class="num">{{ fmtTokens(usage.totalTokens) }}</span>
          </div>
          <div class="ed-price-row">
            <span>消费</span>
            <span class="num"><b>{{ fmtYuan(usage.userAmount) }}</b></span>
          </div>
          <div class="ed-price-row">
            <span>最近使用</span>
            <span class="num">{{ usage.lastUsedAt ? fmtTime(usage.lastUsedAt) : '从未使用' }}</span>
          </div>
        </section>

        <section class="ed__section">
          <h3>
            最近调用
            <span class="count">最多 5 条</span>
            <button
              v-if="!recentLoading && !recentError && recent.length"
              type="button"
              class="more"
              @click="goUsage"
            >查看全部 →</button>
          </h3>

          <div v-if="recentLoading" class="relation-note kd-recent-state" role="status">
            <span class="kd-spinner" aria-hidden="true" />
            正在加载最近调用…
          </div>
          <div v-else-if="recentError" class="relation-empty">
            最近调用加载失败：{{ recentError }}
            <span class="kd-error-hint">（可能无调用流水查看权限）</span>
            <button type="button" class="link-btn" @click="loadRecent">重试</button>
          </div>
          <div v-else-if="!recent.length" class="relation-empty">暂无调用记录</div>
          <div v-else class="drawer-list">
            <button
              v-for="call in recent"
              :key="call.id"
              type="button"
              class="drawer-row"
            :aria-label="`查看调用 #${call.id} 的详情`"
              @click="goUsageId(call)"
            >
              <span class="drawer-row__body">
                <span class="drawer-row__name">{{ call.modelCode || '未记录模型' }}</span>
                <span class="drawer-row__sub">
                  {{ fmtTime(call.createdAt) }} · {{ sourceLabel(call.source) }} · Token {{ fmtTokens(call.promptTokens) }} / {{ fmtTokens(call.completionTokens) }}
                </span>
              </span>
              <span class="drawer-row__meta">
                <b>{{ fmtYuan(call.userAmount) }}</b>
                <span>查看调用</span>
              </span>
              <AppIcon class="drawer-row__chev" name="chevronRight" :size="14" />
            </button>
          </div>
        </section>

        <div class="ed__actions">
          <el-button type="primary" @click="goUsage">打开该 Key 的调用流水</el-button>
          <el-button v-if="row.userId != null" @click="goUser">查看该用户</el-button>
          <template v-if="canEdit">
            <el-button :type="row.status === 1 ? 'warning' : 'success'" plain @click="emit('toggle-status', row)">
              {{ row.status === 1 ? '停用 Key' : '启用 Key' }}
            </el-button>
            <el-button @click="emit('reset', row)">重置密钥</el-button>
            <el-button type="danger" plain @click="emit('delete', row)">删除 Key</el-button>
          </template>
        </div>
      </div>
    </template>
  </EntityDrawer>
</template>

<style scoped>
.kd-uid {
  color: var(--zs-text-muted);
  font-family: var(--zs-font-num);
  font-size: 11.5px;
  font-weight: 500;
}
.kd-remark {
  max-width: 70%;
  overflow-wrap: anywhere;
  font-size: 12px;
  line-height: 1.6;
}
.kd-never {
  margin-bottom: 6px;
}
.kd-recent-state {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 8px 2px;
}
.kd-spinner {
  display: inline-block;
  flex: none;
  width: 12px;
  height: 12px;
  border: 2px solid #c8dbf4;
  border-top-color: var(--zs-accent);
  border-radius: 50%;
  animation: kdSpin 0.8s linear infinite;
}
.kd-error-hint {
  color: var(--zs-text-muted);
  font-size: 11.5px;
}
@keyframes kdSpin {
  to {
    transform: rotate(360deg);
  }
}
@media (prefers-reduced-motion: reduce) {
  .kd-spinner {
    animation: none;
  }
}
</style>
