<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { ArrowUpRight, Check, Cpu, Layers, Sparkles, Terminal, Zap } from 'lucide-vue-next'
import gpuCard3d from '../../../assets/gpu-card-3d.jpg'
import modelCard3d from '../../../assets/model-card-3d.jpg'

const activeTab = ref('gpu')
const canvasRef = ref(null)
let rafId = 0
let mouse = { x: -999, y: -999 }

const workspaceTabs = [
  { key: 'gpu', label: 'GPU-Cloud', icon: Cpu, hint: 'RTX 5090 / H100 弹性算力按小时即开即用' },
  { key: 'model', label: 'AI 模型广场', icon: Layers, hint: '100+ 主流模型低至 8 折 · OpenAI 协议兼容' },
  { key: 'key', label: 'One-Key 网关', icon: Zap, hint: '单个 Bearer zs-xxx 密钥直连全网模型上游' },
  { key: 'agent', label: 'Weave Agent', icon: Terminal, hint: '桌面智能体客户端 · 即将开放内测' },
]

function onHeroPointerMove(e) {
  const rect = e.currentTarget.getBoundingClientRect()
  mouse.x = e.clientX - rect.left
  mouse.y = e.clientY - rect.top
}

function onHeroPointerLeave() {
  mouse.x = -999
  mouse.y = -999
}

function initWeaveCanvas() {
  const canvas = canvasRef.value
  if (!canvas) return
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return

  const ctx = canvas.getContext('2d')
  if (!ctx) return

  let w = 0
  let h = 0
  const dpr = Math.min(window.devicePixelRatio || 1, 2)

  function resize() {
    const parent = canvas.parentElement
    if (!parent) return
    w = parent.clientWidth
    h = parent.clientHeight
    canvas.width = w * dpr
    canvas.height = h * dpr
    canvas.style.width = `${w}px`
    canvas.style.height = `${h}px`
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  }

  resize()
  window.addEventListener('resize', resize)

  const nodes = Array.from({ length: 28 }, (_, i) => ({
    x: (i * 97) % Math.max(w, 800),
    y: (i * 131) % Math.max(h, 500),
    vx: (Math.sin(i * 1.7) * 0.28),
    vy: (Math.cos(i * 2.3) * 0.24),
    r: 1.6 + (i % 3) * 0.7,
  }))

  let t = 0
  function draw() {
    t += 0.008
    ctx.clearRect(0, 0, w, h)

    // Subtle flowing weave waves
    for (let wave = 0; wave < 3; wave++) {
      ctx.beginPath()
      const baseY = h * (0.28 + wave * 0.22)
      for (let x = 0; x <= w; x += 28) {
        const y =
          baseY +
          Math.sin(x * 0.004 + t + wave * 1.4) * 26 +
          Math.cos(x * 0.002 - t * 0.7) * 14
        if (x === 0) ctx.moveTo(x, y)
        else ctx.lineTo(x, y)
      }
      ctx.strokeStyle =
        wave === 1 ? 'rgba(6, 182, 212, 0.08)' : 'rgba(37, 99, 235, 0.07)'
      ctx.lineWidth = 1.2
      ctx.stroke()
    }

    // Floating network nodes
    for (let i = 0; i < nodes.length; i++) {
      const n = nodes[i]
      n.x += n.vx
      n.y += n.vy
      if (n.x < 0 || n.x > w) n.vx *= -1
      if (n.y < 0 || n.y > h) n.vy *= -1

      const dxm = n.x - mouse.x
      const dym = n.y - mouse.y
      const distMouse = Math.hypot(dxm, dym)
      const glow = distMouse < 180 ? 1 - distMouse / 180 : 0

      for (let j = i + 1; j < nodes.length; j++) {
        const m = nodes[j]
        const dist = Math.hypot(n.x - m.x, n.y - m.y)
        if (dist < 145) {
          ctx.beginPath()
          ctx.moveTo(n.x, n.y)
          ctx.lineTo(m.x, m.y)
          ctx.strokeStyle = `rgba(37, 99, 235, ${(1 - dist / 145) * (0.09 + glow * 0.14)})`
          ctx.lineWidth = 1
          ctx.stroke()
        }
      }

      ctx.beginPath()
      ctx.arc(n.x, n.y, n.r + glow * 1.8, 0, Math.PI * 2)
      ctx.fillStyle = glow > 0.2 ? 'rgba(6, 182, 212, 0.55)' : 'rgba(37, 99, 235, 0.22)'
      ctx.fill()
    }

    rafId = requestAnimationFrame(draw)
  }

  rafId = requestAnimationFrame(draw)

  return () => {
    window.removeEventListener('resize', resize)
    cancelAnimationFrame(rafId)
  }
}

let cleanupCanvas = null
onMounted(() => {
  cleanupCanvas = initWeaveCanvas()
})

onUnmounted(() => {
  if (cleanupCanvas) cleanupCanvas()
})
</script>

<template>
  <section
    class="hero"
    aria-label="WeaveCompute 核心入口"
    @mousemove="onHeroPointerMove"
    @mouseleave="onHeroPointerLeave"
  >
    <canvas ref="canvasRef" class="hero__canvas" aria-hidden="true" />

    <div class="hero__wrap">
      <div class="workspace-frame">
        <div class="workspace-frame__top">
          <div class="window-dots" aria-hidden="true">
            <span class="dot dot--red" />
            <span class="dot dot--yellow" />
            <span class="dot dot--green" />
          </div>

          <div class="workspace-tabs" role="tablist" aria-label="产品能力切换">
            <button
              v-for="tab in workspaceTabs"
              :key="tab.key"
              type="button"
              role="tab"
              class="ws-tab"
              :class="{ 'is-active': activeTab === tab.key }"
              :aria-selected="activeTab === tab.key"
              @click="activeTab = tab.key"
            >
              <component :is="tab.icon" :size="14" :stroke-width="2" />
              <span>{{ tab.label }}</span>
            </button>
          </div>

          <div class="workspace-pulse">
            <i aria-hidden="true" />
            <span>{{ workspaceTabs.find((t) => t.key === activeTab)?.hint }}</span>
          </div>
        </div>

        <div class="hero__grid">
          <div class="hero__left">
            <h1>
              一个平台<br />
              连接 <span class="hl-blue">AI 模型</span> 与 <span class="hl-cyan">GPU 算力</span><br />
              让灵感即刻落地
            </h1>

            <ul class="hero__hooks">
              <li>
                <span class="hook-ico"><Check :size="13" :stroke-width="2.6" /></span>
                <span>买卡成本高？GPU 弹性按小时租用，秒级启动随时释放</span>
              </li>
              <li>
                <span class="hook-ico"><Check :size="13" :stroke-width="2.6" /></span>
                <span>多模型对接繁琐？100+ 主流大模型一个 Key 统一调用</span>
              </li>
              <li>
                <span class="hook-ico"><Check :size="13" :stroke-width="2.6" /></span>
                <span>算力与费用不透明？实时监控指标与消费明细同屏可见</span>
              </li>
            </ul>

            <div class="hero__cta-row">
              <div class="cta-gift-wrap">
                <span class="cta-gift-badge">
                  <Sparkles :size="11" />
                  注册送 ¥6 体验金
                </span>
                <RouterLink class="btn btn--primary" to="/register">
                  免费注册即刻体验
                </RouterLink>
              </div>
              <a class="btn btn--ghost" href="#playground">在线试跑大模型</a>
            </div>
          </div>

          <div class="hero__cards">
            <RouterLink
              to="/compute"
              class="p-card p-card--gpu"
              :class="{ 'is-spotlight': activeTab === 'gpu' || activeTab === 'agent' }"
            >
              <div class="p-card__copy">
                <span class="p-card__tag">ELASTIC GPU</span>
                <h2><em>GPU</em> 算力服务</h2>
                <p>RTX 5090 / H100 弹性调度，按小时计费，覆盖训练推理全场景，随用随开随时释放。</p>
              </div>
              <div class="p-card__art">
                <img :src="gpuCard3d" alt="GPU 算力集群三维结构" />
              </div>
              <span class="p-card__go" aria-hidden="true">
                <ArrowUpRight :size="18" :stroke-width="2" />
              </span>
            </RouterLink>

            <RouterLink
              to="/plaza"
              class="p-card p-card--model"
              :class="{ 'is-spotlight': activeTab === 'model' || activeTab === 'key' }"
            >
              <div class="p-card__copy">
                <span class="p-card__tag">ONE-KEY API</span>
                <h2><em>AI</em> 模型服务</h2>
                <p>覆盖 DeepSeek、Kimi、GLM 等百余款模型，一个 Key 统一调用，零代码改造直接切换。</p>
              </div>
              <div class="p-card__art">
                <img :src="modelCard3d" alt="AI 模型服务三维核心" />
              </div>
              <span class="p-card__go" aria-hidden="true">
                <ArrowUpRight :size="18" :stroke-width="2" />
              </span>
            </RouterLink>
          </div>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.hero {
  position: relative;
  padding: 28px 0 40px;
  overflow: hidden;
  background: radial-gradient(70% 80% at 50% 0%, #e8f1ff 0%, var(--zs-bg) 70%);
}

.hero__canvas {
  position: absolute;
  inset: 0;
  pointer-events: none;
}

.hero__wrap {
  position: relative;
  z-index: 1;
  max-width: var(--zs-max);
  margin: 0 auto;
  padding: 0 28px;
}

.workspace-frame {
  border-radius: var(--zs-radius-xl);
  background: rgba(255, 255, 255, 0.86);
  border: 1px solid rgba(255, 255, 255, 0.95);
  box-shadow:
    0 24px 64px rgba(9, 19, 38, 0.08),
    inset 0 1px 0 rgba(255, 255, 255, 0.9);
  backdrop-filter: blur(18px);
  overflow: hidden;
}

.workspace-frame__top {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 12px 20px;
  background: rgba(248, 251, 255, 0.9);
  border-bottom: 1px solid var(--zs-border);
  overflow-x: auto;
}

.window-dots {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
}

.dot--red {
  background: #ff5f57;
}

.dot--yellow {
  background: #febc2e;
}

.dot--green {
  background: #28c840;
}

.workspace-tabs {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-shrink: 0;
}

.ws-tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 30px;
  padding: 0 12px;
  border: 1px solid transparent;
  border-radius: 7px;
  background: transparent;
  color: var(--zs-text-muted);
  font-size: 0.8rem;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.16s ease;
  white-space: nowrap;
}

.ws-tab:hover {
  color: var(--zs-deep);
  background: rgba(37, 99, 235, 0.06);
}

.ws-tab.is-active {
  background: #ffffff;
  color: var(--zs-accent);
  border-color: rgba(37, 99, 235, 0.22);
  box-shadow: 0 2px 6px rgba(9, 19, 38, 0.05);
}

.workspace-pulse {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 0.78rem;
  color: var(--zs-text-muted);
  white-space: nowrap;
}

.workspace-pulse i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--zs-emerald);
  box-shadow: 0 0 0 3px rgba(16, 185, 129, 0.2);
}

.hero__grid {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(0, 0.95fr);
  align-items: center;
  gap: 32px;
  padding: 44px 40px 48px;
}

.hero__left {
  min-width: 0;
}

.hero__left h1 {
  margin: 0;
  font-family: var(--zs-font-display);
  font-size: clamp(2.1rem, 3.8vw, 3.2rem);
  font-weight: 800;
  line-height: 1.18;
  letter-spacing: -0.03em;
  color: var(--zs-deep);
}

.hl-blue {
  color: var(--zs-accent);
}

.hl-cyan {
  color: #0284c7;
}

.hero__hooks {
  margin: 24px 0 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 11px;
}

.hero__hooks li {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 0.94rem;
  font-weight: 500;
  color: var(--zs-text-secondary);
}

.hook-ico {
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background: var(--zs-accent-ice);
  color: var(--zs-accent);
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.hero__cta-row {
  margin-top: 34px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 14px;
}

.cta-gift-wrap {
  position: relative;
  display: inline-flex;
}

.cta-gift-badge {
  position: absolute;
  top: -12px;
  right: -10px;
  z-index: 2;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 9px;
  border-radius: 99px;
  background: linear-gradient(90deg, #10b981 0%, #059669 100%);
  color: #ffffff;
  font-size: 0.72rem;
  font-weight: 700;
  box-shadow: 0 4px 12px rgba(16, 185, 129, 0.35);
  pointer-events: none;
  animation: badgeFloat 2.8s ease-in-out infinite;
}

@keyframes badgeFloat {
  0%,
  100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(-2px);
  }
}

.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 48px;
  padding: 0 24px;
  border-radius: 12px;
  font-size: 0.96rem;
  font-weight: 700;
  transition: transform 0.18s ease, box-shadow 0.18s ease, background 0.18s ease, border-color 0.18s ease;
}

.btn--primary {
  background: var(--zs-deep);
  color: #ffffff;
  box-shadow: 0 10px 24px rgba(9, 19, 38, 0.18);
}

.btn--primary:hover {
  background: var(--zs-accent);
  transform: translateY(-2px);
  box-shadow: 0 14px 30px rgba(37, 99, 235, 0.3);
}

.btn--ghost {
  background: #ffffff;
  color: var(--zs-deep);
  border: 1px solid var(--zs-border);
}

.btn--ghost:hover {
  border-color: var(--zs-accent);
  color: var(--zs-accent);
  transform: translateY(-2px);
}

.hero__cards {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.p-card {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  min-height: 372px;
  padding: 24px 22px 20px;
  border-radius: var(--zs-radius-lg);
  overflow: hidden;
  color: #ffffff;
  transition: transform 0.28s cubic-bezier(0.22, 1, 0.36, 1), box-shadow 0.28s ease;
}

.p-card--gpu {
  background: linear-gradient(165deg, #0f1b38 0%, #091227 100%);
  box-shadow: 0 18px 36px rgba(9, 19, 38, 0.2);
}

.p-card--model {
  background: linear-gradient(165deg, #3b76f6 0%, #1d4ed8 100%);
  box-shadow: 0 18px 36px rgba(37, 99, 235, 0.25);
}

.p-card:hover,
.p-card.is-spotlight {
  transform: translateY(-5px);
}

.p-card--gpu:hover,
.p-card--gpu.is-spotlight {
  box-shadow: 0 24px 48px rgba(9, 19, 38, 0.28);
}

.p-card--model:hover,
.p-card--model.is-spotlight {
  box-shadow: 0 24px 48px rgba(37, 99, 235, 0.34);
}

.p-card__copy {
  position: relative;
  z-index: 2;
}

.p-card__tag {
  display: inline-block;
  padding: 3px 8px;
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.14);
  font-family: var(--zs-font-mono);
  font-size: 0.68rem;
  font-weight: 600;
  letter-spacing: 0.06em;
  color: rgba(255, 255, 255, 0.9);
}

.p-card__copy h2 {
  margin: 10px 0 8px;
  font-size: 1.38rem;
  font-weight: 800;
  letter-spacing: -0.02em;
  line-height: 1.25;
}

.p-card__copy h2 em {
  font-style: italic;
  font-weight: 800;
  margin-right: 4px;
}

.p-card__copy p {
  margin: 0;
  font-size: 0.82rem;
  line-height: 1.55;
  color: rgba(255, 255, 255, 0.82);
}

.p-card__art {
  position: relative;
  z-index: 1;
  margin: 10px auto 0;
  width: 176px;
  height: 176px;
  display: grid;
  place-items: center;
}

.p-card__art img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  mix-blend-mode: lighten;
  -webkit-mask-image: radial-gradient(circle, #000 52%, transparent 80%);
  mask-image: radial-gradient(circle, #000 52%, transparent 80%);
  transition: transform 0.38s cubic-bezier(0.22, 1, 0.36, 1);
}

.p-card:hover .p-card__art img {
  transform: scale(1.07) rotate(2deg);
}

.p-card__go {
  position: absolute;
  left: 20px;
  bottom: 20px;
  z-index: 2;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: 1px solid rgba(255, 255, 255, 0.32);
  background: rgba(255, 255, 255, 0.12);
  backdrop-filter: blur(8px);
  display: grid;
  place-items: center;
  color: #ffffff;
  transition: transform 0.2s ease, background 0.2s ease;
}

.p-card:hover .p-card__go {
  background: #ffffff;
  color: var(--zs-deep);
  transform: scale(1.06);
}

@media (max-width: 1040px) {
  .hero__grid {
    grid-template-columns: 1fr;
    padding: 32px 26px 34px;
  }

  .workspace-pulse {
    display: none;
  }
}

@media (max-width: 640px) {
  .hero {
    padding: 16px 0 28px;
  }

  .hero__wrap {
    padding: 0 16px;
  }

  .hero__grid {
    padding: 24px 18px 26px;
    gap: 24px;
  }

  .hero__cards {
    grid-template-columns: 1fr;
  }

  .p-card {
    min-height: 290px;
  }

  .p-card__art {
    width: 140px;
    height: 140px;
  }
}
</style>
