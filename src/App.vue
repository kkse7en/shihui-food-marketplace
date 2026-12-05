<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import AppIcon from './icons/AppIcon.vue'
import NotificationDialog from './components/NotificationDialog.vue'
import { useDragSwitch } from './composables/useDragSwitch'
import { activeRole, cartCount, guestRole, marketplace, unreadCount, refreshState } from './store/marketplace'
import { roleHome, roleNames } from './auth'
import type { IconName } from './icons'

const route = useRoute()
const router = useRouter()
const notificationsOpen = ref(false)
const pageTitle = computed(() => String(route.meta.title ?? '拾惠'))
const home = computed(() => roleHome(activeRole.value ?? 'CUSTOMER'))
const navigation = computed<{ path: string; label: string; icon: IconName }[]>(() => activeRole.value === 'CUSTOMER'
  ? [{ path: '/', label: '逛好食', icon: 'store' }, { path: '/cart', label: '购物袋', icon: 'shoppingBag' },
      { path: '/orders', label: '订单', icon: 'clipboardCheck' }, { path: '/favorites', label: '收藏', icon: 'heart' },
      { path: '/profile', label: '我的', icon: 'person' }]
  : [{ path: home.value, label: activeRole.value === 'ADMIN' ? '平台管理' : '工作台',
      icon: activeRole.value === 'ADMIN' ? 'shieldCheck' : 'store' },
      { path: '/profile', label: '我的', icon: 'person' }])

const activeIndex = () => navigation.value.findIndex(item => item.path === route.path)
const selectNav = (index: number) => {
  const target = navigation.value[index]
  if (target && target.path !== route.path) void router.push(target.path)
}
const navEl = ref<HTMLElement | null>(null)
const navDrag = useDragSwitch({
  track: navEl, active: activeIndex, onSelect: selectNav,
  items: () => [...(navEl.value?.querySelectorAll<HTMLElement>('a[data-nav]') ?? [])],
})
const dockEl = ref<HTMLElement | null>(null)
const dockDrag = useDragSwitch({
  track: dockEl, active: activeIndex, onSelect: selectNav,
  items: () => [...(dockEl.value?.querySelectorAll<HTMLElement>('a[data-dock]') ?? [])],
})
watch(() => [marketplace.loaded, activeRole.value, marketplace.authOpen] as const, async () => {
  if (!marketplace.loaded || !route.matched.length) return
  if (!activeRole.value || marketplace.authOpen) {
    notificationsOpen.value = false; marketplace.authOpen = false
    if (route.name !== 'login') await router.replace({ name: 'login', query: { next: route.fullPath } })
  } else if (route.meta.role && route.meta.role !== activeRole.value) {
    await router.replace(roleHome(activeRole.value))
  }
})
</script>

<template>
  <RouterView v-if="route.name === 'login'" :key="route.fullPath" />
  <div v-else-if="!activeRole" class="session-loading" role="status"><AppIcon name="loader" :size="22" /><span>正在连接拾惠</span></div>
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
        @pointercancel="navDrag.cancel"
        @lostpointercapture="navDrag.cancel"
        @click.capture="navDrag.onClickCapture"
      ><span class="switch-lens" aria-hidden="true" /><RouterLink v-for="item in navigation" :key="item.path" :to="item.path" data-nav :class="{ active: route.path === item.path }">{{ item.label }}<span v-if="item.path === '/cart' && cartCount" class="nav-count">{{ cartCount }}</span></RouterLink></nav>
      <div class="header-tools">
        <div class="role-identity"><span>{{ roleNames[activeRole] }}{{ guestRole ? '游客' : '' }}</span><strong>{{ marketplace.user?.displayName }}</strong></div>
        <button v-if="marketplace.user" class="header-icon-button notification-trigger" type="button" aria-label="消息中心" title="消息中心" :aria-expanded="notificationsOpen" @click="notificationsOpen = true"><AppIcon name="bell" :size="19" /><span v-if="unreadCount" class="notification-dot" /></button>
      </div>
    </header>
    <div v-if="marketplace.error" class="service-banner" role="alert"><span>{{ marketplace.error }}</span><button class="text-action" type="button" @click="refreshState"><AppIcon name="refresh" :size="15" replay />重新连接</button></div>
    <main id="main-content" class="main-content" :aria-label="pageTitle"><RouterView /></main>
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
      @pointercancel="dockDrag.cancel"
      @lostpointercapture="dockDrag.cancel"
      @click.capture="dockDrag.onClickCapture"
    >
      <span class="switch-lens" aria-hidden="true" />
      <RouterLink v-for="item in navigation" :key="item.path" :to="item.path" data-dock :class="{ active: route.path === item.path }">
        <span class="dock-icon"><AppIcon :name="item.icon" :size="20" replay /><span v-if="item.path === '/cart' && cartCount" class="nav-count">{{ cartCount }}</span></span>
        <small>{{ item.label }}</small>
      </RouterLink>
    </nav>
  </div>
</template>
