<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import {
  CATEGORY_TABS,
  categoryLabel,
  fetchPlazaCatalog,
  fetchPlazaFacets,
} from '../../api/catalog.js'
import {
  buildPackGroups,
  MODALITY_LABELS,
  MODALITY_ORDER,
  savePercent,
  splitCsv,
} from './plaza-helpers.js'
import {
  ALL_FILTERS,
  FALLBACK_CTX_BUCKETS,
  FALLBACK_PRICE_BUCKETS,
  FILTER_GROUPS,
  PRIMARY_FILTERS,
  SECONDARY_FILTERS,
  SORT_OPTIONS,
} from './plaza-filter-meta.js'
import PlazaCatalogHeader from './components/PlazaCatalogHeader.vue'
import PlazaCompareDrawer from './components/PlazaCompareDrawer.vue'
import PlazaFilterBar from './components/PlazaFilterBar.vue'
import PlazaHero from './components/PlazaHero.vue'
import PlazaMobileSheet from './components/PlazaMobileSheet.vue'
import PlazaModelCard from './components/PlazaModelCard.vue'
import PlazaPackRail from './components/PlazaPackRail.vue'
import PlazaStatePanel from './components/PlazaStatePanel.vue'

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
const activePack = ref('chat')

const moreOpen = ref(false)
const openPop = ref('')
const mobileSheetOpen = ref(false)
const compareCodes = ref([])
const compareOpen = ref(false)
const toastMessage = ref('')

const filterBarComp = ref(null)

let toastTimer = 0
let lastFocusBeforeSheet = null
let lastFocusBeforeDrawer = null

function showToast(message) {
  toastMessage.value = message
  window.clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => { toastMessage.value = '' }, 2200)
}

function collectStrings(fromFacets, selector) {
  const set = new Set()
  for (const item of fromFacets || []) if (item) set.add(String(item))
  for (const model of models.value) {
    for (const item of splitCsv(selector(model))) set.add(item)
  }
  return [...set].sort((a, b) => a.localeCompare(b, 'zh-Hans-CN'))
}

function collectModalities(fromFacets, selector) {
  const set = new Set()
  for (const item of fromFacets || []) if (item) set.add(String(item))
  for (const model of models.value) {
    for (const item of splitCsv(selector(model))) set.add(item)
  }
  return [...set].sort((a, b) => {
    const ai = MODALITY_ORDER.indexOf(a)
    const bi = MODALITY_ORDER.indexOf(b)
    if (ai === -1 && bi === -1) return a.localeCompare(b)
    if (ai === -1) return 1
    if (bi === -1) return -1
    return ai - bi
  })
}

const seriesOptions = computed(() => collectStrings(facets.value?.series, (m) => m.series))
const inputModalities = computed(() => collectModalities(facets.value?.inputModalities, (m) => m.inputModalities))
const outputModalities = computed(() => collectModalities(facets.value?.outputModalities, (m) => m.outputModalities))
const sceneOptions = computed(() => collectStrings(facets.value?.scenes, (m) => m.scenes))
const supportParamOptions = computed(() => collectStrings(facets.value?.supportParams, (m) => m.supportParams))

const providerOptions = computed(() => {
  const map = new Map()
  for (const provider of facets.value?.providers || []) {
    if (provider?.id == null) continue
    map.set(String(provider.id), {
      id: provider.id,
      name: provider.name || provider.shortName || '',
      shortName: provider.shortName || '',
    })
  }
  for (const model of models.value) {
    if (model.providerId == null) continue
    const key = String(model.providerId)
    if (!map.has(key)) {
      map.set(key, {
        id: model.providerId,
        name: model.providerName || `厂商 ${key}`,
        shortName: model.providerShort || '',
      })
    } else {
      const current = map.get(key)
      if (!current.name && model.providerName) current.name = model.providerName
      if (!current.shortName && model.providerShort) current.shortName = model.providerShort
    }
  }
  return [...map.values()].sort((a, b) => String(a.shortName || a.name).localeCompare(String(b.shortName || b.name), 'zh-Hans-CN'))
})

const ctxBuckets = computed(() => (
  Array.isArray(facets.value?.ctxBuckets) && facets.value.ctxBuckets.length
    ? facets.value.ctxBuckets
    : FALLBACK_CTX_BUCKETS
))
const priceBuckets = computed(() => (
  Array.isArray(facets.value?.priceBuckets) && facets.value.priceBuckets.length
    ? facets.value.priceBuckets
    : FALLBACK_PRICE_BUCKETS
))

function matchesGroup(model, key, value) {
  if (value === '' || value == null) return true
  if (key === 'series') return model.series === value
  if (key === 'inputModality') return splitCsv(model.inputModalities).includes(value)
  if (key === 'outputModality') return splitCsv(model.outputModalities).includes(value)
  if (key === 'ctxMin') return Number(model.ctxLength || 0) >= Number(value)
  if (key === 'priceInMax') return Number(model.priceIn) <= Number(value)
  if (key === 'scene') return splitCsv(model.scenes).includes(value)
  if (key === 'supportParam') return splitCsv(model.supportParams).includes(value)
  if (key === 'providerId') return String(model.providerId) === String(value)
  return true
}

const groupOptions = computed(() => {
  const all = models.value
  return {
    series: seriesOptions.value.map((value) => ({
      value,
      label: value,
      count: all.filter((model) => matchesGroup(model, 'series', value)).length,
    })),
    inputModality: inputModalities.value.map((value) => ({
      value,
      label: MODALITY_LABELS[value] || value,
      count: all.filter((model) => matchesGroup(model, 'inputModality', value)).length,
    })),
    ctxMin: ctxBuckets.value.map((bucket) => ({
      value: String(bucket.min),
      label: bucket.label,
      count: all.filter((model) => matchesGroup(model, 'ctxMin', String(bucket.min))).length,
    })),
    priceInMax: priceBuckets.value.map((bucket) => ({
      value: String(bucket.maxCents),
      label: bucket.label,
      count: all.filter((model) => matchesGroup(model, 'priceInMax', String(bucket.maxCents))).length,
    })),
    outputModality: outputModalities.value.map((value) => ({
      value,
      label: MODALITY_LABELS[value] || value,
      count: all.filter((model) => matchesGroup(model, 'outputModality', value)).length,
    })),
    scene: sceneOptions.value.map((value) => ({
      value,
      label: value,
      count: all.filter((model) => matchesGroup(model, 'scene', value)).length,
    })),
    supportParam: supportParamOptions.value.map((value) => ({
      value,
      label: value,
      count: all.filter((model) => matchesGroup(model, 'supportParam', value)).length,
    })),
    providerId: providerOptions.value.map((provider) => ({
      value: String(provider.id),
      label: provider.shortName || provider.name || String(provider.id),
      count: all.filter((model) => matchesGroup(model, 'providerId', String(provider.id))).length,
    })),
  }
})

function groupSelectionLabel(key) {
  const value = filters[key]
  if (value === '' || value == null) return '全部'
  const match = (groupOptions.value[key] || []).find((option) => String(option.value) === String(value))
  return match ? match.label : String(value)
}

function isSelected(key, value) {
  return String(filters[key] ?? '') === String(value)
}

const hasActiveFilter = computed(() => (
  filters.category !== 'ALL'
  || filters.hotPick
  || Boolean(filters.q.trim())
  || ALL_FILTERS.some((key) => filters[key] !== '' && filters[key] != null)
))

const activeFieldCount = computed(() => {
  let count = ALL_FILTERS.filter((key) => filters[key] !== '' && filters[key] != null).length
  if (filters.hotPick) count += 1
  if (filters.q.trim()) count += 1
  return count
})

function categoryCount(id) {
  if (id === 'ALL') return models.value.length
  return models.value.filter((model) => model.category === id).length
}

const categoryTabs = computed(() => CATEGORY_TABS.map((tab) => ({
  ...tab,
  count: categoryCount(tab.id),
})))

const visibleModels = computed(() => {
  const query = filters.q.trim().toLowerCase()
  const list = models.value.filter((model) => {
    if (filters.category !== 'ALL' && model.category !== filters.category) return false
    for (const key of ALL_FILTERS) {
      if (!matchesGroup(model, key, filters[key])) return false
    }
    if (filters.hotPick && model.hotPick !== 1) return false
    if (query) {
      const haystack = [
        model.displayName,
        model.modelCode,
        model.brief,
        model.series,
        model.providerName,
        model.scenes,
        model.supportParams,
        model.routeBlurb,
        model.category,
        categoryLabel(model.category),
        model.paramNote,
      ].join(' ').toLowerCase()
      if (!haystack.includes(query)) return false
    }
    return true
  })
  if (sortBy.value === 'default') return list
  const sorted = [...list]
  if (sortBy.value === 'priceIn') sorted.sort((a, b) => Number(a.priceIn) - Number(b.priceIn))
  else if (sortBy.value === 'priceOut') sorted.sort((a, b) => Number(a.priceOut) - Number(b.priceOut))
  else if (sortBy.value === 'save') sorted.sort((a, b) => savePercent(b) - savePercent(a))
  else if (sortBy.value === 'ctx') sorted.sort((a, b) => Number(b.ctxLength || 0) - Number(a.ctxLength || 0))
  return sorted
})

const packGroups = computed(() => buildPackGroups(visibleModels.value))
watch(
  packGroups,
  (groups) => {
    if (groups.length && !groups.some((group) => group.id === activePack.value)) {
      activePack.value = groups[0].id
    }
  },
  { immediate: true },
)
const activePackGroup = computed(() => packGroups.value.find((group) => group.id === activePack.value) || packGroups.value[0] || null)
const activePackId = computed(() => activePackGroup.value?.id || '')
const activePackModels = computed(() => activePackGroup.value?.models || [])

function selectPack(id) {
  activePack.value = id
}

const appliedTags = computed(() => {
  const tags = []
  if (filters.category !== 'ALL') tags.push({ key: 'category', text: `品类：${categoryLabel(filters.category)}` })
  if (filters.q.trim()) tags.push({ key: 'q', text: `搜索：${filters.q.trim()}` })
  if (filters.hotPick) tags.push({ key: 'hotPick', text: '热门精选' })
  for (const key of ALL_FILTERS) {
    if (filters[key] !== '' && filters[key] != null) {
      tags.push({ key, text: `${FILTER_GROUPS[key].label}：${groupSelectionLabel(key)}` })
    }
  }
  return tags
})

function removeApplied(key) {
  if (key === 'category') filters.category = 'ALL'
  else if (key === 'q') filters.q = ''
  else if (key === 'hotPick') filters.hotPick = false
  else filters[key] = ''
}

function resetFilters() {
  filters.category = 'ALL'
  for (const key of ALL_FILTERS) filters[key] = ''
  filters.q = ''
  filters.hotPick = false
  sortBy.value = 'default'
  activePack.value = 'chat'
  moreOpen.value = false
  closePop()
}

function closePop() {
  openPop.value = ''
}

function selectOption(key, value) {
  filters[key] = isSelected(key, value) ? '' : String(value)
  closePop()
}

function clearGroup(key) {
  filters[key] = ''
  closePop()
}

function selectCategory(id) {
  filters.category = id
  closePop()
}

function toggleHot() {
  filters.hotPick = !filters.hotPick
}

function openSheet() {
  closePop()
  lastFocusBeforeSheet = document.activeElement
  mobileSheetOpen.value = true
}

function closeSheet() {
  if (!mobileSheetOpen.value) return
  mobileSheetOpen.value = false
  nextTick(() => {
    if (lastFocusBeforeSheet && typeof lastFocusBeforeSheet.focus === 'function') lastFocusBeforeSheet.focus()
    else filterBarComp.value?.focusOpenFilter?.()
    lastFocusBeforeSheet = null
  })
}

const compareModels = computed(() => compareCodes.value
  .map((code) => models.value.find((model) => model.modelCode === code))
  .filter(Boolean))

function isCompared(code) {
  return compareCodes.value.includes(code)
}

function toggleCompare(code) {
  if (isCompared(code)) {
    compareCodes.value = compareCodes.value.filter((item) => item !== code)
    if (!compareCodes.value.length && compareOpen.value) closeCompareDrawer()
    return
  }
  if (compareCodes.value.length >= 4) {
    showToast('最多同时比较 4 个模型')
    return
  }
  compareCodes.value = [...compareCodes.value, code]
}

function clearCompare() {
  compareCodes.value = []
  if (compareOpen.value) closeCompareDrawer()
}

function openCompareDrawer() {
  if (!compareCodes.value.length) {
    showToast('先选择模型加入比价')
    return
  }
  closePop()
  lastFocusBeforeDrawer = document.activeElement
  compareOpen.value = true
}

function closeCompareDrawer() {
  if (!compareOpen.value) return
  compareOpen.value = false
  nextTick(() => {
    if (lastFocusBeforeDrawer && typeof lastFocusBeforeDrawer.focus === 'function') lastFocusBeforeDrawer.focus()
    lastFocusBeforeDrawer = null
  })
}

watch([mobileSheetOpen, compareOpen], ([sheet, drawer]) => {
  document.body.style.overflow = sheet || drawer ? 'hidden' : ''
})

function onDocumentClick(event) {
  if (!openPop.value) return
  const target = event.target
  if (target instanceof Element && (target.closest('.pv-filter-pop') || target.closest('[data-filter-trigger]'))) return
  closePop()
}

function onKeydown(event) {
  if (event.key !== 'Escape') return
  if (mobileSheetOpen.value) {
    closeSheet()
    return
  }
  if (compareOpen.value) {
    closeCompareDrawer()
    return
  }
  if (openPop.value) closePop()
}

function onResize() {
  if (openPop.value) closePop()
}

async function loadData() {
  loading.value = true
  error.value = ''
  try {
    const [catalogResult, facetsResult] = await Promise.allSettled([
      fetchPlazaCatalog(),
      fetchPlazaFacets(),
    ])
    if (catalogResult.status === 'rejected') throw catalogResult.reason
    models.value = Array.isArray(catalogResult.value) ? catalogResult.value : []
    facets.value = facetsResult.status === 'fulfilled' ? facetsResult.value : null
  } catch (e) {
    error.value = e?.message || '加载失败'
    models.value = []
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  document.addEventListener('click', onDocumentClick)
  document.addEventListener('keydown', onKeydown)
  window.addEventListener('resize', onResize)
  loadData()
})

onBeforeUnmount(() => {
  document.removeEventListener('click', onDocumentClick)
  document.removeEventListener('keydown', onKeydown)
  window.removeEventListener('resize', onResize)
  window.clearTimeout(toastTimer)
  document.body.style.overflow = ''
})
</script>

<template>
  <section class="pv" :class="{ 'has-compare': compareModels.length > 0 }">
    <div class="pv-shell">
      <PlazaHero
        v-model:query="filters.q"
        :loading="loading"
        :model-count="models.length"
        :categories="loading || error ? [] : categoryTabs"
        :active-category="filters.category"
        @select-category="selectCategory"
      />

      <PlazaStatePanel v-if="loading" mode="loading" />

      <PlazaStatePanel v-else-if="error" mode="error" :message="error" @retry="loadData" />

      <template v-else>
        <section class="pv-catalog" aria-labelledby="plaza-catalog-title">
          <PlazaCatalogHeader
            :pack-count="packGroups.length"
            :model-count="visibleModels.length"
            :sort-options="SORT_OPTIONS"
            :sort-by="sortBy"
            @update:sortBy="sortBy = $event"
          />

          <PlazaFilterBar
            ref="filterBarComp"
            :filters="filters"
            :group-options="groupOptions"
            :filter-groups="FILTER_GROUPS"
            :primary-filters="PRIMARY_FILTERS"
            :secondary-filters="SECONDARY_FILTERS"
            :more-open="moreOpen"
            :open-pop="openPop"
            :has-active-filter="hasActiveFilter"
            :active-field-count="activeFieldCount"
            :applied-tags="appliedTags"
            :sort-options="SORT_OPTIONS"
            :sort-by="sortBy"
            :sheet-open="mobileSheetOpen"
            @update:openPop="openPop = $event"
            @update:moreOpen="moreOpen = $event"
            @update:sortBy="sortBy = $event"
            @select-option="selectOption"
            @clear-group="clearGroup"
            @toggle-hot="toggleHot"
            @reset="resetFilters"
            @remove-applied="removeApplied"
            @open-sheet="openSheet"
          />

          <div v-if="visibleModels.length" class="pv-stage">
            <PlazaPackRail
              :packs="packGroups"
              :active-pack-id="activePackId"
              @select-pack="selectPack"
            />

            <div class="pv-grid">
              <PlazaModelCard
                v-for="m in activePackModels"
                :key="m.modelCode || m.id"
                :model="m"
                :compared="isCompared(m.modelCode)"
                @toggle-compare="toggleCompare"
              />
            </div>
          </div>

          <PlazaStatePanel v-else mode="empty" :has-active-filter="hasActiveFilter" @reset="resetFilters" />
        </section>
      </template>
    </div>

    <PlazaMobileSheet
      :open="mobileSheetOpen"
      :filters="filters"
      :group-options="groupOptions"
      :filter-groups="FILTER_GROUPS"
      :filter-keys="ALL_FILTERS"
      :result-count="visibleModels.length"
      @close="closeSheet"
      @reset="resetFilters"
      @select-option="selectOption"
    />

    <PlazaCompareDrawer
      :models="compareModels"
      :open="compareOpen"
      :sheet-open="mobileSheetOpen"
      @open="openCompareDrawer"
      @close="closeCompareDrawer"
      @clear="clearCompare"
      @remove="toggleCompare"
    />

    <div v-if="toastMessage" class="pv-toast" role="status">{{ toastMessage }}</div>
  </section>
</template>

<style scoped>
.pv {
  --pv-border: rgba(15, 23, 42, 0.09);
  --pv-border-strong: rgba(15, 23, 42, 0.14);
  --pv-muted: var(--zs-text-muted);
  color: var(--zs-text);
  background:
    radial-gradient(1100px 480px at 86% -6%, rgba(146, 196, 255, 0.34), transparent 70%),
    linear-gradient(180deg, #f8fbff 0%, #f2f7fe 42%, #f5f9ff 100%);
  padding-bottom: 28px;
}

.pv *,
.pv *::before,
.pv *::after {
  box-sizing: border-box;
}

.pv-shell {
  width: 100%;
  max-width: 1400px;
  margin: 0 auto;
  padding: 20px 24px 52px;
}

.pv-catalog {
  margin-top: 14px;
}

.pv-stage {
  display: grid;
  grid-template-columns: 224px minmax(0, 1fr);
  align-items: start;
  gap: 22px;
  margin-top: 12px;
}

.pv-grid {
  position: relative;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  align-items: stretch;
  isolation: isolate;
  gap: 16px;
  min-width: 0;
  padding-bottom: 10px;
}

.pv-grid::before {
  content: '';
  position: absolute;
  z-index: -1;
  top: 10px;
  right: 3%;
  left: 3%;
  height: 300px;
  background: radial-gradient(ellipse at 50% 45%, rgba(141, 198, 255, 0.35), rgba(141, 198, 255, 0) 68%);
  filter: blur(12px);
  pointer-events: none;
}

.pv-toast {
  position: fixed;
  bottom: 86px;
  left: 50%;
  z-index: 200;
  max-width: calc(100vw - 32px);
  padding: 8px 14px;
  border-radius: 8px;
  background: #0f172a;
  box-shadow: 0 6px 18px rgba(15, 23, 42, 0.2);
  color: #fff;
  font-size: 12.5px;
  line-height: 1.5;
  text-align: center;
  pointer-events: none;
  transform: translateX(-50%);
}

@media (max-width: 1080px) {
  .pv-stage {
        grid-template-columns: 1fr;
        gap: 12px;
      }
}

@media (max-width: 920px) {
  .pv-grid {
        grid-template-columns: repeat(2, minmax(0, 1fr));
      }
}

@media (max-width: 820px) {
  .pv-shell {
        padding: 14px 16px 40px;
      }

  .pv-catalog {
        margin-top: 12px;
      }

  .pv-stage {
        gap: 10px;
        margin-top: 10px;
      }

  .pv-grid {
        grid-template-columns: 1fr;
        gap: 12px;
      }

  .pv-toast {
        bottom: 76px;
      }
}
</style>
