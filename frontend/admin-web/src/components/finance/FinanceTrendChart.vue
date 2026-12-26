<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart } from 'echarts/charts'
import { GridComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import AppIcon from '../AppIcon.vue'
import { countText, formatMoney, formatRate } from '../bill/billMeta.js'

echarts.use([LineChart, GridComponent, TooltipComponent, CanvasRenderer])

/**
 * 每日三栏趋势（ECharts 折线图）：用户扣费 / 上游成本 / 中介费（毛利）。
 * tooltip 同时给出三栏金额、毛利率与调用数；点击图表某天进入当日调用流水。
 * 支持键盘：Tab 聚焦后用 ←/→ 切换日期，Enter 打开当日调用。
 */
const props = defineProps({
  daily: { type: Array, default: () => [] },
  empty: { type: Boolean, default: false },
})
const emit = defineEmits(['select'])

const SERIES_META = [
  { key: 'revenue', label: '用户扣费', valueKey: 'revenueCents', color: '#1d63ff', area: true },
  { key: 'cost', label: '上游成本', valueKey: 'costCents', color: '#7b94b0', lineType: 'dashed' },
  { key: 'profit', label: '中介费（毛利）', valueKey: 'profitCents', color: '#0f766e' },
]

const chartEl = ref(null)
const rows = computed(() => (props.daily || []).map((d) => ({
  date: String(d?.date || ''),
  revenueCents: Number(d?.revenueCents) || 0,
  costCents: Number(d?.costCents) || 0,
  profitCents: Number(d?.profitCents) || 0,
  marginRate: d?.marginRate == null || d?.marginRate === '' || !Number.isFinite(Number(d.marginRate))
    ? null
    : Number(d.marginRate),
  calls: Number(d?.calls) || 0,
})))
const hasData = computed(() => !props.empty && rows.value.length > 0)

let chart = null
let ro = null
let keyboardIndex = 0

const chartLabel = computed(() => {
  if (!rows.value.length) return '每日三栏趋势图，暂无数据'
  return `每日三栏趋势图，${rows.value[0]?.date || ''} 至 ${rows.value[rows.value.length - 1]?.date || ''}。可用左右方向键切换日期，回车查看当日调用，也可直接点击图表。`
})

const reduceMotion = () => typeof window !== 'undefined'
  && typeof window.matchMedia === 'function'
  && window.matchMedia('(prefers-reduced-motion: reduce)').matches

function escapeHtml(value) {
  return String(value ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;')
}

function axisMoney(cents) {
  const v = Number(cents) / 100
  const abs = Math.abs(v)
  const sign = v < 0 ? '−' : ''
  if (abs === 0) return '¥0'
  if (abs >= 10000) return `${sign}¥${(abs / 10000).toFixed(abs >= 100000 ? 0 : 1)}万`
  if (abs >= 100) return `${sign}¥${Math.round(abs).toLocaleString('en-US')}`
  if (abs >= 1) return `${sign}¥${Number(abs.toFixed(2))}`
  return `${sign}¥${abs.toFixed(2)}`
}

function tipRow(color, label, value, opts = {}) {
  const dot = opts.dot === false ? '' : `<i style="display:inline-block;width:7px;height:7px;border-radius:50%;background:${color};margin-right:6px"></i>`
  const colorStyle = opts.negative ? 'color:#a13630;' : 'color:#0c203a;'
  return `<div style="display:flex;justify-content:space-between;gap:24px;align-items:baseline;color:#4d6989;font-size:11.5px;line-height:1.75">
    <span style="display:inline-flex;align-items:center;white-space:nowrap">${dot}${escapeHtml(label)}</span>
    <b style="font-family:Bahnschrift,DIN Alternate,Segoe UI,sans-serif;font-size:12px;font-variant-numeric:tabular-nums;white-space:nowrap;${colorStyle}">${escapeHtml(value)}</b>
  </div>`
}

function tooltipHtml(row) {
  const negProfit = row.profitCents < 0
  const negMargin = row.marginRate != null && row.marginRate < 0
  return `<div style="min-width:204px">
    <div style="margin-bottom:5px;color:#0c203a;font-family:Bahnschrift,DIN Alternate,Segoe UI,sans-serif;font-size:12px;font-weight:600">${escapeHtml(row.date)}</div>
    ${tipRow('#1d63ff', '用户扣费', formatMoney(row.revenueCents))}
    ${tipRow('#7b94b0', '上游成本', formatMoney(row.costCents))}
    ${tipRow('#0f766e', '中介费', formatMoney(row.profitCents), { negative: negProfit })}
    ${tipRow('', '毛利率', formatRate(row.marginRate), { dot: false, negative: negMargin })}
    ${tipRow('', '调用数', `${countText(row.calls)} 次`, { dot: false })}
    <div style="margin:6px 0 0;padding-top:5px;border-top:1px solid #e9f1f9;color:#1d63ff;font-size:11px;line-height:1.4">点击查看当日调用</div>
  </div>`
}

function buildOption() {
  const data = rows.value
  const narrow = (chartEl.value?.clientWidth || 720) < 540
  const dates = data.map((d) => d.date.slice(5))
  const labelInterval = data.length > 12 ? Math.max(1, Math.ceil(data.length / 6) - 1) : 0
  return {
    animation: !reduceMotion(),
    animationDuration: 260,
    animationDurationUpdate: 180,
    grid: { left: narrow ? 50 : 64, right: narrow ? 8 : 16, top: 14, bottom: 28 },
    tooltip: {
      trigger: 'axis',
      confine: true,
      backgroundColor: '#ffffff',
      borderColor: '#c9dcef',
      borderWidth: 1,
      padding: [9, 11],
      textStyle: { color: '#1c3c63', fontSize: 12 },
      extraCssText: 'box-shadow:0 12px 28px -16px rgba(8,32,70,.35);border-radius:8px;',
      axisPointer: { type: 'line', lineStyle: { color: '#9dbbe0', type: 'dashed', width: 1 } },
      formatter: (params) => {
        const first = Array.isArray(params) ? params[0] : params
        const row = data[Number(first?.dataIndex)]
        return row ? tooltipHtml(row) : ''
      },
    },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: dates,
      axisTick: { show: false },
      axisLine: { lineStyle: { color: '#dbe7f5' } },
      axisLabel: {
        color: '#4d6989',
        fontFamily: 'Bahnschrift, DIN Alternate, "Segoe UI", sans-serif',
        fontSize: 11,
        margin: 10,
        interval: labelInterval,
        hideOverlap: true,
      },
    },
    yAxis: {
      type: 'value',
      splitNumber: 4,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: {
        color: '#4d6989',
        fontFamily: 'Bahnschrift, DIN Alternate, "Segoe UI", sans-serif',
        fontSize: 11,
        formatter: (value) => axisMoney(value),
      },
      splitLine: { lineStyle: { color: '#e8f0f9', width: 1 } },
    },
    series: SERIES_META.map((meta, seriesIndex) => ({
      name: meta.label,
      type: 'line',
      smooth: 0.24,
      symbol: 'circle',
      showSymbol: data.length <= 24,
      symbolSize: data.length <= 24 ? 5 : 0,
      emphasis: { focus: 'series', scale: 1.25 },
      lineStyle: { width: 2, color: meta.color, type: meta.lineType || 'solid' },
      itemStyle: { color: meta.color, borderColor: '#ffffff', borderWidth: 1.2 },
      areaStyle: meta.area ? { color: 'rgba(29, 99, 255, 0.065)' } : undefined,
      z: 3 - seriesIndex,
      data: data.map((row) => Number(row[meta.valueKey]) || 0),
    })),
  }
}

function renderChart() {
  if (!hasData.value) {
    chart?.clear()
    return
  }
  if (!chartEl.value) return
  if (!chart) {
    chart = echarts.init(chartEl.value, null, { renderer: 'canvas' })
    chart.getZr().on('click', onZrClick)
    if (typeof ResizeObserver !== 'undefined') {
      ro = new ResizeObserver(() => chart?.resize())
      ro.observe(chartEl.value)
    }
  }
  chart.setOption(buildOption(), true)
  chart.resize()
}

function onZrClick(event) {
  if (!chart || !hasData.value) return
  const point = [event.offsetX, event.offsetY]
  if (!chart.containPixel('grid', point)) return
  let raw = chart.convertFromPixel({ xAxisIndex: 0 }, point[0])
  if (Array.isArray(raw)) raw = raw[0]
  let index = Number(raw)
  if (!Number.isInteger(index) || index < 0 || index >= rows.value.length) {
    index = rows.value.findIndex((row, i) => String(row.date.slice(5)) === String(raw) || i === Math.round(Number(raw)))
  }
  if (Number.isInteger(index) && index >= 0 && rows.value[index]) emit('select', rows.value[index])
}

function showKeyboardTip() {
  if (!chart || !hasData.value) return
  const index = Math.max(0, Math.min(keyboardIndex, rows.value.length - 1))
  chart.dispatchAction({ type: 'showTip', seriesIndex: 0, dataIndex: index })
}

function onKeydown(event) {
  if (!hasData.value) return
  const n = rows.value.length
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    emit('select', rows.value[Math.max(0, Math.min(keyboardIndex, n - 1))])
    return
  }
  let next = null
  if (event.key === 'ArrowLeft') next = Math.max(0, keyboardIndex - 1)
  else if (event.key === 'ArrowRight') next = Math.min(n - 1, keyboardIndex + 1)
  else if (event.key === 'Home') next = 0
  else if (event.key === 'End') next = n - 1
  if (next == null) return
  event.preventDefault()
  keyboardIndex = next
  nextTick(showKeyboardTip)
}

function onFocus() {
  keyboardIndex = Math.max(0, Math.min(keyboardIndex, rows.value.length - 1))
  nextTick(() => {
    showKeyboardTip()
    chart?.getZr()?.refreshImmediately?.()
  })
}

function onBlur() {
  chart?.dispatchAction({ type: 'hideTip' })
}

watch(() => [props.daily, props.empty], () => {
  if (keyboardIndex >= rows.value.length) keyboardIndex = 0
  nextTick(renderChart)
}, { deep: true })

onMounted(() => nextTick(renderChart))
onBeforeUnmount(() => {
  ro?.disconnect()
  ro = null
  try {
    chart?.getZr()?.off('click', onZrClick)
    chart?.dispose()
  } catch {
    /* ignore dispose errors during route teardown */
  }
  chart = null
})
</script>

<template>
  <div class="trend" role="group" aria-label="按日期三栏趋势">
    <div v-if="hasData" class="trend-legend" aria-label="图例">
      <span class="trend-legend__item"><i class="trend-legend__line trend-legend__line--revenue" aria-hidden="true" />用户扣费</span>
      <span class="trend-legend__item"><i class="trend-legend__line trend-legend__line--cost" aria-hidden="true" />上游成本</span>
      <span class="trend-legend__item"><i class="trend-legend__line trend-legend__line--profit" aria-hidden="true" />中介费（毛利）</span>
      <span class="trend-legend__tip">金额单位：元 · 点击某天查看当日调用</span>
    </div>

    <div
      v-show="hasData"
      ref="chartEl"
      class="trend-chart"
      tabindex="0"
      role="img"
      :aria-label="chartLabel"
      @keydown="onKeydown"
      @focus="onFocus"
      @blur="onBlur"
    />

    <div v-if="!hasData" class="trend-empty">
      <span class="trend-empty__icon" aria-hidden="true"><AppIcon name="trend" :size="22" /></span>
      <p class="trend-empty__title">{{ empty ? '该期间没有调用' : '暂无趋势数据' }}</p>
      <p class="trend-empty__sub">调整时间范围或调用来源后查看每日趋势。</p>
    </div>
  </div>
</template>

<style scoped>
.trend {
  position: relative;
  min-width: 0;
}

.trend-legend {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px 16px;
  padding: 2px 8px 4px;
  color: var(--zs-text-secondary);
  font-size: 11.5px;
  line-height: 1.5;
}

.trend-legend__item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  white-space: nowrap;
}

.trend-legend__line {
  display: inline-block;
  width: 18px;
  height: 0;
  border-top: 2px solid #1d63ff;
}

.trend-legend__line--cost {
  border-top: 2px dashed #7b94b0;
}

.trend-legend__line--profit {
  border-top-color: #0f766e;
}

.trend-legend__tip {
  margin-left: auto;
  color: var(--zs-text-soft);
  font-size: 11px;
  white-space: nowrap;
}

.trend-chart {
  width: 100%;
  height: 252px;
  min-width: 0;
  border-radius: 6px;
  cursor: pointer;
}

.trend-chart:focus-visible {
  outline: 2px solid var(--zs-accent);
  outline-offset: 2px;
}

.trend-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  min-height: 190px;
  padding: 22px 12px;
  border: 1px dashed #d3e1f1;
  border-radius: 10px;
  background: #fbfdff;
  text-align: center;
}

.trend-empty__icon {
  display: inline-flex;
  margin-bottom: 2px;
  color: #7b97b5;
}

.trend-empty__title {
  margin: 0;
  color: var(--zs-ink);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.5;
}

.trend-empty__sub {
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.6;
}

@media (max-width: 640px) {
  .trend-chart {
    height: 222px;
  }

  .trend-legend__tip {
    width: 100%;
    margin-left: 0;
  }
}
</style>
