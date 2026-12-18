<script setup>
import { computed, ref } from 'vue'
import { ArrowRight, ArrowUpRight, Check, Copy, Cpu, Flame, Sliders } from 'lucide-vue-next'

const activeTab = ref('compute')
const copiedId = ref('')

// Interactive estimator state
const estSkuIdx = ref(0)
const gpuCount = ref(2)
const hoursPerDay = ref(6)

const gpuCatalog = [
  {
    id: 'rtx-5090',
    name: 'RTX 5090',
    vram: 32,
    vramPct: 40,
    region: '京津冀 · 天津 A 区',
    avail: 12,
    hourly: 3.2,
    monthlyFixed: 3600,
    spec: '12核 Platinum 8558P · 128GB RAM · NVMe',
    badge: '性价比热门',
  },
  {
    id: 'h100-sxm',
    name: 'H100 SXM',
    vram: 80,
    vramPct: 100,
    region: '华东 · 上海 B 区',
    avail: 4,
    hourly: 14.8,
    monthlyFixed: 14800,
    spec: '24核 Emerald Rapids · 256GB RAM · InfiniBand',
    badge: '训练旗舰',
  },
  {
    id: 'tesla-t4',
    name: 'Tesla T4',
    vram: 16,
    vramPct: 20,
    region: '华北 · 济南 A 区',
    avail: 28,
    hourly: 0.68,
    monthlyFixed: 980,
    spec: '16核 Silver 4216 · 62GB RAM · CUDA 13.2',
    badge: '轻量推理',
  },
]

const selectedEstGpu = computed(() => gpuCatalog[estSkuIdx.value])
const estMonthlyOnDemand = computed(() =>
  (selectedEstGpu.value.hourly * gpuCount.value * hoursPerDay.value * 30).toFixed(0)
)
const estMonthlyFixedTotal = computed(() => selectedEstGpu.value.monthlyFixed * gpuCount.value)
const estSavedPct = computed(() => {
  const fixed = estMonthlyFixedTotal.value
  const onDemand = Number(estMonthlyOnDemand.value)
  if (fixed <= 0) return 0
  return Math.max(0, Math.round(((fixed - onDemand) / fixed) * 100))
})

const modelCatalog = [
  {
    id: 'kimi-k3',
    name: 'Kimi K3',
    vendor: '月之暗面',
    mark: 'K',
    tone: '#0F172A',
    discount: '低至 8 折',
    tags: ['1M 上下文', 'Tool Calling', '长文推理'],
    input: '16.00',
    inputOrigin: '20.00',
    output: '48.00',
    outputOrigin: '60.00',
    saveBar: 80,
  },
  {
    id: 'glm-5.2',
    name: 'GLM 5.2',
    vendor: '智谱 AI',
    mark: 'G',
    tone: '#0D9488',
    discount: '限时 2.5 折',
    tags: ['128K 上下文', '代码生成', '低延迟'],
    input: '1.00',
    inputOrigin: '4.00',
    output: '4.00',
    outputOrigin: '16.00',
    saveBar: 92,
  },
  {
    id: 'hunyuan-3',
    name: 'Hunyuan 3',
    vendor: '腾讯混元',
    mark: 'H',
    tone: '#2563EB',
    discount: '企业稳定版',
    tags: ['256K 上下文', '中文增强', '高并发'],
    input: '2.50',
    inputOrigin: '',
    output: '10.00',
    outputOrigin: '',
    saveBar: 74,
  },
]

async function copyModel(id) {
  try {
    await navigator.clipboard.writeText(id)
  } catch {
    // ignore
  }
  copiedId.value = id
  window.setTimeout(() => {
    if (copiedId.value === id) copiedId.value = ''
  }, 1500)
}
</script>

<template>
  <section class="market" aria-label="热门算力与模型报价">
    <div class="wrap">
      <div class="market__head">
        <div>
          <h2>可视化选配与弹性成本估算</h2>
          <p>拖动滑块即时测算包月与按小时弹性的费用差距，显存与报价一目了然。</p>
        </div>

        <div class="market__tabs" role="tablist" aria-label="市场分类">
          <button
            type="button"
            role="tab"
            class="m-tab"
            :class="{ 'is-active': activeTab === 'compute' }"
            :aria-selected="activeTab === 'compute'"
            @click="activeTab = 'compute'"
          >
            GPU 算力与计算器
          </button>
          <button
            type="button"
            role="tab"
            class="m-tab"
            :class="{ 'is-active': activeTab === 'model' }"
            :aria-selected="activeTab === 'model'"
            @click="activeTab = 'model'"
          >
            大模型折扣价目
          </button>
        </div>
      </div>

      <div v-show="activeTab === 'compute'" class="compute-wrap" role="tabpanel">
        <div class="estimator">
          <div class="estimator__controls">
            <div class="est-title">
              <Sliders :size="16" />
              <span>弹性成本估算器</span>
            </div>

            <div class="est-skus">
              <button
                v-for="(gpu, idx) in gpuCatalog"
                :key="gpu.id"
                type="button"
                class="est-sku"
                :class="{ 'is-active': estSkuIdx === idx }"
                @click="estSkuIdx = idx"
              >
                {{ gpu.name }} · ¥{{ gpu.hourly.toFixed(2) }}/h
              </button>
            </div>

            <div class="est-sliders">
              <label class="slider-item">
                <div class="slider-item__top">
                  <span>GPU 卡数</span>
                  <strong class="tabular">{{ gpuCount }} 张</strong>
                </div>
                <input v-model.number="gpuCount" type="range" min="1" max="8" step="1" />
              </label>

              <label class="slider-item">
                <div class="slider-item__top">
                  <span>日均使用时长</span>
                  <strong class="tabular">{{ hoursPerDay }} 小时 / 天</strong>
                </div>
                <input v-model.number="hoursPerDay" type="range" min="1" max="24" step="1" />
              </label>
            </div>
          </div>

          <div class="estimator__result tabular">
            <div class="est-stat">
              <span>WeaveCompute 按小时月预估</span>
              <strong>¥{{ estMonthlyOnDemand }} <small>/月</small></strong>
            </div>
            <div class="est-compare">
              <div class="est-compare__row">
                <span>传统整机包月参考</span>
                <s>¥{{ estMonthlyFixedTotal }}/月</s>
              </div>
              <div class="est-bar">
                <div class="est-bar__fill" :style="{ width: `${Math.max(12, 100 - estSavedPct)}%` }" />
              </div>
              <div class="est-save">
                <Flame :size="14" />
                <span v-if="estSavedPct > 0">按需启停预计节省 <b>{{ estSavedPct }}%</b> 闲置预算</span>
                <span v-else>全天候满载建议联系专属集群折扣</span>
              </div>
            </div>
          </div>
        </div>

        <div class="gpu-grid">
          <article v-for="gpu in gpuCatalog" :key="gpu.id" class="gpu-card">
            <div class="gpu-card__top">
              <div>
                <span class="gpu-badge">{{ gpu.badge }}</span>
                <h3>{{ gpu.name }}</h3>
              </div>
              <span class="gpu-avail">
                <i aria-hidden="true" />
                空闲 {{ gpu.avail }} 卡
              </span>
            </div>

            <div class="vram-meter">
              <div class="vram-meter__label tabular">
                <span>显存容量</span>
                <strong>{{ gpu.vram }} GB</strong>
              </div>
              <div class="vram-meter__track">
                <div class="vram-meter__bar" :style="{ width: `${gpu.vramPct}%` }" />
              </div>
            </div>

            <p class="gpu-spec">{{ gpu.spec }}</p>
            <p class="gpu-region"><Cpu :size="14" /> {{ gpu.region }}</p>

            <footer class="gpu-card__foot">
              <div class="gpu-price tabular">
                <strong>¥{{ gpu.hourly.toFixed(2) }}</strong>
                <span>/ 小时</span>
              </div>
              <RouterLink class="gpu-go" to="/compute">
                <span>立即创建</span>
                <ArrowUpRight :size="15" />
              </RouterLink>
            </footer>
          </article>
        </div>
      </div>

      <div v-show="activeTab === 'model'" class="model-grid" role="tabpanel">
        <article v-for="m in modelCatalog" :key="m.id" class="model-card">
          <header class="model-card__head">
            <span class="model-mark" :style="{ background: m.tone }">{{ m.mark }}</span>
            <div>
              <h3>{{ m.name }}</h3>
              <p>{{ m.vendor }}</p>
            </div>
            <span class="model-discount">{{ m.discount }}</span>
          </header>

          <div class="model-tags">
            <span v-for="t in m.tags" :key="t">{{ t }}</span>
          </div>

          <div class="model-rates tabular">
            <div>
              <span>输入 / 1M</span>
              <strong>¥{{ m.input }}</strong>
              <s v-if="m.inputOrigin">¥{{ m.inputOrigin }}</s>
            </div>
            <div>
              <span>输出 / 1M</span>
              <strong>¥{{ m.output }}</strong>
              <s v-if="m.outputOrigin">¥{{ m.outputOrigin }}</s>
            </div>
          </div>

          <div class="model-bar">
            <div class="model-bar__label">
              <span>性价比指数</span>
              <span class="tabular">{{ m.saveBar }}%</span>
            </div>
            <div class="model-bar__track">
              <div class="model-bar__fill" :style="{ width: `${m.saveBar}%` }" />
            </div>
          </div>

          <footer class="model-card__foot">
            <button type="button" class="model-copy" @click="copyModel(m.id)">
              <Check v-if="copiedId === m.id" :size="14" />
              <Copy v-else :size="14" />
              <span>{{ copiedId === m.id ? `已复制 ${m.id}` : `复制 ${m.id}` }}</span>
            </button>
            <RouterLink class="model-try" to="/chat">
              <span>体验对话</span>
              <ArrowUpRight :size="15" />
            </RouterLink>
          </footer>
        </article>
      </div>

      <div class="market__more">
        <RouterLink :to="activeTab === 'compute' ? '/compute' : '/plaza'">
          <span>{{ activeTab === 'compute' ? '查看全部 GPU 集群与地区节点' : '进入模型广场查看 100+ 模型完整价目' }}</span>
          <ArrowRight :size="16" />
        </RouterLink>
      </div>
    </div>
  </section>
</template>

<style scoped>
.market {
  padding: 64px 0;
  background: var(--zs-bg);
}

.wrap {
  max-width: var(--zs-max);
  margin: 0 auto;
  padding: 0 28px;
}

.market__head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 24px;
}

.market__head h2 {
  margin: 0 0 6px;
  font-family: var(--zs-font-display);
  font-size: clamp(1.5rem, 2.5vw, 2rem);
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--zs-deep);
}

.market__head p {
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 0.95rem;
}

.market__tabs {
  display: inline-flex;
  padding: 4px;
  border-radius: 10px;
  background: #ffffff;
  border: 1px solid var(--zs-border);
  flex-shrink: 0;
}

.m-tab {
  height: 36px;
  padding: 0 16px;
  border: 0;
  border-radius: 7px;
  background: transparent;
  color: var(--zs-text-muted);
  font-size: 0.88rem;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.16s ease;
}

.m-tab.is-active {
  background: var(--zs-deep);
  color: #ffffff;
}

.estimator {
  margin-bottom: 20px;
  padding: 24px;
  border-radius: var(--zs-radius-lg);
  background: #ffffff;
  border: 1px solid var(--zs-border);
  box-shadow: var(--zs-shadow-card);
  display: grid;
  grid-template-columns: 1.35fr 1fr;
  gap: 28px;
  align-items: center;
}

.est-title {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 0.88rem;
  font-weight: 700;
  color: var(--zs-accent);
  margin-bottom: 14px;
}

.est-skus {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 18px;
}

.est-sku {
  height: 32px;
  padding: 0 12px;
  border-radius: 8px;
  border: 1px solid var(--zs-border);
  background: var(--zs-surface-subtle);
  color: var(--zs-text-secondary);
  font-size: 0.8rem;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s ease;
}

.est-sku.is-active {
  border-color: var(--zs-accent);
  background: var(--zs-accent-ice);
  color: var(--zs-accent-mid);
}

.est-sliders {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.slider-item {
  display: grid;
  gap: 8px;
}

.slider-item__top {
  display: flex;
  justify-content: space-between;
  font-size: 0.82rem;
  color: var(--zs-text-muted);
}

.slider-item__top strong {
  color: var(--zs-deep);
}

.slider-item input[type='range'] {
  width: 100%;
  accent-color: var(--zs-accent);
  cursor: pointer;
}

.estimator__result {
  padding: 20px 22px;
  border-radius: 14px;
  background: linear-gradient(155deg, #091326 0%, #11244d 100%);
  color: #ffffff;
}

.est-stat span {
  display: block;
  font-size: 0.78rem;
  color: #93c5fd;
}

.est-stat strong {
  display: block;
  margin-top: 4px;
  font-family: var(--zs-font-display);
  font-size: 2rem;
  font-weight: 800;
  letter-spacing: -0.03em;
}

.est-stat small {
  font-size: 0.88rem;
  font-weight: 500;
  color: #cbd5e1;
}

.est-compare {
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px solid rgba(148, 163, 184, 0.2);
}

.est-compare__row {
  display: flex;
  justify-content: space-between;
  font-size: 0.78rem;
  color: #cbd5e1;
}

.est-bar {
  margin: 8px 0 10px;
  height: 7px;
  border-radius: 99px;
  background: rgba(255, 255, 255, 0.14);
  overflow: hidden;
}

.est-bar__fill {
  height: 100%;
  border-radius: 99px;
  background: linear-gradient(90deg, #38bdf8 0%, #10b981 100%);
  transition: width 0.25s ease;
}

.est-save {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 0.8rem;
  color: #6ee7b7;
}

.gpu-grid,
.model-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
}

.gpu-card,
.model-card {
  display: flex;
  flex-direction: column;
  padding: 22px;
  border-radius: var(--zs-radius-lg);
  background: #ffffff;
  border: 1px solid var(--zs-border);
  box-shadow: var(--zs-shadow-card);
  transition: transform 0.2s ease, border-color 0.2s ease;
}

.gpu-card:hover,
.model-card:hover {
  transform: translateY(-3px);
  border-color: rgba(37, 99, 235, 0.35);
}

.gpu-card__top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.gpu-badge {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--zs-accent-ice);
  color: var(--zs-accent-mid);
  font-size: 0.7rem;
  font-weight: 700;
  margin-bottom: 6px;
}

.gpu-card__top h3 {
  margin: 0;
  font-size: 1.24rem;
  font-weight: 800;
  color: var(--zs-deep);
}

.gpu-avail {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 0.78rem;
  font-weight: 600;
  color: var(--zs-emerald);
}

.gpu-avail i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--zs-emerald);
}

.vram-meter {
  margin-top: 16px;
  padding: 12px 14px;
  border-radius: 10px;
  background: var(--zs-surface-subtle);
  border: 1px solid var(--zs-border);
}

.vram-meter__label {
  display: flex;
  justify-content: space-between;
  font-size: 0.78rem;
  color: var(--zs-text-muted);
  margin-bottom: 7px;
}

.vram-meter__label strong {
  color: var(--zs-deep);
}

.vram-meter__track {
  height: 6px;
  border-radius: 99px;
  background: var(--zs-bg-soft);
  overflow: hidden;
}

.vram-meter__bar {
  height: 100%;
  border-radius: 99px;
  background: linear-gradient(90deg, #2563eb 0%, #06b6d4 100%);
}

.gpu-spec {
  margin: 14px 0 6px;
  font-size: 0.84rem;
  color: var(--zs-text-secondary);
}

.gpu-region {
  margin: 0;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 0.8rem;
  color: var(--zs-text-muted);
}

.gpu-card__foot {
  margin-top: auto;
  padding-top: 18px;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}

.gpu-price strong {
  font-size: 1.38rem;
  font-weight: 800;
  color: var(--zs-deep);
}

.gpu-price span {
  margin-left: 3px;
  font-size: 0.8rem;
  color: var(--zs-text-muted);
}

.gpu-go,
.model-try {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 6px 12px;
  border-radius: 8px;
  background: var(--zs-bg-soft);
  color: var(--zs-accent);
  font-size: 0.84rem;
  font-weight: 700;
  transition: background 0.15s ease, color 0.15s ease;
}

.gpu-go:hover,
.model-try:hover {
  background: var(--zs-accent);
  color: #ffffff;
}

.model-card__head {
  display: grid;
  grid-template-columns: auto 1fr auto;
  align-items: center;
  gap: 12px;
}

.model-mark {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  color: #ffffff;
  font-weight: 800;
}

.model-card__head h3 {
  margin: 0;
  font-size: 1.08rem;
  font-weight: 800;
  color: var(--zs-deep);
}

.model-card__head p {
  margin: 2px 0 0;
  font-size: 0.78rem;
  color: var(--zs-text-muted);
}

.model-discount {
  padding: 3px 9px;
  border-radius: 99px;
  background: var(--zs-emerald-soft);
  color: #059669;
  font-size: 0.72rem;
  font-weight: 700;
}

.model-tags {
  margin-top: 14px;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.model-tags span {
  padding: 3px 9px;
  border-radius: 6px;
  background: var(--zs-bg-soft);
  color: var(--zs-text-secondary);
  font-size: 0.74rem;
  font-weight: 600;
}

.model-rates {
  margin-top: 16px;
  padding: 14px;
  border-radius: 10px;
  background: var(--zs-surface-subtle);
  border: 1px solid var(--zs-border);
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.model-rates span {
  display: block;
  font-size: 0.72rem;
  color: var(--zs-text-muted);
}

.model-rates strong {
  font-size: 1.12rem;
  font-weight: 800;
  color: var(--zs-deep);
}

.model-rates s {
  margin-left: 5px;
  font-size: 0.76rem;
  color: #94a3b8;
}

.model-bar {
  margin-top: 14px;
}

.model-bar__label {
  display: flex;
  justify-content: space-between;
  font-size: 0.74rem;
  color: var(--zs-text-muted);
  margin-bottom: 5px;
}

.model-bar__track {
  height: 6px;
  border-radius: 99px;
  background: var(--zs-bg-soft);
  overflow: hidden;
}

.model-bar__fill {
  height: 100%;
  border-radius: 99px;
  background: linear-gradient(90deg, #2563eb 0%, #10b981 100%);
}

.model-card__foot {
  margin-top: auto;
  padding-top: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.model-copy {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 32px;
  padding: 0 11px;
  border-radius: 7px;
  border: 1px solid var(--zs-border);
  background: #ffffff;
  font-family: var(--zs-font-mono);
  font-size: 0.75rem;
  color: var(--zs-text-secondary);
  cursor: pointer;
}

.market__more {
  margin-top: 28px;
  display: flex;
  justify-content: center;
}

.market__more a {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 0.92rem;
  font-weight: 700;
  color: var(--zs-accent);
}

@media (max-width: 980px) {
  .market__head {
    flex-direction: column;
    align-items: flex-start;
  }

  .estimator,
  .gpu-grid,
  .model-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .wrap {
    padding: 0 16px;
  }

  .est-sliders {
    grid-template-columns: 1fr;
  }
}
</style>
