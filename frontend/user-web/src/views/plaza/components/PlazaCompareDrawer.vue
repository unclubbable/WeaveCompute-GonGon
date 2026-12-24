<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { ArrowRight, X } from 'lucide-vue-next'
import { formatYuanPerMillion } from '../../../api/catalog.js'
import { fmtCtx, formatModalities, modelPath, savePercent, splitCsv } from '../plaza-helpers.js'
import ModelLogo from './ModelLogo.vue'

const props = defineProps({
  models: { type: Array, default: () => [] },
  open: { type: Boolean, default: false },
  sheetOpen: { type: Boolean, default: false },
})
defineEmits(['open', 'close', 'clear', 'remove'])

const closeBtn = ref(null)

watch(
  () => props.open,
  async (isOpen) => {
    if (!isOpen) return
    await nextTick()
    closeBtn.value?.focus?.()
  },
)

const compareMaxIn = computed(() => Math.max(0, ...props.models.map((model) => Number(model.priceIn) || 0)))
const compareMaxOut = computed(() => Math.max(0, ...props.models.map((model) => Number(model.priceOut) || 0)))
const compareCtxMax = computed(() => Math.max(0, ...props.models.map((model) => Number(model.ctxLength) || 0)))

function barWidth(value, max) {
  const n = Number(value)
  if (!max || !Number.isFinite(n) || n <= 0) return '0%'
  return `${Math.max(0, Math.min(100, Math.round((n / max) * 100)))}%`
}
</script>

<template>
  <div
    v-if="models.length && !open && !sheetOpen"
    class="pv-tray"
    role="region"
    aria-label="模型比价"
  >
    <div class="pv-tray__logos" aria-hidden="true">
      <span v-for="m in models" :key="m.modelCode" class="pv-tray__logo">
        <ModelLogo :model="m" size="sm" />
      </span>
    </div>
    <span class="pv-tray__text">已选 {{ models.length }} 个模型</span>
    <button type="button" class="pv-tray__open" @click="$emit('open')">
      打开比价
      <ArrowRight :size="14" :stroke-width="2" aria-hidden="true" />
    </button>
    <button type="button" class="pv-tray__clear" @click="$emit('clear')">清空</button>
  </div>

  <template v-if="open">
    <div class="pv-drawer-bg" aria-hidden="true" @click="$emit('close')" />
    <aside class="pv-drawer" role="dialog" aria-modal="true" aria-labelledby="pv-compare-title">
      <header class="pv-drawer__head">
        <div class="pv-drawer__title">
          <h2 id="pv-compare-title">模型比价</h2>
          <span>已选 {{ models.length }} / 4</span>
        </div>
        <button ref="closeBtn" type="button" class="pv-icon-btn" aria-label="关闭比价" @click="$emit('close')">
          <X :size="18" aria-hidden="true" />
        </button>
      </header>
      <div class="pv-drawer__body">
        <div class="pv-compare-scroll">
          <div class="pv-compare-grid" :style="{ '--compare-count': String(models.length) }">
            <article v-for="m in models" :key="m.modelCode" class="pv-compare-col">
              <div class="pv-compare-col__head">
                <ModelLogo :model="m" size="md" />
                <div class="pv-compare-col__title">
                  <strong>{{ m.displayName }}</strong>
                  <span class="pv-mono">{{ m.modelCode }}</span>
                </div>
                <button
                  type="button"
                  class="pv-compare-col__remove"
                  :aria-label="`移除 ${m.displayName}`"
                  @click="$emit('remove', m.modelCode)"
                >
                  <X :size="14" aria-hidden="true" />
                </button>
              </div>
              <div class="pv-compare-col__price">
                <div class="pv-cp-line">
                  <span>输入 / M</span>
                  <b class="tabular">{{ formatYuanPerMillion(m.priceIn) }}</b>
                </div>
                <div class="pv-cp-bar"><i :style="{ width: barWidth(m.priceIn, compareMaxIn) }" /></div>
                <div class="pv-cp-line">
                  <span>输出 / M</span>
                  <b class="tabular">{{ formatYuanPerMillion(m.priceOut) }}</b>
                </div>
                <div class="pv-cp-bar"><i :style="{ width: barWidth(m.priceOut, compareMaxOut) }" /></div>
                <div class="pv-cp-line pv-cp-line--muted">
                  <span>官方参考</span>
                  <span class="tabular">{{ formatYuanPerMillion(m.officialPriceIn) }} / {{ formatYuanPerMillion(m.officialPriceOut) }}</span>
                </div>
                <div v-if="savePercent(m) > 0" class="pv-cp-line">
                  <span>相对官方</span>
                  <b class="pv-cp-line__blue">省 {{ savePercent(m) }}%</b>
                </div>
              </div>
              <RouterLink class="pv-compare-col__link" :to="modelPath(m.modelCode)">
                查看详情
                <ArrowRight :size="13" :stroke-width="2" aria-hidden="true" />
              </RouterLink>
            </article>
          </div>
          <dl class="pv-compare-rows" :style="{ '--compare-count': String(models.length) }">
            <div class="pv-compare-row">
              <dt>上下文</dt>
              <dd v-for="m in models" :key="m.modelCode" :class="{ 'is-best': compareCtxMax > 0 && Number(m.ctxLength) === compareCtxMax }">{{ fmtCtx(m.ctxLength) }}</dd>
            </div>
            <div class="pv-compare-row">
              <dt>相对官方</dt>
              <dd v-for="m in models" :key="m.modelCode">{{ savePercent(m) > 0 ? `省 ${savePercent(m)}%` : '—' }}</dd>
            </div>
            <div class="pv-compare-row">
              <dt>模态</dt>
              <dd v-for="m in models" :key="m.modelCode">{{ formatModalities(m.inputModalities) }} → {{ formatModalities(m.outputModalities) }}</dd>
            </div>
            <div class="pv-compare-row">
              <dt>场景</dt>
              <dd v-for="m in models" :key="m.modelCode">{{ splitCsv(m.scenes).join(' / ') || '—' }}</dd>
            </div>
            <div class="pv-compare-row">
              <dt>参数</dt>
              <dd v-for="m in models" :key="m.modelCode">{{ splitCsv(m.supportParams).join(' · ') || '—' }}</dd>
            </div>
            <div class="pv-compare-row">
              <dt>厂商</dt>
              <dd v-for="m in models" :key="m.modelCode">{{ m.providerName || m.providerShort || '—' }}</dd>
            </div>
          </dl>
        </div>
        <div class="pv-compare-foot">
          <span class="pv-compare-note">价格单位：元 / 百万 tokens</span>
          <div class="pv-compare-actions">
            <button type="button" class="pv-btn pv-btn--ghost" @click="$emit('clear')">清空</button>
            <button type="button" class="pv-btn pv-btn--primary" @click="$emit('close')">继续挑选</button>
          </div>
        </div>
      </div>
    </aside>
  </template>
</template>

<style scoped>
.pv-mono {
  font-family: var(--zs-font-mono);
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.01em;
}

.pv-icon-btn {
  display: inline-grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--zs-text-muted);
  cursor: pointer;
}

.pv-icon-btn:hover {
  background: #f3f6fa;
  color: var(--zs-text);
}

.pv-btn {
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
  cursor: pointer;
}

.pv-btn--primary {
  background: var(--zs-accent);
  color: #fff;
}

.pv-btn--primary:hover {
  background: var(--zs-accent-mid);
}

.pv-btn--ghost {
  border-color: #d7e0ec;
  background: #fff;
  color: var(--zs-text-secondary);
}

.pv-btn--ghost:hover {
  border-color: #b7c8dc;
  color: var(--zs-text);
}

.pv-tray {
  position: fixed;
  bottom: 16px;
  left: 50%;
  z-index: 70;
  display: flex;
  align-items: center;
  gap: 12px;
  max-width: calc(100vw - 24px);
  padding: 9px 10px 9px 12px;
  border-radius: 12px;
  background: #091326;
  color: #fff;
  box-shadow: 0 10px 26px rgba(15, 23, 42, 0.22);
  transform: translateX(-50%);
}

.pv-tray__logos {
  display: flex;
  align-items: center;
}

.pv-tray__logo {
  display: inline-flex;
  margin-left: -5px;
}

.pv-tray__logo:first-child {
  margin-left: 0;
}

.pv-tray__text {
  font-size: 12.5px;
  white-space: nowrap;
}

.pv-tray__open {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 32px;
  padding: 0 11px;
  border: 0;
  border-radius: 8px;
  background: #fff;
  color: #0b2447;
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
}

.pv-tray__open:hover {
  background: #eef4ff;
}

.pv-tray__clear {
  padding: 4px 2px;
  border: 0;
  background: transparent;
  color: #a9bdd7;
  font-size: 12px;
  white-space: nowrap;
  cursor: pointer;
}

.pv-tray__clear:hover {
  color: #fff;
}

.pv-drawer-bg {
  position: fixed;
  inset: 0;
  z-index: 80;
  background: rgba(15, 23, 42, 0.35);
}

.pv-drawer {
  position: fixed;
  top: 0;
  right: 0;
  z-index: 90;
  display: flex;
  flex-direction: column;
  width: min(880px, 100vw);
  height: 100vh;
  border-left: 1px solid #e2e8f0;
  background: #f8fafc;
  box-shadow: -10px 0 30px rgba(15, 23, 42, 0.14);
}

.pv-drawer__head {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 24px 14px;
  border-bottom: 1px solid #e5eaf1;
  background: #fff;
}

.pv-drawer__title {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.pv-drawer__title h2 {
  margin: 0;
  color: var(--zs-text);
  font-size: 19px;
  font-weight: 700;
  letter-spacing: -0.01em;
}

.pv-drawer__title span {
  color: var(--zs-text-muted);
  font-size: 12px;
}

.pv-drawer__body {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  padding: 18px 24px 24px;
  overflow-y: auto;
}

.pv-compare-scroll {
  min-width: 0;
}

.pv-compare-grid {
  display: grid;
  grid-template-columns: repeat(var(--compare-count, 1), minmax(0, 1fr));
  border-bottom: 1px solid #dfe6ef;
}

.pv-compare-col {
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: 0 14px 14px;
  border-left: 1px solid #e5eaf1;
}

.pv-compare-col:first-child {
  padding-left: 0;
  border-left: 0;
}

.pv-compare-col:last-child {
  padding-right: 0;
}

.pv-compare-col__head {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  min-width: 0;
  margin-bottom: 10px;
}

.pv-compare-col__title {
  flex: 1;
  min-width: 0;
}

.pv-compare-col__title strong {
  display: block;
  color: var(--zs-text);
  font-size: 13.5px;
  font-weight: 700;
  line-height: 1.35;
  overflow-wrap: anywhere;
}

.pv-compare-col__title span {
  display: block;
  margin-top: 2px;
  overflow: hidden;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pv-compare-col__remove {
  display: inline-grid;
  flex: none;
  place-items: center;
  width: 24px;
  height: 24px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #8b9bb0;
  cursor: pointer;
}

.pv-compare-col__remove:hover {
  background: #eef1f5;
  color: var(--zs-text);
}

.pv-cp-line {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 6px;
  color: var(--zs-text-muted);
  font-size: 12px;
}

.pv-cp-line b {
  color: var(--zs-text);
  font-size: 13.5px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.pv-cp-line--muted {
  margin-top: 6px;
  font-size: 11.5px;
}

.pv-cp-line--muted span:last-child {
  overflow-wrap: anywhere;
  text-align: right;
}

.pv-cp-line__blue {
  color: var(--zs-accent) !important;
}

.pv-cp-bar {
  height: 4px;
  margin: 3px 0 8px;
  overflow: hidden;
  border-radius: 2px;
  background: #e8eef6;
}

.pv-cp-bar i {
  display: block;
  height: 100%;
  border-radius: 2px;
  background: #7ea7e8;
}

.pv-compare-col__link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-top: 8px;
  color: var(--zs-accent);
  font-size: 12px;
  font-weight: 600;
  text-decoration: none;
}

.pv-compare-col__link:hover {
  text-decoration: underline;
  text-underline-offset: 2px;
}

.pv-compare-rows {
  margin: 0;
  padding: 0;
}

.pv-compare-row {
  display: grid;
  grid-template-columns: 86px repeat(var(--compare-count, 1), minmax(0, 1fr));
  align-items: start;
  gap: 0;
  padding: 9px 0;
  border-bottom: 1px solid #e5eaf1;
  font-size: 12.5px;
  line-height: 1.5;
}

.pv-compare-row dt {
  margin: 0;
  color: var(--zs-text-muted);
}

.pv-compare-row dd {
  min-width: 0;
  margin: 0;
  padding: 0 14px;
  color: var(--zs-text-secondary);
  overflow-wrap: anywhere;
}

.pv-compare-row dd:last-child {
  padding-right: 0;
}

.pv-compare-row dd.is-best {
  color: var(--zs-accent);
  font-weight: 600;
}

.pv-compare-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 14px;
}

.pv-compare-note {
  color: var(--zs-text-muted);
  font-size: 12px;
}

.pv-compare-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

@media (max-width: 820px) {
  .pv-tray {
      right: 12px;
      bottom: 12px;
      left: 12px;
      gap: 8px;
      max-width: none;
      padding: 9px 10px;
      transform: none;
    }

  .pv-tray__open {
      height: 32px;
      padding: 0 10px;
      font-size: 12px;
    }

  .pv-drawer__head {
      padding: 13px 16px 12px;
    }

  .pv-drawer__body {
      padding: 14px 16px 20px;
    }

  .pv-compare-scroll {
      padding: 0 16px 2px;
      margin: 0 -16px;
      overflow-x: auto;
    }

  .pv-compare-grid {
      display: flex;
      border-bottom-color: #dfe6ef;
    }

  .pv-compare-col {
      flex: 0 0 210px;
      padding: 0 12px 12px;
    }

  .pv-compare-col:first-child {
      padding-left: 0;
    }

  .pv-compare-rows {
      min-width: calc(64px + var(--compare-count, 1) * 210px);
    }

  .pv-compare-row {
      grid-template-columns: 64px repeat(var(--compare-count, 1), 210px);
      font-size: 12px;
    }

  .pv-compare-row dd {
      padding: 0 10px;
    }

  .pv-compare-foot {
      align-items: flex-start;
    }
}

</style>
