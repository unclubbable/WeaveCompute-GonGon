<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import BrandLogo from '../components/BrandLogo.vue'

const scrolled = ref(false)
const openKey = ref('')
const noticeOn = ref(true)
const noticeIdx = ref(0)
let closeTimer = 0
let noticeTimer = 0

const notices = [
  {
    text: 'GPU 算力市场已开放 · 按机型与机房选配，按小时计费',
    to: '/compute',
  },
  {
    text: '新用户注册即赠模型体验金，立刻畅享全球主流大模型!',
    to: '/register',
  },
]

const currentNotice = computed(() => notices[noticeIdx.value % notices.length])

const navMenus = [
  {
    key: 'compute',
    label: '算力市场',
    to: '/compute',
    items: [
      { label: '机型套餐', desc: '按 GPU / 显存选配', to: '/compute' },
      { label: '机房分布', desc: '城市热点与机房状态', to: '/compute' },
      { label: '实例控制', desc: '开通、启停与基础监控', to: '/console' },
    ],
  },
  {
    key: 'plaza',
    label: '模型广场',
    to: '/plaza',
    items: [
      { label: '模型目录', desc: '上架模型与能力说明', to: '/plaza' },
      { label: '价目对比', desc: '官方价与平台价同屏', to: '/plaza' },
      { label: '统一 Key', desc: '一家接入多家上游', to: '/console' },
    ],
  },
  {
    key: 'chat',
    label: '模型问答',
    to: '/chat',
    items: [
      { label: '开始问答', desc: '网页体验流式对话', to: '/chat' },
      { label: '选用模型', desc: '从目录挑选可用模型', to: '/plaza' },
    ],
  },
  {
    key: 'console',
    label: '控制台',
    to: '/console',
    items: [
      { label: '账户余额', desc: '批次余额与流水', to: '/console' },
      { label: 'API Key', desc: '统一调用密钥', to: '/console' },
      { label: '算力订单', desc: '实例与租用记录', to: '/compute' },
    ],
  },
  {
    key: 'docs',
    label: '文档',
    to: '/docs',
    items: [
      { label: 'API 文档', desc: 'OpenAI 兼容接入', to: '/docs' },
      { label: '算力指南', desc: '下单与环境说明', to: '/docs' },
      { label: 'Agent 说明', desc: '客户端即将推出', to: '/docs' },
    ],
  },
]

function onScroll() {
  scrolled.value = window.scrollY > 8
}

function openMenu(key) {
  window.clearTimeout(closeTimer)
  openKey.value = key
}

function scheduleClose() {
  window.clearTimeout(closeTimer)
  closeTimer = window.setTimeout(() => {
    openKey.value = ''
  }, 120)
}

onMounted(() => {
  onScroll()
  window.addEventListener('scroll', onScroll, { passive: true })
  noticeTimer = window.setInterval(() => {
    noticeIdx.value = (noticeIdx.value + 1) % notices.length
  }, 4200)
})

onUnmounted(() => {
  window.removeEventListener('scroll', onScroll)
  window.clearTimeout(closeTimer)
  window.clearInterval(noticeTimer)
})
</script>

<template>
  <div class="site">
    <div v-if="noticeOn" class="notice">
      <div class="notice__viewport">
        <Transition name="notice-slide">
          <RouterLink
            :key="noticeIdx"
            class="notice__link"
            :to="currentNotice.to"
          >
            <span class="notice__dot" aria-hidden="true" />
            {{ currentNotice.text }}
            <span class="notice__go" aria-hidden="true">→</span>
          </RouterLink>
        </Transition>
      </div>
      <button type="button" class="notice__close" aria-label="关闭公告" @click="noticeOn = false">
        ×
      </button>
    </div>

    <header class="nav" :class="{ 'is-scrolled': scrolled }">
      <div class="nav__inner">
        <RouterLink class="brand" to="/" aria-label="WeaveCompute 首页">
          <BrandLogo :size="26" />
          <span class="brand__text">WeaveCompute</span>
        </RouterLink>

        <nav class="nav__links" aria-label="主导航">
          <div
            v-for="menu in navMenus"
            :key="menu.key"
            class="nav__dropdown"
            @mouseenter="openMenu(menu.key)"
            @mouseleave="scheduleClose"
            @focusin="openMenu(menu.key)"
            @focusout="scheduleClose"
          >
            <RouterLink class="nav__item" :to="menu.to" :aria-expanded="openKey === menu.key">
              {{ menu.label }}
              <svg class="nav__chev" viewBox="0 0 12 12" aria-hidden="true">
                <path
                  d="M2.5 4.5L6 8l3.5-3.5"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="1.5"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                />
              </svg>
            </RouterLink>
            <div
              class="nav__menu"
              :class="{ 'is-open': openKey === menu.key }"
              role="menu"
              @mouseenter="openMenu(menu.key)"
              @mouseleave="scheduleClose"
            >
              <RouterLink
                v-for="item in menu.items"
                :key="item.label"
                class="nav__menu-item"
                role="menuitem"
                :to="item.to"
              >
                <strong>{{ item.label }}</strong>
                <span>{{ item.desc }}</span>
              </RouterLink>
            </div>
          </div>
        </nav>

        <div class="nav__actions">
          <RouterLink class="nav__login" to="/login">登录</RouterLink>
          <RouterLink class="nav__cta" to="/register">注册 / 领 6 元</RouterLink>
        </div>
      </div>
    </header>

    <main>
      <RouterView />
    </main>

    <footer class="footer">
      <div class="footer__inner">
        <div class="footer__brand-row">
          <BrandLogo :size="26" :animated="false" />
          <div class="footer__brand">WeaveCompute</div>
        </div>
        <div class="footer__links">
          <RouterLink to="/plaza">模型广场</RouterLink>
          <RouterLink to="/chat">模型问答</RouterLink>
          <RouterLink to="/compute">算力市场</RouterLink>
          <RouterLink to="/console">控制台</RouterLink>
          <RouterLink to="/docs">文档中心</RouterLink>
          <span class="muted">Agent 客户端 · 即将推出</span>
        </div>
        <p class="footer__copy">© {{ new Date().getFullYear() }} WeaveCompute · 模型与算力统一入口</p>
      </div>
    </footer>
  </div>
</template>

<style scoped>
.site {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

main {
  flex: 1;
}

.notice {
  position: relative;
  z-index: 60;
  display: flex;
  align-items: center;
  justify-content: center;
  height: 28px;
  padding: 0 36px;
  background: #0a0a0a;
  color: #f5f5f5;
  overflow: hidden;
}

.notice__viewport {
  position: relative;
  width: min(920px, 100%);
  height: 100%;
  overflow: hidden;
}

.notice__link {
  position: absolute;
  inset: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  padding: 0 12px;
  font-size: 0.78rem;
  font-weight: 500;
  letter-spacing: 0.01em;
  color: inherit;
  white-space: nowrap;
  transition: opacity 0.18s ease;
}

.notice__link:hover {
  opacity: 0.88;
}

/* 从上往下：旧条文滑出下方，新条文从上方落入 */
.notice-slide-enter-active,
.notice-slide-leave-active {
  transition: transform 0.38s cubic-bezier(0.22, 1, 0.36, 1), opacity 0.28s ease;
}

.notice-slide-enter-from {
  transform: translateY(-100%);
  opacity: 0;
}

.notice-slide-enter-to,
.notice-slide-leave-from {
  transform: translateY(0);
  opacity: 1;
}

.notice-slide-leave-to {
  transform: translateY(100%);
  opacity: 0;
}

.notice__dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #fff;
  box-shadow: 0 0 0 2px rgba(255, 255, 255, 0.2);
  flex-shrink: 0;
}

.notice__go {
  opacity: 0.7;
}

.notice__close {
  position: absolute;
  right: 10px;
  top: 50%;
  transform: translateY(-50%);
  width: 22px;
  height: 22px;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: rgba(245, 245, 245, 0.7);
  font-size: 1rem;
  line-height: 1;
  cursor: pointer;
}

.notice__close:hover {
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
}

.nav {
  position: sticky;
  top: 0;
  z-index: 50;
  height: 64px;
  background: rgba(255, 255, 255, 0.92);
  border-bottom: 1px solid transparent;
  backdrop-filter: blur(14px);
  transition: border-color 0.2s ease, box-shadow 0.2s ease, background 0.2s ease;
}

.nav.is-scrolled {
  background: rgba(255, 255, 255, 0.98);
  border-bottom-color: rgba(11, 42, 82, 0.08);
  box-shadow: 0 1px 0 rgba(11, 42, 82, 0.03);
}

.nav__inner {
  max-width: 1200px;
  margin: 0 auto;
  height: 100%;
  padding: 0 28px;
  display: flex;
  align-items: center;
  gap: 28px;
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.brand__text {
  font-family: var(--zs-font-display);
  font-weight: 700;
  font-size: 1.05rem;
  letter-spacing: -0.035em;
  color: var(--zs-deep);
  line-height: 1;
}

.nav__links {
  display: flex;
  align-items: center;
  gap: 2px;
  flex: 1;
  min-width: 0;
  justify-content: flex-start;
}

.nav__dropdown {
  position: relative;
}

.nav__item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-height: 40px;
  padding: 0 12px;
  color: #4b5c73;
  font-size: 0.95rem;
  font-weight: 500;
  letter-spacing: 0.01em;
  transition: color 0.16s ease;
}

.nav__item:hover,
.nav__dropdown:hover .nav__item,
.nav__item.router-link-active {
  color: var(--zs-deep);
}

.nav__item.router-link-active {
  font-weight: 650;
}

.nav__chev {
  width: 10px;
  height: 10px;
  opacity: 0.55;
  transition: transform 0.16s ease, opacity 0.16s ease;
}

.nav__dropdown:hover .nav__chev,
.nav__item[aria-expanded='true'] .nav__chev {
  opacity: 0.9;
  transform: rotate(180deg);
}

.nav__menu {
  position: absolute;
  top: calc(100% - 2px);
  left: 0;
  min-width: 228px;
  padding: 8px;
  border-radius: 12px;
  background: #fff;
  border: 1px solid rgba(11, 42, 82, 0.08);
  box-shadow: 0 16px 40px rgba(11, 42, 82, 0.12);
  opacity: 0;
  visibility: hidden;
  transform: translateY(6px);
  transition: opacity 0.16s ease, transform 0.16s ease, visibility 0.16s ease;
  z-index: 60;
}

.nav__menu.is-open {
  opacity: 1;
  visibility: visible;
  transform: none;
}

.nav__menu-item {
  display: grid;
  gap: 2px;
  padding: 10px 12px;
  border-radius: 8px;
  color: var(--zs-text);
  transition: background 0.14s ease;
}

.nav__menu-item strong {
  font-size: 0.92rem;
  font-weight: 650;
  color: var(--zs-deep);
}

.nav__menu-item span {
  font-size: 0.8rem;
  color: var(--zs-text-muted);
  line-height: 1.4;
}

.nav__menu-item:hover {
  background: rgba(59, 130, 246, 0.06);
}

.nav__actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
  margin-left: auto;
}

.nav__login {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 36px;
  padding: 0 12px;
  color: #4b5c73;
  font-size: 0.94rem;
  font-weight: 500;
  transition: color 0.16s ease;
}

.nav__login:hover {
  color: var(--zs-deep);
}

.nav__cta {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 36px;
  padding: 0 16px;
  border-radius: 8px;
  background: var(--zs-deep);
  color: #fff;
  font-size: 0.9rem;
  font-weight: 650;
  letter-spacing: 0.01em;
  transition: background 0.16s ease;
}

.nav__cta:hover {
  background: #0e3a6e;
}

.footer {
  margin-top: 0;
  background: var(--zs-deep);
  color: #d7e6ff;
}

.footer__inner {
  max-width: 1200px;
  margin: 0 auto;
  padding: 40px 28px 32px;
  display: grid;
  gap: 16px;
}

.footer__brand-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.footer__brand {
  font-family: var(--zs-font-display);
  font-weight: 700;
  font-size: 1.1rem;
  letter-spacing: -0.03em;
  color: #fff;
}

.footer__links {
  display: flex;
  gap: 18px;
  flex-wrap: wrap;
  color: rgba(215, 230, 255, 0.86);
  font-weight: 500;
}

.footer__links a:hover {
  color: #fff;
}

.muted {
  opacity: 0.72;
}

.footer__copy {
  margin: 8px 0 0;
  font-size: 0.88rem;
  opacity: 0.62;
}

@media (max-width: 960px) {
  .nav__links {
    display: none;
  }

  .notice__link {
    font-size: 0.72rem;
    white-space: normal;
    text-align: center;
    line-height: 1.25;
  }
}
</style>
