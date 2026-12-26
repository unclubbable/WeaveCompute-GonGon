<script setup>
import { ArrowRight, ArrowUpRight, Cpu, Server } from 'lucide-vue-next'

defineProps({
  title: { type: String, default: '算力' },
  hint: { type: String, default: '算力模块暂搁置，开通后可在此查看。' },
})
</script>

<template>
  <section class="cp uc-page">
    <header class="uc-head">
      <div class="uc-head__main">
        <p class="uc-eyebrow">个人工作台 · 算力</p>
        <h1 class="uc-title cp__title">
          {{ title }}
          <span class="cp__soon">Soon</span>
        </h1>
        <p class="uc-lead">{{ hint }}</p>
      </div>
    </header>

    <div class="cp__layout">
      <section class="cp__card">
        <div class="cp__deco" aria-hidden="true" />
        <span class="cp__icon" aria-hidden="true">
          <Server :size="26" :stroke-width="1.75" />
        </span>
        <p class="cp__kicker">算力模块</p>
        <h2>正在准备中</h2>
        <p class="cp__desc">
          这里会展示你的 GPU 实例、运行状态与订单。当前为控制台占位页，暂不提供开通与计费操作。
        </p>
        <div class="cp__actions">
          <RouterLink class="uc-btn uc-btn--soft uc-btn--sm" to="/compute">
            浏览算力市场（占位）
            <ArrowUpRight :size="14" :stroke-width="2" aria-hidden="true" />
          </RouterLink>
          <RouterLink class="uc-btn uc-btn--ghost uc-btn--sm" to="/console">
            返回总览
            <ArrowRight :size="14" :stroke-width="2" aria-hidden="true" />
          </RouterLink>
        </div>
      </section>

      <aside class="cp__side" aria-label="算力模块预告">
        <div class="cp__side-item">
          <span class="cp__side-icon" aria-hidden="true"><Cpu :size="17" :stroke-width="1.8" /></span>
          <div>
            <strong>实例</strong>
            <p>开通后的运行实例会集中在这里。</p>
          </div>
        </div>
        <div class="cp__side-item">
          <span class="cp__side-icon" aria-hidden="true"><Server :size="17" :stroke-width="1.8" /></span>
          <div>
            <strong>订单</strong>
            <p>算力订单状态与续费记录。</p>
          </div>
        </div>
        <p class="cp__side-note">当前仅占位，不产生真实实例或订单。</p>
      </aside>
    </div>
  </section>
</template>

<style scoped>
.cp {
  padding-bottom: 8px;
}

.cp__title {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.cp__soon {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 9px;
  border-radius: 999px;
  background: #e6f0fe;
  color: #42679b;
  font-family: var(--zs-font-body);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.06em;
  line-height: 1;
  text-transform: uppercase;
}

.cp__layout {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(0, 0.65fr);
  gap: 16px;
  max-width: 1020px;
  align-items: stretch;
}

.cp__card {
  position: relative;
  min-width: 0;
  overflow: hidden;
  padding: 28px 28px 26px;
  border: 1px solid rgba(37, 99, 235, 0.1);
  border-radius: 22px;
  background:
    radial-gradient(100% 130% at 100% 0%, rgba(191, 219, 254, 0.6), transparent 60%),
    linear-gradient(180deg, #ffffff 0%, #f7fbff 100%);
  box-shadow: 0 1px 2px rgba(9, 19, 38, 0.02), 0 22px 44px -34px rgba(26, 63, 120, 0.28);
  isolation: isolate;
}

.cp__deco {
  position: absolute;
  top: -20px;
  right: -20px;
  z-index: -1;
  width: 300px;
  height: 200px;
  background-image: repeating-linear-gradient(124deg, rgba(96, 155, 226, 0.16) 0 1px, transparent 1px 14px);
  mask-image: linear-gradient(90deg, transparent 10%, #000 100%);
  -webkit-mask-image: linear-gradient(90deg, transparent 10%, #000 100%);
  pointer-events: none;
}

.cp__icon {
  display: inline-grid;
  place-items: center;
  width: 54px;
  height: 54px;
  border-radius: 16px;
  background: linear-gradient(140deg, #e8f3ff 0%, #d5e9ff 100%);
  color: #2563eb;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.75);
}

.cp__kicker {
  margin: 18px 0 0;
  color: #536b86;
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.04em;
  line-height: 1.4;
}

.cp__card h2 {
  margin: 6px 0 0;
  color: #0b2547;
  font-family: var(--zs-font-display);
  font-size: clamp(1.25rem, 1.05rem + 0.7vw, 1.55rem);
  font-weight: 800;
  letter-spacing: -0.025em;
  line-height: 1.3;
}

.cp__desc {
  max-width: 430px;
  margin: 9px 0 0;
  color: #566d88;
  font-size: 13px;
  line-height: 1.7;
}

.cp__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 20px;
}

.cp__side {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-width: 0;
  padding: 18px;
  border: 1px solid rgba(15, 23, 42, 0.075);
  border-radius: 22px;
  background: rgba(255, 255, 255, 0.72);
}

.cp__side-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 11px 12px;
  border: 1px solid rgba(15, 23, 42, 0.055);
  border-radius: 13px;
  background: #fbfdff;
}

.cp__side-icon {
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: #eef5fe;
  color: #4b77b8;
}

.cp__side-item strong {
  display: block;
  color: #274565;
  font-size: 12.5px;
  font-weight: 700;
  line-height: 1.45;
}

.cp__side-item p {
  margin: 3px 0 0;
  color: #5b7089;
  font-size: 11.5px;
  line-height: 1.6;
}

.cp__side-note {
  margin: auto 2px 1px;
  padding-top: 6px;
  color: #5f748e;
  font-size: 11px;
  line-height: 1.6;
}

@media (max-width: 900px) {
  .cp__layout {
    grid-template-columns: minmax(0, 1fr);
    max-width: 620px;
  }
}

@media (max-width: 640px) {
  .cp__card {
    padding: 20px 18px 19px;
    border-radius: 18px;
  }

  .cp__side {
    padding: 13px;
    border-radius: 18px;
  }
}
</style>
