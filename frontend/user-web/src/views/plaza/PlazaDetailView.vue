<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  ArrowLeft,
  ArrowRight,
  KeyRound,
  LoaderCircle,
  MessageSquare,
} from 'lucide-vue-next'
import {
  discountLabel,
  fetchPlazaModel,
  formatYuanPerMillion,
} from '../../api/catalog.js'

const route = useRoute()
const loading = ref(true)
const error = ref('')
const model = ref(null)

async function load() {
  loading.value = true
  error.value = ''
  model.value = null
  const code = String(route.params.modelCode || '').trim()
  if (!code) {
    error.value = '缺少模型编码'
    loading.value = false
    return
  }
  try {
    model.value = await fetchPlazaModel(code)
  } catch (e) {
    error.value = e.message || '加载失败'
  } finally {
    loading.value = false
  }
}

watch(() => route.params.modelCode, load)
onMounted(load)

function markOf(m) {
  if (!m) return '?'
  if (m.markLetter) return String(m.markLetter).slice(0, 1).toUpperCase()
  return String(m.displayName || m.modelCode || '?').slice(0, 1).toUpperCase()
}

function badgeOf(m) {
  if (!m) return null
  if (m.badgeText) return m.badgeText
  return discountLabel(m.priceIn, m.officialPriceIn)
}

function fmtCtx(n) {
  if (n == null || Number.isNaN(Number(n))) return '—'
  const v = Number(n)
  if (v >= 1_000_000) return `${(v / 1_000_000).toFixed(v % 1_000_000 === 0 ? 0 : 1)}M`
  if (v >= 1000) return `${Math.round(v / 1000)}K`
  return String(v)
}

function fmtLatency(ms) {
  if (ms == null || Number.isNaN(Number(ms))) return '—'
  return `${Number(ms)} ms`
}

function fmtStability(n) {
  if (n == null || Number.isNaN(Number(n))) return '—'
  return `${Number(n)}%`
}

const routes = computed(() => {
  const list = model.value?.routes
  return Array.isArray(list) ? list : []
})

const saveIn = computed(() => {
  const m = model.value
  if (!m || m.officialPriceIn == null) return null
  const d = Number(m.officialPriceIn) - Number(m.priceIn)
  return d > 0 ? d : null
})
</script>

<template>
  <section class="detail">
    <div class="wrap">
      <RouterLink class="back" to="/plaza">
        <ArrowLeft :size="16" :stroke-width="2" />
        返回模型广场
      </RouterLink>

      <div v-if="loading" class="state" role="status">
        <LoaderCircle :size="22" class="spin" aria-hidden="true" />
        <span>加载中…</span>
      </div>

      <div v-else-if="error" class="state state--error" role="alert">
        <p>{{ error }}</p>
        <button type="button" class="btn-primary" @click="load">重试</button>
      </div>

      <template v-else-if="model">
        <header class="hero">
          <div class="hero__left">
            <div class="mark" aria-hidden="true">{{ markOf(model) }}</div>
            <div>
              <div class="hero__tags">
                <span v-if="badgeOf(model)" class="badge">{{ badgeOf(model) }}</span>
                <span v-if="model.hotPick === 1" class="hot">热门</span>
                <span class="tag">{{ model.paramNote || (model.chatEnabled === 1 ? '文本模型' : 'API') }}</span>
              </div>
              <h1>{{ model.displayName }}</h1>
              <p class="code tabular">{{ model.modelCode }}</p>
              <p class="brief">{{ model.brief || '统一 Key 可调用；按输入/输出 token 计费，与官方参考价对比更直观。' }}</p>
              <p v-if="model.routeBlurb" class="route">{{ model.routeBlurb }}</p>
            </div>
          </div>
          <div class="hero__cta">
            <RouterLink
              v-if="model.chatEnabled === 1"
              class="btn-ghost"
              :to="{ path: '/chat', query: { model: model.modelCode } }"
            >
              <MessageSquare :size="15" :stroke-width="2" />
              去体验
            </RouterLink>
            <RouterLink class="btn-primary" to="/console">
              <KeyRound :size="15" :stroke-width="2" />
              获取 Key
              <ArrowRight :size="14" :stroke-width="2.2" />
            </RouterLink>
          </div>
        </header>

        <div class="panels">
          <article class="panel">
            <h2>价格</h2>
            <div class="price-grid">
              <div class="price-card">
                <span class="price-k">输入</span>
                <div class="price-vals">
                  <strong class="tabular now">{{ formatYuanPerMillion(model.priceIn) }}</strong>
                  <span
                    v-if="model.officialPriceIn != null && Number(model.officialPriceIn) > Number(model.priceIn)"
                    class="tabular old"
                  >{{ formatYuanPerMillion(model.officialPriceIn) }}</span>
                </div>
                <span class="price-u">元 / 百万 tokens</span>
              </div>
              <div class="price-card">
                <span class="price-k">输出</span>
                <div class="price-vals">
                  <strong class="tabular now">{{ formatYuanPerMillion(model.priceOut) }}</strong>
                  <span
                    v-if="model.officialPriceOut != null && Number(model.officialPriceOut) > Number(model.priceOut)"
                    class="tabular old"
                  >{{ formatYuanPerMillion(model.officialPriceOut) }}</span>
                </div>
                <span class="price-u">元 / 百万 tokens</span>
              </div>
            </div>
            <p v-if="saveIn != null" class="hint">
              输入相对官方参考价可省约
              <strong class="tabular">{{ formatYuanPerMillion(saveIn) }}</strong>
              / 百万 tokens（仅展示对比）。
            </p>
          </article>

          <article class="panel">
            <h2>规格</h2>
            <dl class="specs">
              <div>
                <dt>厂商</dt>
                <dd>{{ model.providerName || model.providerShort || '—' }}</dd>
              </div>
              <div>
                <dt>上下文</dt>
                <dd class="tabular">{{ fmtCtx(model.ctxLength) }}</dd>
              </div>
              <div>
                <dt>备注</dt>
                <dd>{{ model.paramNote || '—' }}</dd>
              </div>
              <div>
                <dt>网页体验</dt>
                <dd>{{ model.chatEnabled === 1 ? '支持' : '仅 API' }}</dd>
              </div>
            </dl>
          </article>
        </div>

        <section class="suppliers" aria-label="供应商线路">
          <header class="suppliers__head">
            <div>
              <h2>{{ model.displayName }} 供应商</h2>
              <p>
                织算按提示规模与参数，将请求路由至合适上游通道；下列为当前可用线路与展示指标。
              </p>
            </div>
            <span class="suppliers__n tabular">{{ routes.length }} 条线路</span>
          </header>

          <div v-if="!routes.length" class="suppliers__empty">
            暂无额外供应商线路；调用走平台默认通道。
          </div>

          <ul v-else class="route-list">
            <li v-for="r in routes" :key="r.id" class="route-card">
              <div class="route-card__top">
                <h3>{{ r.displayName }}</h3>
                <div class="route-card__metrics">
                  <div>
                    <span>首字延迟</span>
                    <strong class="tabular">{{ fmtLatency(r.latencyMs) }}</strong>
                  </div>
                  <div>
                    <span>吞吐量</span>
                    <strong>{{ r.throughput || '—' }}</strong>
                  </div>
                  <div>
                    <span>稳定性</span>
                    <strong class="tabular">{{ fmtStability(r.stability) }}</strong>
                  </div>
                </div>
              </div>
              <div class="route-card__specs">
                <div>
                  <span>上下文</span>
                  <strong class="tabular">{{ fmtCtx(r.ctxLength) }}</strong>
                </div>
                <div>
                  <span>最大输出</span>
                  <strong class="tabular">{{ fmtCtx(r.maxOut) }}</strong>
                </div>
                <div>
                  <span>文本输入</span>
                  <strong class="now tabular">{{ formatYuanPerMillion(r.priceIn) }}/M</strong>
                </div>
                <div>
                  <span>文本输出</span>
                  <strong class="now tabular">{{ formatYuanPerMillion(r.priceOut) }}/M</strong>
                </div>
                <div v-if="r.priceCache != null">
                  <span>命中缓存</span>
                  <strong class="tabular">{{ formatYuanPerMillion(r.priceCache) }}/M</strong>
                </div>
              </div>
            </li>
          </ul>
        </section>

        <aside class="key-banner">
          <div>
            <strong>一个 zs- Key 调全场模型</strong>
            <p>注册即送 ¥6 体验金，费用从同一余额扣减。</p>
          </div>
          <RouterLink class="btn-primary" to="/register">
            免费领取
            <ArrowRight :size="14" :stroke-width="2.2" />
          </RouterLink>
        </aside>
      </template>
    </div>
  </section>
</template>

<style scoped>
.detail {
  padding: 20px 0 56px;
  background: #f5f7fb;
}

.wrap {
  width: 100%;
  margin: 0;
  padding: 0 clamp(14px, 2vw, 28px);
}

.back {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 16px;
  color: var(--zs-text-muted);
  font-size: 0.88rem;
  font-weight: 600;
}

.back:hover {
  color: var(--zs-accent);
}

.state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  min-height: 280px;
  justify-content: center;
  border-radius: 12px;
  border: 1px dashed #e8ebf0;
  background: #fff;
  color: var(--zs-text-muted);
}

.state--error {
  color: var(--zs-danger);
}

.spin {
  animation: spin 0.9s linear infinite;
  color: var(--zs-accent);
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.hero {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 20px;
  padding: 22px 22px 20px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #e8ebf0;
  margin-bottom: 14px;
}

.hero__left {
  display: flex;
  gap: 16px;
  min-width: 0;
  flex: 1;
}

.mark {
  flex-shrink: 0;
  width: 56px;
  height: 56px;
  border-radius: 14px;
  display: grid;
  place-items: center;
  font-size: 1.35rem;
  font-weight: 800;
  color: var(--zs-accent-mid);
  background: linear-gradient(145deg, #eff6ff, #dbeafe);
  border: 1px solid rgba(37, 99, 235, 0.12);
}

.hero__tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}

.badge {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--zs-emerald-soft);
  color: #047857;
  font-size: 0.72rem;
  font-weight: 700;
}

.hot {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--zs-accent-ice);
  color: var(--zs-accent-mid);
  font-size: 0.72rem;
  font-weight: 700;
}

.tag {
  padding: 2px 8px;
  border-radius: 999px;
  border: 1px solid #e8ebf0;
  color: var(--zs-text-muted);
  font-size: 0.72rem;
  font-weight: 600;
}

.hero h1 {
  margin: 0 0 4px;
  font-size: clamp(1.45rem, 2.2vw, 1.85rem);
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--zs-deep);
  line-height: 1.2;
}

.code {
  margin: 0 0 10px;
  font-family: var(--zs-font-mono);
  font-size: 0.8rem;
  color: var(--zs-text-muted);
}

.brief {
  margin: 0;
  max-width: 52rem;
  font-size: 0.94rem;
  line-height: 1.65;
  color: var(--zs-text-secondary);
}

.route {
  margin: 12px 0 0;
  max-width: 52rem;
  padding: 12px 14px;
  border-radius: 10px;
  background: #f5f7fb;
  border-left: 3px solid #3b82f6;
  font-size: 0.88rem;
  line-height: 1.6;
  color: #475569;
}

.hero__cta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: flex-start;
}

.panels {
  display: grid;
  grid-template-columns: 1.2fr 0.8fr;
  gap: 14px;
  margin-bottom: 14px;
}

.panel {
  padding: 18px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #e8ebf0;
}

.panel h2 {
  margin: 0 0 14px;
  font-size: 0.95rem;
  font-weight: 750;
  color: var(--zs-deep);
}

.price-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.price-card {
  padding: 14px;
  border-radius: 10px;
  background: #f5f6f8;
}

.price-k {
  display: block;
  margin-bottom: 6px;
  font-size: 0.75rem;
  font-weight: 600;
  color: #8b95a8;
}

.price-vals {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 8px;
}

.now {
  font-size: 1.35rem;
  font-weight: 800;
  color: #10b981;
  letter-spacing: -0.02em;
}

.old {
  font-size: 0.85rem;
  color: #9aa3b5;
  text-decoration: line-through;
}

.price-u {
  display: block;
  margin-top: 4px;
  font-size: 0.72rem;
  color: #9aa3b5;
}

.hint {
  margin: 12px 0 0;
  font-size: 0.8rem;
  color: var(--zs-text-muted);
  line-height: 1.5;
}

.specs {
  margin: 0;
  display: grid;
  gap: 12px;
}

.specs > div {
  display: grid;
  grid-template-columns: 88px 1fr;
  gap: 8px;
  align-items: baseline;
}

.specs dt {
  margin: 0;
  font-size: 0.8rem;
  color: #8b95a8;
}

.specs dd {
  margin: 0;
  font-size: 0.9rem;
  font-weight: 650;
  color: var(--zs-text);
}

.suppliers {
  margin-bottom: 14px;
  padding: 18px 20px 8px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #e8ebf0;
}

.suppliers__head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
  padding-bottom: 12px;
  border-bottom: 1px solid #eef1f6;
}

.suppliers__head h2 {
  margin: 0 0 6px;
  font-size: 1.05rem;
  font-weight: 780;
  color: var(--zs-deep);
}

.suppliers__head p {
  margin: 0;
  max-width: 46rem;
  font-size: 0.84rem;
  line-height: 1.55;
  color: #64748b;
}

.suppliers__n {
  flex-shrink: 0;
  padding: 4px 10px;
  border-radius: 999px;
  background: #f1f5f9;
  color: #475569;
  font-size: 0.78rem;
  font-weight: 700;
}

.suppliers__empty {
  padding: 28px 8px;
  text-align: center;
  color: #94a3b8;
  font-size: 0.88rem;
}

.route-list {
  list-style: none;
  margin: 0;
  padding: 0;
}

.route-card {
  padding: 16px 4px;
  border-bottom: 1px solid #eef1f6;
}

.route-card:last-child {
  border-bottom: 0;
}

.route-card__top {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 12px;
}

.route-card__top h3 {
  margin: 0;
  font-size: 1rem;
  font-weight: 750;
  color: #0f172a;
}

.route-card__metrics {
  display: flex;
  flex-wrap: wrap;
  gap: 18px;
}

.route-card__metrics > div {
  display: grid;
  gap: 2px;
  min-width: 84px;
}

.route-card__metrics span {
  font-size: 0.72rem;
  color: #94a3b8;
}

.route-card__metrics strong {
  font-size: 0.88rem;
  font-weight: 700;
  color: #0f172a;
}

.route-card__specs {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 10px;
  padding: 12px;
  border-radius: 10px;
  background: #f5f7fb;
}

.route-card__specs > div {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.route-card__specs span {
  font-size: 0.72rem;
  color: #94a3b8;
}

.route-card__specs strong {
  font-size: 0.9rem;
  font-weight: 750;
  color: #0f172a;
}

.route-card__specs .now {
  font-size: 0.9rem;
  color: #059669;
}

.key-banner {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 18px 20px;
  border-radius: 14px;
  background: linear-gradient(160deg, #0e1a36 0%, #122a55 100%);
  color: #dbeafe;
}

.key-banner strong {
  display: block;
  color: #fff;
  font-size: 0.95rem;
}

.key-banner p {
  margin: 4px 0 0;
  font-size: 0.8rem;
  color: rgba(219, 234, 254, 0.72);
}

.btn-primary,
.btn-ghost {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 38px;
  padding: 0 14px;
  border-radius: 9px;
  border: 0;
  font-size: 0.86rem;
  font-weight: 650;
  cursor: pointer;
  text-decoration: none;
}

.btn-primary {
  background: #111827;
  color: #fff;
}

.key-banner .btn-primary {
  background: var(--zs-accent);
}

.btn-primary:hover {
  background: var(--zs-accent);
}

.btn-ghost {
  background: #fff;
  color: var(--zs-accent-mid);
  border: 1px solid var(--zs-border-strong);
}

.btn-ghost:hover {
  background: var(--zs-accent-ice);
}

@media (max-width: 1100px) {
  .route-card__specs {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 900px) {
  .panels {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .price-grid {
    grid-template-columns: 1fr;
  }

  .hero__cta {
    width: 100%;
  }

  .hero__cta a {
    flex: 1;
  }

  .route-card__specs {
    grid-template-columns: 1fr 1fr;
  }
}
</style>
