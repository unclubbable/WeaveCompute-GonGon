<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight, Menu, Sparkles, X } from 'lucide-vue-next'
import BrandLogo from '../components/BrandLogo.vue'
import { clearSession, getUser, isLoggedIn } from '../api/auth.js'

const route = useRoute()
const router = useRouter()
const scrolled = ref(false)
const mobileOpen = ref(false)
const bannerVisible = ref(true)
const noticeIdx = ref(0)
const loggedIn = ref(isLoggedIn())
const user = ref(getUser())
let noticeTimer = 0

const appShell = computed(() => Boolean(route.meta.appShell))

function refreshAuth() {
  loggedIn.value = isLoggedIn()
  user.value = getUser()
}

function logout() {
  clearSession()
  refreshAuth()
  if (route.meta.requiresAuth) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
  }
}

const notices = [
  {
    text: 'GPU 算力市场全新开放 · RTX 5090 / H100 按小时弹性租用，即开即用',
    to: '/compute',
  },
  {
    text: '新用户注册即赠 ¥6.00 体验金 · 一个 Key 畅享百余款主流大模型 API',
    to: '/register',
  },
]

const currentNotice = computed(() => notices[noticeIdx.value % notices.length])

const navLinks = [
  { label: '算力市场', to: '/compute' },
  { label: '模型广场', to: '/plaza' },
  { label: '模型体验', to: '/chat' },
  { label: 'Weave Agent', to: '/#agent', badge: 'Soon' },
  { label: '控制台', to: '/console' },
  { label: '文档', to: '/docs' },
]

function onScroll() {
  scrolled.value = window.scrollY > 12
}

function onKeydown(e) {
  if (e.key === 'Escape') {
    mobileOpen.value = false
  }
}

watch(
  () => route.fullPath,
  () => {
    mobileOpen.value = false
  }
)

onMounted(() => {
  onScroll()
  refreshAuth()
  window.addEventListener('scroll', onScroll, { passive: true })
  window.addEventListener('keydown', onKeydown)
  window.addEventListener('zs-auth-changed', refreshAuth)
  noticeTimer = window.setInterval(() => {
    noticeIdx.value = (noticeIdx.value + 1) % notices.length
  }, 4600)
})

onUnmounted(() => {
  window.removeEventListener('scroll', onScroll)
  window.removeEventListener('keydown', onKeydown)
  window.removeEventListener('zs-auth-changed', refreshAuth)
  window.clearInterval(noticeTimer)
})
</script>

<template>
  <div class="site" :class="{ 'site--app': appShell }">
    <div v-if="bannerVisible && !appShell" class="promo-bar">
      <div class="promo-bar__track">
        <Transition name="promo-swap" mode="out-in">
          <RouterLink :key="noticeIdx" class="promo-bar__link" :to="currentNotice.to">
            <Sparkles :size="13" class="promo-bar__ico" aria-hidden="true" />
            <span>{{ currentNotice.text }}</span>
            <ArrowRight :size="13" class="promo-bar__arrow" aria-hidden="true" />
          </RouterLink>
        </Transition>
      </div>
      <button
        type="button"
        class="promo-bar__close"
        aria-label="关闭顶部公告"
        @click="bannerVisible = false"
      >
        <X :size="14" />
      </button>
    </div>

    <header class="nav" :class="{ 'is-scrolled': scrolled, 'is-open': mobileOpen }">
      <div class="nav__inner">
        <RouterLink class="brand" to="/" aria-label="WeaveCompute Home">
          <BrandLogo :size="26" />
        </RouterLink>

        <nav class="nav__links" aria-label="主导航">
          <RouterLink
            v-for="item in navLinks"
            :key="item.to"
            class="nav__item"
            :to="item.to"
          >
            <span>{{ item.label }}</span>
            <span v-if="item.badge" class="nav__badge">{{ item.badge }}</span>
          </RouterLink>
        </nav>

        <div class="nav__actions">
          <template v-if="loggedIn">
            <span class="nav__user">{{ user?.nickname || user?.phone || '已登录' }}</span>
            <button type="button" class="nav__login" @click="logout">退出</button>
          </template>
          <template v-else>
            <RouterLink class="nav__login" to="/login">登录</RouterLink>
            <RouterLink class="nav__cta" to="/register">免费注册</RouterLink>
          </template>
        </div>

        <button
          type="button"
          class="nav__toggle"
          :aria-expanded="mobileOpen"
          aria-controls="mobile-nav"
          aria-label="切换导航菜单"
          @click="mobileOpen = !mobileOpen"
        >
          <X v-if="mobileOpen" :size="20" :stroke-width="2" />
          <Menu v-else :size="20" :stroke-width="2" />
        </button>
      </div>

      <div v-show="mobileOpen" id="mobile-nav" class="mobile-drawer">
        <nav class="mobile-drawer__links" aria-label="移动端导航">
          <RouterLink
            v-for="item in navLinks"
            :key="item.to"
            class="mobile-drawer__item"
            :to="item.to"
          >
            <span>{{ item.label }}</span>
            <span v-if="item.badge" class="nav__badge">{{ item.badge }}</span>
          </RouterLink>
        </nav>
        <div class="mobile-drawer__actions">
          <template v-if="loggedIn">
            <button type="button" class="mobile-drawer__btn mobile-drawer__btn--ghost" @click="logout">
              退出登录
            </button>
          </template>
          <template v-else>
            <RouterLink class="mobile-drawer__btn mobile-drawer__btn--ghost" to="/login">登录</RouterLink>
            <RouterLink class="mobile-drawer__btn mobile-drawer__btn--primary" to="/register">
              免费注册领 ¥6
            </RouterLink>
          </template>
        </div>
      </div>
    </header>

    <main>
      <RouterView />
    </main>

    <footer v-if="!appShell" class="footer">
      <div class="footer__inner">
        <div class="footer__brand-col">
          <RouterLink class="footer__brand-row" to="/">
            <BrandLogo :size="26" variant="dark" />
          </RouterLink>
          <p class="footer__summary">
            统一 AI 模型网关与弹性 GPU 算力云平台。一个 Key 接入全球主流模型，按需调度多城算力集群。
          </p>
        </div>

        <div class="footer__cols">
          <div class="footer__group">
            <h3>核心产品</h3>
            <RouterLink to="/compute">GPU 算力市场</RouterLink>
            <RouterLink to="/plaza">AI 模型广场</RouterLink>
            <RouterLink to="/chat">网页模型体验</RouterLink>
            <RouterLink to="/#agent">Weave Agent（即将发布）</RouterLink>
          </div>
          <div class="footer__group">
            <h3>开发者中心</h3>
            <RouterLink to="/console">控制台总览</RouterLink>
            <RouterLink to="/docs">API 接入文档</RouterLink>
            <RouterLink to="/register">领取 ¥6.00 体验金</RouterLink>
          </div>
        </div>
      </div>

      <div class="footer__bottom">
        <div class="footer__bottom-inner">
          <span>© {{ new Date().getFullYear() }} WeaveCompute · All Rights Reserved</span>
          <span>Elastic GPU Cloud & Unified Model Gateway</span>
        </div>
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

/* 问答等 app 壳：整页锁在视口内，避免长消息把底部输入栏撑出屏幕 */
.site--app {
  height: 100vh;
  height: 100dvh;
  max-height: 100vh;
  max-height: 100dvh;
  overflow: hidden;
}

.site--app main {
  flex: 1 1 auto;
  min-height: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.site--app :deep(.wb-chat) {
  flex: 1 1 auto;
  min-height: 0;
  height: auto;
  max-height: 100%;
}

.nav__user {
  font-size: 0.84rem;
  font-weight: 650;
  color: var(--zs-text-secondary);
  max-width: 8rem;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

main {
  flex: 1;
}

.promo-bar {
  position: relative;
  z-index: 60;
  height: 34px;
  padding: 0 40px;
  background: linear-gradient(90deg, #091326 0%, #11244d 50%, #091326 100%);
  color: #e2e8f0;
  display: flex;
  align-items: center;
  justify-content: center;
  border-bottom: 1px solid rgba(96, 165, 250, 0.18);
}

.promo-bar__track {
  width: 100%;
  max-width: 960px;
  display: flex;
  justify-content: center;
  overflow: hidden;
}

.promo-bar__link {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 0.78rem;
  font-weight: 500;
  white-space: nowrap;
  transition: color 0.15s ease;
}

.promo-bar__link:hover {
  color: #ffffff;
}

.promo-bar__ico {
  color: #38bdf8;
  flex-shrink: 0;
}

.promo-bar__arrow {
  color: #93c5fd;
  transition: transform 0.2s ease;
}

.promo-bar__link:hover .promo-bar__arrow {
  transform: translateX(3px);
}

.promo-bar__close {
  position: absolute;
  right: 12px;
  top: 50%;
  transform: translateY(-50%);
  width: 24px;
  height: 24px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: rgba(226, 232, 240, 0.65);
  display: grid;
  place-items: center;
  cursor: pointer;
}

.promo-bar__close:hover {
  background: rgba(255, 255, 255, 0.1);
  color: #ffffff;
}

.promo-swap-enter-active,
.promo-swap-leave-active {
  transition: opacity 0.28s ease, transform 0.28s ease;
}

.promo-swap-enter-from {
  opacity: 0;
  transform: translateY(-6px);
}

.promo-swap-leave-to {
  opacity: 0;
  transform: translateY(6px);
}

.nav {
  position: sticky;
  top: 0;
  z-index: 50;
  background: rgba(255, 255, 255, 0.85);
  border-bottom: 1px solid rgba(15, 23, 42, 0.06);
  backdrop-filter: blur(16px);
  transition: background 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
}

.nav.is-scrolled,
.nav.is-open {
  background: rgba(255, 255, 255, 0.96);
  border-bottom-color: var(--zs-border);
  box-shadow: 0 4px 20px rgba(9, 19, 38, 0.04);
}

.nav__inner {
  max-width: var(--zs-max);
  margin: 0 auto;
  height: var(--zs-nav-h);
  padding: 0 28px;
  display: flex;
  align-items: center;
  gap: 28px;
}

.brand {
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
}

.nav__links {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  flex: 1;
  min-width: 0;
}

.nav__item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 36px;
  padding: 0 12px;
  border-radius: 8px;
  color: var(--zs-text-secondary);
  font-size: 0.9rem;
  font-weight: 600;
  transition: color 0.15s ease, background 0.15s ease;
}

.nav__item:hover {
  color: var(--zs-accent);
  background: rgba(37, 99, 235, 0.06);
}

.nav__item.router-link-active {
  color: var(--zs-accent);
  background: rgba(37, 99, 235, 0.09);
}

.nav__badge {
  padding: 1px 6px;
  border-radius: 99px;
  background: var(--zs-accent-ice);
  color: var(--zs-accent-mid);
  font-size: 0.75rem;
  font-weight: 700;
  letter-spacing: 0.02em;
}

.nav__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.nav__login {
  appearance: none;
  background: transparent;
  border: 0;
  font: inherit;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 36px;
  padding: 0 14px;
  border-radius: 8px;
  color: var(--zs-text-secondary);
  font-size: 0.9rem;
  font-weight: 600;
  transition: color 0.15s ease, background 0.15s ease;
}

.nav__login:hover {
  color: var(--zs-text);
  background: rgba(9, 19, 38, 0.05);
}

.nav__cta {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 38px;
  padding: 0 18px;
  border-radius: 9px;
  background: var(--zs-deep);
  color: #ffffff;
  font-size: 0.88rem;
  font-weight: 600;
  transition: background 0.16s ease, transform 0.16s ease, box-shadow 0.16s ease;
}

.nav__cta:hover {
  background: var(--zs-accent);
  transform: translateY(-1px);
  box-shadow: 0 6px 18px rgba(37, 99, 235, 0.25);
}

.nav__toggle {
  display: none;
  margin-left: auto;
  width: 38px;
  height: 38px;
  border-radius: 9px;
  border: 1px solid var(--zs-border);
  background: var(--zs-surface);
  color: var(--zs-deep);
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.mobile-drawer {
  display: none;
  padding: 12px 20px 20px;
  border-top: 1px solid var(--zs-border);
  background: var(--zs-surface);
}

.mobile-drawer__links {
  display: grid;
  gap: 4px;
}

.mobile-drawer__item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 42px;
  padding: 0 12px;
  border-radius: 8px;
  color: var(--zs-text);
  font-size: 0.95rem;
  font-weight: 600;
}

.mobile-drawer__item:hover,
.mobile-drawer__item.router-link-active {
  background: var(--zs-bg-soft);
  color: var(--zs-accent);
}

.mobile-drawer__actions {
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px solid var(--zs-border);
  display: grid;
  grid-template-columns: 1fr 2fr;
  gap: 10px;
}

.mobile-drawer__btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 40px;
  border-radius: 9px;
  font-size: 0.9rem;
  font-weight: 600;
}

.mobile-drawer__btn--ghost {
  border: 1px solid var(--zs-border-strong);
  color: var(--zs-deep);
}

.mobile-drawer__btn--primary {
  background: var(--zs-accent);
  color: #ffffff;
}

.footer {
  background: var(--zs-deep);
  color: #dbeafe;
}

.footer__inner {
  max-width: var(--zs-max);
  margin: 0 auto;
  padding: 52px 28px 38px;
  display: grid;
  grid-template-columns: 1.35fr 1fr;
  gap: 40px;
}

.footer__brand-row {
  display: inline-flex;
  align-items: center;
}

.footer__summary {
  margin: 16px 0 0;
  max-width: 24rem;
  font-size: 0.9rem;
  line-height: 1.65;
  color: rgba(219, 234, 254, 0.72);
}

.footer__cols {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 24px;
}

.footer__group {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.footer__group h3 {
  margin: 0 0 4px;
  font-size: 0.85rem;
  font-weight: 700;
  color: #ffffff;
}

.footer__group a {
  font-size: 0.88rem;
  color: rgba(219, 234, 254, 0.74);
  transition: color 0.15s ease;
}

.footer__group a:hover {
  color: #ffffff;
}

.footer__bottom {
  border-top: 1px solid rgba(219, 234, 254, 0.12);
}

.footer__bottom-inner {
  max-width: var(--zs-max);
  margin: 0 auto;
  padding: 18px 28px;
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 10px;
  font-size: 0.8rem;
  color: rgba(219, 234, 254, 0.58);
}

@media (max-width: 960px) {
  .promo-bar {
    padding: 0 36px 0 14px;
  }

  .promo-bar__link span {
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .nav__inner {
    padding: 0 20px;
  }

  .nav__links,
  .nav__actions {
    display: none;
  }

  .nav__toggle {
    display: inline-flex;
  }

  .mobile-drawer {
    display: block;
  }

  .footer__inner {
    grid-template-columns: 1fr;
    padding: 38px 20px 30px;
    gap: 28px;
  }

  .footer__bottom-inner {
    padding: 16px 20px;
  }
}
</style>
