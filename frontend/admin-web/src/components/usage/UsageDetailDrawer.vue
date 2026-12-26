<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { getAdminChatRound, listAdminKeyOptions } from '../../api/model.js'
import {
  fmtFee,
  fmtTime,
  fmtTokens,
  fmtYuan,
  isApiSource,
  isChatSource,
  isNegative,
  sourceLabel,
  usageStatusClass,
  usageStatusDetail,
  usageStatusLabel,
} from './usageFormat.js'
import EntityDrawer from '../EntityDrawer.vue'
import AppIcon from '../AppIcon.vue'
import ModelCover from '../ModelCover.vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  row: { type: Object, default: null },
  catalog: { type: Array, default: () => [] },
  catalogStatus: { type: String, default: 'loading' },
  contracts: { type: Array, default: () => [] },
  contractsError: { type: String, default: '' },
  channels: { type: Array, default: () => [] },
  channelsError: { type: String, default: '' },
  providers: { type: Array, default: () => [] },
})
const emit = defineEmits(['close', 'open-session'])
const router = useRouter()

/* ---------------- 模型 / 合同 / 渠道 映射 ---------------- */
const catalogById = computed(() => {
  const map = {}
  for (const m of props.catalog || []) if (m && m.id != null) map[String(m.id)] = m
  return map
})
const catalogByCode = computed(() => {
  const map = {}
  for (const m of props.catalog || []) if (m && m.modelCode) map[String(m.modelCode)] = m
  return map
})
const contractById = computed(() => {
  const map = {}
  for (const c of props.contracts || []) if (c && c.id != null) map[String(c.id)] = c
  return map
})
const channelById = computed(() => {
  const map = {}
  for (const c of props.channels || []) if (c && c.id != null) map[String(c.id)] = c
  return map
})
const providerById = computed(() => {
  const map = {}
  for (const p of props.providers || []) if (p && p.id != null) map[String(p.id)] = p
  return map
})

/** 先按 modelCatalogId 匹配；目录重排/迁移过时再以唯一 modelCode 兜底；都没有则如实未匹配。 */
function modelForRow(row) {
  if (!row) return null
  if (row.modelCatalogId != null) {
    const hit = catalogById.value[String(row.modelCatalogId)]
    if (hit) return hit
  }
  if (row.modelCode) return catalogByCode.value[String(row.modelCode)] || null
  return null
}

const model = computed(() => modelForRow(props.row))
const modelName = computed(() => {
  const row = props.row
  if (!row) return ''
  return (
    model.value?.displayName ||
    row.modelCode ||
    (row.modelCatalogId != null ? `模型 #${row.modelCatalogId}` : '未记录模型')
  )
})
const modelCode = computed(() => model.value?.modelCode || props.row?.modelCode || '')
const modelLogoSrc = computed(() => {
  const m = model.value
  if (!m) return ''
  return m.logoUrl || m.providerLogo || providerById.value[String(m.providerId)]?.logoUrl || ''
})
const modelSubtitle = computed(() => {
  const m = model.value
  if (!m) return ''
  return [
    m.modelCode,
    m.status === 1 ? '上架' : '下架',
    `售价 入 ${fmtYuan(m.priceIn)} / 出 ${fmtYuan(m.priceOut)}`,
  ]
    .filter(Boolean)
    .join(' · ')
})
const modelMissingText = computed(() => {
  if (model.value) return ''
  if (props.catalogStatus === 'loading') return '模型目录加载中…'
  if (props.catalogStatus === 'error') return '模型目录未加载（无权限或接口失败）'
  const codePart = props.row?.modelCode ? ` ${props.row.modelCode}` : ''
  return `未匹配目录${codePart}（目录中无对应模型）`
})

const selContract = computed(() =>
  props.row?.contractId != null ? contractById.value[String(props.row.contractId)] || null : null,
)
const selChannel = computed(() =>
  props.row?.channelId != null ? channelById.value[String(props.row.channelId)] || null : null,
)

const contractSubtitle = computed(() => {
  const c = selContract.value
  if (!c) return ''
  return [
    c.versionNo,
    c.status === 1 ? '生效' : '失效',
    `采购 入 ${fmtYuan(c.costIn)} / 出 ${fmtYuan(c.costOut)}`,
  ]
    .filter(Boolean)
    .join(' · ')
})
const channelSubtitle = computed(() => {
  const c = selChannel.value
  if (!c) return ''
  const provider = providerById.value[String(c.providerId)] || null
  return [c.status === 1 ? '启用' : '停用', c.protocol || 'openai', provider?.name || c.providerName || '']
    .filter(Boolean)
    .join(' · ')
})

const contractMissingText = computed(() => {
  const row = props.row
  if (!row || row.contractId == null) return '该笔调用未记录合同'
  if (props.contractsError) return `合同信息加载失败或无权限：${props.contractsError}`
  if (!(props.contracts || []).length) return '合同信息未加载或无权限'
  return `合同 #${row.contractId} · 未匹配（可能已删除）`
})
const channelMissingText = computed(() => {
  const row = props.row
  if (!row || row.channelId == null) return '该笔调用未记录渠道'
  if (props.channelsError) return `渠道信息加载失败或无权限：${props.channelsError}`
  if (!(props.channels || []).length) return '渠道信息未加载或无权限'
  return `渠道 #${row.channelId} · 未匹配（可能已删除）`
})

/* ---------------- 调用本身 ---------------- */
const isChat = computed(() => isChatSource(props.row?.source))
const isApi = computed(() => isApiSource(props.row?.source))
const feeNegative = computed(() => isNegative(props.row?.feeAmount))
const totalTokens = computed(() => {
  const row = props.row
  if (!row) return 0
  return Number(row.promptTokens || 0) + Number(row.completionTokens || 0)
})

/* ---------------- API Key 信息（按需，listAdminKeyOptions） ---------------- */
const keyInfo = ref(null)
const keyLoading = ref(false)
const keyError = ref('')
const keyCache = new Map()
let keySeq = 0

function findKey(list, id) {
  if (!Array.isArray(list)) return null
  return list.find((k) => k && String(k.id) === String(id)) || null
}

async function loadKeyInfo() {
  const row = props.row
  const id = row?.apiKeyId
  keyError.value = ''
  if (id == null) {
    keyInfo.value = null
    keyLoading.value = false
    return
  }
  const cacheKey = String(id)
  if (keyCache.has(cacheKey)) {
    keyInfo.value = keyCache.get(cacheKey)
    keyLoading.value = false
    return
  }
  const mySeq = ++keySeq
  keyLoading.value = true
  keyInfo.value = null
  try {
    const params = { limit: 100 }
    if (row.userId != null) params.userId = Number(row.userId)
    let list = await listAdminKeyOptions(params)
    let hit = findKey(list, id)
    if (!hit) {
      // 选中行的归属用户与 Key owner 可能不同，回退全局选项再确认一次。
      list = await listAdminKeyOptions({ limit: 100 })
      hit = findKey(list, id)
    }
    if (mySeq !== keySeq) return
    keyInfo.value = hit
    if (hit) keyCache.set(cacheKey, hit)
  } catch (e) {
    if (mySeq !== keySeq) return
    keyInfo.value = null
    keyError.value = e?.message || '加载 API Key 信息失败'
  } finally {
    if (mySeq === keySeq) keyLoading.value = false
  }
}

/* ---------------- 对话：只在打开抽屉时按需请求 ---------------- */
const chatLoading = ref(false)
const chatLoaded = ref(false)
const chatError = ref('')
const chatRound = ref(null)
let chatSeq = 0

const chatMessages = computed(() => {
  const list = Array.isArray(chatRound.value?.messages) ? chatRound.value.messages : []
  // 后端已只返回 user/assistant；前端仍白名单过滤，绝不渲染 system 或未知角色。
  return list.filter((m) => m && (m.role === 'user' || m.role === 'assistant'))
})
const chatFound = computed(() => !!chatRound.value?.found && chatMessages.value.length > 0)
const chatHasRequestId = computed(() => String(props.row?.requestId || '').trim() !== '')
const chatSession = computed(() => chatRound.value?.session || null)

function messageText(msg) {
  const content = msg?.content
  if (typeof content === 'string') return content
  if (content == null) return ''
  try {
    return typeof content === 'object' ? JSON.stringify(content, null, 2) : String(content)
  } catch {
    return String(content)
  }
}

function messageMeta(msg) {
  return [msg?.modelCode, msg?.createdAt ? fmtTime(msg.createdAt) : ''].filter(Boolean).join(' · ')
}

async function loadChat() {
  const row = props.row
  const mySeq = ++chatSeq
  chatRound.value = null
  chatError.value = ''
  chatLoaded.value = false
  chatLoading.value = false
  if (!row || !isChatSource(row.source)) return
  const requestId = String(row.requestId || '').trim()
  if (!requestId) return
  chatLoading.value = true
  try {
    const res = await getAdminChatRound(requestId)
    if (mySeq !== chatSeq) return
    chatRound.value = res || null
    chatLoaded.value = true
  } catch (e) {
    if (mySeq !== chatSeq) return
    chatError.value = e?.message || '加载对话失败'
  } finally {
    if (mySeq === chatSeq) chatLoading.value = false
  }
}

/* ---------------- 打开 / 关闭 生命周期 ---------------- */
watch(
  () => (props.open ? `open:${props.row?.id ?? ''}` : 'closed'),
  (lifecycle) => {
    const open = lifecycle !== 'closed'
    if (open) {
      loadChat()
      loadKeyInfo()
    } else {
      chatSeq += 1
      keySeq += 1
      chatLoading.value = false
      chatLoaded.value = false
      chatError.value = ''
      chatRound.value = null
      keyLoading.value = false
      keyError.value = ''
      keyInfo.value = null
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
function goUserUsage() {
  if (props.row?.userId != null) go('/user/usage', { userId: String(props.row.userId) })
}
function goKeyUsage() {
  if (props.row?.apiKeyId != null) go('/user/usage', { apiKeyId: String(props.row.apiKeyId) })
}
function goCatalog() {
  if (model.value?.id != null) go('/model/catalog', { focus: String(model.value.id) })
}
function goContract() {
  if (selContract.value?.id != null) go('/model/contracts', { contract: String(selContract.value.id) })
}
function goChannel() {
  if (selChannel.value?.id != null) go('/model/channels', { channel: String(selChannel.value.id) })
}
</script>

<template>
  <EntityDrawer :open="open" label="调用详情" @close="emit('close')">
    <template v-if="row">
      <div class="ed__head">
        <div class="ed__head-main">
          <p class="ed__eyebrow">调用流水 · #{{ row.id }}</p>
          <div class="ed__hero">
            <ModelCover
              :src="modelLogoSrc"
              :name="modelName"
              :mark="model?.markLetter || ''"
              :code="modelCode || modelName"
              :category="model?.category || ''"
              :size="46"
            />
            <div class="ed__hero-copy">
              <div class="ed__hero-name">
                <span>{{ modelName }}</span>
                <span v-if="!model" class="ud-unmatched">{{ modelMissingText }}</span>
              </div>
              <div class="ed__hero-sub">
                request <span class="mono">{{ row.requestId || '未记录' }}</span>
              </div>
            </div>
          </div>
          <div class="ud-meta">
            <span class="num">{{ fmtTime(row.createdAt) }}</span>
            <span class="ud-dot" aria-hidden="true" />
            <span>{{ sourceLabel(row.source) }}</span>
            <span class="ud-dot" aria-hidden="true" />
            <span class="mono">usage #{{ row.id }}</span>
          </div>
        </div>
        <button type="button" class="ed__close" data-autofocus aria-label="关闭调用详情" @click="emit('close')">
          <AppIcon name="x" :size="16" />
        </button>
      </div>

      <div class="ed__body">
        <section class="ed__section">
          <h3>三栏金额 <span class="count">金额单位：元</span></h3>
          <div class="ud-money-grid">
            <div class="ud-money">
              <div class="ud-money__label">用户扣费</div>
              <div class="ud-money__value" :title="fmtYuan(row.userAmount)">{{ fmtYuan(row.userAmount) }}</div>
              <div class="ud-money__hint">用户实际消耗</div>
            </div>
            <div class="ud-money">
              <div class="ud-money__label">上游成本</div>
              <div class="ud-money__value" :title="fmtYuan(row.upstreamAmount)">{{ fmtYuan(row.upstreamAmount) }}</div>
              <div class="ud-money__hint">按合同采购价</div>
            </div>
            <div class="ud-money">
              <div class="ud-money__label">
                中介费
                <span v-if="feeNegative" class="neg-flag">负毛利</span>
              </div>
              <div
                class="ud-money__value"
                :class="{ 'is-negative': feeNegative }"
                :title="fmtFee(row.feeAmount)"
              >{{ fmtFee(row.feeAmount) }}</div>
              <div class="ud-money__hint">用户扣费 − 上游成本</div>
            </div>
          </div>
          <div class="ed-price-row">
            <span>Token 输入 / 输出</span>
            <span class="num">{{ fmtTokens(row.promptTokens) }} / {{ fmtTokens(row.completionTokens) }}</span>
          </div>
          <div class="ed-price-row">
            <span>Token 合计</span>
            <span class="num"><b>{{ fmtTokens(totalTokens) }}</b></span>
          </div>
          <div class="ed-price-row">
            <span>计费状态</span>
            <span>
              <span class="state" :class="usageStatusClass(row.status)" :title="usageStatusDetail(row.status)">
                {{ usageStatusLabel(row.status) }}<template v-if="row.status != null && Number(row.status) !== 1">（{{ usageStatusDetail(row.status) }}）</template>
              </span>
            </span>
          </div>
        </section>

        <section class="ed__section">
          <h3>用户与调用入口</h3>
          <div class="rel-list">
            <button v-if="row.userId != null" type="button" class="rel-tile" @click="goUser">
              <span class="rel-tile__ico"><AppIcon name="user" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">归属用户</span>
                <span class="rel-tile__v">
                  {{ row.nickname || '未设昵称' }}
                  <span class="mono ud-uid">#{{ row.userId }}</span>
                </span>
              <span class="rel-tile__s">查看用户详情 →</span>
              </span>
              <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
            </button>
            <div v-else class="relation-empty">未记录归属用户</div>

            <template v-if="row.apiKeyId != null">
              <div v-if="keyLoading" class="relation-note ud-key-note" role="status">
                <span class="ud-spinner" aria-hidden="true" />
                正在加载 API Key #{{ row.apiKeyId }} 的标题与状态…
              </div>
              <div v-else-if="keyError" class="relation-empty">
                API Key #{{ row.apiKeyId }} 信息加载失败：{{ keyError }}（可能无 Key 查看权限）
                <button type="button" class="link-btn" @click="loadKeyInfo">重试</button>
              </div>
              <button v-else-if="keyInfo" type="button" class="rel-tile" @click="goKeyUsage">
                <span class="rel-tile__ico"><AppIcon name="key" :size="17" /></span>
                <span class="rel-tile__body">
                  <span class="rel-tile__k">用户 API Key</span>
                  <span class="rel-tile__v">{{ keyInfo.title || '未命名 Key' }}</span>
                  <span class="rel-tile__s">
                    <span class="mono">{{ keyInfo.keyPrefix || '—' }}…</span>
                    · {{ keyInfo.status === 1 ? '启用' : '停用' }}
                    · {{ keyInfo.nickname || '未设昵称' }} #{{ keyInfo.userId }}
                    · 查看该 Key 的调用 →
                  </span>
                </span>
                <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
              </button>
              <div v-else class="relation-empty">
                未匹配 Key #{{ row.apiKeyId }}（Key 可能已删除或不在可选列表）
                <button type="button" class="link-btn" @click="goKeyUsage">仅看该 Key 的调用</button>
              </div>
            </template>
            <div v-else-if="isChat" class="relation-empty">网页端 CHAT · 无 API Key</div>
            <div v-else-if="isApi" class="relation-empty">API 调用 · Key 未记录</div>
            <div v-else class="relation-empty">未记录 API Key</div>
          </div>
        </section>

        <section class="ed__section">
          <h3>模型 / 合同 / 渠道</h3>
          <div class="rel-list">
            <button v-if="model" type="button" class="rel-tile" @click="goCatalog">
              <span class="rel-tile__ico"><AppIcon name="layers" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">模型</span>
                <span class="rel-tile__v">{{ model.displayName || model.modelCode || `模型 #${model.id}` }}</span>
                <span class="rel-tile__s">{{ modelSubtitle }}</span>
              </span>
              <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
            </button>
            <div v-else class="rel-tile is-static">
              <span class="rel-tile__ico"><AppIcon name="layers" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">模型</span>
                <span class="rel-tile__v">{{ row.modelCode || (row.modelCatalogId != null ? `模型 #${row.modelCatalogId}` : '未记录模型') }}</span>
                <span class="rel-tile__s">{{ modelMissingText }}</span>
              </span>
            </div>

            <button v-if="selContract" type="button" class="rel-tile" @click="goContract">
              <span class="rel-tile__ico"><AppIcon name="file" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">合同</span>
                <span class="rel-tile__v">{{ selContract.title || `合同 #${selContract.id}` }}</span>
                <span class="rel-tile__s">{{ contractSubtitle }}</span>
              </span>
              <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
            </button>
            <div v-else class="rel-tile is-static">
              <span class="rel-tile__ico"><AppIcon name="file" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">合同</span>
                <span class="rel-tile__v">{{ row.contractId != null ? `合同 #${row.contractId}` : '未记录' }}</span>
                <span class="rel-tile__s">{{ contractMissingText }}</span>
              </span>
            </div>

            <button v-if="selChannel" type="button" class="rel-tile" @click="goChannel">
              <span class="rel-tile__ico"><AppIcon name="route" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">渠道</span>
                <span class="rel-tile__v">{{ selChannel.name || `渠道 #${selChannel.id}` }}</span>
                <span class="rel-tile__s">{{ channelSubtitle }}</span>
              </span>
              <AppIcon class="rel-tile__chev" name="chevronRight" :size="14" />
            </button>
            <div v-else class="rel-tile is-static">
              <span class="rel-tile__ico"><AppIcon name="route" :size="17" /></span>
              <span class="rel-tile__body">
                <span class="rel-tile__k">渠道</span>
                <span class="rel-tile__v">{{ row.channelId != null ? `渠道 #${row.channelId}` : '未记录' }}</span>
                <span class="rel-tile__s">{{ channelMissingText }}</span>
              </span>
            </div>
          </div>
        </section>

        <section class="ed__section">
          <h3>
            对话
            <span v-if="chatFound" class="count">{{ chatMessages.length }} 条 user / assistant 消息</span>
          </h3>

          <div v-if="!isChat" class="relation-empty">
            {{ isApi ? 'API 调用，无网页对话' : '非网页端调用，无网页对话' }}
          </div>
          <div v-else-if="!chatHasRequestId" class="relation-empty">历史记录未保存对话关联</div>
          <div v-else-if="chatLoading" class="relation-note ud-chat-state" role="status">
            <span class="ud-spinner" aria-hidden="true" />
            正在加载本轮对话…
          </div>
          <div v-else-if="chatError" class="relation-empty">
            对话加载失败：{{ chatError }}
            <button type="button" class="link-btn" @click="loadChat">重试</button>
          </div>
          <template v-else-if="chatFound">
            <button
              v-if="chatSession && chatSession.id != null"
              type="button"
              class="ud-chat-session ud-chat-session--link"
              title="查看该会话只读全文"
              @click="emit('open-session', chatSession.id)"
            >
              <span class="ud-chat-session__label">会话</span>
              <b class="num">#{{ chatSession.id }}</b>
              <span class="ud-chat-session__title">{{ chatSession.title || '未命名会话' }}</span>
              <span class="ud-chat-session__cue">查看会话全文 <AppIcon name="chevronRight" :size="12" /></span>
            </button>
            <div v-else class="ud-chat-session">
              <span class="ud-chat-session__label">会话</span>
              <span class="ud-chat-session__title">会话信息未记录</span>
            </div>
            <div class="ud-chat-thread">
              <article
                v-for="(msg, index) in chatMessages"
                :key="msg.id ?? `${msg.role}-${index}`"
                class="ud-chat-msg"
                :class="msg.role === 'user' ? 'is-user' : 'is-assistant'"
              >
                <header class="ud-chat-msg__head">
                  <span class="ud-chat-msg__role">{{ msg.role === 'user' ? '用户消息' : '助手回答' }}</span>
                  <span v-if="messageMeta(msg)" class="ud-chat-msg__meta">{{ messageMeta(msg) }}</span>
                </header>
                <pre class="ud-chat-msg__body">{{ messageText(msg) }}</pre>
              </article>
            </div>
          </template>
          <div v-else class="relation-empty">历史记录未保存对话关联</div>
        </section>

        <div class="ed__actions">
          <el-button v-if="row.userId != null" type="primary" @click="goUserUsage">打开该用户的调用流水</el-button>
          <el-button v-if="row.apiKeyId != null" @click="goKeyUsage">该 Key 的调用流水</el-button>
          <el-button v-if="row.userId != null" @click="goUser">查看用户</el-button>
        </div>
      </div>
    </template>
  </EntityDrawer>
</template>

<style scoped>
.ud-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 7px;
  margin-top: 7px;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.5;
}
.ud-dot {
  width: 2.5px;
  height: 2.5px;
  border-radius: 50%;
  background: #9db6d0;
}
.ud-uid {
  color: var(--zs-text-muted);
  font-family: var(--zs-font-num);
  font-size: 11.5px;
  font-weight: 500;
}
.ud-unmatched {
  color: var(--zs-amber);
  font-size: 11.5px;
  font-weight: 500;
  line-height: 1.5;
  overflow-wrap: anywhere;
}
.ud-money-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  margin-bottom: 5px;
  overflow: hidden;
  border: 1px solid var(--zs-line-soft);
  border-radius: 10px;
  background: #fbfdff;
}
.ud-money {
  min-width: 0;
  padding: 9px 10px 10px;
  border-left: 1px solid var(--zs-line-soft);
}
.ud-money:first-child {
  border-left: 0;
}
.ud-money__label {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 5px;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.4;
  white-space: nowrap;
}
.ud-money__value {
  margin-top: 3px;
  overflow: hidden;
  color: var(--zs-ink);
  font-family: var(--zs-font-num);
  font-variant-numeric: tabular-nums;
  font-size: 16px;
  font-weight: 600;
  line-height: 1.2;
  letter-spacing: -0.01em;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.ud-money__value.is-negative {
  color: var(--zs-red);
}
.ud-money__hint {
  margin-top: 3px;
  color: var(--zs-text-muted);
  font-size: 11px;
  line-height: 1.4;
}
.neg-flag {
  color: var(--zs-red);
  font-size: 11px;
  font-weight: 600;
  line-height: 1.4;
  white-space: nowrap;
}
.ud-key-note {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 8px 2px;
}
.ud-spinner {
  display: inline-block;
  flex: none;
  width: 12px;
  height: 12px;
  border: 2px solid #c8dbf4;
  border-top-color: var(--zs-accent);
  border-radius: 50%;
  animation: udSpin 0.8s linear infinite;
}
.ud-chat-state {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 8px 2px;
}
.ud-chat-session {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 5px;
  margin: 0 0 9px;
  padding: 7px 10px;
  border: 1px solid var(--zs-line-soft);
  border-radius: 8px;
  background: var(--zs-surface-soft);
  color: var(--zs-text);
  font-size: 12px;
  line-height: 1.5;
}
.ud-chat-session__label {
  color: var(--zs-text-muted);
  font-size: 11.5px;
}
.ud-chat-session b {
  font-weight: 600;
  color: var(--zs-ink);
}
.ud-chat-session__title {
  min-width: 0;
  overflow-wrap: anywhere;
}
.ud-chat-session--link {
  width: 100%;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
}
.ud-chat-session--link:hover {
  border-color: #a9c6ec;
  background: #f1f7ff;
}
.ud-chat-session__cue {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  margin-left: auto;
  flex: none;
  color: var(--zs-accent-deep);
  font-size: 11px;
  white-space: nowrap;
}
.ud-chat-thread {
  display: flex;
  flex-direction: column;
  gap: 9px;
  min-width: 0;
}
.ud-chat-msg {
  min-width: 0;
  overflow: hidden;
  border: 1px solid var(--zs-line-soft);
  border-radius: 10px;
  background: #fbfdff;
}
.ud-chat-msg.is-user {
  border-color: #d8e7fa;
  background: #f5f9ff;
}
.ud-chat-msg__head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 3px 10px;
  padding: 7px 11px 6px;
  border-bottom: 1px solid var(--zs-line-soft);
}
.ud-chat-msg__role {
  color: var(--zs-text-secondary);
  font-size: 11.5px;
  font-weight: 600;
  line-height: 1.45;
}
.ud-chat-msg__meta {
  color: var(--zs-text-muted);
  font-family: var(--zs-font-num);
  font-size: 11px;
  line-height: 1.45;
}
.ud-chat-msg__body {
  margin: 0;
  padding: 10px 11px 12px;
  color: var(--zs-text);
  font-family: var(--zs-font-body);
  font-size: 12.5px;
  line-height: 1.7;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  word-break: break-word;
  tab-size: 2;
  -webkit-overflow-scrolling: touch;
}
@media (max-width: 420px) {
  .ud-money {
    padding: 8px 8px 9px;
  }
  .ud-money__value {
    font-size: 14px;
  }
}
@media (prefers-reduced-motion: reduce) {
  .ud-spinner {
    animation: none;
  }
}
@keyframes udSpin {
  to {
    transform: rotate(360deg);
  }
}
</style>
