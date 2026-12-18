<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { Activity, Check, Copy, Cpu, KeyRound, Play, RefreshCw, ShieldCheck, Sparkles, Terminal } from 'lucide-vue-next'

const activeStep = ref(0)
const isPaused = ref(false)
const generatedKey = ref('zs-live-9f2a7c8b4e10d321c418')
const keyCopied = ref(false)
const stageSubMode = ref('api') // 'api' | 'gpu'
const gpuBootPhase = ref(2) // 0=idle, 1=booting, 2=running
let cycleTimer = 0
let bootTimer = 0

const steps = [
  {
    num: '01',
    title: '注册领 ¥6 并签发统一密钥',
    subtitle: '点击右侧体验一键生成 Key，自动获赠体验金',
    icon: KeyRound,
  },
  {
    num: '02',
    title: '一行配置接入，或秒级拉起 GPU',
    subtitle: '兼容 Cherry Studio / Cursor，支持算力实例一键部署',
    icon: Terminal,
  },
  {
    num: '03',
    title: '实时遥测监控与透明对账',
    subtitle: 'Token 吞吐、显卡温度与余额流水可视化呈现',
    icon: Activity,
  },
]

const keyPrefixes = ['9f2a7c8b', '3e81d40a', '7c05b29f', '4a92e11d']

function selectStep(idx) {
  activeStep.value = idx
}

function regenerateKey() {
  const rand = keyPrefixes[Math.floor(Math.random() * keyPrefixes.length)]
  const tail = Math.floor(1000 + Math.random() * 9000)
  generatedKey.value = `zs-live-${rand}4e10d3${tail}`
}

async function copyKey() {
  try {
    await navigator.clipboard.writeText(generatedKey.value)
  } catch {
    // ignore
  }
  keyCopied.value = true
  window.setTimeout(() => {
    keyCopied.value = false
  }, 1500)
}

function triggerGpuBoot() {
  window.clearTimeout(bootTimer)
  gpuBootPhase.value = 1
  bootTimer = window.setTimeout(() => {
    gpuBootPhase.value = 2
  }, 900)
}

onMounted(() => {
  if (!window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    cycleTimer = window.setInterval(() => {
      if (!isPaused.value) {
        activeStep.value = (activeStep.value + 1) % 3
      }
    }, 5000)
  }
})

onUnmounted(() => {
  window.clearInterval(cycleTimer)
  window.clearTimeout(bootTimer)
})
</script>

<template>
  <section
    class="onboarding"
    aria-label="三步可视化接入体验"
    @mouseenter="isPaused = true"
    @mouseleave="isPaused = false"
  >
    <div class="wrap">
      <div class="ob-head">
        <h2>3 步可视化交互流程，所见即所得</h2>
        <p>不再啃纯文字教程——点击左侧步骤或直接操作右侧面板，体验从密钥签发到监控的全链路。</p>
      </div>

      <div class="ob-stage">
        <div class="ob-steps" role="tablist" aria-label="上手步骤">
          <button
            v-for="(step, idx) in steps"
            :key="step.num"
            type="button"
            role="tab"
            class="ob-step"
            :class="{ 'is-active': activeStep === idx }"
            :aria-selected="activeStep === idx"
            @click="selectStep(idx)"
          >
            <div class="ob-step__row">
              <span class="ob-step__num tabular">{{ step.num }}</span>
              <span class="ob-step__ico">
                <component :is="step.icon" :size="18" />
              </span>
            </div>
            <h3>{{ step.title }}</h3>
            <p>{{ step.subtitle }}</p>
            <div class="ob-step__progress">
              <span
                class="ob-step__bar"
                :class="{ 'is-running': activeStep === idx && !isPaused, 'is-paused': activeStep === idx && isPaused }"
              />
            </div>
          </button>
        </div>

        <div class="ob-visual" role="tabpanel">
          <Transition name="stage-fade" mode="out-in">
            <!-- Step 1 Visual: Key Vault & Gift Balance -->
            <div v-if="activeStep === 0" key="step-1" class="stage-card">
              <div class="stage-card__bar">
                <span class="stage-pill stage-pill--emerald">
                  <Sparkles :size="13" />
                  新用户 ¥6.00 体验金已到账
                </span>
                <span class="stage-tag">One-Key Vault</span>
              </div>

              <div class="balance-banner">
                <div>
                  <span>当前可用体验余额</span>
                  <strong class="tabular">¥ 6.00</strong>
                </div>
                <div class="balance-badges">
                  <span>API 通用</span>
                  <span>网页问答通用</span>
                </div>
              </div>

              <div class="key-box">
                <div class="key-box__label">统一访问密钥 (Bearer Token)</div>
                <div class="key-box__row">
                  <code class="tabular">{{ generatedKey }}</code>
                  <div class="key-box__actions">
                    <button type="button" class="mini-btn" @click="regenerateKey">
                      <RefreshCw :size="13" />
                      <span>换一个</span>
                    </button>
                    <button type="button" class="mini-btn mini-btn--primary" @click="copyKey">
                      <Check v-if="keyCopied" :size="13" />
                      <Copy v-else :size="13" />
                      <span>{{ keyCopied ? '已复制' : '复制' }}</span>
                    </button>
                  </div>
                </div>
              </div>

              <div class="compat-row">
                <span>即插即用生态：</span>
                <span class="compat-chip">Cherry Studio</span>
                <span class="compat-chip">Cursor</span>
                <span class="compat-chip">ChatBox</span>
                <span class="compat-chip">Dify</span>
              </div>
            </div>

            <!-- Step 2 Visual: 1-Line Swap OR GPU 15s Provisioning -->
            <div v-else-if="activeStep === 1" key="step-2" class="stage-card">
              <div class="stage-card__bar">
                <div class="sub-switch">
                  <button
                    type="button"
                    :class="{ 'is-active': stageSubMode === 'api' }"
                    @click="stageSubMode = 'api'"
                  >
                    <Terminal :size="13" />
                    API 端点切换
                  </button>
                  <button
                    type="button"
                    :class="{ 'is-active': stageSubMode === 'gpu' }"
                    @click="stageSubMode = 'gpu'"
                  >
                    <Cpu :size="13" />
                    GPU 实例启动
                  </button>
                </div>
                <span class="stage-tag">零门槛接入</span>
              </div>

              <div v-if="stageSubMode === 'api'" class="diff-box">
                <div class="diff-line diff-line--old">
                  <span>-</span>
                  <code>base_url = "https://api.openai.com/v1"</code>
                </div>
                <div class="diff-line diff-line--new">
                  <span>+</span>
                  <code>base_url = "https://api.weavecompute.cn/v1"</code>
                </div>
                <div class="diff-note">
                  <ShieldCheck :size="15" />
                  <span>协议路径自动兼容 <code>/v1/chat/completions</code>，不改业务代码即可接入百款模型</span>
                </div>
              </div>

              <div v-else class="gpu-boot-box">
                <div class="gpu-boot-head">
                  <div>
                    <strong>RTX 5090 · 32GB · 天津 A 区</strong>
                    <span>镜像：PyTorch 2.5 + CUDA 12.6</span>
                  </div>
                  <button type="button" class="mini-btn mini-btn--primary" @click="triggerGpuBoot">
                    <Play :size="12" />
                    <span>{{ gpuBootPhase === 1 ? '启动中...' : '模拟启动实例' }}</span>
                  </button>
                </div>

                <div class="boot-timeline">
                  <div class="boot-step is-done">
                    <i /> 分配算力节点
                  </div>
                  <div class="boot-step" :class="gpuBootPhase >= 1 ? 'is-done' : ''">
                    <i /> 挂载 PyTorch 镜像
                  </div>
                  <div class="boot-step" :class="gpuBootPhase === 2 ? 'is-active' : ''">
                    <i /> {{ gpuBootPhase === 2 ? '实例运行中 · SSH / Jupyter 就绪' : '初始化容器...' }}
                  </div>
                </div>
              </div>
            </div>

            <!-- Step 3 Visual: Real-time Telemetry & Ledger -->
            <div v-else key="step-3" class="stage-card">
              <div class="stage-card__bar">
                <span class="stage-pill stage-pill--blue">
                  <Activity :size="13" />
                  实时遥测与消费明细
                </span>
                <span class="stage-tag">Live Telemetry</span>
              </div>

              <div class="telemetry-chart">
                <div class="chart-head">
                  <span>Token 吞吐与 GPU 负载曲线</span>
                  <strong class="tabular">96.4% 稳定</strong>
                </div>
                <svg viewBox="0 0 360 88" class="sparkline" aria-hidden="true">
                  <defs>
                    <linearGradient id="spark-fill" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="0%" stop-color="#3B82F6" stop-opacity="0.38" />
                      <stop offset="100%" stop-color="#3B82F6" stop-opacity="0" />
                    </linearGradient>
                  </defs>
                  <path
                    d="M0 68 C 35 60, 55 34, 90 42 S 145 20, 180 28 S 235 48, 270 22 S 325 14, 360 18 L 360 88 L 0 88 Z"
                    fill="url(#spark-fill)"
                  />
                  <path
                    d="M0 68 C 35 60, 55 34, 90 42 S 145 20, 180 28 S 235 48, 270 22 S 325 14, 360 18"
                    fill="none"
                    stroke="#38BDF8"
                    stroke-width="2.5"
                    stroke-linecap="round"
                  />
                  <circle cx="270" cy="22" r="4" fill="#10B981" />
                  <circle cx="360" cy="18" r="4" fill="#38BDF8" />
                </svg>
              </div>

              <div class="ledger-rows tabular">
                <div class="ledger-row">
                  <span>kimi-k3 · 流式对话 (1,820 tok)</span>
                  <b>- ¥0.03</b>
                </div>
                <div class="ledger-row">
                  <span>RTX 5090 · 按小时算力计费</span>
                  <b>- ¥3.20 /h</b>
                </div>
              </div>
            </div>
          </Transition>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.onboarding {
  padding: 68px 0;
  background: #ffffff;
  border-top: 1px solid var(--zs-border);
  border-bottom: 1px solid var(--zs-border);
}

.wrap {
  max-width: var(--zs-max);
  margin: 0 auto;
  padding: 0 28px;
}

.ob-head {
  max-width: 40rem;
  margin-bottom: 28px;
}

.ob-head h2 {
  margin: 0 0 8px;
  font-family: var(--zs-font-display);
  font-size: clamp(1.55rem, 2.5vw, 2.05rem);
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--zs-deep);
}

.ob-head p {
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 0.96rem;
}

.ob-stage {
  display: grid;
  grid-template-columns: 0.95fr 1.15fr;
  gap: 24px;
  align-items: stretch;
}

.ob-steps {
  display: grid;
  gap: 12px;
}

.ob-step {
  position: relative;
  text-align: left;
  padding: 18px 20px;
  border-radius: var(--zs-radius-md);
  border: 1px solid var(--zs-border);
  background: var(--zs-surface-subtle);
  cursor: pointer;
  overflow: hidden;
  transition: all 0.2s ease;
}

.ob-step:hover {
  border-color: rgba(37, 99, 235, 0.32);
  background: #ffffff;
}

.ob-step.is-active {
  background: #ffffff;
  border-color: var(--zs-accent);
  box-shadow: 0 10px 28px rgba(37, 99, 235, 0.08);
}

.ob-step__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.ob-step__num {
  padding: 3px 9px;
  border-radius: 6px;
  background: var(--zs-bg-soft);
  color: var(--zs-accent-mid);
  font-family: var(--zs-font-mono);
  font-size: 0.76rem;
  font-weight: 700;
}

.ob-step.is-active .ob-step__num {
  background: var(--zs-accent);
  color: #ffffff;
}

.ob-step__ico {
  color: var(--zs-text-muted);
}

.ob-step.is-active .ob-step__ico {
  color: var(--zs-accent);
}

.ob-step h3 {
  margin: 0 0 4px;
  font-size: 1.02rem;
  font-weight: 700;
  color: var(--zs-deep);
}

.ob-step p {
  margin: 0;
  font-size: 0.84rem;
  color: var(--zs-text-muted);
}

.ob-step__progress {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 3px;
  background: transparent;
}

.ob-step__bar {
  display: block;
  height: 100%;
  width: 0;
  background: linear-gradient(90deg, #2563eb 0%, #06b6d4 100%);
}

.ob-step__bar.is-running {
  animation: stepProgress 5s linear forwards;
}

.ob-step__bar.is-paused {
  width: 100%;
}

@keyframes stepProgress {
  from {
    width: 0%;
  }
  to {
    width: 100%;
  }
}

.ob-visual {
  border-radius: var(--zs-radius-lg);
  background: linear-gradient(155deg, #091326 0%, #102145 100%);
  padding: 24px;
  color: #ffffff;
  box-shadow: var(--zs-shadow-elevated);
  display: flex;
  flex-direction: column;
  justify-content: center;
  min-height: 324px;
}

.stage-card {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.stage-card__bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.stage-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: 99px;
  font-size: 0.76rem;
  font-weight: 700;
}

.stage-pill--emerald {
  background: rgba(16, 185, 129, 0.18);
  color: #6ee7b7;
}

.stage-pill--blue {
  background: rgba(59, 130, 246, 0.22);
  color: #93c5fd;
}

.stage-tag {
  font-family: var(--zs-font-mono);
  font-size: 0.72rem;
  color: #94a3b8;
}

.balance-banner {
  padding: 16px 18px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(148, 163, 184, 0.18);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.balance-banner span {
  display: block;
  font-size: 0.74rem;
  color: #94a3b8;
}

.balance-banner strong {
  font-size: 1.5rem;
  font-weight: 800;
  color: #ffffff;
}

.balance-badges {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.balance-badges span {
  padding: 3px 9px;
  border-radius: 6px;
  background: rgba(37, 99, 235, 0.25);
  color: #bfdbfe;
  font-size: 0.72rem;
  font-weight: 600;
}

.key-box {
  padding: 14px 16px;
  border-radius: 12px;
  background: #060d1c;
  border: 1px solid rgba(148, 163, 184, 0.16);
}

.key-box__label {
  font-size: 0.72rem;
  color: #94a3b8;
  margin-bottom: 8px;
}

.key-box__row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.key-box__row code {
  font-family: var(--zs-font-mono);
  font-size: 0.84rem;
  color: #38bdf8;
}

.key-box__actions {
  display: inline-flex;
  gap: 6px;
}

.mini-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 30px;
  padding: 0 11px;
  border-radius: 7px;
  border: 1px solid rgba(148, 163, 184, 0.24);
  background: rgba(255, 255, 255, 0.05);
  color: #e2e8f0;
  font-size: 0.76rem;
  font-weight: 600;
  cursor: pointer;
}

.mini-btn--primary {
  border-color: transparent;
  background: var(--zs-accent);
  color: #ffffff;
}

.compat-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
  font-size: 0.76rem;
  color: #94a3b8;
}

.compat-chip {
  padding: 3px 9px;
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.06);
  color: #e2e8f0;
  font-weight: 600;
}

.sub-switch {
  display: inline-flex;
  gap: 4px;
  padding: 3px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.07);
}

.sub-switch button {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 28px;
  padding: 0 10px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #94a3b8;
  font-size: 0.76rem;
  font-weight: 600;
  cursor: pointer;
}

.sub-switch button.is-active {
  background: var(--zs-accent);
  color: #ffffff;
}

.diff-box {
  padding: 16px;
  border-radius: 12px;
  background: #060d1c;
  border: 1px solid rgba(148, 163, 184, 0.16);
  display: grid;
  gap: 10px;
}

.diff-line {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 12px;
  border-radius: 8px;
  font-family: var(--zs-font-mono);
  font-size: 0.8rem;
  overflow-x: auto;
}

.diff-line--old {
  background: rgba(239, 68, 68, 0.12);
  color: #fca5a5;
}

.diff-line--new {
  background: rgba(16, 185, 129, 0.14);
  color: #6ee7b7;
}

.diff-note {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 0.8rem;
  color: #cbd5e1;
}

.diff-note svg {
  color: #38bdf8;
  flex-shrink: 0;
}

.gpu-boot-box {
  padding: 16px;
  border-radius: 12px;
  background: #060d1c;
  border: 1px solid rgba(148, 163, 184, 0.16);
}

.gpu-boot-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-bottom: 14px;
  border-bottom: 1px solid rgba(148, 163, 184, 0.14);
}

.gpu-boot-head strong {
  display: block;
  font-size: 0.92rem;
}

.gpu-boot-head span {
  font-size: 0.76rem;
  color: #94a3b8;
}

.boot-timeline {
  margin-top: 14px;
  display: grid;
  gap: 10px;
}

.boot-step {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 0.82rem;
  color: #64748b;
}

.boot-step i {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: #334155;
}

.boot-step.is-done {
  color: #cbd5e1;
}

.boot-step.is-done i {
  background: #3b82f6;
}

.boot-step.is-active {
  color: #6ee7b7;
  font-weight: 600;
}

.boot-step.is-active i {
  background: #10b981;
  box-shadow: 0 0 0 4px rgba(16, 185, 129, 0.25);
}

.telemetry-chart {
  padding: 14px 16px 8px;
  border-radius: 12px;
  background: #060d1c;
  border: 1px solid rgba(148, 163, 184, 0.16);
}

.chart-head {
  display: flex;
  justify-content: space-between;
  font-size: 0.78rem;
  color: #94a3b8;
  margin-bottom: 8px;
}

.chart-head strong {
  color: #34d399;
}

.sparkline {
  width: 100%;
  height: 82px;
}

.ledger-rows {
  display: grid;
  gap: 8px;
}

.ledger-row {
  display: flex;
  justify-content: space-between;
  padding: 10px 14px;
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.05);
  font-size: 0.82rem;
  color: #cbd5e1;
}

.ledger-row b {
  font-family: var(--zs-font-mono);
  color: #93c5fd;
}

.stage-fade-enter-active,
.stage-fade-leave-active {
  transition: opacity 0.22s ease, transform 0.22s ease;
}

.stage-fade-enter-from {
  opacity: 0;
  transform: translateY(6px);
}

.stage-fade-leave-to {
  opacity: 0;
  transform: translateY(-6px);
}

@media (max-width: 960px) {
  .ob-stage {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .wrap {
    padding: 0 16px;
  }

  .ob-visual {
    padding: 18px;
  }
}
</style>
