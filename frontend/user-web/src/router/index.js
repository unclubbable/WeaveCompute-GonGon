import { createRouter, createWebHistory } from 'vue-router'
import SiteLayout from '../layouts/SiteLayout.vue'
import HomeView from '../views/home/HomeView.vue'
import PlazaView from '../views/plaza/PlazaView.vue'
import PlazaDetailView from '../views/plaza/PlazaDetailView.vue'
import PlaceholderView from '../views/PlaceholderView.vue'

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
        { path: 'chat', name: 'chat', component: PlaceholderView, props: { title: '模型问答' } },
        { path: 'compute', name: 'compute', component: PlaceholderView, props: { title: '算力市场' } },
        { path: 'docs', name: 'docs', component: PlaceholderView, props: { title: '文档' } },
        { path: 'login', name: 'login', component: PlaceholderView, props: { title: '登录' } },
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

export default router
