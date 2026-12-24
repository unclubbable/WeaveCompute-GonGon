<script setup>
import { Route } from 'lucide-vue-next'
import { formatYuanPerMillion } from '../../../api/catalog.js'
import { fmtCtx, fmtLatency, fmtStability } from '../plaza-helpers.js'

defineProps({
  routes: { type: Array, default: () => [] },
})
</script>

<template>
  <section class="dv-panel" aria-label="供应商线路">
    <header class="dv-panel__head">
      <h2>供应商线路</h2>
      <span>{{ routes.length }} 条</span>
    </header>
    <p v-if="!routes.length" class="dv-empty-line">暂无供应商线路，调用走平台默认通道。</p>
    <ul v-else class="dv-routes">
      <li v-for="r in routes" :key="r.id ?? r.displayName" class="dv-route-item">
        <div class="dv-route-item__top">
          <div class="dv-route-item__title">
            <span class="dv-route-item__ico">
              <Route :size="16" :stroke-width="1.9" aria-hidden="true" />
            </span>
            <h3>{{ r.displayName }}</h3>
          </div>
          <div class="dv-metrics">
            <span>延迟 <b class="tabular">{{ fmtLatency(r.latencyMs) }}</b></span>
            <span>吞吐 <b>{{ r.throughput || '—' }}</b></span>
            <span>稳定性 <b class="tabular">{{ fmtStability(r.stability) }}</b></span>
          </div>
        </div>
        <dl class="dv-route-specs">
          <div>
            <dt>上下文</dt>
            <dd class="tabular">{{ fmtCtx(r.ctxLength) }}</dd>
          </div>
          <div>
            <dt>最大输出</dt>
            <dd class="tabular">{{ r.maxOut != null ? fmtCtx(r.maxOut) : '—' }}</dd>
          </div>
          <div>
            <dt>文本输入</dt>
            <dd class="tabular is-blue">{{ formatYuanPerMillion(r.priceIn) }}/M</dd>
          </div>
          <div>
            <dt>文本输出</dt>
            <dd class="tabular is-blue">{{ formatYuanPerMillion(r.priceOut) }}/M</dd>
          </div>
          <div v-if="r.priceCache != null">
            <dt>命中缓存</dt>
            <dd class="tabular">{{ formatYuanPerMillion(r.priceCache) }}/M</dd>
          </div>
        </dl>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.dv-panel {
  min-width: 0;
  padding: 18px 20px;
  border: 1px solid var(--dv-border);
  border-radius: 14px;
  background: #fff;
}

.dv-panel__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.dv-panel__head h2 {
  margin: 0;
  color: var(--zs-text);
  font-size: 16px;
  font-weight: 700;
  letter-spacing: -0.01em;
}

.dv-panel__head span {
  color: var(--zs-text-muted);
  font-size: 12px;
}

.dv-empty-line {
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 12.5px;
  line-height: 1.6;
}

.dv-routes {
  margin: 0;
  padding: 0;
  list-style: none;
}

.dv-route-item {
  padding: 12px 0;
  border-top: 1px solid #edf1f5;
}

.dv-route-item:first-child {
  padding-top: 0;
  border-top: 0;
}

.dv-route-item__top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 14px;
}

.dv-route-item__top h3 {
  margin: 0;
  color: var(--zs-text);
  font-size: 14px;
  font-weight: 700;
  line-height: 1.5;
}

.dv-metrics {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 14px;
  color: var(--zs-text-muted);
  font-size: 12px;
}

.dv-metrics b {
  margin-left: 4px;
  color: var(--zs-text-secondary);
  font-weight: 500;
}

.dv-route-specs {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(96px, 1fr));
  gap: 8px 14px;
  margin: 10px 0 0;
  padding: 9px 12px;
  border-radius: 8px;
  background: #f8fafc;
}

.dv-route-specs dt {
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 11.5px;
}

.dv-route-specs dd {
  margin: 2px 0 0;
  color: var(--zs-text);
  font-size: 13px;
  font-weight: 500;
  overflow-wrap: anywhere;
}

.dv-route-specs dd.is-blue {
  color: var(--zs-accent);
}

.dv-panel {
  position: relative;
  isolation: isolate;
  overflow: hidden;
  padding: 20px 24px 22px;
  border: 1px solid rgba(213, 228, 245, 0.9);
  border-radius: 22px;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.98) 0%, rgba(248, 252, 255, 0.95) 100%);
  box-shadow: 0 22px 55px -42px rgba(15, 60, 130, 0.4);
}

.dv-panel::after {
  content: '';
  position: absolute;
  z-index: 0;
  top: -58px;
  right: -54px;
  width: 280px;
  height: 280px;
  background-image: var(--dv-texture, none);
  background-position: center;
  background-size: cover;
  opacity: 0.16;
  transform: rotate(10deg);
  -webkit-mask-image: radial-gradient(circle at center, #000 0%, transparent 72%);
  mask-image: radial-gradient(circle at center, #000 0%, transparent 72%);
  pointer-events: none;
}

.dv-panel > * {
  position: relative;
  z-index: 1;
}

.dv-panel__head {
  margin-bottom: 14px;
}

.dv-panel__head h2 {
  font-size: 18px;
  font-weight: 750;
  letter-spacing: -0.02em;
}

.dv-panel__head span {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 9px;
  border-radius: 99px;
  background: #eef5ff;
  color: #3f6ba5;
  font-size: 12px;
  font-weight: 500;
}

.dv-routes {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.dv-route-item {
  padding: 14px 16px;
  border: 1px solid #e3eefb;
  border-radius: 16px;
  background: linear-gradient(135deg, #fbfdff 0%, #f2f8ff 100%);
  transition: border-color 0.2s, transform 0.2s, box-shadow 0.2s;
}

.dv-route-item:first-child {
  padding-top: 14px;
  border-top: 1px solid #e3eefb;
}

.dv-route-item:hover {
  border-color: #b9d5fb;
  box-shadow: 0 12px 24px -20px rgba(15, 60, 130, 0.4);
  transform: translateY(-1px);
}

.dv-route-item__title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.dv-route-item__ico {
  display: grid;
  place-items: center;
  flex: none;
  width: 28px;
  height: 28px;
  border-radius: 9px;
  background: #e7f2ff;
  color: #2368e0;
}

.dv-route-item__top h3 {
  font-size: 14px;
  font-weight: 700;
}

.dv-metrics {
  gap: 5px 6px;
}

.dv-metrics span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 24px;
  padding: 0 8px;
  border: 1px solid #e4effb;
  border-radius: 99px;
  background: rgba(255, 255, 255, 0.78);
  font-size: 11.5px;
}

.dv-metrics b {
  margin-left: 0;
  color: #204b7f;
  font-weight: 600;
}

.dv-route-specs {
  gap: 8px 16px;
  margin-top: 10px;
  padding: 10px 14px;
  border-radius: 12px;
  background: rgba(234, 244, 255, 0.7);
}

@media (max-width: 820px) {
  .dv-panel {
      padding: 16px 16px;
    }

  .dv-route-item__top {
      gap: 6px 10px;
    }
}

</style>
