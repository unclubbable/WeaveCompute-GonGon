import { createRouter, createWebHistory } from 'vue-router'
import SiteLayout from '../layouts/SiteLayout.vue'
import HomeView from '../views/home/HomeView.vue'
import PlazaView from '../views/plaza/PlazaView.vue'
import PlazaDetailView from '../views/plaza/PlazaDetailView.vue'
import ChatView from '../views/chat/ChatView.vue'
import LoginView from '../views/auth/LoginView.vue'
import PlaceholderView from '../views/PlaceholderView.vue'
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
        { path: 'console', name: 'console', component: PlaceholderView, props: { title: '控制台' } },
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
  if (to.meta.requiresAuth && !isLoggedIn()) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})

export default router
