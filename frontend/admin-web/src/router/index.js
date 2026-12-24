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

function removeDynamicRoutes() {
  const names = new Set([...dynamicRouteNames, 'RootRedirect', 'EmptyHome'])
  for (const name of names) {
    if (name && router.hasRoute(name)) router.removeRoute(name)
  }
  dynamicRouteNames = []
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
    for (const child of children) {
      router.addRoute('RootLayout', child)
    }
    dynamicRouteNames = children.map((c) => c.name).filter(Boolean)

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
