<script setup>
import { computed, ref, watch } from 'vue'
import {
  Activity,
  ChevronDown,
  CircleAlert,
  Globe,
  KeyRound,
  RefreshCw,
  SlidersHorizontal,
  Sparkles,
} from 'lucide-vue-next'
import ModelLogo from '../../plaza/components/ModelLogo.vue'
import ConsoleSelect from '../../console/components/ConsoleSelect.vue'
import ConsoleFilterChips from '../../console/components/ConsoleFilterChips.vue'
import ConsolePager from '../../console/components/ConsolePager.vue'
import DateRangeFilter from '../../console/components/DateRangeFilter.vue'
import { formatCents } from '../../../utils/money.js'
import { formatDateTime } from '../../../utils/datetime.js'
import { formatTokenCount, keyPrefixLabel } from '../../console/console-agg.js'

const props = defineProps({
  filters: { type: Object, required: true },
  result: { type: Object, required: true },
  keys: { type: Array, default: () => [] },
  keysError: { type: String, default: '' },
  keyOptions: { type: Array, default: () => [] },
  catalog: { type: Array, default: () => [] },
  modelOptions: { type: Array, default: () => [] },
  chips: { type: Array, default: () => [] },
  canClear: { type: Boolean, default: false },
  preset: { type: String, default: '30d' },
  timeFrom: { type: String, default: '' },
  timeTo: { type: String, default: '' },
})
const emit = defineEmits(['apply', 'clear', 'remove-chip', 'page', 'retry'])

const moreOpen = ref(Boolean(props.filters.apiKeyId))
watch(
  () => props.filters.apiKeyId,
  (value) => {
    if (value) moreOpen.value = true
  },
)

const loading = computed(() => Boolean(props.result.loading))
const error = computed(() => props.result.error || '')
const hasData = computed(() => props.result.data != null)
const initialLoading = computed(() => loading.value && !hasData.value)
const items = computed(() => (Array.isArray(props.result.data?.items) ? props.result.data.items : []))
const summary = computed(() => props.result.data?.summary || null)
const total = computed(() => Number(props.result.data?.total) || 0)
const page = computed(() => Number(props.filters.page) || 1)
const pageSize = computed(() => Number(props.result.data?.pageSize) || 20)

const keyMap = computed(() => {
  const map = new Map()
  for (const key of props.keys || []) map.set(String(key.id), key)
  return map
})
const catalogByCode = computed(() => {
  const map = new Map()
  for (const model of props.catalog || []) {
    if (model?.modelCode) map.set(String(model.modelCode), model)
  }
  return map
})
const catalogById = computed(() => {
  const map = new Map()
  for (const model of props.catalog || []) {
    if (model?.id != null) map.set(String(model.id), model)
  }
  return map
})

const viewItems = computed(() =>
  items.value.map((row) => {
    const catalogModel = catalogByCode.value.get(String(row.modelCode || ''))
      || (row.modelCatalogId != null ? catalogById.value.get(String(row.modelCatalogId)) : null)
    const name = catalogModel?.displayName || row.modelCode || '未知模型'
    const code = row.modelCode || ''
    const logo = catalogModel || { displayName: name, modelCode: code || 'unknown', category: 'TEXT' }
    const key = row.apiKeyId != null ? keyMap.value.get(String(row.apiKeyId)) || null : null
    return {
      ...row,
      viewName: name,
      viewCode: code && code !== name ? code : '',
      viewLogo: logo,
      viewLink: code ? `/plaza/${encodeURIComponent(code)}` : '',
      viewKeyTitle: key?.title || (row.apiKeyId != null ? `API Key #${row.apiKeyId}` : ''),
      viewKeyPrefix: key ? keyPrefixLabel(key.keyPrefix) : '—',
    }
  }),
)

const modelValue = computed(() => {
  if (props.filters.modelCode) return props.filters.modelCode
  if (props.filters.modelCatalogId) return `__id__${props.filters.modelCatalogId}`
  return ''
})
const keyValue = computed(() => (props.filters.apiKeyId ? String(props.filters.apiKeyId) : ''))
const keyEmptyText = computed(() =>
  props.keysError ? 'Key 列表加载失败，暂时无法按 Key 筛选' : '没有匹配的 Key',
)

const sourceOptions = [
  { value: '', label: '全部' },
  { value: 'API', label: 'API' },
  { value: 'CHAT', label: '网页端' },
]

function onTimeChange(range) {
  const patch = { from: undefined, to: undefined, range: undefined }
  if (range.preset === 'all') {
    patch.range = 'all'
  } else {
    patch.from = range.from
    patch.to = range.to
  }
  emit('apply', patch)
}

function onSource(value) {
  const patch = { source: value || undefined }
  if (value === 'CHAT' && props.filters.apiKeyId) patch.apiKeyId = undefined
  emit('apply', patch)
}

function onModelChange(option) {
  if (!option) {
    emit('apply', { modelCode: undefined, modelCatalogId: undefined })
    return
  }
  const value = String(option.value ?? '')
  if (value.startsWith('__id__')) {
    emit('apply', { modelCatalogId: value.slice(6), modelCode: undefined })
  } else {
    emit('apply', { modelCode: value, modelCatalogId: undefined })
  }
}

function onKeyChange(option) {
  if (!option) {
    emit('apply', { apiKeyId: undefined })
    return
  }
  const patch = { apiKeyId: String(option.value) }
  if (props.filters.source === 'CHAT') patch.source = 'API'
  emit('apply', patch)
}

function onKeyClick(row) {
  if (row?.apiKeyId == null) return
  emit('apply', { apiKeyId: String(row.apiKeyId) })
}
</script>

<template>
  <div class="ut">
    <div class="uc-filterbar">
      <DateRangeFilter
        :preset="preset"
        :from="timeFrom"
        :to="timeTo"
        @change="onTimeChange"
      />

      <div class="uc-seg" role="group" aria-label="来源">
        <button
          v-for="opt in sourceOptions"
          :key="opt.value || 'all'"
          type="button"
          class="uc-seg__btn"
          :class="{ 'is-active': (filters.source || '') === opt.value }"
          :aria-pressed="(filters.source || '') === opt.value"
          @click="onSource(opt.value)"
        >
          {{ opt.label }}
        </button>
      </div>

      <ConsoleSelect
        class="ut__select ut__select--model"
        :model-value="modelValue"
        :options="modelOptions"
        placeholder="全部模型"
        search-placeholder="搜索模型名称或代码"
        empty-text="没有匹配的模型"
        :icon="Sparkles"
        aria-label="按模型筛选"
        @update:model-value="onModelChange"
      />

      <button
        type="button"
        class="uc-btn uc-btn--ghost uc-btn--sm ut__more"
        aria-controls="usage-more-filter"
        :aria-expanded="moreOpen"
        @click="moreOpen = !moreOpen"
      >
        <SlidersHorizontal :size="14" :stroke-width="1.9" aria-hidden="true" />
        更多筛选
        <span v-if="filters.apiKeyId" class="ut__more-badge" aria-label="已启用 1 项">1</span>
        <ChevronDown :size="13" :stroke-width="2" class="ut__more-chev" aria-hidden="true" />
      </button>
    </div>

    <div v-if="moreOpen" id="usage-more-filter" class="uc-filter-more ut__more-panel">
      <div class="ut__more-row">
        <span class="uc-filter-more__label">
          <KeyRound :size="14" :stroke-width="1.9" aria-hidden="true" />
          API Key
        </span>
        <ConsoleSelect
          class="ut__select ut__select--key"
          :model-value="keyValue"
          :options="keyOptions"
          placeholder="全部 Key"
          search-placeholder="搜索 Key 标题或前缀"
          :empty-text="keyEmptyText"
          :icon="KeyRound"
          aria-label="按 API Key 筛选"
          @update:model-value="onKeyChange"
        />
      </div>
      <p class="uc-help ut__more-help">
        只显示所选 Key 的调用。若当前来源是「网页端」，选择 Key 会自动切到 API。
      </p>
    </div>

    <ConsoleFilterChips
      :chips="chips"
      :can-clear="canClear"
      @remove="(key) => emit('remove-chip', key)"
      @clear="emit('clear')"
    />

    <!-- 初次加载 -->
    <template v-if="initialLoading">
      <div class="uc-summary" aria-label="正在加载用量合计">
        <div class="uc-summary__head">
          <span class="uc-summary__label">筛选范围合计</span>
          <span class="uc-summary__meta">正在加载…</span>
        </div>
        <div class="uc-summary__grid">
          <div v-for="n in 4" :key="n" class="uc-summary__cell">
            <span class="uc-skeleton uc-skeleton--text" style="width: 48%" />
            <span class="uc-skeleton uc-skeleton--title" style="width: 78%; margin-top: 8px" />
          </div>
        </div>
      </div>
      <div class="uc-panel ut__list">
        <div class="ut__skeleton-rows">
          <span v-for="n in 3" :key="n" class="uc-skeleton" style="height: 78px; border-radius: 15px" />
        </div>
      </div>
    </template>

    <!-- 首屏失败 -->
    <div v-else-if="error && !hasData" class="uc-panel">
      <div class="uc-state uc-state--error">
        <span class="uc-state__icon"><Activity :size="21" :stroke-width="1.8" /></span>
        <p class="uc-state__title">用量明细暂时无法加载</p>
        <p class="uc-state__desc">{{ error }}</p>
        <div class="uc-state__actions">
          <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm" @click="emit('retry')">
            <RefreshCw :size="13" :stroke-width="1.9" aria-hidden="true" />
            重新加载
          </button>
        </div>
      </div>
    </div>

    <template v-else-if="hasData">
      <p v-if="error" class="uc-inline-error" role="alert">
        <CircleAlert :size="14" :stroke-width="1.9" aria-hidden="true" />
        {{ error }}
        <button type="button" class="uc-link" @click="emit('retry')">重试</button>
      </p>

      <div class="uc-summary">
        <div class="uc-summary__head">
          <span class="uc-summary__label">筛选范围合计</span>
          <span class="uc-summary__meta">全部筛选结果，不受分页影响</span>
        </div>
        <div class="uc-summary__grid">
          <div class="uc-summary__cell">
            <span class="uc-summary__k">用户消费</span>
            <strong class="uc-summary__v">{{ formatCents(summary?.userAmount) }}</strong>
          </div>
          <div class="uc-summary__cell">
            <span class="uc-summary__k">调用次数</span>
            <strong class="uc-summary__v">{{ Number(summary?.calls) || 0 }}</strong>
          </div>
          <div class="uc-summary__cell">
            <span class="uc-summary__k">输入 Token</span>
            <strong class="uc-summary__v">{{ formatTokenCount(summary?.promptTokens) }}</strong>
          </div>
          <div class="uc-summary__cell">
            <span class="uc-summary__k">输出 Token</span>
            <strong class="uc-summary__v">{{ formatTokenCount(summary?.completionTokens) }}</strong>
            <span class="uc-summary__note">合计 {{ formatTokenCount(summary?.totalTokens) }} Tokens</span>
          </div>
        </div>
      </div>

      <div class="uc-panel ut__list" :aria-busy="loading">
        <div class="uc-panel__head">
          <div class="uc-panel__heading">
            <h2 class="uc-panel__title">用量明细</h2>
            <span class="uc-panel__meta">每页 {{ pageSize }} 条</span>
          </div>
        </div>

        <div v-if="!viewItems.length" class="uc-state uc-state--compact">
          <span class="uc-state__icon"><Activity :size="21" :stroke-width="1.8" /></span>
          <template v-if="canClear">
            <p class="uc-state__title">没有符合条件的用量记录</p>
            <p class="uc-state__desc">调整时间范围、来源或模型筛选后再试。</p>
            <div class="uc-state__actions">
              <button type="button" class="uc-btn uc-btn--soft uc-btn--sm" @click="emit('clear')">清空筛选</button>
            </div>
          </template>
          <template v-else>
            <p class="uc-state__title">最近 30 天没有用量记录</p>
            <p class="uc-state__desc">发起一次对话或调用 API 后，用量会出现在这里；也可以在时间范围里选择「全部」。</p>
            <div class="uc-state__actions">
              <RouterLink class="uc-btn uc-btn--soft uc-btn--sm" to="/plaza">去广场看看</RouterLink>
              <RouterLink class="uc-btn uc-btn--ghost uc-btn--sm" to="/account/key">管理 API Key</RouterLink>
            </div>
          </template>
        </div>

        <div v-else class="ut__rows" :class="{ 'is-refreshing': loading }">
          <article v-for="row in viewItems" :key="row.id" class="urow">
            <div class="urow__main">
              <RouterLink
                v-if="row.viewLink"
                class="urow__model"
                :to="row.viewLink"
                :title="`查看 ${row.viewName} 模型详情`"
              >
                <ModelLogo :model="row.viewLogo" size="sm" />
                <span class="urow__modeltext">
                  <span class="urow__name">{{ row.viewName }}</span>
                  <span v-if="row.viewCode" class="urow__code">{{ row.viewCode }}</span>
                </span>
              </RouterLink>
              <span v-else class="urow__model urow__model--static">
                <ModelLogo :model="row.viewLogo" size="sm" />
                <span class="urow__modeltext">
                  <span class="urow__name">{{ row.viewName }}</span>
                </span>
              </span>

              <div class="urow__tags">
                <button
                  v-if="row.source === 'API' && row.apiKeyId != null"
                  type="button"
                  class="urow__key"
                  :title="`只看 ${row.viewKeyTitle} 的调用`"
                  :aria-label="`按 ${row.viewKeyTitle} 筛选用量`"
                  @click="onKeyClick(row)"
                >
                  <KeyRound :size="12" :stroke-width="1.9" aria-hidden="true" />
                  <span class="urow__keytitle">{{ row.viewKeyTitle }}</span>
                  <span class="urow__keyprefix tabular">{{ row.viewKeyPrefix }}</span>
                </button>
                <span v-else-if="row.source === 'CHAT'" class="uc-pill uc-pill--blue">
                  <Globe :size="11" :stroke-width="1.9" aria-hidden="true" />
                  网页端
                </span>
                <span v-else class="uc-pill">API · Key 未记录</span>
                <span v-if="row.status != null && Number(row.status) !== 1" class="uc-pill uc-pill--warn">
                  状态异常
                </span>
              </div>
            </div>

            <div class="urow__stats">
              <div class="urow__stat">
                <span>输入 Token</span>
                <strong class="tabular">{{ formatTokenCount(row.promptTokens) }}</strong>
              </div>
              <div class="urow__stat">
                <span>输出 Token</span>
                <strong class="tabular">{{ formatTokenCount(row.completionTokens) }}</strong>
              </div>
              <div class="urow__stat urow__stat--amt">
                <span>用户消费</span>
                <strong class="tabular">{{ formatCents(row.userAmount) }}</strong>
              </div>
            </div>

            <time class="urow__time tabular" :datetime="row.createdAt || undefined">
              {{ formatDateTime(row.createdAt) }}
            </time>
          </article>
        </div>

        <ConsolePager
          v-if="total > 0"
          :total="total"
          :page="page"
          :page-size="pageSize"
          unit="条用量"
          @change="(p) => emit('page', p)"
        />
      </div>
    </template>
  </div>
</template>

<style scoped>
.ut {
  min-width: 0;
}

.ut__select--model {
  width: 200px;
  flex: 0 1 200px;
}

.ut__select--key {
  width: 300px;
  flex: 0 1 300px;
}

.ut__more {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.ut__more-badge {
  display: inline-grid;
  place-items: center;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 999px;
  background: #2563eb;
  color: #ffffff;
  font-family: var(--zs-font-mono);
  font-size: 11px;
  font-weight: 700;
  line-height: 1;
}

.ut__more-chev {
  color: #7a8fa8;
  transition: transform 0.16s ease;
}

.ut__more[aria-expanded='true'] .ut__more-chev {
  transform: rotate(180deg);
}

.ut__more-panel {
  margin-top: -2px;
}

.ut__more-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 10px;
  flex: 1 1 280px;
  min-width: 0;
}

.ut__more-help {
  flex: 1 1 100%;
}

.ut__skeleton-rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.ut__rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
  transition: opacity 0.16s ease;
}

.ut__rows.is-refreshing {
  opacity: 0.6;
}

.ut__list {
  padding-bottom: 18px;
}

.urow {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto auto;
  grid-template-areas: 'main stats time';
  align-items: center;
  gap: 10px 18px;
  min-width: 0;
  padding: 12px 14px;
  border: 1px solid rgba(15, 23, 42, 0.065);
  border-radius: 15px;
  background: linear-gradient(180deg, #ffffff 0%, #fdfeff 100%);
  transition: border-color 0.16s ease, box-shadow 0.16s ease, background 0.16s ease;
}

.urow:hover {
  border-color: rgba(37, 99, 235, 0.18);
  background: #ffffff;
  box-shadow: 0 14px 28px -24px rgba(26, 63, 120, 0.35);
}

.urow__main {
  grid-area: main;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px 12px;
  min-width: 0;
}

.urow__model {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
  max-width: 100%;
  border-radius: 9px;
  color: inherit;
  text-decoration: none;
}

.urow__model:hover .urow__name {
  color: #1d4ed8;
}

.urow__model--static {
  cursor: default;
}

.urow__modeltext {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.urow__name {
  overflow: hidden;
  color: #173456;
  font-size: 13px;
  font-weight: 650;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color 0.15s ease;
}

.urow__code {
  overflow: hidden;
  color: #5b7089;
  font-family: var(--zs-font-mono);
  font-size: 11px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.urow__tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px;
  min-width: 0;
}

.urow__key {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  max-width: 100%;
  min-width: 0;
  height: 23px;
  padding: 0 8px;
  border: 1px solid rgba(37, 99, 235, 0.14);
  border-radius: 999px;
  background: #f2f8ff;
  color: #25508f;
  font: inherit;
  font-size: 11px;
  font-weight: 600;
  line-height: 1;
  cursor: pointer;
  transition: background 0.15s ease, border-color 0.15s ease;
}

.urow__key:hover {
  border-color: rgba(37, 99, 235, 0.25);
  background: #e4f0ff;
}

.urow__keytitle {
  overflow: hidden;
  max-width: 132px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.urow__keyprefix {
  overflow: hidden;
  max-width: 92px;
  color: #5b7089;
  font-family: var(--zs-font-mono);
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.urow__stats {
  grid-area: stats;
  display: flex;
  align-items: center;
  gap: 14px;
}

.urow__stat {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 48px;
}

.urow__stat > span {
  color: #5b7089;
  font-size: 11px;
  line-height: 1.35;
  white-space: nowrap;
}

.urow__stat > strong {
  color: #24405f;
  font-family: var(--zs-font-mono);
  font-size: 12px;
  font-weight: 650;
  line-height: 1.4;
  white-space: nowrap;
}

.urow__stat--amt {
  padding-left: 14px;
  border-left: 1px solid rgba(15, 23, 42, 0.07);
}

.urow__stat--amt > strong {
  color: #0c2b56;
  font-size: 13px;
  font-weight: 700;
}

.urow__time {
  grid-area: time;
  color: #5b7089;
  font-family: var(--zs-font-mono);
  font-size: 11px;
  line-height: 1.45;
  text-align: right;
  white-space: nowrap;
}

@media (max-width: 1060px) {
  .urow {
    grid-template-columns: minmax(0, 1fr) auto;
    grid-template-areas:
      'main time'
      'stats stats';
    align-items: start;
  }

  .urow__stats {
    padding-top: 9px;
    border-top: 1px dashed rgba(15, 23, 42, 0.08);
  }

  .urow__time {
    align-self: center;
  }
}

@media (max-width: 760px) {
  .ut__select--model,
  .ut__select--key {
    width: 100%;
    flex: 1 1 100%;
  }

  .ut__more {
    width: 100%;
  }
}

@media (max-width: 560px) {
  .urow {
    grid-template-columns: minmax(0, 1fr);
    grid-template-areas:
      'main'
      'stats'
      'time';
    gap: 8px;
    padding: 11px 12px;
  }

  .urow__stats {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 8px;
    padding-top: 9px;
  }

  .urow__stat {
    min-width: 0;
  }

  .urow__stat--amt {
    padding-left: 0;
    border-left: 0;
  }

  .urow__stat > strong {
    font-size: 11.5px;
  }

  .urow__stat--amt > strong {
    font-size: 12.5px;
  }

  .urow__time {
    text-align: left;
  }

  .urow__name {
    font-size: 12.5px;
  }

  .urow__keytitle {
    max-width: 110px;
  }

  .urow__keyprefix {
    max-width: 70px;
  }
}
</style>
