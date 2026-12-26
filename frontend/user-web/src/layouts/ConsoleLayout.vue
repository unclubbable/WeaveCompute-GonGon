<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Activity,
  ChevronRight,
  Globe,
  KeyRound,
  LayoutDashboard,
  LogOut,
  Menu,
  Server,
  ShoppingBag,
  UserRound,
  Wallet,
  X,
} from 'lucide-vue-next'
import BrandLogo from '../components/BrandLogo.vue'
import { clearSession, getUser, isLoggedIn } from '../api/auth.js'
import { fetchWallet } from '../api/bill.js'
import { formatCents } from '../utils/money.js'
import { avatarLetter, displayNameOf } from '../views/console/console-agg.js'
import { lockBodyScroll, unlockBodyScroll } from '../views/console/drawer-scroll-lock.js'
import '../views/console/ui.css'

const route = useRoute()
const router = useRouter()
const user = ref(getUser())
const mobileOpen = ref(false)
const wallet = ref(null)
const menuButton = ref(null)
const sideCloseButton = ref(null)
let walletSeq = 0
let navLocked = false

const navGroups = [
  {
    label: '工作台',
    items: [{ label: '总览', to: '/console', icon: LayoutDashboard, section: '总览' }],
  },
  {
    label: '账户',
    items: [
      { label: '用量与账单', to: '/account/usage', icon: Activity, section: '用量与账单' },
      { label: '我的 Key', to: '/account/key', icon: KeyRound, section: '我的 Key' },
      { label: '个人资料', to: '/account/profile', icon: UserRound, section: '个人资料' },
    ],
  },
  {
    label: '算力',
    soon: true,
    items: [
      { label: '我的实例', to: '/compute/instances', icon: Server, section: '算力' },
      { label: '我的订单', to: '/compute/orders', icon: ShoppingBag, section: '算力' },
    ],
  },
]

const sectionLabel = computed(() => {
  const path = route.path || ''
  if (path.startsWith('/account/usage')) return '用量与账单'
  if (path.startsWith('/account/key')) return '我的 Key'
  if (path.startsWith('/account/profile')) return '个人资料'
  if (path.startsWith('/compute')) return '算力'
  return '总览'
})

const displayName = computed(() => displayNameOf(user.value))
const avatar = computed(() => avatarLetter(user.value))
const hasBalance = computed(
  () => wallet.value && Number.isFinite(Number(wallet.value.availableCents)),
)
const balanceLabel = computed(() => formatCents(wallet.value?.availableCents))

async function loadWallet() {
  if (!isLoggedIn()) return
  const seq = ++walletSeq
  try {
    const data = await fetchWallet()
    if (seq !== walletSeq) return
    wallet.value = data && Number.isFinite(Number(data.availableCents)) ? data : null
  } catch {
    if (seq === walletSeq) wallet.value = null
  }
}

function refreshAuth() {
  user.value = getUser()
  if (!isLoggedIn()) {
    closeMobile()
    router.replace({ name: 'login', query: { redirect: route.fullPath } })
  }
}

function closeMobile(focusMenu = false) {
  if (!mobileOpen.value) return
  mobileOpen.value = false
  if (focusMenu) nextTick(() => menuButton.value?.focus())
}

async function openMobile() {
  mobileOpen.value = true
  await nextTick()
  sideCloseButton.value?.focus()
}

function toggleMobile() {
  if (mobileOpen.value) closeMobile(true)
  else openMobile()
}

function logout() {
  closeMobile()
  clearSession()
  router.replace({ name: 'login' })
}

function onKeydown(event) {
  if (event.key === 'Escape' && mobileOpen.value) {
    closeMobile(true)
  }
}

function onAuthChanged() {
  refreshAuth()
}

function onWalletChanged() {
  loadWallet()
}

watch(mobileOpen, (open) => {
  if (open && !navLocked) {
    navLocked = true
    lockBodyScroll()
  } else if (!open && navLocked) {
    navLocked = false
    unlockBodyScroll()
  }
})

watch(
  () => route.fullPath,
  () => {
    if (mobileOpen.value) closeMobile()
  },
)

watch(
  () => route.path,
  () => {
    loadWallet()
  },
)

let mobileMedia = null
function onMediaChange(event) {
  if (!event.matches) closeMobile()
}

onMounted(() => {
  refreshAuth()
  loadWallet()
  window.addEventListener('zs-auth-changed', onAuthChanged)
  window.addEventListener('zs-wallet-changed', onWalletChanged)
  window.addEventListener('keydown', onKeydown)
  if (typeof window.matchMedia === 'function') {
    mobileMedia = window.matchMedia('(max-width: 900px)')
    if (mobileMedia.addEventListener) mobileMedia.addEventListener('change', onMediaChange)
  }
})

onBeforeUnmount(() => {
  walletSeq += 1
  window.removeEventListener('zs-auth-changed', onAuthChanged)
  window.removeEventListener('zs-wallet-changed', onWalletChanged)
  window.removeEventListener('keydown', onKeydown)
  if (mobileMedia?.removeEventListener) mobileMedia.removeEventListener('change', onMediaChange)
  if (navLocked) {
    navLocked = false
    unlockBodyScroll()
  }
})
</script>

<template>
  <div class="console uc-shell" :class="{ 'is-nav-open': mobileOpen }">
    <aside id="console-nav" class="side" aria-label="控制台导航">
      <div class="side__top">
        <RouterLink class="side__brand" to="/" aria-label="织算官网">
          <BrandLogo :size="26" />
        </RouterLink>
        <button
          ref="sideCloseButton"
          type="button"
          class="side__close"
          aria-label="关闭导航"
          @click="closeMobile(true)"
        >
          <X :size="18" :stroke-width="1.9" aria-hidden="true" />
        </button>
      </div>

      <p class="side__kicker">个人工作台</p>

      <nav class="side__nav" aria-label="控制台页面">
        <section v-for="group in navGroups" :key="group.label" class="side__group">
          <div class="side__group-label">
            <span>{{ group.label }}</span>
            <span v-if="group.soon" class="side__soon">Soon</span>
            <span class="side__rule" aria-hidden="true" />
          </div>
          <RouterLink
            v-for="item in group.items"
            :key="item.to"
            :to="item.to"
            class="side__link"
            active-class="is-active"
            @click="closeMobile()"
          >
            <component :is="item.icon" :size="17" :stroke-width="1.8" aria-hidden="true" />
            <span>{{ item.label }}</span>
          </RouterLink>
        </section>
      </nav>

      <div class="side__foot">
        <RouterLink class="side__home" to="/" @click="closeMobile()">
          <Globe :size="15" :stroke-width="1.8" aria-hidden="true" />
          <span>返回官网</span>
        </RouterLink>
        <span class="side__foot-note">统一余额</span>
      </div>
    </aside>

    <button
      v-if="mobileOpen"
      type="button"
      class="nav-scrim"
      aria-label="关闭导航"
      tabindex="-1"
      @click="closeMobile(true)"
    />

    <div class="main">
      <header class="top">
        <button
          ref="menuButton"
          type="button"
          class="top__menu uc-btn uc-btn--ghost uc-btn--icon uc-btn--sm"
          aria-label="打开导航"
          aria-controls="console-nav"
          :aria-expanded="mobileOpen"
          @click="toggleMobile"
        >
          <X v-if="mobileOpen" :size="18" :stroke-width="1.9" aria-hidden="true" />
          <Menu v-else :size="18" :stroke-width="1.9" aria-hidden="true" />
        </button>

        <div class="top__lead">
          <RouterLink class="top__crumb" to="/console" aria-label="个人工作台总览">
            <span class="top__crumb-root">个人工作台</span>
            <ChevronRight :size="13" :stroke-width="2" class="top__crumb-sep" aria-hidden="true" />
            <strong>{{ sectionLabel }}</strong>
          </RouterLink>
          <RouterLink class="top__mobile-brand" to="/console" aria-label="控制台总览">
            <BrandLogo :size="22" :show-text="false" />
            <span class="top__mobile-brand-text">控制台</span>
          </RouterLink>
        </div>

        <RouterLink
          v-if="hasBalance"
          class="top__balance"
          :to="{ path: '/account/usage', query: { tab: 'ledger' } }"
          :aria-label="`可用余额 ${balanceLabel}，查看账户流水`"
          :title="`可用余额 ${balanceLabel}`"
          @click="closeMobile()"
        >
          <Wallet :size="15" :stroke-width="1.9" aria-hidden="true" />
          <span class="top__balance-label">可用余额</span>
          <strong class="top__balance-value tabular">{{ balanceLabel }}</strong>
        </RouterLink>

        <RouterLink
          class="top__user"
          to="/account/profile"
          :title="`当前用户：${displayName}`"
          :aria-label="`当前用户 ${displayName}，查看个人资料`"
          @click="closeMobile()"
        >
          <span class="top__avatar" aria-hidden="true">{{ avatar }}</span>
          <span class="top__user-name">{{ displayName }}</span>
        </RouterLink>

        <button
          type="button"
          class="top__logout uc-btn uc-btn--subtle uc-btn--sm"
          aria-label="退出登录"
          title="退出登录"
          @click="logout"
        >
          <LogOut :size="15" :stroke-width="1.9" aria-hidden="true" />
          <span>退出</span>
        </button>
      </header>

      <main class="body">
        <RouterView />
      </main>
    </div>
  </div>
</template>

<style scoped>
.console {
  --side-w: 244px;
  position: relative;
  display: grid;
  grid-template-columns: var(--side-w) minmax(0, 1fr);
  align-items: start;
  min-height: 100vh;
  min-height: 100dvh;
  background: #f5f9fe;
  color: var(--uc-text);
}

/* ---------------- Sidebar ---------------- */
.side {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  flex-direction: column;
  width: 100%;
  height: 100vh;
  height: 100dvh;
  padding: 18px 12px 12px;
  overflow: hidden;
  border-right: 1px solid rgba(15, 23, 42, 0.075);
  background:
    radial-gradient(130% 44% at 0% 0%, rgba(219, 234, 254, 0.64), transparent 70%),
    linear-gradient(180deg, #fbfdff 0%, #f8fbff 100%);
}

.side__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 2px 8px 0;
}

.side__brand {
  display: inline-flex;
  align-items: center;
  min-width: 0;
  padding: 4px 2px;
  border-radius: 8px;
}

.side__kicker {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 15px 10px 9px;
  color: #1c3b64;
  font-size: 12.5px;
  font-weight: 700;
  letter-spacing: 0.035em;
  line-height: 1.4;
}

.side__kicker::before {
  content: '';
  flex: none;
  width: 7px;
  height: 7px;
  border-radius: 2px;
  background: linear-gradient(135deg, #5ea3ff, #2563eb);
  transform: rotate(45deg);
}

.side__nav {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 2px 2px 12px;
  scrollbar-width: thin;
}

.side__group + .side__group {
  margin-top: 17px;
}

.side__group-label {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 0 10px;
  margin-bottom: 5px;
  color: #516987;
  font-size: 11.5px;
  font-weight: 650;
  letter-spacing: 0.03em;
  line-height: 1.5;
}

.side__rule {
  flex: 1;
  height: 1px;
  background: rgba(15, 23, 42, 0.06);
}

.side__soon {
  padding: 2px 6px;
  border-radius: 999px;
  background: #e6f0fe;
  color: #42679b;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.06em;
  line-height: 1.35;
  text-transform: uppercase;
}

.side__link {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 3px;
  padding: 10px 11px;
  border: 1px solid transparent;
  border-radius: 11px;
  color: #3e5878;
  font-size: 13.5px;
  font-weight: 650;
  line-height: 1.4;
  text-decoration: none;
  transition: background 0.16s ease, border-color 0.16s ease, color 0.16s ease;
}

.side__link svg {
  flex: none;
  color: #617c9e;
  transition: color 0.16s ease;
}

.side__link:hover {
  border-color: rgba(15, 23, 42, 0.06);
  background: rgba(255, 255, 255, 0.86);
  color: #173456;
}

.side__link.is-active {
  border-color: rgba(37, 99, 235, 0.14);
  background: #eaf3ff;
  color: #0a2a5b;
}

.side__link.is-active svg {
  color: #2563eb;
}

.side__link.is-active::before {
  content: '';
  position: absolute;
  top: 11px;
  bottom: 11px;
  left: -1px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: #2563eb;
}

.side__foot {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 9px 4px 2px;
  border-top: 1px solid rgba(15, 23, 42, 0.06);
}

.side__home {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 8px 8px;
  border-radius: 9px;
  color: #536b86;
  font-size: 12.5px;
  font-weight: 650;
  text-decoration: none;
  transition: background 0.16s ease, color 0.16s ease;
}

.side__home:hover {
  background: rgba(255, 255, 255, 0.86);
  color: #1d4ed8;
}

.side__foot-note {
  padding-right: 6px;
  color: #5f748e;
  font-size: 11px;
  letter-spacing: 0.03em;
  white-space: nowrap;
}

.side__close {
  display: none;
  align-items: center;
  justify-content: center;
  flex: none;
  width: 33px;
  height: 33px;
  padding: 0;
  border: 1px solid transparent;
  border-radius: 10px;
  background: transparent;
  color: #5a7090;
  cursor: pointer;
}

.side__close:hover {
  border-color: rgba(15, 23, 42, 0.08);
  background: #ffffff;
  color: #0b2547;
}

/* ---------------- Main column ---------------- */
.main {
  position: relative;
  min-width: 0;
  min-height: 100vh;
  min-height: 100dvh;
  display: flex;
  flex-direction: column;
  background:
    radial-gradient(800px 460px at 98% -12%, rgba(147, 197, 253, 0.24) 0%, rgba(147, 197, 253, 0) 68%),
    radial-gradient(560px 400px at 2% 102%, rgba(191, 219, 254, 0.2) 0%, rgba(191, 219, 254, 0) 72%),
    linear-gradient(180deg, #f7faff 0%, #f4f8fd 100%);
  isolation: isolate;
}

.main::before {
  content: '';
  position: absolute;
  top: 0;
  right: 0;
  z-index: 0;
  width: min(620px, 70vw);
  height: 290px;
  opacity: 0.34;
  pointer-events: none;
  background-image: repeating-linear-gradient(124deg, rgba(96, 155, 226, 0.15) 0 1px, transparent 1px 15px);
  mask-image: linear-gradient(180deg, #000 0%, transparent 94%);
  -webkit-mask-image: linear-gradient(180deg, #000 0%, transparent 94%);
}

.top {
  position: sticky;
  top: 0;
  z-index: 40;
  flex: none;
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 64px;
  padding: 0 28px;
  border-bottom: 1px solid rgba(15, 23, 42, 0.065);
  background: rgba(248, 251, 255, 0.8);
  backdrop-filter: saturate(150%) blur(12px);
}

.top .top__menu {
  display: none;
}

.top__lead {
  flex: 1;
  min-width: 0;
}

.top__crumb {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  max-width: 100%;
  color: #536b86;
  font-size: 12.5px;
  line-height: 1.4;
  text-decoration: none;
}

.top__crumb-root {
  white-space: nowrap;
}

.top__crumb strong {
  overflow: hidden;
  color: #173456;
  font-weight: 700;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.top__crumb-sep {
  flex: none;
  color: #6b809a;
}

.top__crumb:hover strong {
  color: #1d4ed8;
}

.top__mobile-brand {
  display: none;
  align-items: center;
  gap: 7px;
  min-width: 0;
  color: #173456;
  font-size: 13px;
  font-weight: 750;
  text-decoration: none;
  white-space: nowrap;
}

.top__balance {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex: none;
  height: 34px;
  padding: 0 11px;
  border: 1px solid rgba(15, 23, 42, 0.075);
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.8);
  color: #1e3a5f;
  font-size: 12px;
  line-height: 1;
  text-decoration: none;
  white-space: nowrap;
  transition: border-color 0.16s ease, background 0.16s ease, box-shadow 0.16s ease;
}

.top__balance svg {
  color: #2563eb;
}

.top__balance:hover {
  border-color: rgba(37, 99, 235, 0.24);
  background: #ffffff;
  box-shadow: 0 8px 18px -14px rgba(37, 99, 235, 0.4);
}

.top__balance-label {
  color: #536b86;
  font-weight: 600;
}

.top__balance-value {
  color: #0c2b56;
  font-size: 12.5px;
  font-weight: 700;
}

.top__user {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  flex: none;
  min-width: 0;
  padding: 3px 7px 3px 3px;
  border: 1px solid transparent;
  border-radius: 999px;
  text-decoration: none;
  transition: background 0.16s ease, border-color 0.16s ease;
}

.top__user:hover {
  border-color: rgba(15, 23, 42, 0.07);
  background: #ffffff;
}

.top__avatar {
  display: inline-grid;
  place-items: center;
  flex: none;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: linear-gradient(135deg, #5d9aff 0%, #1e63f1 100%);
  color: #ffffff;
  font-family: var(--zs-font-display);
  font-size: 12px;
  font-weight: 700;
  line-height: 1;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.25), 0 6px 12px -8px rgba(37, 99, 235, 0.75);
}

.top__user-name {
  max-width: 112px;
  overflow: hidden;
  color: #173456;
  font-size: 12.5px;
  font-weight: 650;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.top .top__logout {
  flex: none;
  padding: 0 9px;
  color: #536b86;
}

.top .top__logout:hover {
  color: #b91c1c;
  background: #fef2f2;
}

.body {
  position: relative;
  z-index: 1;
  flex: 1;
  min-width: 0;
  padding: 26px 32px 48px;
}

.nav-scrim {
  display: none;
}

@media (max-width: 1180px) {
  .console {
    --side-w: 224px;
  }

  .body {
    padding: 24px 24px 42px;
  }

  .top {
    padding: 0 22px;
  }
}

@media (max-width: 900px) {
  .console {
    grid-template-columns: minmax(0, 1fr);
  }

  .side {
    position: fixed;
    top: 0;
    bottom: 0;
    left: 0;
    z-index: 70;
    width: min(292px, 86vw);
    height: 100vh;
    height: 100dvh;
    visibility: hidden;
    transform: translateX(-106%);
    transition: transform 0.26s cubic-bezier(0.22, 0.8, 0.24, 1), visibility 0s linear 0.26s;
    box-shadow: 0 24px 70px rgba(9, 19, 38, 0.22);
  }

  .console.is-nav-open .side {
    visibility: visible;
    transform: translateX(0);
    transition: transform 0.26s cubic-bezier(0.22, 0.8, 0.24, 1), visibility 0s linear 0s;
  }

  .side__close {
    display: inline-flex;
  }

  .top {
    padding: 0 16px;
    min-height: 60px;
  }

  .top .top__menu {
    display: inline-flex;
  }

  .top__crumb {
    display: none;
  }

  .top__mobile-brand {
    display: inline-flex;
  }

  .nav-scrim {
    display: block;
    position: fixed;
    inset: 0;
    z-index: 65;
    padding: 0;
    border: 0;
    background: rgba(9, 19, 38, 0.36);
    backdrop-filter: blur(3px);
    cursor: pointer;
  }

  .body {
    padding: 22px 20px 38px;
  }
}

@media (max-width: 640px) {
  .top {
    gap: 6px;
    padding: 0 12px;
    min-height: 58px;
  }

  .top .top__mobile-brand-text {
    display: none;
  }

  .top__balance {
    gap: 5px;
    height: 32px;
    padding: 0 9px;
  }

  .top__balance-label {
    display: none;
  }

  .top__user {
    gap: 5px;
    padding: 2px 4px 2px 2px;
  }

  .top__avatar {
    width: 27px;
    height: 27px;
    font-size: 11.5px;
  }

  .top__user-name {
    max-width: 58px;
    font-size: 12px;
  }

  .top .top__logout {
    width: 32px;
    height: 32px;
    padding: 0;
  }

  .top .top__logout span {
    display: none;
  }

  .body {
    padding: 18px 16px 32px;
  }
}

@media (max-width: 380px) {
  .top {
    gap: 4px;
    padding: 0 9px;
  }

  .top__user-name {
    max-width: 42px;
  }

  .top__balance {
    padding: 0 7px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .side,
  .console.is-nav-open .side {
    transition-duration: 0.01ms;
  }
}
</style>
