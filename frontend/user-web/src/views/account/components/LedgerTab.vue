<script setup>
import { computed } from 'vue'
import {
  ArrowDownLeft,
  ArrowUpRight,
  CircleAlert,
  ReceiptText,
  RefreshCw,
} from 'lucide-vue-next'
import ConsoleSelect from '../../console/components/ConsoleSelect.vue'
import ConsoleFilterChips from '../../console/components/ConsoleFilterChips.vue'
import ConsolePager from '../../console/components/ConsolePager.vue'
import DateRangeFilter from '../../console/components/DateRangeFilter.vue'
import { formatCents, formatSignedCents } from '../../../utils/money.js'
import { formatDateKey, formatDateTime } from '../../../utils/datetime.js'
import { bizLabel } from '../../console/console-agg.js'

const props = defineProps({
  filters: { type: Object, required: true },
  result: { type: Object, required: true },
  chips: { type: Array, default: () => [] },
  canClear: { type: Boolean, default: false },
  preset: { type: String, default: '30d' },
  timeFrom: { type: String, default: '' },
  timeTo: { type: String, default: '' },
})
const emit = defineEmits(['apply', 'clear', 'remove-chip', 'page', 'retry'])

const loading = computed(() => Boolean(props.result.loading))
const error = computed(() => props.result.error || '')
const hasData = computed(() => props.result.data != null)
const initialLoading = computed(() => loading.value && !hasData.value)
const items = computed(() => (Array.isArray(props.result.data?.items) ? props.result.data.items : []))
const summary = computed(() => props.result.data?.summary || null)
const total = computed(() => Number(props.result.data?.total) || 0)
const page = computed(() => Number(props.filters.page) || 1)
const pageSize = computed(() => Number(props.result.data?.pageSize) || 20)

const bizOptions = computed(() => {
  const options = [{ value: '', label: '全部业务类型', sub: '不限制业务类型' }]
  for (const item of props.result.data?.bizTypes || []) {
    if (!item?.value) continue
    options.push({
      value: String(item.value),
      label: bizLabel(item.value),
      sub: `${item.value} · ${Number(item.count) || 0} 笔`,
    })
  }
  if (props.filters.bizType && !options.some((opt) => opt.value === props.filters.bizType)) {
    options.push({
      value: props.filters.bizType,
      label: bizLabel(props.filters.bizType),
      sub: `${props.filters.bizType} · 当前筛选`,
    })
  }
  return options
})

const bizValue = computed(() => props.filters.bizType || '')

const viewItems = computed(() =>
  items.value.map((row) => {
    const amount = Number(row.changeAmount)
    const isIn = Number.isFinite(amount) ? amount >= 0 : false
    return {
      ...row,
      viewIn: isIn,
      viewRelations: relationParts(row),
      viewDayLink: usageDayLink(row),
    }
  }),
)

function relationParts(row) {
  const parts = []
  if (row.batchId != null && row.batchId !== '') parts.push(`批次 #${row.batchId}`)
  if (row.usageId != null && row.usageId !== '') parts.push(`调用 #${row.usageId}`)
  if (
    row.bizId != null
    && row.bizId !== ''
    && String(row.bizId) !== String(row.batchId ?? '')
    && (row.usageId == null || row.usageId === '')
  ) {
    parts.push(`业务号 ${row.bizId}`)
  }
  return parts
}

function usageDayLink(row) {
  if (row.usageId == null || row.usageId === '') return null
  const day = formatDateKey(row.createdAt)
  if (!day) return null
  return { path: '/account/usage', query: { tab: 'usage', from: day, to: day } }
}

const directionOptions = [
  { value: '', label: '全部' },
  { value: 'IN', label: '入账' },
  { value: 'OUT', label: '出账' },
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

function onBizChange(option) {
  emit('apply', { bizType: option?.value ? String(option.value) : undefined })
}

function onDirection(value) {
  emit('apply', { direction: value || undefined })
}
</script>

<template>
  <div class="lt">
    <div class="uc-filterbar">
      <DateRangeFilter
        :preset="preset"
        :from="timeFrom"
        :to="timeTo"
        @change="onTimeChange"
      />

      <ConsoleSelect
        class="lt__select lt__select--biz"
        :model-value="bizValue"
        :options="bizOptions"
        placeholder="全部业务类型"
        search-placeholder="搜索业务类型"
        :allow-clear="false"
        :icon="ReceiptText"
        aria-label="按业务类型筛选"
        @update:model-value="onBizChange"
      />

      <div class="uc-seg" role="group" aria-label="流水方向">
        <button
          v-for="opt in directionOptions"
          :key="opt.value || 'all'"
          type="button"
          class="uc-seg__btn"
          :class="{ 'is-active': (filters.direction || '') === opt.value }"
          :aria-pressed="(filters.direction || '') === opt.value"
          @click="onDirection(opt.value)"
        >
          {{ opt.label }}
        </button>
      </div>
    </div>

    <ConsoleFilterChips
      :chips="chips"
      :can-clear="canClear"
      @remove="(key) => emit('remove-chip', key)"
      @clear="emit('clear')"
    />

    <!-- 初次加载 -->
    <template v-if="initialLoading">
      <div class="uc-summary" aria-label="正在加载流水合计">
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
      <div class="uc-panel">
        <div class="lt__skeleton-rows">
          <span v-for="n in 4" :key="n" class="uc-skeleton" style="height: 82px; border-radius: 15px" />
        </div>
      </div>
    </template>

    <!-- 首屏失败 -->
    <div v-else-if="error && !hasData" class="uc-panel">
      <div class="uc-state uc-state--error">
        <span class="uc-state__icon"><ReceiptText :size="21" :stroke-width="1.8" /></span>
        <p class="uc-state__title">账户流水暂时无法加载</p>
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
            <span class="uc-summary__k">入账合计</span>
            <strong class="uc-summary__v is-in">
              {{ Number(summary?.inCents) > 0 ? '+' : '' }}{{ formatCents(summary?.inCents) }}
            </strong>
          </div>
          <div class="uc-summary__cell">
            <span class="uc-summary__k">出账合计</span>
            <strong class="uc-summary__v is-out">
              {{ Number(summary?.outCents) > 0 ? '-' : '' }}{{ formatCents(summary?.outCents) }}
            </strong>
          </div>
          <div class="uc-summary__cell">
            <span class="uc-summary__k">净变动</span>
            <strong class="uc-summary__v">{{ formatSignedCents(summary?.netCents) }}</strong>
          </div>
          <div class="uc-summary__cell">
            <span class="uc-summary__k">记录条数</span>
            <strong class="uc-summary__v">{{ Number(summary?.count) || 0 }}</strong>
            <span class="uc-summary__note">当前筛选共 {{ total }} 笔</span>
          </div>
        </div>
      </div>

      <div class="uc-panel lt__list" :aria-busy="loading">
        <div class="uc-panel__head">
          <div class="uc-panel__heading">
            <h2 class="uc-panel__title">流水明细</h2>
            <span class="uc-panel__meta">每页 {{ pageSize }} 条</span>
          </div>
        </div>

        <div v-if="!viewItems.length" class="uc-state uc-state--compact">
          <span class="uc-state__icon"><ReceiptText :size="21" :stroke-width="1.8" /></span>
          <template v-if="canClear">
            <p class="uc-state__title">没有符合条件的流水</p>
            <p class="uc-state__desc">调整时间范围、业务类型或方向后再试。</p>
            <div class="uc-state__actions">
              <button type="button" class="uc-btn uc-btn--soft uc-btn--sm" @click="emit('clear')">清空筛选</button>
            </div>
          </template>
          <template v-else>
            <p class="uc-state__title">还没有账户流水</p>
            <p class="uc-state__desc">充值或调用模型后，每一笔余额变动都会记录在这里。</p>
            <div class="uc-state__actions">
              <RouterLink class="uc-btn uc-btn--soft uc-btn--sm" to="/console">回总览充值</RouterLink>
            </div>
          </template>
        </div>

        <div v-else class="lt__rows" :class="{ 'is-refreshing': loading }">
          <article v-for="row in viewItems" :key="row.id" class="litem">
            <span class="litem__icon" :class="row.viewIn ? 'is-in' : 'is-out'" aria-hidden="true">
              <ArrowDownLeft v-if="row.viewIn" :size="16" :stroke-width="1.9" />
              <ArrowUpRight v-else :size="16" :stroke-width="1.9" />
            </span>

            <div class="litem__main">
              <div class="litem__titleline">
                <span class="litem__title">{{ bizLabel(row.bizType) }}</span>
                <span class="litem__code">{{ row.bizType }}</span>
              </div>
              <p v-if="row.remark" class="litem__remark">{{ row.remark }}</p>
              <div class="litem__meta">
                <time class="tabular" :datetime="row.createdAt || undefined">{{ formatDateTime(row.createdAt) }}</time>
                <template v-for="(part, idx) in row.viewRelations" :key="idx">
                  <span class="litem__sep" aria-hidden="true" />
                  <span class="litem__rel">{{ part }}</span>
                </template>
                <template v-if="row.bizType === 'USAGE' && (row.usageId == null || row.usageId === '')">
                  <span class="litem__sep" aria-hidden="true" />
                  <span class="litem__unmatched">调用未匹配</span>
                </template>
                <template v-if="row.viewDayLink">
                  <span class="litem__sep" aria-hidden="true" />
                  <RouterLink class="uc-link litem__link" :to="row.viewDayLink">查看当天用量</RouterLink>
                </template>
              </div>
            </div>

            <div class="litem__right">
              <strong :class="row.viewIn ? 'uc-amount-in' : 'uc-amount-out'">
                {{ formatSignedCents(row.changeAmount) }}
              </strong>
              <span class="litem__bal">
                变动后余额
                <span class="tabular">{{ formatCents(row.balanceAfter) }}</span>
              </span>
            </div>
          </article>
        </div>

        <ConsolePager
          v-if="total > 0"
          :total="total"
          :page="page"
          :page-size="pageSize"
          unit="笔流水"
          @change="(p) => emit('page', p)"
        />
      </div>
    </template>
  </div>
</template>

<style scoped>
.lt {
  min-width: 0;
}

.lt__select--biz {
  width: 210px;
  flex: 0 1 210px;
}

.lt__skeleton-rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.lt__rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
  transition: opacity 0.16s ease;
}

.lt__rows.is-refreshing {
  opacity: 0.6;
}

.lt__list {
  padding-bottom: 18px;
}

.litem {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  grid-template-areas: 'icon main right';
  align-items: start;
  gap: 10px 12px;
  min-width: 0;
  padding: 13px 14px;
  border: 1px solid rgba(15, 23, 42, 0.065);
  border-radius: 15px;
  background: linear-gradient(180deg, #ffffff 0%, #fdfeff 100%);
  transition: border-color 0.16s ease, box-shadow 0.16s ease, background 0.16s ease;
}

.litem:hover {
  border-color: rgba(37, 99, 235, 0.16);
  background: #ffffff;
  box-shadow: 0 14px 28px -24px rgba(26, 63, 120, 0.32);
}

.litem__icon {
  grid-area: icon;
  display: inline-grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 11px;
}

.litem__icon.is-in {
  background: #e9f8f2;
  color: #059669;
}

.litem__icon.is-out {
  background: #edf4fd;
  color: #3d6db3;
}

.litem__main {
  grid-area: main;
  min-width: 0;
}

.litem__titleline {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 2px 7px;
  margin-bottom: 2px;
}

.litem__title {
  color: #173456;
  font-size: 13px;
  font-weight: 700;
  line-height: 1.45;
}

.litem__code {
  color: #5f748e;
  font-family: var(--zs-font-mono);
  font-size: 11px;
  line-height: 1.4;
}

.litem__remark {
  margin: 1px 0 0;
  color: #566d88;
  font-size: 12px;
  line-height: 1.55;
  overflow-wrap: anywhere;
}

.litem__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 3px 6px;
  margin-top: 5px;
  color: #5b7089;
  font-size: 11px;
  line-height: 1.5;
}

.litem__meta time {
  font-family: var(--zs-font-mono);
  color: #5b7089;
}

.litem__sep {
  flex: none;
  width: 2px;
  height: 2px;
  border-radius: 50%;
  background: #bdc9d8;
}

.litem__rel {
  color: #5b7089;
  overflow-wrap: anywhere;
}

.litem__unmatched {
  color: #5b7089;
}

.litem__link {
  font-size: 11px;
}

.litem__right {
  grid-area: right;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 3px;
  white-space: nowrap;
  text-align: right;
}

.litem__right strong {
  font-size: 14px;
  line-height: 1.4;
  letter-spacing: -0.01em;
}

.litem__bal {
  color: #5b7089;
  font-size: 11px;
  line-height: 1.45;
}

.litem__bal span {
  color: #536b86;
  font-family: var(--zs-font-mono);
  font-weight: 600;
}

@media (max-width: 760px) {
  .lt__select--biz {
    width: 100%;
    flex: 1 1 100%;
  }
}

@media (max-width: 560px) {
  .litem {
    grid-template-columns: auto minmax(0, 1fr);
    grid-template-areas:
      'icon main'
      '. right';
    padding: 12px;
  }

  .litem__right {
    flex-direction: row;
    align-items: baseline;
    justify-content: space-between;
    gap: 8px;
    width: 100%;
    margin-top: 2px;
    padding-top: 8px;
    border-top: 1px dashed rgba(15, 23, 42, 0.08);
  }

  .litem__right strong {
    font-size: 13px;
  }
}
</style>
