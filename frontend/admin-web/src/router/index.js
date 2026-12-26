import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '../api/http.js'
import { useAuthStore } from '../stores/auth.js'
import { pickDefaultRoute } from '../permission/routeBuilder.js'
import AdminLayout from '../layout/AdminLayout.vue'
import LoginView from '../views/login/LoginView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', component: LoginView, meta: { public: true } },
    // 旧链接兼容：/model/usage 已在信息架构中迁到 /user/usage，保留 query 与 hash。
    { path: '/model/usage', redirect: (to) => ({ path: '/user/usage', query: to.query, hash: to.hash }) },
    { path: '/user/admins', redirect: (to) => ({ path: '/system/admins', query: to.query, hash: to.hash }) },
    { path: '/user/roles', redirect: (to) => ({ path: '/system/roles', query: to.query, hash: to.hash }) },
    {
      path: '/',
      name: 'RootLayout',
      component: AdminLayout,
      meta: { requiresAuth: true },
      children: [],
    },
  ],
})

let registering = false
let dynamicRouteNames = []
let dynamicGroupNames = []

function removeDynamicRoutes() {
  const names = new Set([...dynamicRouteNames, 'RootRedirect', 'EmptyHome'])
  for (const name of names) {
    if (name && router.hasRoute(name)) router.removeRoute(name)
  }
  dynamicRouteNames = []
  for (const name of dynamicGroupNames) {
    if (name && router.hasRoute(name)) router.removeRoute(name)
  }
  dynamicGroupNames = []
}

async function ensureDynamicRoutes() {
  const auth = useAuthStore()
  if (auth.state.routesReady || registering) return
  registering = true
  try {
    const children = await auth.loadRouters()
    // remove previous dynamic routes (permission may change between logins)
    const stale = new Set([...dynamicRouteNames, 'RootRedirect', 'EmptyHome', ...children.map((c) => c.name).filter(Boolean)])
    for (const name of stale) {
      if (router.hasRoute(name)) router.removeRoute(name)
    }
    for (const name of dynamicGroupNames) {
      if (router.hasRoute(name)) router.removeRoute(name)
    }
    dynamicGroupNames = []
    for (const child of children) {
      router.addRoute('RootLayout', child)
    }
    dynamicRouteNames = children.map((c) => c.name).filter(Boolean)
    // 每个一级菜单的根路径落到该组第一个有权限的子项（财务组默认 /bill/finance）。
    for (const m of auth.state.menus || []) {
      if (!m?.children?.length) continue
      const rootPath = String(m.index || '').replace(/^\//, '')
      const firstPath = String(m.children[0].index || '').replace(/^\//, '')
      if (!rootPath || !firstPath) continue
      const name = `GroupRedirect_${rootPath.replace(/[^a-zA-Z0-9]/g, '_')}`
      router.addRoute('RootLayout', { path: rootPath, name, redirect: `/${firstPath}` })
      dynamicGroupNames.push(name)
    }

    const first = pickDefaultRoute(children)
    if (first) {
      router.addRoute('RootLayout', {
        path: '',
        name: 'RootRedirect',
        redirect: `/${first.path}`,
      })
    } else {
      router.addRoute('RootLayout', {
        path: 'no-access',
        name: 'EmptyHome',
        component: () => import('../views/EmptyPermView.vue'),
        meta: { title: '无可用菜单' },
      })
      router.addRoute('RootLayout', {
        path: '',
        name: 'RootRedirect',
        redirect: '/no-access',
      })
    }
    auth.markRoutesReady()
    return first ? `/${first.path}` : '/no-access'
  } finally {
    registering = false
  }
}

router.beforeEach(async (to) => {
  if (to.meta.public) return true
  if (!getToken()) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  const auth = useAuthStore()
  if (!auth.state.ready) {
    await auth.bootstrap()
  }
  if (!auth.state.user) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (!auth.state.routesReady) {
    const defaultPath = await ensureDynamicRoutes()
    // 动态路由刚注册完，不能把带 name=RootLayout 的旧 to 直接复用，否则 / 仍停在空 Layout。
    const noAccess = defaultPath === '/no-access'
    return {
      path: noAccess || to.path === '/' ? defaultPath : to.path,
      query: to.query,
      hash: to.hash,
      replace: true,
    }
  }
  return true
})

export function resetRouter() {
  const auth = useAuthStore()
  auth.resetRoutes()
  removeDynamicRoutes()
  // 下次 beforeEach 会重新 addRoute
}

export default router
