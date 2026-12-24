<script setup>
import { computed, reactive } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth.js'
import { resetRouter } from '../router/index.js'
import AppIcon from '../components/AppIcon.vue'
import BrandLogo from '../components/BrandLogo.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const collapsed = reactive({})

const phone = computed(() => auth.state.user?.phone || '')
const title = computed(() => route.meta.title || '模型管理')
const menus = computed(() => auth.state.menus || [])
const rootTitle = computed(() => {
  const hit = menus.value.find((m) => route.path === m.index || route.path.startsWith(`${m.index}/`) || (m.children || []).some((c) => isActive(c.index)))
  return hit?.title || menus.value[0]?.title || '模型管理'
})

const ICON_BY_SEGMENT = {
  contracts: 'file',
  channels: 'route',
  catalog: 'layers',
  usage: 'activity',
}

function menuIcon(index) {
  const segment = String(index || '').split('/').filter(Boolean).pop() || ''
  return ICON_BY_SEGMENT[segment] || 'grid'
}

function shortLabel(index, fallback = '') {
  const segment = String(index || '').split('/').filter(Boolean).pop() || ''
  return { contracts: '合同', channels: '渠道', catalog: '目录', usage: '流水' }[segment] || String(fallback || '').slice(0, 2)
}

function isActive(index) {
  return route.path === index || route.path.startsWith(`${index}/`)
}

function toggle(index) {
  collapsed[index] = !collapsed[index]
}

function logout() {
  auth.logout()
  resetRouter()
  router.replace('/login')
}
</script>

<template>
  <div class="shell">
    <aside class="side">
      <div class="brand">
        <BrandLogo />
        <span class="brand__sub">管理中台</span>
      </div>

      <nav class="side-nav" aria-label="管理端导航">
        <section v-for="m in menus" :key="m.index" class="nav-group">
          <button
            v-if="m.children?.length"
            type="button"
            class="nav-group__head"
            :aria-expanded="!collapsed[m.index]"
            :aria-label="m.title"
            :title="m.title"
            @click="toggle(m.index)"
          >
            <AppIcon name="cpu" :size="16" />
            <span class="nav-group__name">{{ m.title }}</span>
            <span class="nav-group__short" aria-hidden="true">{{ String(m.title || '').slice(0, 2) }}</span>
            <AppIcon class="nav-group__chev" :class="{ 'is-collapsed': collapsed[m.index] }" name="chevronDown" :size="14" />
          </button>
          <RouterLink v-else :to="m.index" class="nav-link" :class="{ active: isActive(m.index) }" :title="m.title" :aria-label="m.title">
            <AppIcon :name="menuIcon(m.index)" :size="17" />
            <span class="nav-link__text">{{ m.title }}</span>
            <span class="nav-link__short" aria-hidden="true">{{ shortLabel(m.index, m.title) }}</span>
          </RouterLink>

          <div v-if="m.children?.length" v-show="!collapsed[m.index]" class="nav-group__items">
            <RouterLink
              v-for="c in m.children"
              :key="c.index"
              :to="c.index"
              class="nav-link"
              :class="{ active: isActive(c.index) }"
              :title="c.title"
              :aria-label="c.title"
              :aria-current="isActive(c.index) ? 'page' : undefined"
            >
              <AppIcon :name="menuIcon(c.index)" :size="17" />
              <span class="nav-link__text">{{ c.title }}</span>
              <span class="nav-link__short" aria-hidden="true">{{ shortLabel(c.index, c.title) }}</span>
            </RouterLink>
          </div>
        </section>
      </nav>

      <div class="side-foot">
        <span>WeaveCompute</span>
        <span>管理中台</span>
      </div>
    </aside>

    <div class="main">
      <header class="top">
        <nav class="crumbs" aria-label="面包屑">
          <span class="crumbs__root">{{ rootTitle }}</span>
          <AppIcon name="chevronRight" :size="13" />
          <span class="crumbs__cur">{{ title }}</span>
        </nav>
        <div class="top__right">
          <span class="top__phone">{{ phone }}</span>
          <span class="top__rule" aria-hidden="true" />
          <button type="button" class="logout" @click="logout">
            <AppIcon name="logout" :size="15" />
            <span>退出</span>
          </button>
        </div>
      </header>
      <section class="content">
        <RouterView />
      </section>
    </div>
  </div>
</template>

<style scoped>
.shell {
  display: grid;
  grid-template-columns: 236px minmax(0, 1fr);
  min-height: 100vh;
  background: var(--zs-bg);
}
.side {
  position: sticky;
  top: 0;
  z-index: 30;
  height: 100vh;
  display: flex;
  flex-direction: column;
  padding: 20px 12px 14px;
  background: var(--zs-side);
  border-right: 1px solid var(--zs-line);
}
.brand {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  padding: 2px 8px 15px;
  min-height: 46px;
}
.brand__sub {
  margin: 4px 0 0 34px;
  font-size: 12px;
  line-height: 1.4;
  letter-spacing: 0.05em;
  color: var(--zs-text-muted);
  white-space: nowrap;
}
.side-nav {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-top: 6px;
  border-top: 1px solid var(--zs-line-soft);
  scrollbar-width: thin;
}
.nav-group + .nav-group {
  margin-top: 8px;
}
.nav-group__head {
  width: 100%;
  height: 32px;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 8px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--zs-text-muted);
  font: inherit;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.03em;
  text-align: left;
  cursor: default;
}
.nav-group__name {
  flex: 1;
  min-width: 0;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.nav-group__chev {
  color: #7691ad;
  transition: transform 0.18s ease;
}
.nav-group__chev.is-collapsed {
  transform: rotate(-90deg);
}
.nav-group__items {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin-top: 3px;
}
.nav-link {
  display: flex;
  align-items: center;
  gap: 9px;
  height: 37px;
  padding: 0 10px;
  border-radius: 8px;
  color: var(--zs-text);
  font-size: 13px;
  font-weight: 500;
  white-space: nowrap;
  transition: background 0.15s ease, color 0.15s ease;
}
.nav-link :deep(.app-icon) {
  color: #5d7b9b;
}
.nav-link:hover {
  background: #f0f7ff;
  color: var(--zs-accent-deep);
}
.nav-link:hover :deep(.app-icon) {
  color: var(--zs-accent-deep);
}
.nav-link.active {
  background: var(--zs-accent-soft);
  color: var(--zs-accent-deep);
  font-weight: 600;
  box-shadow: inset 2px 0 0 var(--zs-accent);
}
.nav-link.active :deep(.app-icon) {
  color: var(--zs-accent);
}
.nav-link__text {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
}
.nav-link__short,
.nav-group__short {
  display: none;
}
.side-foot {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  margin-top: 10px;
  padding: 10px 8px 0;
  border-top: 1px solid var(--zs-line-soft);
  color: var(--zs-text-muted);
  font-size: 11.5px;
  white-space: nowrap;
}
.main {
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.top {
  position: sticky;
  top: 0;
  z-index: 20;
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 0 28px;
  background: rgba(244, 248, 254, 0.92);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid var(--zs-line-soft);
}
.crumbs {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
  color: var(--zs-text-muted);
  font-size: 12.5px;
  white-space: nowrap;
}
.crumbs :deep(.app-icon) {
  color: #92aac3;
}
.crumbs__root {
  overflow: hidden;
  text-overflow: ellipsis;
}
.crumbs__cur {
  color: var(--zs-text);
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
}
.top__right {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: none;
}
.top__phone {
  font-family: var(--zs-font-num);
  font-size: 12.5px;
  color: var(--zs-text);
  letter-spacing: 0.01em;
  white-space: nowrap;
}
.top__rule {
  width: 1px;
  height: 14px;
  background: var(--zs-line);
}
.logout {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 30px;
  padding: 0 6px;
  border: 0;
  border-radius: 7px;
  background: transparent;
  color: var(--zs-text-muted);
  font: inherit;
  font-size: 12px;
  cursor: pointer;
}
.logout:hover {
  background: #eaf2ff;
  color: var(--zs-accent-deep);
}
.content {
  padding: 22px 30px 38px;
  max-width: 1560px;
  width: 100%;
}
@media (max-width: 1120px) {
  .shell {
    grid-template-columns: 76px minmax(0, 1fr);
  }
  .side {
    padding: 18px 9px 12px;
  }
  .brand {
    align-items: center;
    padding: 0 0 14px;
  }
  .brand :deep(.brand-logo__text),
  .brand__sub {
    display: none;
  }
  .nav-group__head {
    flex-direction: column;
    justify-content: center;
    height: 44px;
    gap: 2px;
    padding: 0;
  }
  .nav-group__name,
  .nav-group__chev {
    display: none;
  }
  .nav-group__short {
    display: block;
    color: var(--zs-text-muted);
    font-size: 11px;
    font-weight: 500;
    letter-spacing: 0;
    line-height: 1.1;
  }
  .nav-link {
    flex-direction: column;
    justify-content: center;
    height: 50px;
    gap: 3px;
    padding: 2px 0;
  }
  .nav-link__text {
    display: none;
  }
  .nav-link__short {
    display: block;
    color: inherit;
    font-size: 11px;
    font-weight: 500;
    letter-spacing: 0;
    line-height: 1.15;
  }
  .side-foot {
    display: none;
  }
  .top {
    padding: 0 20px;
    height: 54px;
  }
  .content {
    padding: 18px 20px 32px;
  }
}
@media (max-width: 900px) {
  .top {
    padding: 0 14px;
  }
  .content {
    padding: 14px 12px 28px;
  }
  .top__phone {
    display: none;
  }
  .top__rule {
    display: none;
  }
}
</style>
