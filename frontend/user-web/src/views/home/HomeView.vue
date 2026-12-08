<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import BrandLogo from '../../components/BrandLogo.vue'
import { useReveal } from '../../composables/useReveal'
import heroImg from '../../assets/hero-home.png'
import room1 from '../../assets/room-1.png'
import room2 from '../../assets/room-2.png'
import room3 from '../../assets/room-3.png'
import room4 from '../../assets/room-4.png'
import story1 from '../../assets/story-1.png'
import story2 from '../../assets/story-2.png'
import story3 from '../../assets/story-3.png'
import feat1 from '../../assets/feat-1.png'
import feat2 from '../../assets/feat-2.png'
import feat3 from '../../assets/feat-3.png'
import step1 from '../../assets/step-1.png'
import step2 from '../../assets/step-2.png'
import step3 from '../../assets/step-3.png'
import roomLoop from '../../assets/room-loop.mp4'
import avatar1 from '../../assets/avatar-1.png'
import avatar2 from '../../assets/avatar-2.png'
import avatar3 from '../../assets/avatar-3.png'
import avatar4 from '../../assets/avatar-4.png'
import avatar5 from '../../assets/avatar-5.png'
import avatar6 from '../../assets/avatar-6.png'
import avatar7 from '../../assets/avatar-7.png'
import avatar8 from '../../assets/avatar-8.png'
import avatar9 from '../../assets/avatar-9.png'
import avatar10 from '../../assets/avatar-10.png'
import avatar11 from '../../assets/avatar-11.png'
import avatar12 from '../../assets/avatar-12.png'

useReveal('.reveal')

const ready = ref(false)
const scrollY = ref(0)
const voicePaused = ref(false)
const voiceTrack = ref(null)
const voiceX = ref(0)
let voiceRaf = 0
let voiceLastTs = 0

const parallaxY = computed(() => {
  if (typeof window === 'undefined') return 0
  if (window.matchMedia('(max-width: 860px)').matches) return 0
  return Math.min(scrollY.value * 0.18, 64)
})

const storyCards = [
  {
    title: '一站入口',
    text: '模型调用与 GPU 租用不再拆成两套账号、两套账单。',
    img: story1,
  },
  {
    title: '统一扣费',
    text: '网页问答与 API 调用扣同一余额，流水可追溯。',
    img: story2,
  },
  {
    title: '透明比价',
    text: '官方参考价与织算价同屏对比，先看清再下单。',
    img: story3,
  },
]

const stepCards = [
  {
    num: '01',
    title: '注册领 6 元',
    text: '余额批次入账，问答与 API 都能直接体验。',
    img: step1,
  },
  {
    num: '02',
    title: '调用或租用',
    text: '进广场调模型，或到算力市场下单 GPU。',
    img: step2,
  },
  {
    num: '03',
    title: '看流水',
    text: '用量、扣费、三栏成本可追溯，对账不靠猜。',
    img: step3,
  },
]

const featCards = [
  {
    title: '统一 Key',
    label: '一把 Key',
    text: '一次开通，转发多家上游；C 端问答与 B 端 API 共用账户余额。',
    img: feat1,
  },
  {
    title: '三栏流水',
    label: '三栏流水',
    text: '用户扣费 / 上游成本 / 中介费分列，运营与对账都能看懂。',
    img: feat2,
  },
  {
    title: '余额可运营',
    label: '运营发放',
    text: '管理端可发放永久或限期余额，新人 6 元、活动补偿都走同一账本。',
    img: feat3,
  },
  {
    title: '机房可感知',
    label: '机房可见',
    text: '城市机房、机型套餐、实例状态与基础监控，租算力不再黑盒。',
    img: room4,
  },
]

const voices = [
  {
    name: '林启明',
    handle: '@linqm',
    role: '应用团队技术负责人',
    text: '以前模型官网和 GPU 云各开一套账。织算一个入口，演示给老板看也方便。',
    avatar: avatar1,
  },
  {
    name: '陈予安',
    handle: '@chenya',
    role: '独立开发者',
    text: '注册送 6 元够把流式问答和 API 都摸一遍，比空壳落地页有说服力。',
    avatar: avatar2,
  },
  {
    name: '周航',
    handle: '@zhouhang',
    role: '中小团队运营',
    text: '价目和流水能对上，比只喊生态完整更让人放心。',
    avatar: avatar3,
  },
  {
    name: '许知秋',
    handle: '@xuzq',
    role: '全栈工程师',
    text: 'OpenAI 兼容切 base_url 就能跑，统一 Key 少维护一套鉴权。',
    avatar: avatar4,
  },
  {
    name: '苏晚',
    handle: '@suwan',
    role: '产品经理',
    text: '机房和机型状态看得见，租 GPU 不再完全黑盒。',
    avatar: avatar5,
  },
  {
    name: '韩哲',
    handle: '@hanzhe',
    role: '学生开发者',
    text: '先拿赠金试问答，再决定要不要充，上手成本低。',
    avatar: avatar6,
  },
  {
    name: '沈可',
    handle: '@shenke',
    role: '前端工程师',
    text: '流式问答体感顺，落地页到试用几乎零摩擦。',
    avatar: avatar7,
  },
  {
    name: '马博文',
    handle: '@mabw',
    role: '运维工程师',
    text: '实例状态和机房信息能对上，排障不用到处翻控制台。',
    avatar: avatar8,
  },
  {
    name: '顾言',
    handle: '@guyan',
    role: '算法工程师',
    text: '一个 Key 切多家模型做对比实验，比各自开户省事太多。',
    avatar: avatar9,
  },
  {
    name: '叶宁',
    handle: '@yening',
    role: '创业者',
    text: '给投资人演示时，模型和 GPU 都在一个入口里，故事更完整。',
    avatar: avatar10,
  },
  {
    name: '蒋辰',
    handle: '@jiangc',
    role: '客户端工程师',
    text: 'API 兼容成本低，接入我们现有 SDK 只改了 base_url。',
    avatar: avatar11,
  },
  {
    name: '何清',
    handle: '@heqing',
    role: '数据分析',
    text: '三栏流水对账清楚，成本核算终于不用靠截图拼。',
    avatar: avatar12,
  },
]

/* 两份拼接；用 JS 推像素，避开系统「减少动态效果」把 CSS animation 掐死 */
const voiceLoop = computed(() => [...voices, ...voices])

function onScroll() {
  scrollY.value = window.scrollY
}

function tickVoice(ts) {
  if (!voiceLastTs) voiceLastTs = ts
  const dt = Math.min(ts - voiceLastTs, 48)
  voiceLastTs = ts

  const el = voiceTrack.value
  if (el && !voicePaused.value) {
    // ~55px/s，缩放时仍按 CSS 像素推进
    voiceX.value += dt * 0.055
    const loopWidth = el.scrollWidth / 2
    if (loopWidth > 0 && voiceX.value >= loopWidth) {
      voiceX.value -= loopWidth
    }
    el.style.transform = `translate3d(${-voiceX.value}px, 0, 0)`
  }

  voiceRaf = requestAnimationFrame(tickVoice)
}

onMounted(() => {
  requestAnimationFrame(() => {
    ready.value = true
  })
  onScroll()
  window.addEventListener('scroll', onScroll, { passive: true })
  voiceRaf = requestAnimationFrame(tickVoice)
})

onUnmounted(() => {
  window.removeEventListener('scroll', onScroll)
  cancelAnimationFrame(voiceRaf)
})
</script>

<template>
  <div class="home" :class="{ 'is-ready': ready }">
    <section class="hero" aria-label="首页首屏">
      <div
        class="hero__media"
        aria-hidden="true"
        :style="{ transform: `translate3d(0, ${parallaxY}px, 0)` }"
      >
        <img :src="heroImg" alt="" class="hero__img" />
        <div class="hero__veil" />
      </div>
      <div class="hero__content">
        <div class="hero__brand">
          <BrandLogo :size="28" />
          <span>织算</span>
        </div>
        <h1>模型与算力的<br />统一入口</h1>
        <p class="lead">
          一个 Key 调多家模型；网页问答同余额扣费；GPU 可租可管。把分散的算力与模型，织成一条能落地的业务链路。
        </p>
        <div class="cta">
          <RouterLink class="btn btn--primary" to="/register">注册领 6 元</RouterLink>
          <RouterLink class="btn btn--ghost" to="/plaza">进入模型广场</RouterLink>
          <RouterLink class="btn btn--ghost" to="/console">打开控制台</RouterLink>
        </div>
        <p class="hero__note">新人专项：注册即送 <strong>6 元</strong> 体验余额，可用于问答与 API 试调用。</p>
      </div>
    </section>

    <section class="gift reveal">
      <div class="wrap gift__box">
        <div>
          <h2>6 元新人专项</h2>
          <p>不是空头券。注册入账到余额批次，问答与调用都能花，先体验再决定要不要留下。</p>
        </div>
        <RouterLink class="btn btn--primary" to="/register">马上领取</RouterLink>
      </div>
    </section>

    <section class="band reveal">
      <div class="wrap">
        <div class="band__frame">
          <video
            class="band__media"
            :src="roomLoop"
            :poster="room1"
            autoplay
            muted
            loop
            playsinline
            aria-label="机房实拍循环短片"
          />
          <div class="band__cap">
            <strong>机房可感知</strong>
            <span>华北 · 高密度机柜走廊</span>
          </div>
        </div>
      </div>
    </section>

    <section class="strip reveal">
      <div class="wrap">
        <div class="sec-head">
          <h2>价格透明，先看清再调用</h2>
          <p>清爽价目，不堆指标墙。目录上架后按实时报价更新。</p>
        </div>
        <div class="strip__row">
          <article class="price">
            <div class="price__icon" aria-hidden="true">
              <svg viewBox="0 0 48 48" fill="none">
                <rect x="8" y="12" width="32" height="24" rx="4" stroke="currentColor" stroke-width="2.2" />
                <path d="M16 20h16M16 26h10" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" />
              </svg>
            </div>
            <span class="price__name">热门对话模型</span>
            <span class="price__val">¥0.8<span>/百万 token 起</span></span>
            <span class="price__hint">官方参考价同屏划线对比</span>
          </article>
          <article class="price">
            <div class="price__icon" aria-hidden="true">
              <svg viewBox="0 0 48 48" fill="none">
                <circle cx="24" cy="24" r="14" stroke="currentColor" stroke-width="2.2" />
                <path d="M18 24h12M24 18v12" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" />
              </svg>
            </div>
            <span class="price__name">统一 API Key</span>
            <span class="price__val">OpenAI 兼容</span>
            <span class="price__hint">Bearer zs-xxx，一家接入多家模型</span>
          </article>
          <article class="price">
            <div class="price__icon" aria-hidden="true">
              <svg viewBox="0 0 48 48" fill="none">
                <rect x="10" y="10" width="28" height="28" rx="3" stroke="currentColor" stroke-width="2.2" />
                <path d="M16 18h16M16 24h16M16 30h10" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" />
              </svg>
            </div>
            <span class="price__name">GPU 实例</span>
            <span class="price__val">按小时计费</span>
            <span class="price__hint">机型 / 机房 / 库存状态可见</span>
          </article>
        </div>
      </div>
    </section>

    <section class="features reveal">
      <div class="wrap">
        <div class="sec-head">
          <h2>平台特点：把复杂供给收成可控入口</h2>
          <p>织算不是又一个聊天壳，而是模型中台 + 算力市场 + 账本的统一门面。</p>
        </div>
        <div class="feat-grid">
          <article v-for="card in featCards" :key="card.title" class="feat">
            <div class="feat__visual">
              <img :src="card.img" :alt="card.title" />
              <span>{{ card.label }}</span>
            </div>
            <h3>{{ card.title }}</h3>
            <p>{{ card.text }}</p>
          </article>
        </div>
      </div>
    </section>

    <section class="mask reveal">
      <div class="wrap">
        <div class="sec-head">
          <h2>三块能力，一块入口</h2>
        </div>
        <div class="mask__grid">
          <RouterLink class="mask__card" to="/plaza">
            <span class="mask__cover">模型广场</span>
            <div class="mask__body">
              <h3>模型广场</h3>
              <p>目录上架、官方价对比、统一 Key 引导。OpenAI 兼容，改一行 base_url 就能切过来。</p>
            </div>
          </RouterLink>
          <RouterLink class="mask__card" to="/chat">
            <span class="mask__cover">模型问答</span>
            <div class="mask__body">
              <h3>模型问答</h3>
              <p>网页流式对话，选广场可用模型与力度参数，扣同一余额，适合演示与试用。</p>
            </div>
          </RouterLink>
          <RouterLink class="mask__card" to="/compute">
            <span class="mask__cover">算力市场</span>
            <div class="mask__body">
              <h3>算力市场</h3>
              <p>GPU 机型、机房、下单与实例控制台。先假开通跑通形态，再接真集群。</p>
            </div>
          </RouterLink>
        </div>
      </div>
    </section>

    <section class="rooms reveal">
      <div class="wrap">
        <div class="sec-head">
          <h2>机房侧写</h2>
          <p>横向滑看各地机柜氛围。</p>
        </div>
        <div class="rooms__track" tabindex="0" aria-label="机房图片横向滚动">
          <figure>
            <img :src="room1" alt="华北高密度机柜走廊" />
            <figcaption>华北 · 高密度机柜走廊</figcaption>
          </figure>
          <figure>
            <img :src="room2" alt="华东 GPU 托盘特写" />
            <figcaption>华东 · GPU 托盘特写</figcaption>
          </figure>
          <figure class="is-video">
            <img :src="room3" alt="西南光纤汇聚区，后期可换短片" />
            <figcaption>西南 · 光纤汇聚（可换短片）</figcaption>
          </figure>
          <figure>
            <img :src="room4" alt="多城机房统一运营视图" />
            <figcaption>多城机房 · 统一运营视图</figcaption>
          </figure>
        </div>
      </div>
    </section>

    <section class="story reveal">
      <div class="wrap">
        <div class="sec-head">
          <h2>为什么是织算</h2>
          <p>一个入口、同一余额、价格先看清。</p>
        </div>
        <div class="story__grid">
          <article v-for="card in storyCards" :key="card.title">
            <img :src="card.img" :alt="card.title" />
            <h3>{{ card.title }}</h3>
            <p>{{ card.text }}</p>
          </article>
        </div>
      </div>
    </section>

    <section class="voices">
      <div class="wrap reveal">
        <div class="sec-head">
          <h2>开发者为什么愿意先试</h2>
          <p>来自试用用户的反馈摘录。</p>
        </div>
      </div>
      <div class="voices__rail" aria-label="用户评价横向滚动">
        <div ref="voiceTrack" class="voices__track">
          <article
            v-for="(v, i) in voiceLoop"
            :key="`${v.handle}-${i}`"
            class="voice"
            @mouseenter="voicePaused = true"
            @mouseleave="voicePaused = false"
          >
            <header>
              <img :src="v.avatar" :alt="v.name" />
              <div>
                <strong>{{ v.name }}</strong>
                <span>{{ v.handle }} · {{ v.role }}</span>
              </div>
            </header>
            <p>「{{ v.text }}」</p>
          </article>
        </div>
      </div>
    </section>

    <section class="steps reveal">
      <div class="wrap">
        <div class="sec-head">
          <h2>三步上手</h2>
          <p>从注册到看清流水，几分钟就能走完。</p>
        </div>
        <ol class="steps__board">
          <li v-for="card in stepCards" :key="card.num">
            <div class="steps__media">
              <img :src="card.img" :alt="card.title" />
              <span class="steps__num">{{ card.num }}</span>
            </div>
            <h3>{{ card.title }}</h3>
            <p>{{ card.text }}</p>
          </li>
        </ol>
        <div class="steps__cta">
          <RouterLink class="btn btn--primary btn--lg" to="/register">开始使用织算</RouterLink>
          <RouterLink class="btn btn--ghost" to="/console">进入控制台</RouterLink>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.wrap {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 28px;
}

.sec-head {
  margin-bottom: 22px;
  max-width: 52rem;
}

.sec-head h2 {
  margin: 0 0 8px;
  font-family: var(--zs-font-display);
  font-size: clamp(1.5rem, 2.8vw, 2rem);
  letter-spacing: -0.03em;
  color: var(--zs-deep);
}

.sec-head p {
  margin: 0;
  color: var(--zs-text-muted);
  line-height: 1.6;
}

.hero {
  position: relative;
  min-height: calc(100vh - 76px);
  display: grid;
  align-items: center;
  overflow: hidden;
  background: linear-gradient(180deg, #f8fbff 0%, var(--zs-bg) 72%);
}

.hero__media {
  position: absolute;
  inset: 0;
  will-change: transform;
  pointer-events: none;
}

.hero__img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: 72% center;
  opacity: 0.28;
  transform: scale(1.04);
  transition: opacity 1s ease, transform 1.15s ease;
}

.home.is-ready .hero__img {
  opacity: 0.55;
  transform: scale(1);
}

.hero__veil {
  position: absolute;
  inset: 0;
  background: linear-gradient(
    90deg,
    rgba(245, 248, 252, 0.98) 0%,
    rgba(245, 248, 252, 0.9) 36%,
    rgba(245, 248, 252, 0.35) 66%,
    rgba(245, 248, 252, 0.12) 100%
  );
}

.hero__content {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 1200px;
  margin: 0 auto;
  padding: 56px 28px 64px;
  text-align: left;
}

.hero__brand {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
  opacity: 0;
  transform: translateY(14px);
  transition: opacity 0.5s ease, transform 0.5s ease;
}

.hero__brand span {
  font-family: var(--zs-font-display);
  font-size: clamp(1.35rem, 2.4vw, 1.7rem);
  font-weight: 700;
  letter-spacing: -0.03em;
  color: var(--zs-deep);
  line-height: 1;
}

.hero__content h1 {
  margin: 0;
  max-width: 10em;
  font-family: var(--zs-font-display);
  font-size: clamp(1.9rem, 4.4vw, 3.1rem);
  font-weight: 700;
  letter-spacing: -0.035em;
  line-height: 1.12;
  color: var(--zs-text);
  opacity: 0;
  transform: translateY(14px);
  transition: opacity 0.5s ease 0.06s, transform 0.5s ease 0.06s;
}

.lead {
  margin: 16px 0 0;
  max-width: 34em;
  font-size: 1.08rem;
  line-height: 1.65;
  color: var(--zs-text-muted);
  opacity: 0;
  transform: translateY(14px);
  transition: opacity 0.5s ease 0.12s, transform 0.5s ease 0.12s;
}

.cta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 24px;
  opacity: 0;
  transform: translateY(14px);
  transition: opacity 0.5s ease 0.18s, transform 0.5s ease 0.18s;
}

.hero__note {
  margin: 14px 0 0;
  color: var(--zs-accent-mid);
  font-weight: 600;
  opacity: 0;
  transform: translateY(14px);
  transition: opacity 0.5s ease 0.24s, transform 0.5s ease 0.24s;
}

.home.is-ready .hero__brand,
.home.is-ready .hero__content h1,
.home.is-ready .lead,
.home.is-ready .cta,
.home.is-ready .hero__note {
  opacity: 1;
  transform: none;
}

.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 46px;
  padding: 0 20px;
  border-radius: 10px;
  font-weight: 700;
  border: 1px solid transparent;
  transition: transform 0.18s ease, background 0.18s ease, border-color 0.18s ease;
}

.btn--primary {
  background: var(--zs-accent);
  color: #fff;
}

.btn--primary:hover {
  background: var(--zs-accent-mid);
  transform: translateY(-1px);
}

.btn--ghost {
  background: rgba(255, 255, 255, 0.88);
  color: var(--zs-accent-mid);
  border-color: rgba(59, 130, 246, 0.45);
}

.btn--ghost:hover {
  border-color: var(--zs-accent);
  transform: translateY(-1px);
}

.btn--lg {
  min-height: 52px;
  padding: 0 28px;
  font-size: 1.08rem;
}

.gift,
.band,
.strip,
.features,
.mask,
.rooms,
.story,
.voices,
.steps {
  padding: 40px 0;
}

.gift__box {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 26px 28px;
  border-radius: 14px;
  background:
    linear-gradient(135deg, rgba(59, 130, 246, 0.12), transparent 42%),
    linear-gradient(120deg, #eff6ff, #ffffff 55%, #f8fbff);
  border: 1px solid rgba(59, 130, 246, 0.22);
  box-shadow: 0 12px 32px rgba(11, 42, 82, 0.06);
}

.gift h2 {
  margin: 0 0 6px;
  font-family: var(--zs-font-display);
  font-size: 1.65rem;
  letter-spacing: -0.03em;
}

.gift p {
  margin: 0;
  max-width: 42rem;
  color: var(--zs-text-muted);
  line-height: 1.55;
}

.band__frame {
  position: relative;
  border-radius: 14px;
  overflow: hidden;
  border: 1px solid var(--zs-border);
  min-height: 260px;
  background: #0b2a52;
  box-shadow: 0 16px 40px rgba(11, 42, 82, 0.1);
}

.band__media {
  width: 100%;
  height: 300px;
  object-fit: cover;
  display: block;
}

.band__cap {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 1;
  display: flex;
  flex-wrap: wrap;
  gap: 10px 16px;
  padding: 28px 18px 16px;
  background: linear-gradient(
    180deg,
    transparent 0%,
    rgba(11, 42, 82, 0.55) 40%,
    rgba(11, 42, 82, 0.92) 100%
  );
  color: #e8f3ff;
  pointer-events: none;
}

.band__cap strong {
  font-size: 1.05rem;
}

.band__cap span {
  opacity: 0.9;
  font-size: 0.95rem;
}

.strip {
  background:
    radial-gradient(ellipse at top, rgba(59, 130, 246, 0.06), transparent 55%),
    var(--zs-surface);
}

.strip__row {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.price {
  position: relative;
  padding: 20px 18px 18px;
  border: 1px solid rgba(26, 91, 184, 0.14);
  border-radius: 14px;
  background:
    linear-gradient(180deg, #ffffff, #f5f9ff);
  box-shadow:
    0 1px 0 rgba(255, 255, 255, 0.9) inset,
    0 14px 28px rgba(11, 42, 82, 0.07);
}

.price__icon {
  width: 44px;
  height: 44px;
  margin-bottom: 12px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  color: var(--zs-accent-mid);
  background: linear-gradient(160deg, #e8f2ff, #dbeafe);
  box-shadow: inset 0 0 0 1px rgba(59, 130, 246, 0.18);
}

.price__icon svg {
  width: 28px;
  height: 28px;
}

.price__name {
  display: block;
  color: var(--zs-text-muted);
  margin-bottom: 6px;
  font-weight: 600;
}

.price__val {
  display: block;
  font-family: var(--zs-font-display);
  font-size: 1.45rem;
  font-weight: 700;
  color: var(--zs-deep);
}

.price__val span {
  margin-left: 4px;
  font-family: var(--zs-font-body);
  font-size: 0.85rem;
  font-weight: 500;
  color: var(--zs-text-muted);
}

.price__hint {
  display: block;
  margin-top: 10px;
  color: var(--zs-text-muted);
  font-size: 0.92rem;
  line-height: 1.45;
}

.feat-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.feat {
  overflow: hidden;
  border-radius: 14px;
  border: 1px solid rgba(26, 91, 184, 0.14);
  background: #fff;
  box-shadow: 0 14px 30px rgba(11, 42, 82, 0.06);
  transition: transform 0.2s ease, border-color 0.2s ease;
}

.feat:hover {
  transform: translateY(-3px);
  border-color: rgba(59, 130, 246, 0.35);
}

.feat__visual {
  position: relative;
  height: 168px;
  background: #0b2a52;
}

.feat__visual img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.feat__visual span {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  padding: 28px 14px 12px;
  font-size: 0.92rem;
  font-weight: 700;
  letter-spacing: 0.02em;
  color: #fff;
  text-shadow: 0 1px 2px rgba(0, 0, 0, 0.45);
  background: linear-gradient(
    180deg,
    transparent 0%,
    rgba(11, 42, 82, 0.55) 42%,
    rgba(11, 42, 82, 0.92) 100%
  );
}

.feat h3 {
  margin: 14px 16px 6px;
  font-family: var(--zs-font-display);
  font-size: 1.18rem;
}

.feat p {
  margin: 0 16px 16px;
  color: var(--zs-text-muted);
  line-height: 1.55;
}

.mask__grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.mask__card {
  position: relative;
  min-height: 210px;
  border-radius: 14px;
  overflow: hidden;
  border: 0;
  box-shadow:
    inset 0 0 0 1px rgba(11, 42, 82, 0.28),
    0 16px 34px rgba(11, 42, 82, 0.12);
  background: #0b2a52;
  color: #fff;
  isolation: isolate;
}

.mask__cover {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  font-family: var(--zs-font-display);
  font-size: 1.4rem;
  font-weight: 700;
  background: linear-gradient(160deg, #0b2a52, #1a5bb8 70%, #3b82f6);
  clip-path: inset(0 0 0 0);
  transition: clip-path 0.4s ease;
  z-index: 2;
  border-radius: inherit;
}

.mask__card:hover .mask__cover {
  clip-path: inset(0 0 100% 0);
}

.mask__body {
  position: relative;
  z-index: 1;
  height: 100%;
  padding: 20px;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  background: linear-gradient(180deg, #123a6b, #0b2a52);
}

.mask__body h3 {
  margin: 0 0 6px;
  font-family: var(--zs-font-display);
}

.mask__body p {
  margin: 0;
  color: rgba(232, 243, 255, 0.88);
  line-height: 1.5;
}

.rooms__track {
  display: grid;
  grid-auto-flow: column;
  grid-auto-columns: minmax(260px, 1fr);
  gap: 12px;
  overflow-x: auto;
  margin: 0;
  padding: 0 0 6px;
  scroll-snap-type: x mandatory;
  scrollbar-gutter: stable;
}

.rooms__track figure {
  margin: 0;
  scroll-snap-align: start;
  border-radius: 14px;
  overflow: hidden;
  border: 1px solid var(--zs-border);
  background: #fff;
  box-shadow: 0 10px 24px rgba(11, 42, 82, 0.05);
}

.rooms__track img {
  width: 100%;
  height: 180px;
  object-fit: cover;
}

.rooms__track figcaption {
  padding: 10px 12px;
  color: var(--zs-text-muted);
  font-weight: 500;
  font-size: 0.92rem;
}

.story__grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.story__grid article {
  border: 1px solid rgba(26, 91, 184, 0.12);
  border-radius: 14px;
  overflow: hidden;
  background: #fff;
  box-shadow: 0 12px 28px rgba(11, 42, 82, 0.06);
}

.story__grid img {
  width: 100%;
  height: 160px;
  object-fit: cover;
}

.story__grid h3 {
  margin: 14px 14px 6px;
  font-family: var(--zs-font-display);
}

.story__grid p {
  margin: 0 14px 16px;
  color: var(--zs-text-muted);
  line-height: 1.5;
}

.voices {
  background: transparent;
  overflow: hidden;
}

.voices__rail {
  margin-top: 8px;
  overflow: hidden;
  mask-image: linear-gradient(90deg, transparent, #000 2%, #000 98%, transparent);
}

.voices__track {
  display: flex;
  flex-wrap: nowrap;
  gap: 14px;
  width: max-content;
  padding: 6px 28px 10px;
  will-change: transform;
  transform: translate3d(0, 0, 0);
}

.voice {
  width: 300px;
  flex: 0 0 auto;
  padding: 16px;
  border-radius: 14px;
  background: #fff;
  border: 1px solid rgba(26, 91, 184, 0.12);
  box-shadow: 0 12px 28px rgba(11, 42, 82, 0.06);
}

.voice header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.voice header img {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  object-fit: cover;
  box-shadow: inset 0 0 0 1px rgba(11, 42, 82, 0.12);
}

.voice header strong {
  display: block;
  color: var(--zs-deep);
  font-size: 0.98rem;
}

.voice header span {
  display: block;
  color: var(--zs-text-muted);
  font-size: 0.82rem;
  margin-top: 2px;
}

.voice p {
  margin: 0;
  line-height: 1.6;
  color: var(--zs-text);
}

.steps {
  background: linear-gradient(180deg, transparent, rgba(59, 130, 246, 0.05) 40%, rgba(59, 130, 246, 0.08));
}

.steps__board {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}

.steps__board li {
  overflow: hidden;
  border-radius: 16px;
  background: #fff;
  border: 1px solid rgba(26, 91, 184, 0.12);
  box-shadow: 0 18px 40px rgba(11, 42, 82, 0.08);
}

.steps__media {
  position: relative;
  height: 150px;
  background: #0b2a52;
}

.steps__media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  opacity: 0.88;
}

.steps__num {
  position: absolute;
  left: 14px;
  bottom: 12px;
  min-width: 52px;
  height: 36px;
  padding: 0 12px;
  border-radius: 999px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-family: var(--zs-font-display);
  font-size: 0.95rem;
  font-weight: 700;
  letter-spacing: 0.04em;
  color: #fff;
  background: rgba(11, 42, 82, 0.82);
  box-shadow: 0 8px 18px rgba(11, 42, 82, 0.28);
}

.steps__board h3 {
  margin: 16px 16px 6px;
  font-family: var(--zs-font-display);
  font-size: 1.22rem;
  color: var(--zs-deep);
}

.steps__board p {
  margin: 0 16px 18px;
  color: var(--zs-text-muted);
  line-height: 1.55;
}

.steps__cta {
  margin-top: 24px;
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.reveal {
  opacity: 0;
  transform: translateY(14px);
  transition: opacity 0.55s ease, transform 0.55s ease;
}

.reveal.is-in {
  opacity: 1;
  transform: none;
}

@media (max-width: 960px) {
  .strip__row,
  .mask__grid,
  .feat-grid,
  .story__grid,
  .steps__board {
    grid-template-columns: 1fr;
  }

  .gift__box {
    flex-direction: column;
    align-items: flex-start;
  }

  .rooms__track {
    grid-auto-columns: minmax(240px, 80%);
  }
}

@media (prefers-reduced-motion: reduce) {
  .reveal,
  .hero__brand,
  .hero__content h1,
  .lead,
  .cta,
  .hero__note,
  .hero__img,
  .mask__cover {
    transition: none !important;
    animation: none !important;
    opacity: 1 !important;
    transform: none !important;
    clip-path: none !important;
  }
}
</style>
