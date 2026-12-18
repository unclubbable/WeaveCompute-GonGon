<script setup>
import { ref } from 'vue'
import { ArrowRight, Bell, Check, Cpu, Laptop, Layers, ShieldCheck } from 'lucide-vue-next'
import agentBanner3d from '../../../assets/agent-banner-3d.jpg'

const waitlisted = ref(false)
const activeFeature = ref(0)

const agentHighlights = [
  {
    title: '本地工程 × 云端百款模型',
    desc: '直接在桌面工作区挂载项目目录，按任务复杂度自动路由 Kimi K3 或 GLM 5.2。',
    icon: Layers,
  },
  {
    title: '一键拉起远端 GPU 容器',
    desc: '本地编写训练脚本，一键同步至 WeaveCompute 远端 RTX 5090 / H100 实例执行。',
    icon: Cpu,
  },
  {
    title: '统一余额实时结算',
    desc: '与网页控制台、API Key 共用同一账户体系，告别跨端重复充值。',
    icon: ShieldCheck,
  },
]
</script>

<template>
  <section id="agent" class="agent-sec" aria-label="Weave Agent 与行动号召">
    <div class="wrap">
      <div class="agent-banner">
        <img :src="agentBanner3d" alt="" class="agent-banner__bg" aria-hidden="true" />
        <div class="agent-banner__veil" aria-hidden="true" />

        <div class="agent-banner__content">
          <div class="agent-pill">
            <Laptop :size="14" />
            <span>Weave Agent 桌面客户端 · 即将开放</span>
          </div>

          <h2>把云端模型与 GPU 集群<br />装进你的本地开发工作台</h2>

          <div class="agent-features">
            <button
              v-for="(item, idx) in agentHighlights"
              :key="item.title"
              type="button"
              class="af-item"
              :class="{ 'is-active': activeFeature === idx }"
              @click="activeFeature = idx"
            >
              <span class="af-ico">
                <component :is="item.icon" :size="16" />
              </span>
              <div>
                <strong>{{ item.title }}</strong>
                <p>{{ item.desc }}</p>
              </div>
            </button>
          </div>

          <div class="agent-actions">
            <button
              type="button"
              class="agent-btn"
              :class="{ 'is-done': waitlisted }"
              @click="waitlisted = !waitlisted"
            >
              <Check v-if="waitlisted" :size="16" />
              <Bell v-else :size="16" />
              <span>{{ waitlisted ? '已加入内测提醒队列' : '预约桌面端内测资格' }}</span>
            </button>
            <RouterLink class="agent-link" to="/docs">
              <span>查看客户端规划</span>
              <ArrowRight :size="15" />
            </RouterLink>
          </div>
        </div>
      </div>

      <div class="closing-cta">
        <div class="closing-cta__copy">
          <h2>你的下一个 AI 产品，只差一个开始</h2>
          <p>100+ 主流大模型 API 与多城 GPU 算力一站就位，注册即送 ¥6.00 体验金，几分钟就跑起来。</p>
        </div>
        <div class="closing-cta__btns">
          <RouterLink class="c-btn c-btn--primary" to="/register">
            <span>免费注册领 ¥6</span>
            <ArrowRight :size="17" />
          </RouterLink>
          <RouterLink class="c-btn c-btn--ghost" to="/compute">浏览 GPU 算力</RouterLink>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.agent-sec {
  padding: 20px 0 72px;
  background: var(--zs-bg);
}

.wrap {
  max-width: var(--zs-max);
  margin: 0 auto;
  padding: 0 28px;
  display: grid;
  gap: 28px;
}

.agent-banner {
  position: relative;
  border-radius: var(--zs-radius-xl);
  overflow: hidden;
  background: #091326;
  color: #ffffff;
  box-shadow: var(--zs-shadow-elevated);
  min-height: 410px;
  display: flex;
  align-items: center;
}

.agent-banner__bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: right center;
}

.agent-banner__veil {
  position: absolute;
  inset: 0;
  background: linear-gradient(
    90deg,
    rgba(9, 19, 38, 0.96) 0%,
    rgba(9, 19, 38, 0.88) 52%,
    rgba(9, 19, 38, 0.28) 100%
  );
}

.agent-banner__content {
  position: relative;
  z-index: 2;
  max-width: 600px;
  padding: 38px 42px;
}

.agent-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 5px 12px;
  border-radius: 99px;
  background: rgba(59, 130, 246, 0.22);
  border: 1px solid rgba(96, 165, 250, 0.35);
  color: #93c5fd;
  font-size: 0.78rem;
  font-weight: 700;
}

.agent-banner__content h2 {
  margin: 16px 0 0;
  font-family: var(--zs-font-display);
  font-size: clamp(1.6rem, 2.8vw, 2.25rem);
  font-weight: 800;
  line-height: 1.22;
  letter-spacing: -0.02em;
}

.agent-features {
  margin-top: 22px;
  display: grid;
  gap: 10px;
}

.af-item {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 12px;
  align-items: start;
  text-align: left;
  padding: 12px 14px;
  border-radius: 12px;
  border: 1px solid rgba(148, 163, 184, 0.14);
  background: rgba(255, 255, 255, 0.04);
  color: #e2e8f0;
  cursor: pointer;
  transition: all 0.18s ease;
}

.af-item:hover,
.af-item.is-active {
  background: rgba(37, 99, 235, 0.2);
  border-color: rgba(96, 165, 250, 0.45);
}

.af-ico {
  width: 30px;
  height: 30px;
  border-radius: 8px;
  background: rgba(59, 130, 246, 0.2);
  color: #60a5fa;
  display: grid;
  place-items: center;
}

.af-item strong {
  display: block;
  font-size: 0.9rem;
  color: #ffffff;
}

.af-item p {
  margin: 3px 0 0;
  font-size: 0.8rem;
  line-height: 1.5;
  color: rgba(226, 232, 240, 0.78);
}

.agent-actions {
  margin-top: 24px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 14px;
}

.agent-btn {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 44px;
  padding: 0 20px;
  border: 0;
  border-radius: 10px;
  background: var(--zs-accent);
  color: #ffffff;
  font-size: 0.9rem;
  font-weight: 700;
  cursor: pointer;
  transition: background 0.16s ease, transform 0.16s ease;
}

.agent-btn:hover {
  background: var(--zs-accent-bright);
  transform: translateY(-1px);
}

.agent-btn.is-done {
  background: #059669;
}

.agent-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 0.9rem;
  font-weight: 600;
  color: #bfdbfe;
}

.agent-link:hover {
  color: #ffffff;
}

.closing-cta {
  padding: 40px 38px;
  border-radius: var(--zs-radius-xl);
  background: linear-gradient(120deg, #1d4ed8 0%, #2563eb 52%, #0284c7 100%);
  color: #ffffff;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 22px;
  box-shadow: 0 20px 44px rgba(37, 99, 235, 0.24);
}

.closing-cta__copy h2 {
  margin: 0 0 8px;
  font-family: var(--zs-font-display);
  font-size: clamp(1.45rem, 2.5vw, 1.95rem);
  font-weight: 800;
  letter-spacing: -0.02em;
}

.closing-cta__copy p {
  margin: 0;
  font-size: 0.95rem;
  color: rgba(255, 255, 255, 0.88);
}

.closing-cta__btns {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.c-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 46px;
  padding: 0 22px;
  border-radius: 10px;
  font-size: 0.94rem;
  font-weight: 700;
  transition: transform 0.16s ease, background 0.16s ease;
}

.c-btn--primary {
  background: #ffffff;
  color: var(--zs-deep);
}

.c-btn--primary:hover {
  transform: translateY(-2px);
}

.c-btn--ghost {
  border: 1px solid rgba(255, 255, 255, 0.42);
  color: #ffffff;
}

.c-btn--ghost:hover {
  background: rgba(255, 255, 255, 0.12);
}

@media (max-width: 860px) {
  .agent-banner__veil {
    background: linear-gradient(
      180deg,
      rgba(9, 19, 38, 0.88) 0%,
      rgba(9, 19, 38, 0.94) 100%
    );
  }

  .agent-banner__content {
    padding: 28px 22px;
  }

  .closing-cta {
    padding: 28px 22px;
  }
}

@media (max-width: 640px) {
  .wrap {
    padding: 0 16px;
  }
}
</style>
