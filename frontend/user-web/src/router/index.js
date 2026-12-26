import { createRouter, createWebHistory } from 'vue-router'
import SiteLayout from '../layouts/SiteLayout.vue'
import ConsoleLayout from '../layouts/ConsoleLayout.vue'
import HomeView from '../views/home/HomeView.vue'
import PlazaView from '../views/plaza/PlazaView.vue'
import PlazaDetailView from '../views/plaza/PlazaDetailView.vue'
import ChatView from '../views/chat/ChatView.vue'
import LoginView from '../views/auth/LoginView.vue'
import PlaceholderView from '../views/PlaceholderView.vue'
import ConsoleOverviewView from '../views/console/ConsoleOverviewView.vue'
import ComputePlaceholderView from '../views/console/ComputePlaceholderView.vue'
import UsageView from '../views/account/UsageView.vue'
import KeyView from '../views/account/KeyView.vue'
import ProfileView from '../views/account/ProfileView.vue'
import { isLoggedIn } from '../api/auth.js'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: SiteLayout,
      children: [
        { path: '', name: 'home', component: HomeView },
        { path: 'plaza', name: 'plaza', component: PlazaView },
        { path: 'plaza/:modelCode', name: 'plaza-detail', component: PlazaDetailView },
        { path: 'chat', name: 'chat', component: ChatView, meta: { requiresAuth: true, appShell: true } },
        { path: 'compute', name: 'compute', component: PlaceholderView, props: { title: '算力市场' } },
        { path: 'docs', name: 'docs', component: PlaceholderView, props: { title: '文档' } },
        { path: 'login', name: 'login', component: LoginView },
        { path: 'register', name: 'register', component: PlaceholderView, props: { title: '注册' } },
      ],
    },
    {
      path: '/',
      component: ConsoleLayout,
      meta: { requiresAuth: true },
      children: [
        { path: 'console', name: 'console', component: ConsoleOverviewView },
        { path: 'account/usage', name: 'account-usage', component: UsageView },
        { path: 'account/key', name: 'account-key', component: KeyView },
        { path: 'account/profile', name: 'account-profile', component: ProfileView },
        {
          path: 'compute/instances',
          name: 'compute-instances',
          component: ComputePlaceholderView,
          props: {
            title: '我的实例',
            hint: '算力开通、启停与假监控将在后续步骤接入，此处为控制台占位。',
          },
        },
        {
          path: 'compute/orders',
          name: 'compute-orders',
          component: ComputePlaceholderView,
          props: {
            title: '我的订单',
            hint: '算力订单状态与续费将在后续步骤接入，此处为控制台占位。',
          },
        },
      ],
    },
  ],
  scrollBehavior(to) {
    if (to.hash) {
      return { el: to.hash, behavior: 'smooth' }
    }
    return { top: 0 }
  },
})

router.beforeEach((to) => {
  const needAuth = to.matched.some((r) => r.meta.requiresAuth)
  if (needAuth && !isLoggedIn()) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router
