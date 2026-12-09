<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import BrandLogo from '../../components/BrandLogo.vue'
import { useReveal } from '../../composables/useReveal'
import heroImg from '../../assets/hero-home.png'
import room1 from '../../assets/room-1.png'
import room2 from '../../assets/room-2.png'
import room3 from '../../assets/room-3.png'
import room4 from '../../assets/room-4.png'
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

/** 机房背景：随滚动视差 + 左侧渐隐罩同步变宽/加深（无 CSS 过渡，跟手） */
const heroMediaStyle = computed(() => {
  if (typeof window === 'undefined') {
    return { transform: 'translate3d(0, 0, 0)' }
  }
  const mobile = window.matchMedia('(max-width: 860px)').matches
  const y = Math.max(0, scrollY.value)
  const p = Math.min(y / 360, 1)
  const shift = mobile ? 0 : Math.min(y * 0.28, 96)
  return {
    transform: `translate3d(0, ${shift}px, 0) scale(${1 + p * 0.05})`,
  }
})

const heroVeilStyle = computed(() => {
  const y = Math.max(0, scrollY.value)
  const p = Math.min(y / 340, 1)
  const stop1 = 36 + p * 28
  const stop2 = 66 + p * 22
  return {
    background: `linear-gradient(90deg,
      rgba(245, 248, 252, 0.98) 0%,
      rgba(245, 248, 252, ${0.9 - p * 0.15}) ${stop1}%,
      rgba(245, 248, 252, ${0.35 + p * 0.45}) ${stop2}%,
      rgba(245, 248, 252, ${0.12 + p * 0.72}) 100%)`,
  }
})

const heroImgStyle = computed(() => {
  const y = Math.max(0, scrollY.value)
  const p = Math.min(y / 360, 1)
  return {
    objectPosition: `${72 + p * 10}% center`,
    opacity: String(Math.max(0.2, 0.58 - p * 0.38)),
  }
})

const featCards = [
  {
    title: '统一 Key',
    text: '一次开通，转发多家上游；C 端问答与 B 端 API 共用账户余额。',
    icon: 'key',
  },
  {
    title: '三栏流水',
    text: '用户扣费 / 上游成本 / 中介费分列，运营与对账都能看懂。',
    icon: 'ledger',
  },
  {
    title: '余额可运营',
    text: '管理端可发放永久或限期余额，新人 6 元、活动补偿走同一账本。',
    icon: 'gift',
  },
  {
    title: '机房可感知',
    text: '城市机房、机型套餐、实例状态与基础监控，租算力不再黑盒。',
    icon: 'rack',
  },
]

const pickTab = ref('compute')

/** 热门精选假数据：后端算力 / 模型打通后替换 */
const hotCompute = [
  {
    id: 'gpu-t4',
    name: 'Tesla T4 / 16GB',
    location: '山东 · 济南A区 · cc0347cde9cd4751aa0fdfb1b5bb1a32',
    cpu: '16核, Intel(R) Xeon(R) Silver 4216 CPU @ 2.10GHz',
    memory: '62 GB',
    sysDisk: '30 GB',
    dataDisk: '50 GB',
    dataExpand: '可扩容100GB',
    driver: '595.71.05',
    cuda: '≤ 13.2',
    price: '¥0.68',
    unit: '/小时',
  },
  {
    id: 'gpu-5090',
    name: 'RTX 5090 / 32GB',
    location: '京津冀 · 天津A区 · 9800216107973992',
    cpu: '12核, Intel(R) Xeon(R) Platinum 8558P',
    memory: '128 GB',
    sysDisk: '30 GB',
    dataDisk: '50 GB',
    dataExpand: '可扩容3TB',
    driver: '595.58.03',
    cuda: '≤ 12.6',
    price: '¥3.20',
    unit: '/小时',
  },
]

const hotModels = [
  {
    id: 'kimi-k3',
    name: 'Kimi K3',
    vendor: '月之暗面',
    mark: 'K',
    tone: '#1a1a1a',
    discount: '低至8折',
    desc: '2T 参数，1M 上下文，擅长长文推理与多步工具调用…',
    input: 16,
    inputOrigin: 20,
    output: 48,
    outputOrigin: 60,
  },
  {
    id: 'hunyuan-3',
    name: 'Hunyuan 3',
    vendor: '腾讯',
    mark: 'H',
    tone: '#1a5bb8',
    discount: '',
    desc: '旗舰对话模型，官方参考价同屏对比，适合通用问答与…',
    input: 2.5,
    inputOrigin: null,
    output: 10,
    outputOrigin: null,
  },
  {
    id: 'glm-5',
    name: 'GLM 5.2',
    vendor: '智谱',
    mark: 'G',
    tone: '#2bb3a3',
    discount: '低至8折',
    desc: '高性价比编码与对话，OpenAI 兼容接口，统一 Key 即可…',
    input: 1,
    inputOrigin: 4,
    output: 4,
    outputOrigin: 16,
  },
]

const dualPanels = [
  {
    title: 'GPU 算力市场',
    desc: '按机型与机房选配，按小时计费，状态可见、成本可控。',
    to: '/compute',
    items: [
      { title: '按需灵活选配', text: '覆盖主流加速卡机型，机房与库存状态可见。', icon: 'chip' },
      { title: '弹性按量计费', text: '按小时计费，先假开通跑通形态，再接真集群。', icon: 'coin' },
      { title: '环境开箱即用', text: '实例控制台预留环境与基础监控入口。', icon: 'bolt' },
    ],
  },
  {
    title: 'AI 模型服务',
    desc: '统一 Key 调多家模型，OpenAI 兼容，网页问答同余额扣费。',
    to: '/plaza',
    items: [
      { title: '模型一站接入', text: '广场目录上架，官方价同屏对比。', icon: 'nodes' },
      { title: '协议无缝兼容', text: '改一行 base_url，即可切到 WeaveCompute。', icon: 'plug' },
      { title: '同一余额扣费', text: '网页问答与 API 调用共用账本。', icon: 'stairs' },
    ],
  },
]

const storyCards = [
  {
    title: '一站入口',
    text: '模型调用与 GPU 租用不再拆成两套账号、两套账单。',
    icon: 'entry',
  },
  {
    title: '统一扣费',
    text: '网页问答与 API 调用扣同一余额，流水可追溯。',
    icon: 'bill',
  },
  {
    title: '透明比价',
    text: '官方参考价与平台价同屏对比，先看清再下单。',
    icon: 'price',
  },
]

const stepCards = [
  {
    num: '01',
    title: '注册领 6 元',
    text: '余额批次入账，问答与 API 都能直接体验。',
    icon: 'reg',
  },
  {
    num: '02',
    title: '调用或租用',
    text: '进广场调模型，或到算力市场下单 GPU。',
    icon: 'use',
  },
  {
    num: '03',
    title: '看流水',
    text: '用量、扣费、三栏成本可追溯，对账不靠猜。',
    icon: 'flow',
  },
]

const voices = [
  {
    name: '林启明',
    handle: '@linqm',
    role: '应用团队技术负责人',
    text: '以前模型官网和 GPU 云各开一套账。WeaveCompute 一个入口，演示给老板看也方便。',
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

const voiceLoop = computed(() => [...voices, ...voices])

let scrollRaf = 0
function onScroll() {
  if (scrollRaf) return
  scrollRaf = requestAnimationFrame(() => {
    scrollY.value = window.scrollY
    scrollRaf = 0
  })
}

function tickVoice(ts) {
  if (!voiceLastTs) voiceLastTs = ts
  const dt = Math.min(ts - voiceLastTs, 48)
  voiceLastTs = ts

  const el = voiceTrack.value
  if (el && !voicePaused.value) {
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
  cancelAnimationFrame(scrollRaf)
})
</script>

<template>
  <div class="home" :class="{ 'is-ready': ready }">
    <section class="hero" aria-label="首页首屏">
      <div class="hero__media" aria-hidden="true" :style="heroMediaStyle">
        <img :src="heroImg" alt="" class="hero__img" :style="heroImgStyle" />
        <div class="hero__veil" :style="heroVeilStyle" />
      </div>
      <div class="hero__content">
        <div class="hero__brand">
          <BrandLogo :size="28" />
          <span>WeaveCompute</span>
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

    <section class="features reveal">
      <div class="wrap">
        <div class="sec-head sec-head--center">
          <h2>平台特点</h2>
          <p>把复杂供给收成可控入口：模型中台、算力市场与账本同一门面。</p>
        </div>
        <div class="feat-row">
          <article v-for="card in featCards" :key="card.title" class="feat">
            <div class="feat__icon" aria-hidden="true">
              <svg v-if="card.icon === 'key'" viewBox="0 0 48 48" fill="none">
                <circle cx="18" cy="24" r="8" stroke="currentColor" stroke-width="2" />
                <path d="M24 24h16M34 24v6M38 24v4" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
              </svg>
              <svg v-else-if="card.icon === 'ledger'" viewBox="0 0 48 48" fill="none">
                <rect x="8" y="10" width="10" height="28" rx="2" stroke="currentColor" stroke-width="2" />
                <rect x="19" y="16" width="10" height="22" rx="2" stroke="currentColor" stroke-width="2" />
                <rect x="30" y="12" width="10" height="26" rx="2" stroke="currentColor" stroke-width="2" />
              </svg>
              <svg v-else-if="card.icon === 'gift'" viewBox="0 0 48 48" fill="none">
                <rect x="10" y="20" width="28" height="18" rx="2" stroke="currentColor" stroke-width="2" />
                <path d="M24 20v18M10 28h28M18 16c0-3 2.5-5 6-5s6 2 6 5" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
              </svg>
              <svg v-else viewBox="0 0 48 48" fill="none">
                <rect x="8" y="12" width="10" height="24" rx="1.5" stroke="currentColor" stroke-width="2" />
                <rect x="19" y="12" width="10" height="24" rx="1.5" stroke="currentColor" stroke-width="2" />
                <rect x="30" y="12" width="10" height="24" rx="1.5" stroke="currentColor" stroke-width="2" />
                <path d="M11 18h4M22 18h4M33 18h4" stroke="currentColor" stroke-width="1.6" />
              </svg>
            </div>
            <h3>{{ card.title }}</h3>
            <p>{{ card.text }}</p>
          </article>
        </div>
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
            <span class="price__name">热门对话模型</span>
            <span class="price__val">¥0.8<span>/百万 token 起</span></span>
            <span class="price__hint">官方参考价同屏划线对比</span>
          </article>
          <article class="price">
            <span class="price__name">统一 API Key</span>
            <span class="price__val">OpenAI 兼容</span>
            <span class="price__hint">Bearer zs-xxx，一家接入多家模型</span>
          </article>
          <article class="price">
            <span class="price__name">GPU 实例</span>
            <span class="price__val">按小时计费</span>
            <span class="price__hint">机型 / 机房 / 库存状态可见</span>
          </article>
        </div>
      </div>
    </section>

    <section class="picks reveal" aria-label="热门精选专区">
      <div class="wrap">
        <div class="picks__head">
          <div>
            <p class="picks__kicker">/ 算力与模型，即选即用</p>
            <h2>热门精选专区</h2>
          </div>
          <div class="picks__tabs" role="tablist" aria-label="精选类型">
            <button
              type="button"
              role="tab"
              class="picks__tab"
              :class="{ 'is-active': pickTab === 'compute' }"
              :aria-selected="pickTab === 'compute'"
              @click="pickTab = 'compute'"
            >
              算力
            </button>
            <button
              type="button"
              role="tab"
              class="picks__tab"
              :class="{ 'is-active': pickTab === 'model' }"
              :aria-selected="pickTab === 'model'"
              @click="pickTab = 'model'"
            >
              模型
            </button>
          </div>
        </div>

        <div v-show="pickTab === 'compute'" class="picks__compute" role="tabpanel">
          <RouterLink
            v-for="item in hotCompute"
            :key="item.id"
            class="gpu-card"
            to="/compute"
          >
            <header class="gpu-card__head">
              <h3>{{ item.name }}</h3>
              <p>{{ item.location }}</p>
            </header>
            <dl class="gpu-card__specs">
              <div>
                <dt>CPU</dt>
                <dd>{{ item.cpu }}</dd>
              </div>
              <div>
                <dt>内存</dt>
                <dd>{{ item.memory }}</dd>
              </div>
              <div>
                <dt>系统盘</dt>
                <dd>{{ item.sysDisk }}</dd>
              </div>
              <div>
                <dt>数据盘</dt>
                <dd>
                  {{ item.dataDisk }}
                  <span>{{ item.dataExpand }}</span>
                </dd>
              </div>
              <div>
                <dt>GPU 驱动</dt>
                <dd>{{ item.driver }}</dd>
              </div>
              <div>
                <dt>CUDA 版本</dt>
                <dd>{{ item.cuda }}</dd>
              </div>
            </dl>
            <footer class="gpu-card__foot">
              <span class="gpu-card__price">{{ item.price }}<small>{{ item.unit }}</small></span>
              <span class="gpu-card__go">查看详情</span>
            </footer>
          </RouterLink>
        </div>

        <div v-show="pickTab === 'model'" class="picks__models" role="tabpanel">
          <RouterLink
            v-for="item in hotModels"
            :key="item.id"
            class="model-card"
            to="/plaza"
          >
            <header class="model-card__head">
              <span class="model-card__mark" :style="{ background: item.tone }" aria-hidden="true">
                {{ item.mark }}
              </span>
              <div>
                <h3>{{ item.name }}</h3>
                <p>{{ item.vendor }}</p>
              </div>
              <span v-if="item.discount" class="model-card__badge">{{ item.discount }}</span>
            </header>
            <p class="model-card__desc">{{ item.desc }}</p>
            <footer class="model-card__foot">
              <div class="model-card__rates">
                <div>
                  <span>输入</span>
                  <strong>¥ {{ item.input }}/M</strong>
                  <s v-if="item.inputOrigin != null">¥ {{ item.inputOrigin }}/M</s>
                </div>
                <div>
                  <span>输出</span>
                  <strong>¥ {{ item.output }}/M</strong>
                  <s v-if="item.outputOrigin != null">¥ {{ item.outputOrigin }}/M</s>
                </div>
              </div>
              <span class="model-card__go" aria-hidden="true">
                <svg viewBox="0 0 24 24" fill="none">
                  <path
                    d="M7 17L17 7M10 7h7v7"
                    stroke="currentColor"
                    stroke-width="1.8"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                  />
                </svg>
              </span>
            </footer>
          </RouterLink>
        </div>

        <div class="picks__more">
          <RouterLink v-if="pickTab === 'compute'" to="/compute">查看所有算力 →</RouterLink>
          <RouterLink v-else to="/plaza">查看所有模型 →</RouterLink>
        </div>
      </div>
    </section>

    <section class="dual reveal">
      <div class="wrap">
        <div class="dual__head">
          <p class="dual__kicker">租算力、调模型，各取所需</p>
          <h2>一个平台，满足两类核心需求</h2>
        </div>
        <div class="dual__panel">
          <RouterLink
            v-for="panel in dualPanels"
            :key="panel.title"
            class="dual__col"
            :to="panel.to"
          >
            <div class="dual__top">
              <div>
                <h3>{{ panel.title }}</h3>
                <p>{{ panel.desc }}</p>
              </div>
              <span class="dual__go" aria-hidden="true">
                <svg viewBox="0 0 24 24" fill="none">
                  <path d="M7 17L17 7M10 7h7v7" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
                </svg>
              </span>
            </div>
            <ul>
              <li v-for="item in panel.items" :key="item.title">
                <span class="dual__ico" aria-hidden="true">
                  <svg v-if="item.icon === 'chip'" viewBox="0 0 24 24" fill="none">
                    <rect x="7" y="7" width="10" height="10" rx="1.5" stroke="currentColor" stroke-width="1.6" />
                    <path d="M10 4v3M14 4v3M10 17v3M14 17v3M4 10h3M4 14h3M17 10h3M17 14h3" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" />
                  </svg>
                  <svg v-else-if="item.icon === 'coin'" viewBox="0 0 24 24" fill="none">
                    <rect x="5" y="6" width="14" height="12" rx="2" stroke="currentColor" stroke-width="1.6" />
                    <path d="M12 9v6M10 11.5c.4-.7 1-.9 2-.9s1.6.3 1.6 1.1c0 1.5-3.6 1-3.6 2.8 0 .8.8 1.2 2 1.2s1.5-.3 1.9-.8" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" />
                  </svg>
                  <svg v-else-if="item.icon === 'bolt'" viewBox="0 0 24 24" fill="none">
                    <path d="M13 3L6 13h5l-1 8 8-11h-5l0-7z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" />
                  </svg>
                  <svg v-else-if="item.icon === 'nodes'" viewBox="0 0 24 24" fill="none">
                    <circle cx="7" cy="7" r="2.2" stroke="currentColor" stroke-width="1.6" />
                    <circle cx="17" cy="7" r="2.2" stroke="currentColor" stroke-width="1.6" />
                    <circle cx="12" cy="17" r="2.2" stroke="currentColor" stroke-width="1.6" />
                    <path d="M9 8.2l2.2 6.2M15 8.2l-2.2 6.2M9.2 7h5.6" stroke="currentColor" stroke-width="1.5" />
                  </svg>
                  <svg v-else-if="item.icon === 'plug'" viewBox="0 0 24 24" fill="none">
                    <path d="M9 7v4M15 7v4M8 11h8v2a4 4 0 01-8 0v-2zM12 17v3" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" />
                  </svg>
                  <svg v-else viewBox="0 0 24 24" fill="none">
                    <path d="M5 17h4v-3H5v3zm5 0h4v-6h-4v6zm5 0h4V7h-4v10z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" />
                  </svg>
                </span>
                <div>
                  <strong>{{ item.title }}</strong>
                  <p>{{ item.text }}</p>
                </div>
              </li>
            </ul>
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
          <figure>
            <img :src="room3" alt="西南光纤汇聚区" />
            <figcaption>西南 · 光纤汇聚</figcaption>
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
        <div class="sec-head sec-head--center">
          <h2>为什么是 WeaveCompute</h2>
          <p>一个入口、同一余额、价格先看清。</p>
        </div>
        <div class="story__grid">
          <article v-for="card in storyCards" :key="card.title">
            <div class="story__icon" aria-hidden="true">
              <svg v-if="card.icon === 'entry'" viewBox="0 0 48 48" fill="none">
                <rect x="8" y="12" width="32" height="24" rx="3" stroke="currentColor" stroke-width="2" />
                <path d="M16 24h16M28 20l4 4-4 4" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" />
              </svg>
              <svg v-else-if="card.icon === 'bill'" viewBox="0 0 48 48" fill="none">
                <rect x="12" y="8" width="24" height="32" rx="2" stroke="currentColor" stroke-width="2" />
                <path d="M18 16h12M18 22h12M18 28h8" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
              </svg>
              <svg v-else viewBox="0 0 48 48" fill="none">
                <path d="M10 30l8-12 7 8 6-10 7 14" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" />
                <path d="M10 36h28" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
              </svg>
            </div>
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
        <div class="sec-head sec-head--center">
          <h2>简单三步，立即体验</h2>
          <p>从注册到看清流水，几分钟就能走完。</p>
        </div>
        <ol class="steps__flow">
          <li v-for="(card, idx) in stepCards" :key="card.num">
            <div class="steps__node">
              <span class="steps__ring" aria-hidden="true">
                <svg v-if="card.icon === 'reg'" viewBox="0 0 48 48" fill="none">
                  <rect x="14" y="8" width="20" height="32" rx="3" stroke="currentColor" stroke-width="2" />
                  <path d="M20 14h8M22 34h4" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
                </svg>
                <svg v-else-if="card.icon === 'use'" viewBox="0 0 48 48" fill="none">
                  <rect x="8" y="12" width="22" height="16" rx="2" stroke="currentColor" stroke-width="2" />
                  <path d="M14 34h10M34 14v20M30 18h8M30 24h8" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
                </svg>
                <svg v-else viewBox="0 0 48 48" fill="none">
                  <path d="M12 14h24v20H12z" stroke="currentColor" stroke-width="2" />
                  <path d="M16 20h16M16 26h10" stroke="currentColor" stroke-width="2" stroke-linecap="round" />
                </svg>
              </span>
              <svg
                v-if="idx < stepCards.length - 1"
                class="steps__curve"
                :class="idx % 2 === 0 ? 'is-up' : 'is-down'"
                viewBox="0 0 160 48"
                preserveAspectRatio="none"
                aria-hidden="true"
              >
                <path
                  v-if="idx % 2 === 0"
                  d="M2 36 C 40 36, 56 8, 80 8 S 120 36, 158 36"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="1.6"
                  stroke-dasharray="5 6"
                  stroke-linecap="round"
                />
                <path
                  v-else
                  d="M2 12 C 40 12, 56 40, 80 40 S 120 12, 158 12"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="1.6"
                  stroke-dasharray="5 6"
                  stroke-linecap="round"
                />
              </svg>
            </div>
            <p class="steps__idx">{{ card.num }}</p>
            <h3>{{ card.title }}</h3>
            <p>{{ card.text }}</p>
          </li>
        </ol>
        <div class="steps__cta">
          <RouterLink class="btn btn--primary btn--lg" to="/register">开始使用 WeaveCompute</RouterLink>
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
  margin-bottom: 28px;
  max-width: 40rem;
}

.sec-head--center {
  margin-left: auto;
  margin-right: auto;
  text-align: center;
}

.sec-head h2 {
  margin: 0 0 10px;
  font-family: var(--zs-font-display);
  font-size: clamp(1.55rem, 2.6vw, 2.05rem);
  letter-spacing: -0.03em;
  color: var(--zs-deep);
  font-weight: 700;
}

.sec-head p {
  margin: 0;
  color: var(--zs-text-muted);
  line-height: 1.65;
  font-size: 1.02rem;
}

.hero {
  position: relative;
  min-height: calc(100vh - var(--zs-nav-h) - 28px);
  display: grid;
  align-items: center;
  overflow: hidden;
  background: linear-gradient(180deg, #f8fbff 0%, var(--zs-bg) 85%);
}

.hero__media {
  position: absolute;
  inset: -8% 0 -12%;
  will-change: transform;
  pointer-events: none;
}

.hero__img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: 72% center;
  will-change: opacity, object-position;
}

.home:not(.is-ready) .hero__img {
  opacity: 0.28 !important;
}

.hero__veil {
  position: absolute;
  inset: 0;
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
  transition: opacity 0.28s ease, transform 0.28s ease;
}

.hero__brand span {
  font-family: var(--zs-font-display);
  font-size: clamp(1.15rem, 2vw, 1.4rem);
  font-weight: 700;
  letter-spacing: -0.035em;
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
  transition: opacity 0.28s ease 0.03s, transform 0.28s ease 0.03s;
}

.lead {
  margin: 16px 0 0;
  max-width: 34em;
  font-size: 1.08rem;
  line-height: 1.65;
  color: var(--zs-text-muted);
  opacity: 0;
  transform: translateY(14px);
  transition: opacity 0.28s ease 0.05s, transform 0.28s ease 0.05s;
}

.cta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 24px;
  opacity: 0;
  transform: translateY(14px);
  transition: opacity 0.28s ease 0.07s, transform 0.28s ease 0.07s;
}

.hero__note {
  margin: 14px 0 0;
  color: var(--zs-accent-mid);
  font-weight: 600;
  opacity: 0;
  transform: translateY(14px);
  transition: opacity 0.28s ease 0.09s, transform 0.28s ease 0.09s;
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
  border-radius: 8px;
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

.home {
  background: var(--zs-bg);
}

.band,
.strip,
.features,
.picks,
.dual,
.rooms,
.story,
.voices,
.steps {
  padding: 56px 0;
  background: transparent;
}

.band__frame {
  position: relative;
  border-radius: 12px;
  overflow: hidden;
  border: 1px solid var(--zs-border);
  min-height: 260px;
  background: #0b2a52;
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

.strip__row {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0;
  border: 1px solid var(--zs-border);
  border-radius: 12px;
  overflow: hidden;
  background: #fff;
}

.price {
  padding: 22px 22px 20px;
  border-right: 1px solid var(--zs-border);
}

.price:last-child {
  border-right: 0;
}

.price__name {
  display: block;
  color: var(--zs-text-muted);
  margin-bottom: 8px;
  font-size: 0.95rem;
  font-weight: 500;
}

.price__val {
  display: block;
  font-family: var(--zs-font-display);
  font-size: 1.55rem;
  font-weight: 700;
  color: var(--zs-deep);
  letter-spacing: -0.02em;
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
  font-size: 0.9rem;
  line-height: 1.45;
}

.feat-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 28px 20px;
}

.feat {
  text-align: center;
  padding: 8px 6px;
}

.feat__icon {
  width: 56px;
  height: 56px;
  margin: 0 auto 16px;
  display: grid;
  place-items: center;
  color: var(--zs-accent-mid);
}

.feat__icon svg {
  width: 44px;
  height: 44px;
}

.feat h3 {
  margin: 0 0 8px;
  font-family: var(--zs-font-display);
  font-size: 1.12rem;
  color: var(--zs-deep);
}

.feat p {
  margin: 0 auto;
  max-width: 16rem;
  color: var(--zs-text-muted);
  line-height: 1.6;
  font-size: 0.95rem;
}

.picks__head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 28px;
}

.picks__kicker {
  margin: 0 0 8px;
  color: var(--zs-accent);
  font-size: 0.92rem;
  font-weight: 600;
  letter-spacing: 0.01em;
}

.picks__head h2 {
  margin: 0;
  font-family: var(--zs-font-display);
  font-size: clamp(1.55rem, 2.6vw, 2.05rem);
  letter-spacing: -0.03em;
  color: var(--zs-deep);
  font-weight: 700;
}

.picks__tabs {
  display: inline-flex;
  gap: 22px;
  flex-shrink: 0;
}

.picks__tab {
  position: relative;
  padding: 6px 2px 10px;
  border: 0;
  background: transparent;
  color: var(--zs-text-muted);
  font-size: 1rem;
  font-weight: 500;
  cursor: pointer;
}

.picks__tab.is-active {
  color: var(--zs-deep);
  font-weight: 700;
}

.picks__tab.is-active::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 2px;
  background: var(--zs-deep);
}

.picks__compute {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.gpu-card {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 22px 24px 20px;
  border: 1px solid #e8edf4;
  border-radius: 10px;
  background: #fff;
  transition: border-color 0.2s ease, background 0.2s ease;
}

.gpu-card:hover {
  border-color: rgba(26, 91, 184, 0.28);
  background: #fbfcfe;
}

.gpu-card__head h3 {
  margin: 0 0 6px;
  font-family: var(--zs-font-display);
  font-size: 1.22rem;
  letter-spacing: -0.02em;
  color: var(--zs-deep);
}

.gpu-card__head p {
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 0.86rem;
  line-height: 1.45;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.gpu-card__specs {
  margin: 0;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px 20px;
}

.gpu-card__specs > div {
  min-width: 0;
}

.gpu-card__specs dt {
  margin: 0 0 4px;
  color: var(--zs-text-muted);
  font-size: 0.8rem;
}

.gpu-card__specs dd {
  margin: 0;
  color: var(--zs-text);
  font-size: 0.92rem;
  line-height: 1.45;
  word-break: break-word;
}

.gpu-card__specs dd span {
  display: block;
  margin-top: 2px;
  color: var(--zs-text-muted);
  font-size: 0.78rem;
}

.gpu-card__foot {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  padding-top: 4px;
  border-top: 1px solid #f0f3f8;
}

.gpu-card__price {
  color: var(--zs-accent-mid);
  font-family: var(--zs-font-display);
  font-size: 1.2rem;
  font-weight: 700;
}

.gpu-card__price small {
  margin-left: 2px;
  font-size: 0.82rem;
  font-weight: 500;
  color: var(--zs-text-muted);
}

.gpu-card__go {
  color: var(--zs-text-muted);
  font-size: 0.88rem;
}

.picks__models {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.model-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 18px 18px 16px;
  border: 1px solid #e8edf4;
  border-radius: 10px;
  background: #fff;
  transition: border-color 0.2s ease, background 0.2s ease;
}

.model-card:hover {
  border-color: rgba(26, 91, 184, 0.28);
  background: #fbfcfe;
}

.model-card__head {
  display: grid;
  grid-template-columns: auto 1fr auto;
  gap: 10px;
  align-items: center;
}

.model-card__mark {
  width: 36px;
  height: 36px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  color: #fff;
  font-family: var(--zs-font-display);
  font-size: 0.95rem;
  font-weight: 700;
}

.model-card__head h3 {
  margin: 0;
  font-size: 1.02rem;
  color: var(--zs-deep);
  font-weight: 700;
}

.model-card__head p {
  margin: 2px 0 0;
  color: var(--zs-text-muted);
  font-size: 0.8rem;
}

.model-card__badge {
  padding: 3px 8px;
  border-radius: 4px;
  background: rgba(43, 179, 163, 0.12);
  color: #1f8f82;
  font-size: 0.72rem;
  font-weight: 700;
  white-space: nowrap;
}

.model-card__desc {
  margin: 0;
  color: var(--zs-text-muted);
  font-size: 0.88rem;
  line-height: 1.55;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 2.7em;
}

.model-card__foot {
  margin-top: auto;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 10px;
}

.model-card__rates {
  display: flex;
  gap: 18px;
}

.model-card__rates > div {
  display: grid;
  gap: 2px;
}

.model-card__rates span {
  color: var(--zs-text-muted);
  font-size: 0.75rem;
}

.model-card__rates strong {
  color: #1f8f82;
  font-size: 0.95rem;
  font-weight: 700;
}

.model-card__rates s {
  color: #9aa8ba;
  font-size: 0.78rem;
}

.model-card__go {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: var(--zs-accent-mid);
  background: rgba(59, 130, 246, 0.08);
  flex-shrink: 0;
}

.model-card__go svg {
  width: 16px;
  height: 16px;
}

.picks__more {
  margin-top: 22px;
  text-align: center;
}

.picks__more a {
  color: var(--zs-text-muted);
  font-size: 0.95rem;
  transition: color 0.18s ease;
}

.picks__more a:hover {
  color: var(--zs-accent-mid);
}

.dual__head {
  margin-bottom: 28px;
}

.dual__kicker {
  margin: 0 0 10px;
  display: inline-flex;
  align-items: center;
  gap: 10px;
  color: #3b82f6;
  font-size: 0.95rem;
  font-weight: 600;
}

.dual__kicker::before {
  content: "";
  width: 3px;
  height: 14px;
  border-radius: 2px;
  background: #3b82f6;
}

.dual__head h2 {
  margin: 0;
  font-family: var(--zs-font-display);
  font-size: clamp(1.7rem, 3vw, 2.2rem);
  letter-spacing: -0.03em;
  color: #111827;
  font-weight: 700;
}

.dual__panel {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  background: transparent;
  border: 0;
}

.dual__col {
  padding: 32px 30px 28px;
  border: 1px solid #e8edf4;
  border-radius: 14px;
  color: inherit;
  text-decoration: none;
  background: #fff;
  transition: border-color 0.2s ease, background 0.2s ease;
}

.dual__col:hover {
  border-color: rgba(26, 91, 184, 0.28);
  background: #fbfcfe;
}

.dual__col:hover .dual__go {
  border-color: rgba(59, 130, 246, 0.35);
  color: var(--zs-accent-mid);
}

.dual__top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 18px;
  margin-bottom: 28px;
  min-height: 5.2rem;
}

.dual__top h3 {
  margin: 0 0 10px;
  font-family: var(--zs-font-display);
  font-size: 1.55rem;
  letter-spacing: -0.02em;
  color: #111827;
  font-weight: 700;
}

.dual__top p {
  margin: 0;
  max-width: 22rem;
  color: #6b7280;
  line-height: 1.65;
  font-size: 0.98rem;
}

.dual__go {
  flex-shrink: 0;
  width: 42px;
  height: 42px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #3b82f6;
  border: 1px solid #e2e8f0;
  background: #fff;
  transition: background 0.25s ease, color 0.25s ease, border-color 0.25s ease;
}

.dual__go svg {
  width: 18px;
  height: 18px;
}

.dual__col ul {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 22px;
}

.dual__col li {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 14px;
  align-items: start;
}

.dual__ico {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  color: #3b82f6;
  background: #f3f7ff;
  flex-shrink: 0;
}

.dual__ico svg {
  width: 20px;
  height: 20px;
}

.dual__col strong {
  display: block;
  margin-bottom: 4px;
  color: #111827;
  font-size: 1.02rem;
  font-weight: 700;
}

.dual__col li p {
  margin: 0;
  color: #6b7280;
  font-size: 0.94rem;
  line-height: 1.55;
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
  border-radius: 12px;
  overflow: hidden;
  border: 1px solid var(--zs-border);
  background: #fff;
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
  gap: 24px;
}

.story__grid article {
  text-align: center;
  padding: 8px 10px;
}

.story__icon {
  width: 52px;
  height: 52px;
  margin: 0 auto 14px;
  color: var(--zs-accent-mid);
  display: grid;
  place-items: center;
}

.story__icon svg {
  width: 42px;
  height: 42px;
}

.story__grid h3 {
  margin: 0 0 8px;
  font-family: var(--zs-font-display);
  font-size: 1.15rem;
  color: var(--zs-deep);
}

.story__grid p {
  margin: 0 auto;
  max-width: 18rem;
  color: var(--zs-text-muted);
  line-height: 1.6;
}

.voices {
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
  border-radius: 12px;
  background: #fff;
  border: 1px solid var(--zs-border);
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

.steps__flow {
  margin: 0;
  padding: 8px 0 0;
  list-style: none;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.steps__flow li {
  text-align: center;
  position: relative;
  padding: 0 12px;
}

.steps__node {
  position: relative;
  display: flex;
  justify-content: center;
  margin-bottom: 16px;
  min-height: 72px;
}

.steps__ring {
  width: 72px;
  height: 72px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: var(--zs-accent-mid);
  background: #fff;
  border: 1px solid rgba(26, 91, 184, 0.2);
  box-shadow: 0 10px 24px rgba(11, 42, 82, 0.06);
  position: relative;
  z-index: 1;
}

.steps__ring svg {
  width: 28px;
  height: 28px;
}

.steps__curve {
  position: absolute;
  top: 50%;
  left: calc(50% + 38px);
  width: calc(100% - 4px);
  height: 48px;
  color: rgba(90, 107, 130, 0.45);
  transform: translateY(-50%);
  z-index: 0;
  overflow: visible;
  pointer-events: none;
}

.steps__idx {
  margin: 0 0 6px;
  font-family: var(--zs-font-mono);
  font-size: 0.85rem;
  color: var(--zs-accent-mid);
  letter-spacing: 0.06em;
}

.steps__flow h3 {
  margin: 0 0 8px;
  font-family: var(--zs-font-display);
  font-size: 1.18rem;
  color: var(--zs-deep);
}

.steps__flow p:not(.steps__idx) {
  margin: 0 auto;
  max-width: 16rem;
  color: var(--zs-text-muted);
  line-height: 1.55;
  font-size: 0.95rem;
}

.steps__cta {
  margin-top: 36px;
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 12px;
}

.reveal {
  opacity: 0;
  transform: translateY(10px);
  transition: opacity 0.3s ease, transform 0.3s ease;
}

.reveal.is-in {
  opacity: 1;
  transform: none;
}

@media (max-width: 960px) {
  .strip__row,
  .feat-row,
  .picks__compute,
  .picks__models,
  .dual__panel,
  .story__grid,
  .steps__flow {
    grid-template-columns: 1fr;
  }

  .picks__head {
    flex-direction: column;
    align-items: flex-start;
  }

  .gpu-card__specs {
    grid-template-columns: 1fr;
  }

  .dual__col {
    padding: 28px 24px;
  }

  .price {
    border-right: 0;
    border-bottom: 1px solid var(--zs-border);
  }

  .price:last-child {
    border-bottom: 0;
  }

  .steps__curve {
    display: none;
  }

  .rooms__track {
    grid-auto-columns: minmax(240px, 80%);
  }
}

@media (prefers-reduced-motion: reduce) {
  .hero__media,
  .hero__veil,
  .hero__img {
    transition: none !important;
    transform: none !important;
  }

  .reveal,
  .hero__brand,
  .hero__content h1,
  .lead,
  .cta,
  .hero__note,
  .hero__img {
    transition: none !important;
    animation: none !important;
    opacity: 1 !important;
    transform: none !important;
  }
}
</style>
