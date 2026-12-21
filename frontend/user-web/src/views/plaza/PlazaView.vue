<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import {
  ArrowRight,
  ChevronDown,
  LoaderCircle,
  RotateCcw,
  Search,
  Sparkles,
} from 'lucide-vue-next'
import {
  CATEGORY_TABS,
  categoryLabel,
  discountLabel,
  fetchPlazaCatalog,
  fetchPlazaFacets,
  formatYuanPerMillion,
} from '../../api/catalog.js'

const loading = ref(true)
const error = ref('')
const models = ref([])
const facets = ref(null)

const filters = reactive({
  category: 'ALL',
  providerId: '',
  series: '',
  inputModality: '',
  outputModality: '',
  scene: '',
  supportParam: '',
  hotPick: false,
  ctxMin: '',
  priceInMax: '',
  q: '',
})
const sortBy = ref('default')
const openGroups = reactive({
  series: true,
  input: true,
  output: true,
  ctx: true,
  price: true,
  scene: false,
  params: false,
  provider: false,
})

let searchTimer = 0

async function loadFacets() {
  facets.value = await fetchPlazaFacets()
}

async function loadModels() {
  loading.value = true
  error.value = ''
  try {
    const list = await fetchPlazaCatalog({
      category: filters.category === 'ALL' ? undefined : filters.category,
      providerId: filters.providerId || undefined,
      series: filters.series || undefined,
      inputModality: filters.inputModality || undefined,
      outputModality: filters.outputModality || undefined,
      scene: filters.scene || undefined,
      supportParam: filters.supportParam || undefined,
      hotPick: filters.hotPick ? 1 : undefined,
      ctxMin: filters.ctxMin || undefined,
      priceInMax: filters.priceInMax || undefined,
      q: filters.q.trim() || undefined,
    })
    models.value = Array.isArray(list) ? list : []
  } catch (e) {
    error.value = e.message || '加载失败'
    models.value = []
  } finally {
    loading.value = false
  }
}

function onSearchInput() {
  window.clearTimeout(searchTimer)
  searchTimer = window.setTimeout(loadModels, 260)
}

function toggleChip(key, value) {
  filters[key] = filters[key] === value ? '' : value
}

function resetFilters() {
  filters.category = 'ALL'
  filters.providerId = ''
  filters.series = ''
  filters.inputModality = ''
  filters.outputModality = ''
  filters.scene = ''
  filters.supportParam = ''
  filters.hotPick = false
  filters.ctxMin = ''
  filters.priceInMax = ''
  filters.q = ''
  sortBy.value = 'default'
  loadModels()
}

const hasActiveFilter = computed(() =>
  filters.category !== 'ALL'
  || filters.providerId
  || filters.series
  || filters.inputModality
  || filters.outputModality
  || filters.scene
  || filters.supportParam
  || filters.hotPick
  || filters.ctxMin
  || filters.priceInMax
  || filters.q.trim()
)

watch(
  () => [
    filters.category,
    filters.providerId,
    filters.series,
    filters.inputModality,
    filters.outputModality,
    filters.scene,
    filters.supportParam,
    filters.hotPick,
    filters.ctxMin,
    filters.priceInMax,
  ],
  () => loadModels()
)

const sortedModels = computed(() => {
  const list = [...models.value]
  if (sortBy.value === 'priceIn') list.sort((a, b) => Number(a.priceIn) - Number(b.priceIn))
  else if (sortBy.value === 'priceOut') list.sort((a, b) => Number(a.priceOut) - Number(b.priceOut))
  else if (sortBy.value === 'ctx') list.sort((a, b) => Number(b.ctxLength || 0) - Number(a.ctxLength || 0))
  else if (sortBy.value === 'save') {
    list.sort((a, b) => saveRatio(b) - saveRatio(a))
  }
  return list
})

function saveRatio(m) {
  const oi = Number(m.officialPriceIn)
  const pi = Number(m.priceIn)
  if (!oi || oi <= 0 || pi >= oi) return 0
  return (oi - pi) / oi
}

function markOf(m) {
  if (m.markLetter) return String(m.markLetter).slice(0, 1).toUpperCase()
  return String(m.displayName || m.modelCode || '?').slice(0, 1).toUpperCase()
}

function badgeOf(m) {
  return m.badgeText || discountLabel(m.priceIn, m.officialPriceIn)
}

function fmtCtx(n) {
  if (n == null || Number.isNaN(Number(n))) return '—'
  const v = Number(n)
  if (v >= 1_000_000) return `${(v / 1_000_000).toFixed(v % 1_000_000 === 0 ? 0 : 1)}M`
  if (v >= 1000) return `${Math.round(v / 1000)}K`
  return String(v)
}

function categoryCount(id) {
  if (!facets.value?.categories) return 0
  if (id === 'ALL') return facets.value.total || 0
  return facets.value.categories[id] || 0
}

function splitCsv(s) {
  return String(s || '').split(/[,，]/).map((x) => x.trim()).filter(Boolean)
}

onMounted(async () => {
  try {
    await loadFacets()
  } catch {
    /* facets 失败不挡列表 */
  }
  await loadModels()
})
</script>

<template>
  <section class="plaza">
    <aside class="side" aria-label="快捷筛选">
      <div class="side__head">
        <h2>快捷筛选</h2>
        <button
          type="button"
          class="icon-btn"
          title="重置"
          :disabled="!hasActiveFilter"
          @click="resetFilters"
        >
          <RotateCcw :size="15" />
        </button>
      </div>

      <div class="side__block">
        <button type="button" class="side__toggle" @click="openGroups.series = !openGroups.series">
          <span>系列</span>
          <ChevronDown :size="16" :class="{ open: openGroups.series }" />
        </button>
        <div v-show="openGroups.series" class="chips">
          <button
            v-for="s in facets?.series || []"
            :key="s"
            type="button"
            class="chip"
            :class="{ 'is-on': filters.series === s }"
            @click="toggleChip('series', s)"
          >
            {{ s }}
          </button>
        </div>
      </div>

      <div class="side__block">
        <button type="button" class="side__toggle" @click="openGroups.input = !openGroups.input">
          <span>输入模态</span>
          <ChevronDown :size="16" :class="{ open: openGroups.input }" />
        </button>
        <div v-show="openGroups.input" class="chips">
          <button
            v-for="m in facets?.inputModalities || []"
            :key="'in-' + m"
            type="button"
            class="chip"
            :class="{ 'is-on': filters.inputModality === m }"
            @click="toggleChip('inputModality', m)"
          >
            {{ m }}
          </button>
        </div>
      </div>

      <div class="side__block">
        <button type="button" class="side__toggle" @click="openGroups.output = !openGroups.output">
          <span>输出模态</span>
          <ChevronDown :size="16" :class="{ open: openGroups.output }" />
        </button>
        <div v-show="openGroups.output" class="chips">
          <button
            v-for="m in facets?.outputModalities || []"
            :key="'out-' + m"
            type="button"
            class="chip"
            :class="{ 'is-on': filters.outputModality === m }"
            @click="toggleChip('outputModality', m)"
          >
            {{ m }}
          </button>
        </div>
      </div>

      <div class="side__block">
        <button type="button" class="side__toggle" @click="openGroups.ctx = !openGroups.ctx">
          <span>上下文长度</span>
          <ChevronDown :size="16" :class="{ open: openGroups.ctx }" />
        </button>
        <div v-show="openGroups.ctx" class="chips">
          <button
            v-for="b in facets?.ctxBuckets || []"
            :key="b.id"
            type="button"
            class="chip"
            :class="{ 'is-on': String(filters.ctxMin) === String(b.min) }"
            @click="toggleChip('ctxMin', String(b.min))"
          >
            {{ b.label }}
          </button>
        </div>
      </div>

      <div class="side__block">
        <button type="button" class="side__toggle" @click="openGroups.price = !openGroups.price">
          <span>提示词定价</span>
          <ChevronDown :size="16" :class="{ open: openGroups.price }" />
        </button>
        <div v-show="openGroups.price" class="chips">
          <button
            v-for="b in facets?.priceBuckets || []"
            :key="b.id"
            type="button"
            class="chip"
            :class="{ 'is-on': String(filters.priceInMax) === String(b.maxCents) }"
            @click="toggleChip('priceInMax', String(b.maxCents))"
          >
            {{ b.label }}
          </button>
        </div>
      </div>

      <div class="side__block">
        <button type="button" class="side__toggle" @click="openGroups.scene = !openGroups.scene">
          <span>应用场景</span>
          <ChevronDown :size="16" :class="{ open: openGroups.scene }" />
        </button>
        <div v-show="openGroups.scene" class="chips">
          <button
            v-for="s in facets?.scenes || []"
            :key="'sc-' + s"
            type="button"
            class="chip"
            :class="{ 'is-on': filters.scene === s }"
            @click="toggleChip('scene', s)"
          >
            {{ s }}
          </button>
        </div>
      </div>

      <div class="side__block">
        <button type="button" class="side__toggle" @click="openGroups.params = !openGroups.params">
          <span>支持参数</span>
          <ChevronDown :size="16" :class="{ open: openGroups.params }" />
        </button>
        <div v-show="openGroups.params" class="chips">
          <button
            v-for="p in facets?.supportParams || []"
            :key="'sp-' + p"
            type="button"
            class="chip"
            :class="{ 'is-on': filters.supportParam === p }"
            @click="toggleChip('supportParam', p)"
          >
            {{ p }}
          </button>
        </div>
      </div>

      <div class="side__block">
        <button type="button" class="side__toggle" @click="openGroups.provider = !openGroups.provider">
          <span>厂商</span>
          <ChevronDown :size="16" :class="{ open: openGroups.provider }" />
        </button>
        <div v-show="openGroups.provider" class="chips">
          <button
            v-for="p in facets?.providers || []"
            :key="p.id"
            type="button"
            class="chip"
            :class="{ 'is-on': filters.providerId === String(p.id) }"
            @click="toggleChip('providerId', String(p.id))"
          >
            {{ p.shortName || p.name }}
          </button>
        </div>
      </div>

      <button
        type="button"
        class="chip chip--block"
        :class="{ 'is-on': filters.hotPick }"
        @click="filters.hotPick = !filters.hotPick"
      >
        <Sparkles :size="14" />
        仅看热门精选
      </button>
    </aside>

    <div class="main">
      <header class="main__head">
        <div class="main__title">
          <h1>模型广场</h1>
          <p>共 {{ sortedModels.length }} 个模型</p>
        </div>
        <div class="main__tools">
          <label class="search">
            <Search :size="15" />
            <input
              v-model="filters.q"
              type="search"
              placeholder="搜索模型"
              @input="onSearchInput"
            />
          </label>
          <select v-model="sortBy" class="select" aria-label="排序">
            <option value="default">推荐排序</option>
            <option value="priceIn">输入价从低到高</option>
            <option value="priceOut">输出价从低到高</option>
            <option value="save">优惠幅度优先</option>
            <option value="ctx">上下文从大到小</option>
          </select>
        </div>
      </header>

      <div class="cats" role="tablist" aria-label="模型种类">
        <button
          v-for="tab in CATEGORY_TABS"
          :key="tab.id"
          type="button"
          role="tab"
          class="cat"
          :class="{ 'is-on': filters.category === tab.id }"
          :aria-selected="filters.category === tab.id"
          @click="filters.category = tab.id"
        >
          <span class="cat__label">{{ tab.label }}</span>
          <span class="cat__n tabular">{{ categoryCount(tab.id) }}</span>
        </button>
      </div>

      <div v-if="loading" class="state" role="status">
        <LoaderCircle :size="22" class="spin" />
        <span>加载中…</span>
      </div>
      <div v-else-if="error" class="state state--error" role="alert">
        <p>{{ error }}</p>
        <button type="button" class="btn-dark" @click="loadModels">重试</button>
      </div>
      <div v-else-if="!sortedModels.length" class="state">
        <p>没有符合条件的模型，试试重置筛选。</p>
        <button type="button" class="btn-outline" @click="resetFilters">重置筛选</button>
      </div>

      <ul v-else class="grid">
        <li v-for="m in sortedModels" :key="m.id" class="card">
          <RouterLink class="card__hit" :to="`/plaza/${encodeURIComponent(m.modelCode)}`">
            <div class="card__top">
              <div class="mark">{{ markOf(m) }}</div>
              <div class="card__title">
                <div class="card__name-row">
                  <h2>{{ m.displayName }}</h2>
                  <span v-if="badgeOf(m)" class="badge">{{ badgeOf(m) }}</span>
                  <span v-if="m.hotPick === 1" class="hot">热门</span>
                </div>
                <div class="card__code tabular">{{ m.modelCode }}</div>
              </div>
            </div>

            <p class="card__brief">{{ m.brief || '统一 Key 可调用。' }}</p>
            <p v-if="m.routeBlurb" class="card__route">{{ m.routeBlurb }}</p>

            <div class="card__panel">
              <div class="card__mods">
                <span
                  v-for="t in splitCsv(m.inputModalities).slice(0, 3)"
                  :key="'i' + t"
                  class="mod"
                >入 {{ t }}</span>
                <span
                  v-for="t in splitCsv(m.outputModalities).slice(0, 2)"
                  :key="'o' + t"
                  class="mod"
                >出 {{ t }}</span>
              </div>
              <div class="card__specs">
                <div>
                  <span class="spec-k">厂商</span>
                  <strong>{{ m.providerShort || m.providerName || '—' }}</strong>
                </div>
                <div>
                  <span class="spec-k">上下文</span>
                  <strong class="tabular">{{ fmtCtx(m.ctxLength) }}</strong>
                </div>
                <div>
                  <span class="spec-k">输入</span>
                  <strong class="now tabular">{{ formatYuanPerMillion(m.priceIn) }}/M</strong>
                  <s
                    v-if="m.officialPriceIn != null && Number(m.officialPriceIn) > Number(m.priceIn)"
                    class="tabular"
                  >{{ formatYuanPerMillion(m.officialPriceIn) }}</s>
                </div>
                <div>
                  <span class="spec-k">输出</span>
                  <strong class="now tabular">{{ formatYuanPerMillion(m.priceOut) }}/M</strong>
                  <s
                    v-if="m.officialPriceOut != null && Number(m.officialPriceOut) > Number(m.priceOut)"
                    class="tabular"
                  >{{ formatYuanPerMillion(m.officialPriceOut) }}</s>
                </div>
              </div>
            </div>
          </RouterLink>

          <div class="card__foot">
            <span class="kind">{{ categoryLabel(m.category) }}</span>
            <RouterLink class="btn-dark" :to="`/plaza/${encodeURIComponent(m.modelCode)}`">
              查看详情
              <ArrowRight :size="14" />
            </RouterLink>
          </div>
        </li>
      </ul>
    </div>
  </section>
</template>

<style scoped>
.plaza {
  display: grid;
  grid-template-columns: 268px minmax(0, 1fr);
  width: 100%;
  min-height: calc(100vh - var(--zs-nav-h));
  background: #f5f7fb;
}

.side {
  position: sticky;
  top: var(--zs-nav-h);
  align-self: start;
  height: calc(100vh - var(--zs-nav-h));
  overflow: auto;
  padding: 18px 14px 28px 18px;
  background: #fff;
  border-right: 1px solid #e8ecf2;
}

.side__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.side__head h2 {
  margin: 0;
  font-size: 0.95rem;
  font-weight: 750;
  color: #0f172a;
}

.icon-btn {
  width: 30px;
  height: 30px;
  border: 0;
  border-radius: 8px;
  background: #f3f5f9;
  color: #64748b;
  display: grid;
  place-items: center;
  cursor: pointer;
}

.icon-btn:disabled {
  opacity: 0.35;
  cursor: default;
}

.side__block {
  padding: 8px 0;
  border-top: 1px solid #eef1f6;
}

.side__toggle {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border: 0;
  background: transparent;
  padding: 6px 2px;
  font-size: 0.82rem;
  font-weight: 700;
  color: #334155;
  cursor: pointer;
}

.side__toggle svg {
  transition: transform 0.15s ease;
  color: #94a3b8;
}

.side__toggle svg.open {
  transform: rotate(180deg);
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 6px 0 2px;
}

.chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 30px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid #e6e9ef;
  background: #f8fafc;
  color: #475569;
  font-size: 0.76rem;
  font-weight: 650;
  cursor: pointer;
}

.chip.is-on {
  border-color: rgba(37, 99, 235, 0.45);
  background: #eff6ff;
  color: #1d4ed8;
}

.chip--block {
  width: 100%;
  justify-content: center;
  margin-top: 10px;
  height: 36px;
}

.main {
  min-width: 0;
  padding: 22px 24px 48px;
  background: #f5f7fb;
}

.main__head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 16px;
}

.main__title h1 {
  margin: 0 0 4px;
  font-size: 1.55rem;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: #0f172a;
}

.main__title p {
  margin: 0;
  font-size: 0.88rem;
  color: #64748b;
}

.main__tools {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.search {
  display: flex;
  align-items: center;
  gap: 8px;
  width: min(240px, 100%);
  height: 38px;
  padding: 0 12px;
  border-radius: 10px;
  border: 1px solid #e2e8f0;
  background: #fff;
  color: #94a3b8;
}

.search input {
  flex: 1;
  border: 0;
  outline: none;
  background: transparent;
  color: #0f172a;
  font-size: 0.88rem;
}

.select {
  height: 38px;
  padding: 0 12px;
  border-radius: 10px;
  border: 1px solid #e2e8f0;
  background: #fff;
  font-weight: 650;
  color: #475569;
}

.cats {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 18px;
}

.cat {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 42px;
  padding: 0 14px;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  background: #fff;
  color: #64748b;
  font-size: 0.86rem;
  font-weight: 650;
  cursor: pointer;
}

.cat.is-on {
  background: #111827;
  border-color: #111827;
  color: #fff;
}

.cat__n {
  font-size: 0.78rem;
  opacity: 0.72;
  font-variant-numeric: tabular-nums;
}

.state {
  min-height: 280px;
  display: grid;
  place-content: center;
  gap: 12px;
  justify-items: center;
  border-radius: 14px;
  border: 1px dashed #d5dbe6;
  background: #fff;
  color: #64748b;
  padding: 40px 16px;
}

.state--error {
  color: #dc2626;
}

.spin {
  animation: spin 0.9s linear infinite;
  color: #2563eb;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.grid {
  list-style: none;
  margin: 0;
  padding: 0;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 100%;
  padding: 18px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid #e8ecf2;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.card:hover {
  border-color: rgba(37, 99, 235, 0.35);
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.07);
}

.card__hit {
  display: flex;
  flex-direction: column;
  gap: 10px;
  color: inherit;
  text-decoration: none;
  min-width: 0;
  flex: 1;
}

.card__top {
  display: flex;
  gap: 12px;
  min-width: 0;
}

.mark {
  flex-shrink: 0;
  width: 44px;
  height: 44px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  font-weight: 800;
  color: #1d4ed8;
  background: linear-gradient(145deg, #eff6ff, #dbeafe);
}

.card__title {
  min-width: 0;
}

.card__name-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: center;
}

.card__name-row h2 {
  margin: 0;
  font-size: 1.05rem;
  font-weight: 750;
  color: #0f172a;
}

.badge {
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(16, 185, 129, 0.12);
  color: #047857;
  font-size: 0.7rem;
  font-weight: 700;
}

.hot {
  padding: 2px 8px;
  border-radius: 999px;
  background: #eff6ff;
  color: #1d4ed8;
  font-size: 0.7rem;
  font-weight: 700;
}

.card__code {
  margin-top: 3px;
  font-family: var(--zs-font-mono);
  font-size: 0.72rem;
  color: #94a3b8;
}

.card__brief {
  margin: 0;
  font-size: 0.88rem;
  line-height: 1.55;
  color: #475569;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.card__route {
  margin: 0;
  font-size: 0.8rem;
  line-height: 1.55;
  color: #64748b;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.card__panel {
  margin-top: auto;
  padding: 12px;
  border-radius: 10px;
  background: #f5f7fb;
}

.card__mods {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 10px;
}

.mod {
  padding: 2px 8px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #e6e9ef;
  font-size: 0.7rem;
  color: #64748b;
}

.card__specs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px 14px;
  font-size: 0.8rem;
}

.card__specs > div {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 6px;
  min-width: 0;
}

.spec-k {
  color: #94a3b8;
}

.card__specs strong {
  color: #0f172a;
  font-weight: 700;
}

.card__specs .now {
  color: #059669;
}

.card__specs s {
  color: #94a3b8;
  font-size: 0.72rem;
}

.card__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.kind {
  padding: 3px 8px;
  border-radius: 999px;
  border: 1px solid #e6e9ef;
  color: #64748b;
  font-size: 0.72rem;
  font-weight: 650;
}

.btn-dark,
.btn-outline {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  height: 34px;
  padding: 0 12px;
  border-radius: 9px;
  font-size: 0.82rem;
  font-weight: 700;
  text-decoration: none;
  border: 0;
  cursor: pointer;
}

.btn-dark {
  background: #111827;
  color: #fff;
}

.btn-dark:hover {
  background: #2563eb;
}

.btn-outline {
  border: 1px solid #cbd5e1;
  background: #fff;
  color: #334155;
}

@media (max-width: 1180px) {
  .plaza {
    grid-template-columns: 240px minmax(0, 1fr);
  }

  .main {
    padding: 18px 16px 40px;
  }
}

@media (max-width: 980px) {
  .plaza {
    grid-template-columns: 1fr;
  }

  .side {
    position: static;
    height: auto;
    max-height: none;
    border-right: 0;
    border-bottom: 1px solid #e8ecf2;
  }

  .grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .main {
    padding: 14px 12px 36px;
  }

  .side {
    padding: 14px 12px 18px;
  }

  .card__specs {
    grid-template-columns: 1fr;
  }
}
</style>
