<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import AppIcon from './icons/AppIcon.vue'
import CartDrawer from './components/CartDrawer.vue'
import NotificationDialog from './components/NotificationDialog.vue'
import { useDragSwitch } from './composables/useDragSwitch'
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

/* 导航条与底部 dock 也是"相邻标签"：同样按住横向滑动即可切换。 */
const navEl = ref<HTMLElement | null>(null)
const navDrag = useDragSwitch({
  items: () => [...(navEl.value?.querySelectorAll<HTMLElement>('a[data-nav]') ?? [])],
  onSelect: (index) => { const target = navigation.value[index]; if (target) router.push(target.path) },
})
const dockEl = ref<HTMLElement | null>(null)
const dockItems = computed(() => {
  const list = [{ path: home.value, label: customer.value ? '逛好食' : '工作台' }]
  if (customer.value) list.push({ path: '/favorites', label: '收藏' }, { path: '/orders', label: '订单' })
  return list
})
const dockDrag = useDragSwitch({
  items: () => [...(dockEl.value?.querySelectorAll<HTMLElement>('a[data-dock]') ?? [])],
  onSelect: (index) => { const target = dockItems.value[index]; if (target) router.push(target.path) },
})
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
  <div v-else-if="!marketplace.user" class="session-loading" role="status"><AppIcon name="loader" :size="22" /><span>正在连接拾惠</span></div>
  <div v-else class="site-frame" :data-page="route.name">
    <header class="site-header">
      <RouterLink class="brand-lockup" :to="home" aria-label="拾惠首页">
        <span class="brand-mark"><svg viewBox="0 0 42 42" aria-hidden="true"><path d="M10 26c3 2 7 2 11-1 4-4 5-10 2-12-3-2-7 0-8 4-1 4 1 8 5 10 3 2 8 1 12-3M9 32c8 2 17 2 25-2" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" /></svg></span>
        <span class="brand-type"><strong>拾惠</strong></span>
      </RouterLink>
      <nav
        ref="navEl"
        class="main-navigation"
        :class="{ 'is-dragging': navDrag.dragging.value }"
        aria-label="主导航"
        @pointerdown="navDrag.onPointerDown"
        @pointermove="navDrag.onPointerMove"
        @pointerup="navDrag.finish"
        @pointercancel="navDrag.finish"
        @click.capture="navDrag.onClickCapture"
      ><RouterLink v-for="item in navigation" :key="item.path" :to="item.path" data-nav :class="{ active: route.path === item.path }">{{ item.label }}</RouterLink></nav>
      <div class="header-tools">
        <div class="role-identity"><span>{{ roleNames[marketplace.user.role] }}</span><strong>{{ marketplace.user.displayName }}</strong></div>
        <button class="header-icon-button notification-trigger" type="button" aria-label="消息中心" title="消息中心" :aria-expanded="notificationsOpen" @click="notificationsOpen = true"><AppIcon name="bell" :size="19" replay /><span v-if="unreadCount" class="notification-dot" /></button>
        <button v-if="customer" class="header-icon-button header-cart" type="button" aria-label="打开好食袋" @click="marketplace.cartOpen = true"><AppIcon name="shoppingBag" :size="19" replay /><span v-if="cartCount" class="cart-badge">{{ cartCount }}</span></button>
        <button class="header-icon-button" type="button" aria-label="退出登录" :title="`${marketplace.user.displayName} · 退出登录`" :disabled="marketplace.busy" @click="logout"><AppIcon name="logOut" :size="19" replay /></button>
        <button class="menu-toggle" :aria-expanded="menuOpen" :aria-label="menuOpen ? '关闭导航' : '打开导航'" type="button" @click="menuOpen = !menuOpen"><AppIcon v-if="menuOpen" name="close" :size="20" /><AppIcon v-else name="menu" :size="20" /></button>
      </div>
      <Transition name="menu"><nav v-if="menuOpen" class="mobile-menu" aria-label="移动端导航"><RouterLink v-for="item in navigation" :key="item.path" :to="item.path" :class="{ active: route.path === item.path }">{{ item.label }}</RouterLink></nav></Transition>
    </header>
    <div v-if="marketplace.error" class="service-banner" role="alert"><span>{{ marketplace.error }}</span><button class="text-action" type="button" @click="refreshState"><AppIcon name="refresh" :size="15" replay />重新连接</button></div>
    <Transition name="page" mode="out-in">
      <main id="main-content" :key="route.path" class="main-content" :aria-label="pageTitle"><RouterView /></main>
    </Transition>
    <CartDrawer v-if="customer" />
    <NotificationDialog :open="notificationsOpen" @close="notificationsOpen = false" />
    <div v-show="!notificationsOpen" class="toast-stack" role="status" aria-live="polite"><TransitionGroup name="toast"><div v-for="toast in marketplace.toasts" :key="toast.id" class="toast-message" :class="`toast-${toast.tone}`"><span class="toast-dot" /><span>{{ toast.message }}</span><button :aria-label="`关闭提示：${toast.message}`" type="button" @click="marketplace.toasts = marketplace.toasts.filter(item => item.id !== toast.id)"><AppIcon name="close" :size="14" /></button></div></TransitionGroup></div>
    <nav
      ref="dockEl"
      class="bottom-navigation"
      :class="{ 'is-dragging': dockDrag.dragging.value }"
      aria-label="移动端快捷导航"
      @pointerdown="dockDrag.onPointerDown"
      @pointermove="dockDrag.onPointerMove"
      @pointerup="dockDrag.finish"
      @pointercancel="dockDrag.finish"
      @click.capture="dockDrag.onClickCapture"
    >
      <RouterLink :to="home" data-dock :class="{ active: route.path === home }"><AppIcon v-if="customer" name="shoppingBag" :size="19" /><AppIcon v-else-if="marketplace.user.role === 'ADMIN'" name="shieldCheck" :size="19" /><AppIcon v-else name="store" :size="19" /><small>{{ customer ? '逛好食' : marketplace.user.role === 'ADMIN' ? '平台管理' : '工作台' }}</small></RouterLink>
      <RouterLink v-if="customer" to="/favorites" data-dock :class="{ active: route.path === '/favorites' }"><AppIcon name="heart" :size="19" /><small>收藏</small></RouterLink>
      <RouterLink v-if="customer" to="/orders" data-dock :class="{ active: route.path === '/orders' }"><AppIcon name="shoppingBag" :size="19" /><small>订单</small></RouterLink>
      <button type="button" @click="notificationsOpen = true"><AppIcon name="bell" :size="19" /><small>消息<span v-if="unreadCount"> · {{ unreadCount }}</span></small></button>
    </nav>
  </div>
</template>
