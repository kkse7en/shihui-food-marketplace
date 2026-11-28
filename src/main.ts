import { createApp } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import '@fontsource-variable/noto-sans-sc'
import '@fontsource-variable/noto-serif-sc'
import '@fontsource-variable/fraunces'
import App from './App.vue'
import HomeView from './views/HomeView.vue'
import FavoritesView from './views/FavoritesView.vue'
import OrdersView from './views/OrdersView.vue'
import SellerView from './views/SellerView.vue'
import AdminView from './views/AdminView.vue'
import './style.css'
import './styles/icons.css'
import './styles/storefront.css'
import './styles/auth.css'
import './styles/marks.css'
import { initializeMarketplace, marketplace } from './store/marketplace'
const AuthView = () => import('./views/AuthView.vue')
import { roleHome } from './auth'
import { rescanReveal, startReveal } from './composables/useReveal'

document.documentElement.classList.add('reveal-ready')

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior: () => ({ top: 0, behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' }),
  routes: [
    { path: '/login', name: 'login', component: AuthView, meta: { title: '欢迎来到拾惠' } },
    { path: '/', name: 'home', component: HomeView, meta: { title: '附近好食', role: 'CUSTOMER' } },
    { path: '/favorites', name: 'favorites', component: FavoritesView, meta: { title: '我的收藏', role: 'CUSTOMER' } },
    { path: '/orders', name: 'orders', component: OrdersView, meta: { title: '我的订单', role: 'CUSTOMER' } },
    { path: '/seller', name: 'seller', component: SellerView, meta: { title: '小店工作台', role: 'MERCHANT' } },
    { path: '/admin', name: 'admin', component: AdminView, meta: { title: '平台管理', role: 'ADMIN' } },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

const ready = initializeMarketplace()
router.beforeEach(async (to) => {
  await ready
  const user = marketplace.user
  if (to.name === 'login') return user ? roleHome(user.role) : true
  if (!user) return { name: 'login', query: { next: to.fullPath } }
  if (to.meta.role && to.meta.role !== user.role) return roleHome(user.role)
  return true
})

router.afterEach((to) => {
  document.title = `${String(to.meta.title ?? '附近好食')} · 拾惠`
  rescanReveal()
})

const app = createApp(App)
app.use(router)
app.mount('#app')
startReveal()
