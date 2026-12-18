<script setup>
import { onMounted, onUnmounted, ref } from 'vue'

const ecosystemItems = [
  { name: 'DeepSeek R1 / V3', tag: '推理旗舰' },
  { name: 'Kimi K3', tag: '1M 长文本' },
  { name: 'Qwen 3 Max', tag: '开源生态' },
  { name: 'GLM 5.2', tag: '代码增强' },
  { name: 'Hunyuan 3', tag: '中文通用' },
  { name: 'Cursor / Cline', tag: 'IDE 零改造' },
  { name: 'Cherry Studio', tag: '桌面客户端' },
  { name: 'Dify / LangChain', tag: 'Agent 编排' },
  { name: 'PyTorch 2.5', tag: '预装镜像' },
  { name: 'CUDA 12.6', tag: '算力底座' },
]

const statsSection = ref(null)
const hasCounted = ref(false)
const statValues = ref([100, 99.95, 38, 0.68])

const metrics = [
  { label: '已聚合主流大模型', suffix: '+', decimals: 0 },
  { label: '网关 SLA 可用率', suffix: '%', decimals: 2 },
  { label: '平均首字响应延迟', suffix: ' ms', decimals: 0 },
  { label: 'GPU 算力低至每小时', prefix: '¥', suffix: '', decimals: 2 },
]

const targets = [100, 99.95, 38, 0.68]

let observer = null
let raf = 0

function animateNumbers() {
  if (hasCounted.value) return
  hasCounted.value = true
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    statValues.value = [...targets]
    return
  }

  const start = performance.now()
  const duration = 900

  function frame(now) {
    const p = Math.min((now - start) / duration, 1)
    const ease = 1 - Math.pow(1 - p, 3)
    statValues.value = targets.map((t, i) => {
      const val = t * ease
      return Number(val.toFixed(metrics[i].decimals))
    })
    if (p < 1) {
      raf = requestAnimationFrame(frame)
    } else {
      statValues.value = [...targets]
    }
  }

  raf = requestAnimationFrame(frame)
}

onMounted(() => {
  if (!statsSection.value) return
  observer = new IntersectionObserver(
    (entries) => {
      if (entries.some((e) => e.isIntersecting)) {
        animateNumbers()
        observer?.disconnect()
      }
    },
    { threshold: 0.25 }
  )
  observer.observe(statsSection.value)
})

onUnmounted(() => {
  observer?.disconnect()
  cancelAnimationFrame(raf)
})
</script>

<template>
  <section class="pulse" aria-label="生态与核心指标">
    <div class="marquee-wrap" aria-label="支持的模型与开发生态">
      <div class="marquee-track">
        <div v-for="loop in 2" :key="loop" class="marquee-group">
          <div v-for="item in ecosystemItems" :key="`${loop}-${item.name}`" class="eco-chip">
            <strong>{{ item.name }}</strong>
            <span>{{ item.tag }}</span>
          </div>
        </div>
      </div>
    </div>

    <div ref="statsSection" class="wrap">
      <div class="metrics-strip">
        <div v-for="(m, idx) in metrics" :key="m.label" class="metric-tile">
          <div class="metric-tile__num tabular">
            <span v-if="m.prefix">{{ m.prefix }}</span>{{ statValues[idx].toFixed(m.decimals) }}<span>{{ m.suffix }}</span>
          </div>
          <div class="metric-tile__label">{{ m.label }}</div>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.pulse {
  padding: 18px 0 48px;
}

.marquee-wrap {
  overflow: hidden;
  padding: 8px 0 26px;
  mask-image: linear-gradient(90deg, transparent 0%, #000 8%, #000 92%, transparent 100%);
}

.marquee-track {
  display: flex;
  width: max-content;
  animation: ecoScroll 32s linear infinite;
}

.marquee-wrap:hover .marquee-track {
  animation-play-state: paused;
}

@keyframes ecoScroll {
  0% {
    transform: translateX(0);
  }
  100% {
    transform: translateX(-50%);
  }
}

.marquee-group {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-right: 12px;
}

.eco-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 14px;
  border-radius: 99px;
  background: #ffffff;
  border: 1px solid var(--zs-border);
  box-shadow: 0 2px 8px rgba(9, 19, 38, 0.03);
  white-space: nowrap;
}

.eco-chip strong {
  font-size: 0.84rem;
  font-weight: 700;
  color: var(--zs-deep);
}

.eco-chip span {
  padding: 2px 7px;
  border-radius: 99px;
  background: var(--zs-bg-soft);
  color: var(--zs-accent-mid);
  font-size: 0.72rem;
  font-weight: 600;
}

.wrap {
  max-width: var(--zs-max);
  margin: 0 auto;
  padding: 0 28px;
}

.metrics-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  border-radius: var(--zs-radius-lg);
  background: #ffffff;
  border: 1px solid var(--zs-border);
  box-shadow: var(--zs-shadow-card);
  overflow: hidden;
}

.metric-tile {
  padding: 22px 24px;
  border-right: 1px solid var(--zs-border);
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.metric-tile:last-child {
  border-right: 0;
}

.metric-tile__num {
  font-family: var(--zs-font-display);
  font-size: clamp(1.55rem, 2.5vw, 2.15rem);
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--zs-deep);
}

.metric-tile__num span {
  color: var(--zs-accent);
  font-size: 0.78em;
}

.metric-tile__label {
  font-size: 0.84rem;
  font-weight: 500;
  color: var(--zs-text-muted);
}

@media (max-width: 860px) {
  .metrics-strip {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .metric-tile:nth-child(2) {
    border-right: 0;
  }

  .metric-tile:nth-child(1),
  .metric-tile:nth-child(2) {
    border-bottom: 1px solid var(--zs-border);
  }
}

@media (max-width: 640px) {
  .wrap {
    padding: 0 16px;
  }

  .metric-tile {
    padding: 18px 16px;
  }
}
</style>
