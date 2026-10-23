<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import { Bell, Heart, Menu, ShoppingBag, X, LogOut, RefreshCw, Store, ShieldCheck } from 'lucide-vue-next'
import CartDrawer from './components/CartDrawer.vue'
import NotificationDialog from './components/NotificationDialog.vue'
import { cartCount, marketplace, unreadCount, refreshState, signOut } from './store/marketplace'
import { roleHome, roleNames } from './auth'

const route = useRoute()
const router = useRouter()
const menuOpen = ref(false)
const notificationsOpen = ref(false)
const pageTitle = computed(() => String(route.meta.title ?? '拾惠'))
const home = computed(() => roleHome(marketplace.user?.role ?? 'CUSTOMER'))
const customer = computed(() => marketplace.user?.role === 'CUSTOMER')
const navigation = computed(() => customer.value
  ? [{ path: '/', label: '今日好食' }, { path: '/favorites', label: '我的收藏' }, { path: '/orders', label: '我的订单' }]
  : [{ path: home.value, label: marketplace.user?.role === 'ADMIN' ? '平台管理' : '小店工作台' }])
watch(() => route.path, () => { menuOpen.value = false })
watch(() => [marketplace.loaded, marketplace.user?.role, marketplace.authOpen] as const, async () => {
  if (!marketplace.loaded) return
  if (!marketplace.user || marketplace.authOpen) {
    notificationsOpen.value = false; marketplace.cartOpen = false; marketplace.authOpen = false
    if (route.name !== 'login') await router.replace({ name: 'login', query: { next: route.fullPath } })
  } else if (route.meta.role && route.meta.role !== marketplace.user.role) {
    await router.replace(roleHome(marketplace.user.role))
  }
})
async function logout() {
  notificationsOpen.value = false
  await signOut()
  if (!marketplace.user) await router.replace('/login')
}
</script>

<template>
  <RouterView v-if="route.name === 'login'" />
  <div v-else-if="!marketplace.user" class="session-loading" role="status"><RefreshCw :size="22" class="spin" /><span>正在连接拾惠</span></div>
  <div v-else class="site-frame" :data-page="route.name">
    <header class="site-header">
      <RouterLink class="brand-lockup" :to="home" aria-label="拾惠首页">
        <span class="brand-mark"><svg viewBox="0 0 42 42" aria-hidden="true"><path d="M10 26c3 2 7 2 11-1 4-4 5-10 2-12-3-2-7 0-8 4-1 4 1 8 5 10 3 2 8 1 12-3M9 32c8 2 17 2 25-2" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" /></svg></span>
        <span class="brand-type"><strong>拾惠</strong></span>
      </RouterLink>
      <nav class="main-navigation" aria-label="主导航"><RouterLink v-for="item in navigation" :key="item.path" :to="item.path" :class="{ active: route.path === item.path }">{{ item.label }}</RouterLink></nav>
      <div class="header-tools">
        <div class="role-identity"><span>{{ roleNames[marketplace.user.role] }}</span><strong>{{ marketplace.user.displayName }}</strong></div>
        <button class="header-icon-button notification-trigger" type="button" aria-label="消息中心" title="消息中心" :aria-expanded="notificationsOpen" @click="notificationsOpen = true"><Bell :size="19" /><span v-if="unreadCount" class="notification-dot" /></button>
        <button v-if="customer" class="header-icon-button header-cart" type="button" aria-label="打开好食袋" @click="marketplace.cartOpen = true"><ShoppingBag :size="19" /><span v-if="cartCount" class="cart-badge">{{ cartCount }}</span></button>
        <button class="header-icon-button" type="button" aria-label="退出登录" :title="`${marketplace.user.displayName} · 退出登录`" :disabled="marketplace.busy" @click="logout"><LogOut :size="19" /></button>
        <button class="menu-toggle" :aria-expanded="menuOpen" :aria-label="menuOpen ? '关闭导航' : '打开导航'" type="button" @click="menuOpen = !menuOpen"><X v-if="menuOpen" :size="20" /><Menu v-else :size="20" /></button>
      </div>
      <Transition name="menu"><nav v-if="menuOpen" class="mobile-menu" aria-label="移动端导航"><RouterLink v-for="item in navigation" :key="item.path" :to="item.path" :class="{ active: route.path === item.path }">{{ item.label }}</RouterLink></nav></Transition>
    </header>
    <div v-if="marketplace.error" class="service-banner" role="alert"><span>{{ marketplace.error }}</span><button class="text-action" type="button" @click="refreshState"><RefreshCw :size="15" />重新连接</button></div>
    <main id="main-content" class="main-content" :aria-label="pageTitle"><RouterView /></main>
    <CartDrawer v-if="customer" />
    <NotificationDialog :open="notificationsOpen" @close="notificationsOpen = false" />
    <div v-show="!notificationsOpen" class="toast-stack" role="status" aria-live="polite"><TransitionGroup name="toast"><div v-for="toast in marketplace.toasts" :key="toast.id" class="toast-message" :class="`toast-${toast.tone}`"><span class="toast-dot" /><span>{{ toast.message }}</span><button :aria-label="`关闭提示：${toast.message}`" type="button" @click="marketplace.toasts = marketplace.toasts.filter(item => item.id !== toast.id)"><X :size="14" /></button></div></TransitionGroup></div>
    <nav class="bottom-navigation" aria-label="移动端快捷导航">
      <RouterLink :to="home" :class="{ active: route.path === home }"><ShoppingBag v-if="customer" :size="19" /><ShieldCheck v-else-if="marketplace.user.role === 'ADMIN'" :size="19" /><Store v-else :size="19" /><small>{{ customer ? '逛好食' : marketplace.user.role === 'ADMIN' ? '平台管理' : '工作台' }}</small></RouterLink>
      <RouterLink v-if="customer" to="/favorites" :class="{ active: route.path === '/favorites' }"><Heart :size="19" /><small>收藏</small></RouterLink>
      <RouterLink v-if="customer" to="/orders" :class="{ active: route.path === '/orders' }"><ShoppingBag :size="19" /><small>订单</small></RouterLink>
      <button type="button" @click="notificationsOpen = true"><Bell :size="19" /><small>消息<span v-if="unreadCount"> · {{ unreadCount }}</span></small></button>
    </nav>
  </div>
</template>
