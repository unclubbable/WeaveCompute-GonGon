<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, CircleAlert, LoaderCircle } from 'lucide-vue-next'
import {
  fetchPlazaCatalog,
  fetchPlazaModel,
} from '../../api/catalog.js'
import {
  packIdForCategory,
} from './plaza-helpers.js'
import { modelCover } from './plaza-covers.js'
import DetailHero from './components/DetailHero.vue'
import DetailPriceDock from './components/DetailPriceDock.vue'
import DetailRoutesPanel from './components/DetailRoutesPanel.vue'
import DetailSidePanel from './components/DetailSidePanel.vue'
import DetailSpecsPanel from './components/DetailSpecsPanel.vue'

const route = useRoute()
const loading = ref(true)
const error = ref('')
const model = ref(null)
const catalog = ref([])
const toastMessage = ref('')

let requestId = 0
let toastTimer = 0

function showToast(message) {
  toastMessage.value = message
  window.clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => { toastMessage.value = '' }, 2200)
}

async function load() {
  const code = String(route.params.modelCode || '').trim()
  const currentRequest = ++requestId
  loading.value = true
  error.value = ''
  model.value = null

  if (!code) {
    error.value = '缺少模型编码'
    loading.value = false
    return
  }

  try {
    const [detailResult, catalogResult] = await Promise.allSettled([
      fetchPlazaModel(code),
      fetchPlazaCatalog(),
    ])
    if (currentRequest !== requestId) return
    if (detailResult.status === 'rejected') throw detailResult.reason
    model.value = detailResult.value
    catalog.value = catalogResult.status === 'fulfilled' && Array.isArray(catalogResult.value)
      ? catalogResult.value
      : []
  } catch (e) {
    if (currentRequest === requestId) {
      error.value = e?.message || '加载失败'
      model.value = null
    }
  } finally {
    if (currentRequest === requestId) loading.value = false
  }
}

watch(() => route.params.modelCode, load)
onMounted(load)

onBeforeUnmount(() => {
  window.clearTimeout(toastTimer)
  requestId += 1
})

const routes = computed(() => (Array.isArray(model.value?.routes) ? model.value.routes : []))
const heroCover = computed(() => modelCover(model.value))

const packId = computed(() => packIdForCategory(model.value?.category))
const relatedModels = computed(() => {
  if (!model.value) return []
  const list = Array.isArray(catalog.value) ? catalog.value : []
  return list
    .filter((item) => item.modelCode !== model.value.modelCode && packIdForCategory(item.category) === packId.value)
    .slice(0, 4)
})

async function copyCode() {
  if (!model.value?.modelCode) return
  try {
    await navigator.clipboard.writeText(model.value.modelCode)
    showToast('已复制模型编码')
  } catch {
    showToast('复制失败，请手动选择模型编码')
  }
}
</script>

<template>
  <section class="dv">
    <div class="dv-shell">
      <div class="dv-head">
        <RouterLink class="dv-back" to="/plaza">
          <ArrowLeft :size="15" :stroke-width="2" aria-hidden="true" />
          返回模型广场
        </RouterLink>
        <h1>模型详情</h1>
      </div>

      <div v-if="loading" class="dv-state" role="status">
        <LoaderCircle :size="22" class="dv-spin" aria-hidden="true" />
        <span>加载中…</span>
      </div>

      <div v-else-if="error" class="dv-state dv-state--error" role="alert">
        <CircleAlert :size="24" aria-hidden="true" />
        <p>{{ error }}</p>
        <button type="button" class="dv-btn dv-btn--primary" @click="load">重试</button>
      </div>

      <template v-else-if="model">
        <DetailHero :model="model" @copy="copyCode" />
        <DetailPriceDock :model="model" />
        <div class="dv-grid" :style="heroCover ? { '--dv-texture': `url(${heroCover})` } : undefined">
          <div class="dv-main">
            <DetailSpecsPanel :model="model" />
            <DetailRoutesPanel :routes="routes" />
            <p class="dv-note">价格单位：元 / 百万 tokens</p>
          </div>

          <aside class="dv-side">
            <DetailSidePanel :related="relatedModels" />
          </aside>
        </div>
      </template>
    </div>

    <div v-if="toastMessage" class="dv-toast" role="status">{{ toastMessage }}</div>
  </section>
</template>

<style scoped>
.dv {
  --dv-border: rgba(15, 23, 42, 0.09);
  --dv-border-strong: rgba(15, 23, 42, 0.14);
  color: var(--zs-text);
  background: var(--zs-bg);
  padding-bottom: 28px;
}

.dv *,
.dv *::before,
.dv *::after {
  box-sizing: border-box;
}

.dv-shell {
  width: 100%;
  max-width: 1240px;
  margin: 0 auto;
  padding: 20px 28px 52px;
}

.dv-head {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  margin-bottom: 12px;
}

.dv-back {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--zs-text-muted);
  font-size: 12.5px;
  font-weight: 500;
  text-decoration: none;
}

.dv-back:hover {
  color: var(--zs-accent);
}

.dv-head h1 {
  margin: 0;
  color: var(--zs-text);
  font-size: 26px;
  font-weight: 750;
  letter-spacing: -0.02em;
  line-height: 1.25;
}

.dv-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  min-height: 240px;
  padding: 36px 20px;
  border: 1px solid var(--dv-border);
  border-radius: 14px;
  background: #fff;
  color: var(--zs-text-muted);
  font-size: 13px;
  text-align: center;
}

.dv-state p {
  margin: 0;
  font-size: 12.5px;
}

.dv-state--error {
  color: #b42318;
}

.dv-spin {
  color: var(--zs-accent);
  animation: dv-spin 0.9s linear infinite;
}

@keyframes dv-spin {
  to { transform: rotate(360deg); }
}

.dv-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  height: 38px;
  padding: 0 14px;
  border: 1px solid transparent;
  border-radius: 9px;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
}

.dv-btn--primary {
  background: var(--zs-accent);
  color: #fff;
}

.dv-btn--primary:hover {
  background: var(--zs-accent-mid);
}

.dv-btn--ghost {
  border-color: #d7e0ec;
  background: #fff;
  color: var(--zs-text-secondary);
}

.dv-btn--ghost:hover {
  border-color: #b7c8dc;
  color: var(--zs-text);
}

.dv-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  align-items: start;
  gap: 20px;
  margin-top: 18px;
}

.dv-main {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;
}

.dv-note {
  margin: 0;
  padding: 0 2px;
  color: var(--zs-text-muted);
  font-size: 12px;
}

.dv-side {
  position: sticky;
  top: 82px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;
}

.dv-toast {
  position: fixed;
  bottom: 32px;
  left: 50%;
  z-index: 200;
  max-width: calc(100vw - 32px);
  padding: 8px 14px;
  border-radius: 8px;
  background: #0f172a;
  color: #fff;
  font-size: 12.5px;
  line-height: 1.5;
  text-align: center;
  pointer-events: none;
  transform: translateX(-50%);
}

.dv {
  background:
    radial-gradient(1100px 480px at 86% -6%, rgba(146, 196, 255, 0.34), transparent 70%),
    linear-gradient(180deg, #f8fbff 0%, #f2f7fe 42%, #f5f9ff 100%);
}

.dv-shell {
  max-width: 1400px;
  padding: 20px 24px 52px;
}

.dv-grid {
  position: relative;
  isolation: isolate;
  grid-template-columns: minmax(0, 1fr) 340px;
  gap: 22px;
  margin-top: 18px;
}

.dv-grid::before {
  content: '';
  position: absolute;
  z-index: 0;
  top: 44px;
  right: 2%;
  left: 2%;
  height: 360px;
  background: radial-gradient(ellipse at 42% 46%, rgba(128, 188, 255, 0.24), rgba(128, 188, 255, 0) 70%);
  filter: blur(14px);
  pointer-events: none;
  animation: dvAuroraDrift 14s ease-in-out infinite alternate;
}

.dv-main {
  position: relative;
  z-index: 1;
  gap: 16px;
}

.dv-side {
  z-index: 1;
  gap: 16px;
}

@keyframes dvAuroraDrift {
  0% { opacity: 0.8; transform: translate3d(-14px, 0, 0) scale(1); }
  100% { opacity: 1; transform: translate3d(18px, 10px, 0) scale(1.06); }
}

@media (max-width: 1080px) {
  .dv-grid {
      grid-template-columns: 1fr;
      gap: 16px;
    }

  .dv-side {
      position: static;
      display: grid;
      grid-template-columns: 1fr 1fr;
      align-items: start;
    }
}

@media (max-width: 820px) {
  .dv-shell {
      padding: 14px 16px 40px;
    }

  .dv-head {
      margin-bottom: 10px;
    }

  .dv-head h1 {
      font-size: 24px;
    }

  .dv-grid {
      margin-top: 14px;
      gap: 14px;
    }

  .dv-side {
      grid-template-columns: 1fr;
    }

  .dv-note {
      font-size: 11.5px;
    }

  .dv-state {
      min-height: 200px;
    }
}

@media (prefers-reduced-motion: reduce) {
  .dv-grid::before,
  .dv-spin {
      animation: none !important;
    }
}
</style>
