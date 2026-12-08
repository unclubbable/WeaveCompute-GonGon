<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import BrandLogo from '../components/BrandLogo.vue'

const scrolled = ref(false)
const docsOpen = ref(false)

function onScroll() {
  scrolled.value = window.scrollY > 12
}

onMounted(() => {
  onScroll()
  window.addEventListener('scroll', onScroll, { passive: true })
})

onUnmounted(() => {
  window.removeEventListener('scroll', onScroll)
})
</script>

<template>
  <div class="site">
    <header class="nav" :class="{ 'is-scrolled': scrolled }">
      <div class="nav__inner">
        <RouterLink class="brand" to="/" aria-label="织算首页">
          <BrandLogo :size="28" />
          <span class="brand__text">织算</span>
        </RouterLink>

        <nav class="nav__links" aria-label="主导航">
          <RouterLink class="nav__item" to="/plaza">广场</RouterLink>
          <RouterLink class="nav__item" to="/chat">问答</RouterLink>
          <RouterLink class="nav__item" to="/compute">算力</RouterLink>
          <div
            class="nav__dropdown"
            @mouseenter="docsOpen = true"
            @mouseleave="docsOpen = false"
            @focusin="docsOpen = true"
            @focusout="docsOpen = false"
          >
            <RouterLink class="nav__item" to="/docs">文档</RouterLink>
            <div class="nav__menu" :class="{ 'is-open': docsOpen }" role="menu">
              <RouterLink role="menuitem" to="/docs">API 文档</RouterLink>
              <RouterLink role="menuitem" to="/docs">算力指南</RouterLink>
              <RouterLink role="menuitem" to="/docs">Agent 说明</RouterLink>
            </div>
          </div>
        </nav>

        <div class="nav__actions">
          <RouterLink class="btn btn--ghost" to="/console">控制台</RouterLink>
          <RouterLink class="link-quiet" to="/login">登录</RouterLink>
          <RouterLink class="btn btn--primary" to="/register">注册领 6 元</RouterLink>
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
          <div class="footer__brand">织算</div>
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

.nav {
  position: sticky;
  top: 0;
  z-index: 50;
  height: 76px;
  backdrop-filter: blur(12px);
  background: rgba(245, 248, 252, 0.72);
  border-bottom: 1px solid transparent;
  transition: background 0.28s ease, border-color 0.28s ease, box-shadow 0.28s ease;
}

.nav.is-scrolled {
  background: rgba(255, 255, 255, 0.96);
  border-bottom-color: var(--zs-border);
  box-shadow: 0 8px 24px rgba(11, 42, 82, 0.06);
}

.nav__inner {
  max-width: 1200px;
  margin: 0 auto;
  height: 100%;
  padding: 0 28px;
  display: flex;
  align-items: center;
  gap: 20px;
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
  font-size: 1.4rem;
  letter-spacing: -0.03em;
  color: var(--zs-deep);
}

.nav__links {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: 1;
  min-width: 0;
}

.nav__item {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 48px;
  padding: 0 18px;
  color: var(--zs-text);
  font-size: 1.12rem;
  font-weight: 650;
  letter-spacing: -0.01em;
  border-radius: 10px;
  transition: color 0.18s ease, background 0.18s ease;
}

.nav__item::after {
  content: "";
  position: absolute;
  left: 18px;
  right: 18px;
  bottom: 8px;
  height: 2px;
  border-radius: 2px;
  background: var(--zs-accent);
  transform: scaleX(0);
  transform-origin: left;
  transition: transform 0.2s ease;
}

.nav__item:hover,
.nav__item.router-link-active {
  color: var(--zs-accent-mid);
  background: rgba(59, 130, 246, 0.1);
}

.nav__item:hover::after,
.nav__item.router-link-active::after {
  transform: scaleX(1);
}

.nav__dropdown {
  position: relative;
}

.nav__menu {
  position: absolute;
  top: calc(100% + 4px);
  left: 0;
  min-width: 196px;
  padding: 8px;
  border-radius: 12px;
  background: #fff;
  border: 1px solid var(--zs-border);
  box-shadow: 0 14px 36px rgba(11, 42, 82, 0.12);
  opacity: 0;
  visibility: hidden;
  transform: translateY(6px);
  transition: opacity 0.18s ease, transform 0.18s ease, visibility 0.18s ease;
}

.nav__menu.is-open {
  opacity: 1;
  visibility: visible;
  transform: none;
}

.nav__menu a {
  display: block;
  min-height: 44px;
  padding: 12px 14px;
  border-radius: 8px;
  color: var(--zs-text);
  font-size: 1.02rem;
  font-weight: 600;
  line-height: 1.3;
}

.nav__menu a:hover {
  background: rgba(59, 130, 246, 0.08);
  color: var(--zs-accent-mid);
}

.nav__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.link-quiet {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 44px;
  padding: 0 12px;
  color: var(--zs-text);
  font-weight: 650;
  font-size: 1.05rem;
  border-radius: 10px;
  transition: background 0.18s ease, color 0.18s ease;
}

.link-quiet:hover {
  color: var(--zs-accent-mid);
  background: rgba(59, 130, 246, 0.08);
}

.btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 44px;
  padding: 0 18px;
  border-radius: 10px;
  font-weight: 700;
  font-size: 1.02rem;
  border: 1px solid transparent;
  transition: transform 0.18s ease, background 0.18s ease, border-color 0.18s ease, color 0.18s ease;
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
  background: #fff;
  color: var(--zs-accent-mid);
  border-color: rgba(26, 91, 184, 0.35);
}

.btn--ghost:hover {
  border-color: var(--zs-accent);
  background: rgba(59, 130, 246, 0.06);
  transform: translateY(-1px);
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
  font-size: 1.25rem;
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

  .btn--ghost {
    display: none;
  }
}
</style>
