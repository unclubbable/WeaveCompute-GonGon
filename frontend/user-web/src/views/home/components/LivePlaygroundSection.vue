<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { Check, Code2, Copy, MessageSquare, RotateCcw, Sparkles, Zap } from 'lucide-vue-next'

const viewMode = ref('chat')
const selectedModel = ref('kimi-k3')
const selectedPromptIdx = ref(0)
const codeLang = ref('python')
const copied = ref(false)
const typedChars = ref(0)
const isStreaming = ref(false)
let streamTimer = 0

const models = [
  { id: 'kimi-k3', name: 'Kimi K3', badge: '8折', tps: 94, ttft: '36ms', cost: '¥0.0018' },
  { id: 'glm-5.2', name: 'GLM 5.2', badge: '2.5折', tps: 128, ttft: '24ms', cost: '¥0.0004' },
  { id: 'hunyuan-3', name: 'Hunyuan 3', badge: '高速', tps: 106, ttft: '39ms', cost: '¥0.0009' },
]

const prompts = [
  {
    label: 'FastAPI 令牌桶限流',
    user: '帮我写一个轻量的异步令牌桶限流器，适合模型网关并发控制',
    replies: {
      'kimi-k3': `class TokenBucket:
    def __init__(self, rate: float, cap: int):
        self.rate, self.cap = rate, cap
        self.tokens, self.ts = cap, time.monotonic()

    def allow(self) -> bool:
        now = time.monotonic()
        self.tokens = min(self.cap, self.tokens + (now - self.ts) * self.rate)
        self.ts = now
        if self.tokens >= 1:
            self.tokens -= 1
            return True
        return False`,
      'glm-5.2': `# 推荐结合 Redis Lua 原子脚本实现分布式限流
async def check_quota(redis, api_key: str, limit: int = 60):
    key = f"wc:rl:{api_key}:{int(time.time() // 60)}"
    count = await redis.incr(key)
    if count == 1:
        await redis.expire(key, 60)
    return count <= limit`,
      'hunyuan-3': `建议采用「网关本地滑动窗口 + Redis 异步校对」双层限流：
1. 单节点微秒级拦截突发流量
2. 按 Key 维度配置 RPM / TPM 双阈值
3. 触发限流返回标准 429 与 Retry-After 头`,
    },
  },
  {
    label: 'GPU 推理卡型选型',
    user: '部署 32B 量化模型并发推理，RTX 5090 和 H100 怎么选更划算？',
    replies: {
      'kimi-k3': `• 中小并发 / 成本敏感 → 选 RTX 5090 (32GB)
  单卡 ¥3.20/h，INT4 量化可轻松装下 32B 模型，单请求响应快。
• 高并发 / 长上下文批量 → 选 H100 SXM (80GB)
  FP8 算力与 HBM3 显存带宽优势明显，KV Cache 吞吐翻倍。`,
      'glm-5.2': `性价比结论：
- 日均并发 < 20：单卡 RTX 5090（¥3.20/h）综合成本仅为 H100 的 21%
- 需要 vLLM Continuous Batching 跑满吞吐：推荐 H100 80GB`,
      'hunyuan-3': `按业务阶段推荐：
1. 原型验证：Tesla T4 (16GB) ¥0.68/h
2. 正式上线：RTX 5090 (32GB) ¥3.20/h
3. 峰值扩容：H100 SXM (80GB) ¥14.80/h`,
    },
  },
  {
    label: 'WeaveCompute 接入',
    user: '现有项目已经用了 OpenAI Python SDK，切过来要改多少代码？',
    replies: {
      'kimi-k3': `只需改动 2 行配置，零业务代码侵入：
1. base_url 改为 https://api.weavecompute.cn/v1
2. api_key 替换为控制台签发的 zs-live-xxx
现有流式输出、Function Calling 与多轮上下文全部原样兼容。`,
      'glm-5.2': `from openai import OpenAI

client = OpenAI(
    base_url="https://api.weavecompute.cn/v1",
    api_key="zs-live-88f2••••a91c",
)
# 直接发起 chat.completions.create 即可`,
      'hunyuan-3': `完全兼容 OpenAI v1 协议标准：
- 支持 Python / Node.js / Go SDK
- 支持 Cherry Studio、Cursor、Dify 一键填入接口地址
- 所有模型共享同一账户余额，免去多平台充值`,
    },
  },
]

const currentModel = computed(() => models.find((m) => m.id === selectedModel.value) || models[0])
const currentPrompt = computed(() => prompts[selectedPromptIdx.value])
const fullReply = computed(() => currentPrompt.value.replies[selectedModel.value])
const visibleReply = computed(() => fullReply.value.slice(0, typedChars.value))

const apiSnippet = computed(() => {
  const m = selectedModel.value
  const q = currentPrompt.value.user
  if (codeLang.value === 'curl') {
    return `curl https://api.weavecompute.cn/v1/chat/completions \\
  -H "Authorization: Bearer zs-live-88f2••••••••a91c" \\
  -H "Content-Type: application/json" \\
  -d '{
    "model": "${m}",
    "messages": [{"role": "user", "content": "${q}"}],
    "stream": true
  }'`
  }
  if (codeLang.value === 'node') {
    return `import OpenAI from 'openai'

const client = new OpenAI({
  baseURL: 'https://api.weavecompute.cn/v1',
  apiKey: 'zs-live-88f2••••••••a91c',
})

const stream = await client.chat.completions.create({
  model: '${m}',
  messages: [{ role: 'user', content: '${q}' }],
  stream: true,
})`
  }
  return `from openai import OpenAI

client = OpenAI(
    base_url="https://api.weavecompute.cn/v1",
    api_key="zs-live-88f2••••••••a91c",
)

stream = client.chat.completions.create(
    model="${m}",
    messages=[{"role": "user", "content": "${q}"}],
    stream=True,
)`
})

function startStreaming() {
  window.clearInterval(streamTimer)
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    typedChars.value = fullReply.value.length
    isStreaming.value = false
    return
  }
  typedChars.value = 0
  isStreaming.value = true
  streamTimer = window.setInterval(() => {
    const step = Math.max(2, Math.ceil(fullReply.value.length / 42))
    typedChars.value = Math.min(fullReply.value.length, typedChars.value + step)
    if (typedChars.value >= fullReply.value.length) {
      isStreaming.value = false
      window.clearInterval(streamTimer)
    }
  }, 24)
}

function selectPrompt(idx) {
  selectedPromptIdx.value = idx
  startStreaming()
}

function selectModel(id) {
  selectedModel.value = id
  startStreaming()
}

async function copyCode() {
  try {
    await navigator.clipboard.writeText(apiSnippet.value)
  } catch {
    // ignore in non-https
  }
  copied.value = true
  window.setTimeout(() => {
    copied.value = false
  }, 1500)
}

onMounted(() => {
  startStreaming()
})

onUnmounted(() => {
  window.clearInterval(streamTimer)
})
</script>

<template>
  <section id="playground" class="playground" aria-label="实时交互演示">
    <div class="wrap">
      <div class="pg-head">
        <div>
          <h2>边看边试：实时模型沙盒与统一接口</h2>
          <p>切换模型与问题模板，直观感受流式输出速度与协议接入方式。</p>
        </div>

        <div class="pg-mode-switch" role="tablist" aria-label="沙盒视图">
          <button
            type="button"
            role="tab"
            class="pg-mode-btn"
            :class="{ 'is-active': viewMode === 'chat' }"
            :aria-selected="viewMode === 'chat'"
            @click="viewMode = 'chat'"
          >
            <MessageSquare :size="15" />
            <span>流式问答</span>
          </button>
          <button
            type="button"
            role="tab"
            class="pg-mode-btn"
            :class="{ 'is-active': viewMode === 'code' }"
            :aria-selected="viewMode === 'code'"
            @click="viewMode = 'code'"
          >
            <Code2 :size="15" />
            <span>API 代码</span>
          </button>
        </div>
      </div>

      <div class="pg-stage">
        <aside class="pg-sidebar">
          <div class="pg-block">
            <span class="pg-label">选择模型</span>
            <div class="pg-model-list">
              <button
                v-for="m in models"
                :key="m.id"
                type="button"
                class="pg-model-btn"
                :class="{ 'is-active': selectedModel === m.id }"
                @click="selectModel(m.id)"
              >
                <span class="pg-model-btn__name">{{ m.name }}</span>
                <span class="pg-model-btn__badge">{{ m.badge }}</span>
              </button>
            </div>
          </div>

          <div class="pg-block">
            <span class="pg-label">点选场景提示词</span>
            <div class="pg-prompt-list">
              <button
                v-for="(p, idx) in prompts"
                :key="p.label"
                type="button"
                class="pg-prompt-btn"
                :class="{ 'is-active': selectedPromptIdx === idx }"
                @click="selectPrompt(idx)"
              >
                <Sparkles :size="14" />
                <span>{{ p.label }}</span>
              </button>
            </div>
          </div>

          <div class="pg-telemetry tabular">
            <div>
              <span>生成速率</span>
              <strong>{{ currentModel.tps }} tok/s</strong>
            </div>
            <div>
              <span>首字延迟</span>
              <strong>{{ currentModel.ttft }}</strong>
            </div>
            <div>
              <span>本次预估</span>
              <strong class="text-emerald">{{ currentModel.cost }}</strong>
            </div>
          </div>
        </aside>

        <div class="pg-main">
          <div v-show="viewMode === 'chat'" class="chat-panel">
            <div class="chat-bubble chat-bubble--user">
              <span class="chat-role">You</span>
              <p>{{ currentPrompt.user }}</p>
            </div>

            <div class="chat-bubble chat-bubble--bot">
              <div class="chat-bot-head">
                <span class="chat-role chat-role--bot">
                  <Zap :size="13" />
                  {{ currentModel.name }}
                </span>
                <button type="button" class="replay-btn" @click="startStreaming">
                  <RotateCcw :size="13" />
                  <span>重播流式输出</span>
                </button>
              </div>
              <pre class="chat-stream">{{ visibleReply }}<span v-if="isStreaming" class="cursor" /></pre>
            </div>
          </div>

          <div v-show="viewMode === 'code'" class="code-panel">
            <div class="code-panel__top">
              <div class="lang-tabs">
                <button
                  type="button"
                  :class="{ 'is-active': codeLang === 'python' }"
                  @click="codeLang = 'python'"
                >
                  Python
                </button>
                <button
                  type="button"
                  :class="{ 'is-active': codeLang === 'node' }"
                  @click="codeLang = 'node'"
                >
                  Node.js
                </button>
                <button
                  type="button"
                  :class="{ 'is-active': codeLang === 'curl' }"
                  @click="codeLang = 'curl'"
                >
                  cURL
                </button>
              </div>
              <button type="button" class="copy-btn" @click="copyCode">
                <Check v-if="copied" :size="14" />
                <Copy v-else :size="14" />
                <span>{{ copied ? '已复制' : '复制代码' }}</span>
              </button>
            </div>
            <pre class="code-block"><code>{{ apiSnippet }}</code></pre>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.playground {
  padding: 56px 0 64px;
  background: #ffffff;
  border-top: 1px solid var(--zs-border);
  border-bottom: 1px solid var(--zs-border);
}

.wrap {
  max-width: var(--zs-max);
  margin: 0 auto;
  padding: 0 28px;
}

.pg-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 24px;
}

.pg-head h2 {
  margin: 0 0 6px;
  font-family: var(--zs-font-display);
  font-size: clamp(1.5rem, 2.5vw, 2rem);
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--zs-deep);
}

.pg-head p {
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 0.95rem;
}

.pg-mode-switch {
  display: inline-flex;
  padding: 4px;
  border-radius: 10px;
  background: var(--zs-bg-soft);
  border: 1px solid var(--zs-border);
  flex-shrink: 0;
}

.pg-mode-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 14px;
  border: 0;
  border-radius: 7px;
  background: transparent;
  color: var(--zs-text-muted);
  font-size: 0.86rem;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.16s ease;
}

.pg-mode-btn.is-active {
  background: #ffffff;
  color: var(--zs-accent);
  box-shadow: 0 2px 6px rgba(9, 19, 38, 0.06);
}

.pg-stage {
  display: grid;
  grid-template-columns: 310px minmax(0, 1fr);
  border-radius: var(--zs-radius-lg);
  overflow: hidden;
  border: 1px solid var(--zs-border);
  background: #091326;
  box-shadow: var(--zs-shadow-elevated);
}

.pg-sidebar {
  padding: 20px;
  background: #0d1a33;
  border-right: 1px solid rgba(148, 163, 184, 0.14);
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.pg-label {
  display: block;
  margin-bottom: 10px;
  font-size: 0.74rem;
  font-weight: 700;
  color: #94a3b8;
  letter-spacing: 0.04em;
}

.pg-model-list,
.pg-prompt-list {
  display: grid;
  gap: 7px;
}

.pg-model-btn {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-radius: 9px;
  border: 1px solid rgba(148, 163, 184, 0.14);
  background: rgba(255, 255, 255, 0.03);
  color: #e2e8f0;
  font-size: 0.86rem;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s ease;
}

.pg-model-btn:hover {
  border-color: rgba(96, 165, 250, 0.45);
}

.pg-model-btn.is-active {
  background: rgba(37, 99, 235, 0.24);
  border-color: #3b82f6;
  color: #ffffff;
}

.pg-model-btn__badge {
  padding: 2px 7px;
  border-radius: 99px;
  background: rgba(16, 185, 129, 0.18);
  color: #34d399;
  font-size: 0.7rem;
}

.pg-prompt-btn {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 9px;
  border: 1px solid rgba(148, 163, 184, 0.12);
  background: transparent;
  color: #cbd5e1;
  font-size: 0.84rem;
  font-weight: 500;
  text-align: left;
  cursor: pointer;
  transition: all 0.15s ease;
}

.pg-prompt-btn:hover {
  background: rgba(255, 255, 255, 0.04);
  color: #ffffff;
}

.pg-prompt-btn.is-active {
  background: rgba(6, 182, 212, 0.14);
  border-color: rgba(6, 182, 212, 0.5);
  color: #67e8f9;
}

.pg-telemetry {
  margin-top: auto;
  padding-top: 16px;
  border-top: 1px solid rgba(148, 163, 184, 0.14);
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}

.pg-telemetry > div {
  display: grid;
  gap: 3px;
}

.pg-telemetry span {
  font-size: 0.7rem;
  color: #94a3b8;
}

.pg-telemetry strong {
  font-family: var(--zs-font-mono);
  font-size: 0.84rem;
  color: #ffffff;
}

.text-emerald {
  color: #34d399 !important;
}

.pg-main {
  min-width: 0;
  padding: 24px;
  display: flex;
  flex-direction: column;
}

.chat-panel {
  display: flex;
  flex-direction: column;
  gap: 16px;
  height: 100%;
}

.chat-bubble {
  padding: 16px 18px;
  border-radius: 12px;
}

.chat-bubble--user {
  background: rgba(37, 99, 235, 0.16);
  border: 1px solid rgba(59, 130, 246, 0.28);
  color: #f1f5f9;
}

.chat-bubble--user p {
  margin: 6px 0 0;
  font-size: 0.92rem;
  line-height: 1.55;
}

.chat-bubble--bot {
  flex: 1;
  background: #060d1c;
  border: 1px solid rgba(148, 163, 184, 0.16);
  display: flex;
  flex-direction: column;
}

.chat-bot-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
}

.chat-role {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-family: var(--zs-font-mono);
  font-size: 0.74rem;
  font-weight: 700;
  color: #93c5fd;
}

.chat-role--bot {
  color: #34d399;
}

.replay-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 26px;
  padding: 0 10px;
  border-radius: 6px;
  border: 1px solid rgba(148, 163, 184, 0.2);
  background: rgba(255, 255, 255, 0.04);
  color: #cbd5e1;
  font-size: 0.74rem;
  cursor: pointer;
}

.replay-btn:hover {
  color: #ffffff;
  border-color: rgba(147, 197, 253, 0.45);
}

.chat-stream {
  margin: 0;
  font-family: var(--zs-font-mono);
  font-size: 0.82rem;
  line-height: 1.65;
  color: #e2e8f0;
  white-space: pre-wrap;
  word-break: break-word;
  min-height: 185px;
}

.cursor {
  display: inline-block;
  width: 7px;
  height: 14px;
  margin-left: 2px;
  vertical-align: -2px;
  background: #38bdf8;
  animation: blink 0.75s step-end infinite;
}

@keyframes blink {
  50% {
    opacity: 0;
  }
}

.code-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.code-panel__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.lang-tabs {
  display: inline-flex;
  gap: 4px;
  padding: 3px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.06);
}

.lang-tabs button {
  height: 28px;
  padding: 0 12px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #94a3b8;
  font-family: var(--zs-font-mono);
  font-size: 0.78rem;
  cursor: pointer;
}

.lang-tabs button.is-active {
  background: var(--zs-accent);
  color: #ffffff;
}

.copy-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 30px;
  padding: 0 12px;
  border-radius: 7px;
  border: 1px solid rgba(148, 163, 184, 0.22);
  background: rgba(255, 255, 255, 0.04);
  color: #e2e8f0;
  font-size: 0.78rem;
  cursor: pointer;
}

.code-block {
  flex: 1;
  margin: 0;
  padding: 18px;
  border-radius: 12px;
  background: #060d1c;
  border: 1px solid rgba(148, 163, 184, 0.16);
  font-family: var(--zs-font-mono);
  font-size: 0.82rem;
  line-height: 1.68;
  color: #dbeafe;
  overflow-x: auto;
  min-height: 250px;
}

@media (max-width: 960px) {
  .pg-head {
    flex-direction: column;
    align-items: flex-start;
  }

  .pg-stage {
    grid-template-columns: 1fr;
  }

  .pg-sidebar {
    border-right: 0;
    border-bottom: 1px solid rgba(148, 163, 184, 0.14);
  }
}

@media (max-width: 640px) {
  .wrap {
    padding: 0 16px;
  }

  .pg-main {
    padding: 16px;
  }
}
</style>
