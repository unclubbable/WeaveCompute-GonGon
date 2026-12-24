import { computed, reactive } from 'vue'
import { adminLogin, adminLogout, adminMe, adminRouters } from '../api/auth.js'
import { getToken } from '../api/http.js'
import { buildMenusFromRouters, buildRoutesFromRouters } from '../permission/routeBuilder.js'

const state = reactive({
  ready: false,
  routesReady: false,
  user: null,
  routers: [],
  menus: [],
})

export function useAuthStore() {
  const isLogin = computed(() => !!getToken() && !!state.user)
  const permissions = computed(() => state.user?.permissions || [])

  async function bootstrap() {
    if (!getToken()) {
      state.user = null
      state.routers = []
      state.menus = []
      state.routesReady = false
      state.ready = true
      return
    }
    try {
      state.user = await adminMe()
    } catch {
      state.user = null
      adminLogout()
      state.routers = []
      state.menus = []
      state.routesReady = false
    } finally {
      state.ready = true
    }
  }

  async function loadRouters() {
    const data = (await adminRouters()) || []
    state.routers = data
    state.menus = buildMenusFromRouters(data)
    return buildRoutesFromRouters(data)
  }

  function markRoutesReady() {
    state.routesReady = true
  }

  function resetRoutes() {
    state.routers = []
    state.menus = []
    state.routesReady = false
  }

  async function login(phone, password) {
    const data = await adminLogin(phone, password)
    state.user = {
      userId: data.userId,
      phone: data.phone,
      nickname: data.nickname,
      roles: data.roles,
      permissions: data.permissions,
    }
    resetRoutes()
    return data
  }

  function logout() {
    adminLogout()
    state.user = null
    resetRoutes()
  }

  function hasPerm(code) {
    return permissions.value.includes(code)
  }

  return {
    state,
    isLogin,
    permissions,
    bootstrap,
    loadRouters,
    markRoutesReady,
    resetRoutes,
    login,
    logout,
    hasPerm,
  }
}
