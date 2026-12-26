<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { PieChart } from 'echarts/charts'
import { TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import AppIcon from '../AppIcon.vue'
import { countText, formatMoney } from '../bill/billMeta.js'

echarts.use([PieChart, TooltipComponent, CanvasRenderer])

/**
 * 来源收入构成（ECharts 环形图 + 可点图例）。
 * 数据来自 /admin/finance/overview 的 bySource：API / CHAT 的用户扣费（平台收入）。
 * 保留文字金额与占比，点击扇区或图例行都按该来源进入调用流水。
 */
const props = defineProps({
  rows: { type: Array, default: () => [] },
})
const emit = defineEmits(['select'])

const chartEl = ref(null)
let chart = null
let ro = null

const totalCents = computed(() => (props.rows || []).reduce((sum, row) => sum + Math.max(0, Number(row?.revenueCents) || 0), 0))
const hasData = computed(() => totalCents.value > 0)

function colorOf(row) {
  if (row?.source === 'API') return '#1d63ff'
  if (row?.source === 'CHAT') return '#0f766e'
  return '#7b94b0'
}

function chartAria() {
  const parts = (props.rows || []).map((row) => `${row.label || row.source} ${formatMoney(row.revenueCents)}，占比 ${Number(row.share || 0).toFixed(2)}%`)
  return `来源收入构成环形图。${parts.join('；')}。点击某来源查看调用流水。`
}

function escapeHtml(value) {
  return String(value ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;')
}

function reduceMotion() {
  return typeof window !== 'undefined'
    && typeof window.matchMedia === 'function'
    && window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

function tooltipHtml(row) {
  return `<div style="min-width:172px">
    <div style="display:flex;align-items:center;gap:6px;margin-bottom:4px;color:#0c203a;font-size:12px;font-weight:600">
      <i style="display:inline-block;width:7px;height:7px;border-radius:50%;background:${colorOf(row)}"></i>${escapeHtml(row.label || row.source)}
    </div>
    <div style="color:#4d6989;font-size:11.5px;line-height:1.8">用户扣费 <b style="float:right;color:#0c203a;font-family:Bahnschrift,'Segoe UI',sans-serif;font-size:12px">${escapeHtml(formatMoney(row.revenueCents))}</b></div>
    <div style="color:#4d6989;font-size:11.5px;line-height:1.8">收入占比 <b style="float:right;color:#0c203a;font-family:Bahnschrift,'Segoe UI',sans-serif;font-size:12px">${Number(row.share || 0).toFixed(2)}%</b></div>
    <div style="color:#4d6989;font-size:11.5px;line-height:1.8">调用数 <b style="float:right;color:#0c203a;font-family:Bahnschrift,'Segoe UI',sans-serif;font-size:12px">${escapeHtml(countText(row.calls))} 次</b></div>
    <div style="margin-top:6px;padding-top:5px;border-top:1px solid #e9f1f9;color:#1d63ff;font-size:11px">点击查看该来源调用</div>
  </div>`
}

function buildOption() {
  const data = hasData.value
    ? props.rows.map((row) => ({
        name: row.label || row.source,
        value: Math.max(0, Number(row.revenueCents) || 0),
        itemStyle: { color: colorOf(row) },
      }))
    : [{ name: '暂无收入', value: 1, itemStyle: { color: '#e7eff8' }, emphasis: { disabled: true } }]
  return {
    animation: !reduceMotion(),
    animationDuration: 300,
    animationDurationUpdate: 200,
    tooltip: hasData.value
      ? {
          trigger: 'item',
          confine: true,
          backgroundColor: '#ffffff',
          borderColor: '#c9dcef',
          borderWidth: 1,
          padding: [9, 11],
          textStyle: { color: '#1c3c63', fontSize: 12 },
          extraCssText: 'box-shadow:0 12px 28px -16px rgba(8,32,70,.35);border-radius:8px;',
          formatter: (params) => {
            const row = props.rows[Number(params?.dataIndex)]
            return row ? tooltipHtml(row) : ''
          },
        }
      : { show: false },
    series: [
      {
        type: 'pie',
        radius: ['61%', '84%'],
        center: ['50%', '50%'],
        startAngle: 90,
        clockwise: true,
        avoidLabelOverlap: false,
        minAngle: 2,
        padAngle: 2,
        label: { show: false },
        labelLine: { show: false },
        itemStyle: { borderColor: '#ffffff', borderWidth: 2, borderRadius: 4 },
        emphasis: { scale: true, scaleSize: 4 },
        data,
      },
    ],
  }
}

function renderChart() {
  if (!chartEl.value) return
  if (!chart) {
    chart = echarts.init(chartEl.value, null, { renderer: 'canvas' })
    chart.on('click', (params) => {
      if (!hasData.value) return
      const row = props.rows[Number(params?.dataIndex)]
      if (row) emit('select', row)
    })
    if (typeof ResizeObserver !== 'undefined') {
      ro = new ResizeObserver(() => chart?.resize())
      ro.observe(chartEl.value)
    }
  }
  chart.setOption(buildOption(), true)
  chart.resize()
}

watch(() => props.rows, () => nextTick(renderChart), { deep: true })
onMounted(() => nextTick(renderChart))
onBeforeUnmount(() => {
  ro?.disconnect()
  ro = null
  try {
    chart?.dispose()
  } catch {
    /* ignore dispose errors */
  }
  chart = null
})
</script>

<template>
  <div class="source-chart" role="group" aria-label="API 与网页端收入构成">
    <div class="source-donut">
      <div ref="chartEl" class="source-donut__chart" role="img" :aria-label="chartAria()"></div>
      <div class="source-donut__center" aria-hidden="true">
        <span>用户扣费</span>
        <b class="num">{{ formatMoney(totalCents) }}</b>
        <small>{{ hasData ? '本期收入' : '本期无收入' }}</small>
      </div>
    </div>

    <div class="source-legend">
      <button
        v-for="row in rows"
        :key="row.source"
        type="button"
        class="source-legend__item"
        :aria-label="`${row.label}，用户扣费 ${formatMoney(row.revenueCents)}，收入占比 ${Number(row.share || 0).toFixed(2)}%，调用 ${countText(row.calls)} 次。查看该来源调用流水。`"
        @click="emit('select', row)"
      >
        <span class="source-legend__dot" :style="{ background: colorOf(row) }" aria-hidden="true" />
        <span class="source-legend__copy">
          <span class="source-legend__name">{{ row.label }}</span>
          <span class="source-legend__meta">调用 {{ countText(row.calls) }} 次 · 收入占比 {{ Number(row.share || 0).toFixed(2) }}%</span>
        </span>
        <span class="source-legend__amount num">{{ formatMoney(row.revenueCents) }}</span>
        <AppIcon name="arrowRight" :size="13" />
      </button>
    </div>
  </div>
</template>

<style scoped>
.source-chart {
  display: grid;
  grid-template-columns: 212px minmax(0, 1fr);
  align-items: center;
  gap: 22px;
  min-width: 0;
  padding: 4px 18px 18px;
}
.source-donut {
  position: relative;
  width: 190px;
  height: 190px;
  margin: 0 auto;
}
.source-donut__chart {
  width: 100%;
  height: 100%;
}
.source-donut__center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  pointer-events: none;
  text-align: center;
}
.source-donut__center span {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.4;
}
.source-donut__center b {
  color: var(--zs-ink);
  font-family: var(--zs-font-num);
  font-size: 20px;
  font-weight: 600;
  line-height: 1.2;
}
.source-donut__center small {
  color: var(--zs-text-soft);
  font-size: 10.5px;
  line-height: 1.4;
}
.source-legend {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}
.source-legend__item {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  min-height: 50px;
  padding: 8px 11px;
  border: 1px solid #dce8f5;
  border-radius: 10px;
  background: #fbfdff;
  color: var(--zs-text);
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}
.source-legend__item:hover {
  border-color: #a9c6ec;
  background: #f3f9ff;
}
.source-legend__item:focus-visible {
  outline: 2px solid var(--zs-accent);
  outline-offset: 1px;
}
.source-legend__dot {
  flex: none;
  width: 8px;
  height: 8px;
  border-radius: 50%;
}
.source-legend__copy {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  gap: 1px;
}
.source-legend__name {
  color: var(--zs-ink);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.4;
}
.source-legend__meta {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.45;
}
.source-legend__amount {
  flex: none;
  color: var(--zs-ink);
  font-size: 16px;
  font-weight: 600;
  line-height: 1.3;
}
.source-legend__item > :deep(.app-icon) {
  flex: none;
  color: #7592b2;
}
.source-legend__note {
  margin: 1px 0 0;
  color: var(--zs-text-soft);
  font-size: 11.5px;
  line-height: 1.55;
}
@media (max-width: 760px) {
  .source-chart {
    grid-template-columns: minmax(0, 1fr);
    gap: 8px;
    padding: 0 12px 14px;
  }
  .source-donut {
    width: 164px;
    height: 164px;
  }
  .source-donut__center b {
    font-size: 18px;
  }
  .source-legend__amount {
    font-size: 14px;
  }
}
@media (prefers-reduced-motion: reduce) {
  .source-legend__item {
    transition: none;
  }
}
</style>
