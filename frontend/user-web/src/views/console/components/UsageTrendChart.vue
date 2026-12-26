<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart } from 'echarts/charts'
import { GridComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { formatCents } from '../../../utils/money.js'
import { dayLabel } from '../date-range.js'
import { formatTokenCount } from '../console-agg.js'

echarts.use([LineChart, GridComponent, TooltipComponent, CanvasRenderer])

/**
 * 用户端消费趋势（ECharts 折线图）：按天展示用户消费、调用次数、Token。
 * 点击某天或键盘聚焦后用 ←/→ 选日，Enter 打开当日用量。
 */
const props = defineProps({
  /** 服务端 /usage/mine/overview 的 daily：[{date,calls,promptTokens,completionTokens,totalTokens,userAmount}] */
  days: { type: Array, default: () => [] },
})
const emit = defineEmits(['pick'])

const chartEl = ref(null)
const rows = computed(() => (props.days || []).map((d) => ({
  date: String(d?.date || ''),
  calls: Number(d?.calls) || 0,
  promptTokens: Number(d?.promptTokens) || 0,
  completionTokens: Number(d?.completionTokens) || 0,
  totalTokens: Number(d?.totalTokens) || 0,
  userAmount: Number(d?.userAmount) || 0,
})))
const hasData = computed(() => rows.value.length > 0)

let chart = null
let ro = null
let keyboardIndex = 0

const chartLabel = computed(() => {
  if (!rows.value.length) return '消费趋势图，暂无数据'
  return `消费趋势图，${dayLabel(rows.value[0].date)}至${dayLabel(rows.value[rows.value.length - 1].date)}。可用左右方向键切换日期，回车查看当日用量，也可直接点击图表。`
})

function reduceMotion() {
  return typeof window !== 'undefined'
    && typeof window.matchMedia === 'function'
    && window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

function escapeHtml(value) {
  return String(value ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;')
}

function axisLabel(cents) {
  if (!Number.isFinite(cents)) return '¥—'
  const yuan = cents / 100
  if (cents >= 10000) return `¥${yuan.toLocaleString('zh-CN', { maximumFractionDigits: 0 })}`
  if (cents >= 100) return `¥${Number(yuan.toFixed(2))}`
  return `¥${yuan.toFixed(2)}`
}

function tooltipHtml(row) {
  return `<div style="min-width:166px">
    <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;margin-bottom:4px;color:#536b86;font-size:11px;line-height:1.4">
      <span>${escapeHtml(dayLabel(row.date))}</span>
      <i style="display:inline-block;width:6px;height:6px;border-radius:50%;background:#2563eb"></i>
    </div>
    <div style="color:#0c2b56;font-family:Bahnschrift,DIN Alternate,Segoe UI,sans-serif;font-size:18px;font-weight:600;line-height:1.3">${escapeHtml(formatCents(row.userAmount))}</div>
    <div style="display:flex;flex-wrap:wrap;gap:3px 12px;margin-top:5px;color:#536b86;font-size:11px;line-height:1.5">
      <span>调用 <b style="color:#294a70;font-family:Bahnschrift,Segoe UI,sans-serif">${row.calls}</b> 次</span>
      <span>Tokens <b style="color:#294a70;font-family:Bahnschrift,Segoe UI,sans-serif">${escapeHtml(formatTokenCount(row.totalTokens))}</b></span>
    </div>
    <div style="margin-top:6px;padding-top:5px;border-top:1px dashed rgba(15,23,42,.12);color:#2563eb;font-size:11px;font-weight:600">点击查看当日用量</div>
  </div>`
}

function buildOption() {
  const data = rows.value
  const narrow = (chartEl.value?.clientWidth || 640) < 430
  const dates = data.map((row) => row.date.slice(5))
  return {
    animation: !reduceMotion(),
    animationDuration: 260,
    animationDurationUpdate: 180,
    grid: { left: narrow ? 42 : 50, right: narrow ? 8 : 14, top: 16, bottom: 28 },
    tooltip: {
      trigger: 'axis',
      confine: true,
      backgroundColor: 'rgba(255,255,255,0.98)',
      borderColor: 'rgba(15,23,42,0.08)',
      borderWidth: 1,
      padding: [10, 12],
      textStyle: { color: '#334a68', fontSize: 12 },
      extraCssText: 'border-radius:12px;box-shadow:0 18px 42px -20px rgba(12,36,76,.38),0 2px 6px rgba(9,25,50,.05);',
      axisPointer: { type: 'line', lineStyle: { color: '#9fbbe4', type: 'dashed', width: 1 } },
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
      axisLine: { lineStyle: { color: 'rgba(15,23,42,0.1)' } },
      axisLabel: {
        color: '#5b7089',
        fontFamily: 'Bahnschrift, DIN Alternate, "Segoe UI", sans-serif',
        fontSize: 11,
        margin: 10,
        interval: data.length > 10 ? Math.max(1, Math.ceil(data.length / 7) - 1) : 0,
        hideOverlap: true,
      },
    },
    yAxis: {
      type: 'value',
      splitNumber: 4,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: {
        color: '#5b7089',
        fontFamily: 'Bahnschrift, DIN Alternate, "Segoe UI", sans-serif',
        fontSize: 11,
        formatter: (value) => axisLabel(value),
      },
      splitLine: { lineStyle: { color: 'rgba(15, 23, 42, 0.065)', width: 1 } },
    },
    series: [
      {
        name: '用户消费',
        type: 'line',
        smooth: 0.26,
        symbol: 'circle',
        showSymbol: data.length <= 31,
        symbolSize: 6,
        lineStyle: { width: 2.3, color: '#2563eb' },
        itemStyle: { color: '#2563eb', borderColor: '#ffffff', borderWidth: 1.6 },
        areaStyle: {
          color: {
            type: 'linear',
            x: 0,
            y: 0,
            x2: 0,
            y2: 1,
            colorStops: [
              { offset: 0, color: 'rgba(37, 99, 235, 0.20)' },
              { offset: 0.7, color: 'rgba(37, 99, 235, 0.045)' },
              { offset: 1, color: 'rgba(37, 99, 235, 0.005)' },
            ],
          },
        },
        emphasis: { focus: 'series', scale: 1.2 },
        data: data.map((row) => row.userAmount),
      },
    ],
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
    chart.getZr().on('click', onChartClick)
    if (typeof ResizeObserver !== 'undefined') {
      ro = new ResizeObserver(() => chart?.resize())
      ro.observe(chartEl.value)
    }
  }
  chart.setOption(buildOption(), true)
  chart.resize()
}

function onChartClick(event) {
  if (!chart || !hasData.value) return
  const point = [event.offsetX, event.offsetY]
  if (!chart.containPixel('grid', point)) return
  let raw = chart.convertFromPixel({ xAxisIndex: 0 }, point[0])
  if (Array.isArray(raw)) raw = raw[0]
  let index = Number(raw)
  if (!Number.isInteger(index) || index < 0 || index >= rows.value.length) {
    index = rows.value.findIndex((row, i) => String(row.date.slice(5)) === String(raw) || i === Math.round(Number(raw)))
  }
  pick(index)
}

function pick(index) {
  const row = rows.value[index]
  if (row?.date) emit('pick', row.date)
}

function showKeyboardTip() {
  if (!chart || !hasData.value) return
  chart.dispatchAction({ type: 'showTip', seriesIndex: 0, dataIndex: Math.max(0, Math.min(keyboardIndex, rows.value.length - 1)) })
}

function onKeydown(event) {
  if (!hasData.value) return
  const n = rows.value.length
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    pick(Math.max(0, Math.min(keyboardIndex, n - 1)))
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
  nextTick(showKeyboardTip)
}

function onBlur() {
  chart?.dispatchAction({ type: 'hideTip' })
}

watch(() => props.days, () => {
  if (keyboardIndex >= rows.value.length) keyboardIndex = 0
  nextTick(renderChart)
}, { deep: true })
onMounted(() => nextTick(renderChart))
onBeforeUnmount(() => {
  ro?.disconnect()
  ro = null
  try {
    chart?.getZr()?.off('click', onChartClick)
    chart?.dispose()
  } catch {
    /* ignore dispose errors */
  }
  chart = null
})
</script>

<template>
  <div class="trend" role="group" aria-label="消费趋势，按天展示；点击某天查看当天用量">
    <div
      v-show="hasData"
      ref="chartEl"
      class="trend__chart"
      tabindex="0"
      role="img"
      :aria-label="chartLabel"
      @keydown="onKeydown"
      @focus="onFocus"
      @blur="onBlur"
    />
    <p v-if="!hasData" class="trend__empty">该时间范围暂无消费趋势</p>
  </div>
</template>

<style scoped>
.trend {
  width: 100%;
  min-width: 0;
}
.trend__chart {
  width: 100%;
  height: 248px;
  min-width: 0;
  border-radius: 8px;
  cursor: pointer;
}
.trend__chart:focus-visible {
  outline: 2px solid rgba(37, 99, 235, 0.6);
  outline-offset: 2px;
}
.trend__empty {
  display: grid;
  place-items: center;
  height: 200px;
  margin: 0;
  color: #5b7089;
  font-size: 12.5px;
  text-align: center;
}
@media (max-width: 640px) {
  .trend__chart {
    height: 214px;
  }
}
</style>
