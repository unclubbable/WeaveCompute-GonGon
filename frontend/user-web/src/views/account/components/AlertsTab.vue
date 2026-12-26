<script setup>
import { computed } from 'vue'
import {
  ArrowRight,
  BellRing,
  CircleAlert,
  RefreshCw,
  Settings2,
  ShieldCheck,
  TriangleAlert,
} from 'lucide-vue-next'
import ConsoleFilterChips from '../../console/components/ConsoleFilterChips.vue'
import ConsolePager from '../../console/components/ConsolePager.vue'
import DateRangeFilter from '../../console/components/DateRangeFilter.vue'
import { formatCents, formatSignedCents } from '../../../utils/money.js'
import { formatDateTime } from '../../../utils/datetime.js'

const props = defineProps({
  filters: { type: Object, required: true },
  result: { type: Object, required: true },
  chips: { type: Array, default: () => [] },
  canClear: { type: Boolean, default: false },
  preset: { type: String, default: 'all' },
  timeFrom: { type: String, default: '' },
  timeTo: { type: String, default: '' },
})
const emit = defineEmits(['apply', 'clear', 'remove-chip', 'page', 'retry', 'open-threshold'])

const loading = computed(() => Boolean(props.result.loading))
const error = computed(() => props.result.error || '')
const hasData = computed(() => props.result.data != null)
const initialLoading = computed(() => loading.value && !hasData.value)
const items = computed(() => (Array.isArray(props.result.data?.items) ? props.result.data.items : []))
const total = computed(() => Number(props.result.data?.total) || 0)
const page = computed(() => Number(props.filters.page) || 1)
const pageSize = computed(() => Number(props.result.data?.pageSize) || 20)
const counts = computed(() => props.result.data?.counts || {})

function countOf(value) {
  const raw = counts.value?.[value]
  return raw != null && Number.isFinite(Number(raw)) ? Number(raw) : null
}

const statusOptions = computed(() => [
  { value: '', label: '全部', count: countOf('all') },
  { value: '0', label: '未处理', count: countOf('open') },
  { value: '1', label: '已确认', count: countOf('acked') },
])

const viewItems = computed(() =>
  items.value.map((row) => {
    const open = Number(row.status) === 0
    const available = Number(row.availableCents)
    const threshold = Number(row.thresholdCents)
    const diff = Number.isFinite(available) && Number.isFinite(threshold) ? available - threshold : null
    return {
      ...row,
      viewOpen: open,
      viewDiff: diff,
      viewDiffLabel: diff == null ? '差值 —' : `差值 ${formatSignedCents(diff)}`,
      viewAckedAt: row.ackedAt || '',
    }
  }),
)

function onTimeChange(range) {
  const patch = { from: undefined, to: undefined, range: undefined }
  if (range.preset === 'all') {
    emit('apply', patch)
    return
  }
  patch.from = range.from
  patch.to = range.to
  emit('apply', patch)
}

function onStatus(value) {
  emit('apply', { status: value || undefined })
}
</script>

<template>
  <div class="at">
    <div class="uc-filterbar">
      <DateRangeFilter
        :preset="preset"
        :from="timeFrom"
        :to="timeTo"
        @change="onTimeChange"
      />

      <div class="uc-seg" role="group" aria-label="预警状态">
        <button
          v-for="opt in statusOptions"
          :key="opt.value || 'all'"
          type="button"
          class="uc-seg__btn"
          :class="{ 'is-active': (filters.status || '') === opt.value }"
          :aria-pressed="(filters.status || '') === opt.value"
          @click="onStatus(opt.value)"
        >
          {{ opt.label }}
          <span v-if="opt.count != null" class="uc-seg__count">{{ opt.count }}</span>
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
    <div v-if="initialLoading" class="uc-panel" aria-label="正在加载余额预警">
      <div class="at__skeleton-rows">
        <span v-for="n in 3" :key="n" class="uc-skeleton" style="height: 120px; border-radius: 15px" />
      </div>
    </div>

    <!-- 首屏失败 -->
    <div v-else-if="error && !hasData" class="uc-panel">
      <div class="uc-state uc-state--error">
        <span class="uc-state__icon"><BellRing :size="21" :stroke-width="1.8" /></span>
        <p class="uc-state__title">余额预警暂时无法加载</p>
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

      <div class="uc-panel at__list" :aria-busy="loading">
        <div class="uc-panel__head">
          <div class="uc-panel__heading">
            <h2 class="uc-panel__title">预警记录</h2>
            <span class="uc-panel__meta">当前筛选共 {{ total }} 条</span>
          </div>
          <span class="at__hint">可用余额低于阈值时自动生成</span>
        </div>

        <div v-if="!viewItems.length" class="uc-state uc-state--compact">
          <span class="uc-state__icon">
            <ShieldCheck v-if="filters.status === '1'" :size="21" :stroke-width="1.8" />
            <BellRing v-else :size="21" :stroke-width="1.8" />
          </span>
          <template v-if="canClear">
            <p class="uc-state__title">没有符合条件的余额预警</p>
            <p class="uc-state__desc">调整时间范围或状态后再试。</p>
            <div class="uc-state__actions">
              <button type="button" class="uc-btn uc-btn--soft uc-btn--sm" @click="emit('clear')">清空筛选</button>
            </div>
          </template>
          <template v-else-if="filters.status === '0'">
            <p class="uc-state__title">当前没有未处理预警</p>
            <p class="uc-state__desc">你的可用余额目前高于预警阈值，或历史预警都已确认。</p>
          </template>
          <template v-else-if="filters.status === '1'">
            <p class="uc-state__title">还没有已确认的预警</p>
            <p class="uc-state__desc">已确认的余额预警会出现在这里。</p>
          </template>
          <template v-else>
            <p class="uc-state__title">还没有余额预警</p>
            <p class="uc-state__desc">可用余额低于阈值时，会自动在这里生成一条预警。阈值默认为平台设置，你可以自行调整。</p>
            <div class="uc-state__actions">
              <button type="button" class="uc-btn uc-btn--soft uc-btn--sm" @click="emit('open-threshold')">
                <Settings2 :size="14" :stroke-width="1.9" aria-hidden="true" />
                设置预警阈值
              </button>
            </div>
          </template>
        </div>

        <div v-else class="at__rows" :class="{ 'is-refreshing': loading }">
          <article
            v-for="row in viewItems"
            :key="row.id"
            class="alertitem"
            :class="{ 'is-open': row.viewOpen }"
          >
            <span class="alertitem__icon" :class="row.viewOpen ? 'is-open' : 'is-acked'" aria-hidden="true">
              <TriangleAlert v-if="row.viewOpen" :size="17" :stroke-width="1.9" />
              <ShieldCheck v-else :size="17" :stroke-width="1.9" />
            </span>

            <div class="alertitem__body">
              <div class="alertitem__head">
                <span class="alertitem__title">{{ row.viewOpen ? '余额低于预警阈值' : '余额预警（已确认）' }}</span>
                <span class="uc-pill" :class="row.viewOpen ? 'uc-pill--warn' : 'uc-pill--on'">
                  <span class="uc-pill__dot" aria-hidden="true" />
                  {{ row.viewOpen ? '未处理' : '已确认' }}
                </span>
              </div>

              <div class="alertitem__amounts">
                <div class="acell">
                  <span class="acell__k">当时可用</span>
                  <strong class="acell__v tabular">{{ formatCents(row.availableCents) }}</strong>
                </div>
                <span class="alertitem__arrow" aria-hidden="true">
                  <ArrowRight :size="14" :stroke-width="1.8" />
                </span>
                <div class="acell">
                  <span class="acell__k">预警阈值</span>
                  <strong class="acell__v tabular">{{ formatCents(row.thresholdCents) }}</strong>
                </div>
                <span class="alertitem__diff" :class="{ 'is-low': row.viewDiff != null && row.viewDiff < 0 }">
                  {{ row.viewDiffLabel }}
                </span>
              </div>

              <p v-if="row.remark" class="alertitem__remark">{{ row.remark }}</p>

              <div class="alertitem__foot">
                <span class="alertitem__foot-item">
                  触发时间
                  <time class="tabular" :datetime="row.createdAt || undefined">{{ formatDateTime(row.createdAt) }}</time>
                </span>
                <template v-if="!row.viewOpen && row.viewAckedAt">
                  <span class="alertitem__dot" aria-hidden="true" />
                  <span class="alertitem__foot-item">
                    确认时间
                    <time class="tabular" :datetime="row.viewAckedAt">{{ formatDateTime(row.viewAckedAt) }}</time>
                  </span>
                </template>
              </div>
            </div>
          </article>
        </div>

        <ConsolePager
          v-if="total > 0"
          :total="total"
          :page="page"
          :page-size="pageSize"
          unit="条预警"
          @change="(p) => emit('page', p)"
        />
      </div>
    </template>
  </div>
</template>

<style scoped>
.at {
  min-width: 0;
}

.at__skeleton-rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.at__list {
  padding-bottom: 18px;
}

.at__hint {
  color: #5f748e;
  font-size: 11px;
  line-height: 1.4;
}

.at__rows {
  display: flex;
  flex-direction: column;
  gap: 8px;
  transition: opacity 0.16s ease;
}

.at__rows.is-refreshing {
  opacity: 0.6;
}

.alertitem {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 11px;
  align-items: flex-start;
  min-width: 0;
  padding: 13px 14px;
  border: 1px solid rgba(15, 23, 42, 0.065);
  border-radius: 15px;
  background: linear-gradient(180deg, #ffffff 0%, #fdfeff 100%);
}

.alertitem.is-open {
  border-color: rgba(245, 158, 11, 0.18);
  background:
    radial-gradient(90% 120% at 100% 0%, rgba(254, 243, 199, 0.4), transparent 62%),
    linear-gradient(180deg, #ffffff 0%, #fffdf9 100%);
}

.alertitem__icon {
  display: inline-grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 11px;
}

.alertitem__icon.is-open {
  background: #fff4e4;
  color: #c2740b;
}

.alertitem__icon.is-acked {
  background: #e9f8f2;
  color: #059669;
}

.alertitem__body {
  min-width: 0;
}

.alertitem__head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px 8px;
  margin-bottom: 9px;
}

.alertitem__title {
  color: #173456;
  font-size: 13px;
  font-weight: 700;
  line-height: 1.45;
}

.alertitem__amounts {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 12px;
  padding: 9px 11px;
  border: 1px solid rgba(15, 23, 42, 0.055);
  border-radius: 11px;
  background: rgba(248, 251, 255, 0.82);
}

.acell {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.acell__k {
  color: #5b7089;
  font-size: 11px;
  line-height: 1.4;
}

.acell__v {
  color: #143557;
  font-family: var(--zs-font-mono);
  font-size: 12.5px;
  font-weight: 650;
  line-height: 1.45;
}

.alertitem__arrow {
  display: inline-flex;
  color: #a6b6c9;
}

.alertitem__diff {
  margin-left: auto;
  padding: 3px 8px;
  border-radius: 999px;
  background: #edf4fd;
  color: #3d638f;
  font-family: var(--zs-font-mono);
  font-size: 11px;
  font-weight: 650;
  line-height: 1.5;
  white-space: nowrap;
}

.alertitem__diff.is-low {
  background: #fff4e4;
  color: #a35a09;
}

.alertitem__remark {
  margin: 8px 0 0;
  color: #566d88;
  font-size: 12px;
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.alertitem__foot {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 3px 7px;
  margin-top: 8px;
  color: #5b7089;
  font-size: 11px;
  line-height: 1.5;
}

.alertitem__foot-item {
  display: inline-flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 4px;
}

.alertitem__foot time {
  color: #5b7089;
  font-family: var(--zs-font-mono);
}

.alertitem__dot {
  flex: none;
  width: 2px;
  height: 2px;
  border-radius: 50%;
  background: #bdc9d8;
}

@media (max-width: 760px) {
  .at__hint {
    display: none;
  }
}

@media (max-width: 480px) {
  .alertitem {
    padding: 12px;
  }

  .alertitem__amounts {
    gap: 7px 9px;
    padding: 8px 9px;
  }

  .acell__v {
    font-size: 12px;
  }

  .alertitem__diff {
    margin-left: 0;
    flex-basis: 100%;
    width: fit-content;
  }

  .alertitem__icon {
    width: 30px;
    height: 30px;
    border-radius: 10px;
  }
}
</style>
