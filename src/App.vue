<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import { Bell, Heart, MapPin, Menu, ShoppingBag, X, LogIn, LogOut, RefreshCw, UserRound } from 'lucide-vue-next'
import CartDrawer from './components/CartDrawer.vue'
import AuthDialog from './components/AuthDialog.vue'
import NotificationDialog from './components/NotificationDialog.vue'
import { cartCount, marketplace, unreadCount, refreshState, signOut } from './store/marketplace'

const route = useRoute()
const menuOpen = ref(false)
const notificationsOpen = ref(false)
const pageTitle = computed(() => String(route.meta.title ?? '附近好食'))
</script>

<template>
  <div class="site-frame">
    <div class="ticker-bar">
      <div class="ticker-inner"><span class="ticker-stamp"><span /> 今天</span><span>把刚刚好的新鲜，带回家。</span><span class="ticker-right">今晚好食正在上架 <span class="live-mark" /></span></div>
    </div>
    <header class="site-header">
      <RouterLink class="brand-lockup" to="/" aria-label="拾惠首页">
        <span class="brand-mark"><svg viewBox="0 0 42 42" aria-hidden="true"><path d="M10 26c3 2 7 2 11-1 4-4 5-10 2-12-3-2-7 0-8 4-1 4 1 8 5 10 3 2 8 1 12-3" fill="none" stroke="currentColor" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round"/><path d="M9 32c8 2 17 2 25-2" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg></span>
        <span class="brand-type"><strong>拾惠</strong><small>SHI HUI · 每日余量好食</small></span>
      </RouterLink>
      <nav class="main-navigation" aria-label="主导航">
        <RouterLink to="/" :class="{ active: route.path === '/' }">逛今日好食</RouterLink>
        <RouterLink to="/favorites" :class="{ active: route.path === '/favorites' }">我的收藏</RouterLink>
        <RouterLink to="/orders" :class="{ active: route.path === '/orders' }">我的订单</RouterLink>
      </nav>
      <div class="header-tools">
        <div class="location-control location-caption" title="示例商圈"><MapPin :size="16" /><span>杭州 · 西湖区</span></div>
        <button class="header-icon-button notification-trigger" type="button" aria-label="消息中心" title="消息中心" @click="marketplace.user ? notificationsOpen = true : marketplace.authOpen = true"><Bell :size="19" /><span v-if="unreadCount" class="notification-dot" /></button>
        <button class="header-icon-button header-cart" type="button" aria-label="打开好食袋" @click="marketplace.cartOpen = true"><ShoppingBag :size="19" /><span class="cart-badge">{{ cartCount }}</span></button>
        <RouterLink class="seller-link" :class="{ active: route.path === '/seller' }" to="/seller">我是商家 <span aria-hidden="true">↗</span></RouterLink>
        <button v-if="!marketplace.user" class="header-icon-button" type="button" aria-label="登录 / 注册" title="登录 / 注册" @click="marketplace.authOpen = true"><LogIn :size="19" /></button>
        <button v-else class="header-icon-button" type="button" :aria-label="`${marketplace.user.displayName}，退出登录`" :title="`${marketplace.user.displayName} · 退出登录`" :disabled="marketplace.busy" @click="notificationsOpen = false; signOut()"><LogOut :size="19" /></button>
        <button class="menu-toggle" :aria-expanded="menuOpen" :aria-label="menuOpen ? '关闭导航' : '打开导航'" type="button" @click="menuOpen = !menuOpen"><X v-if="menuOpen" :size="20" /><Menu v-else :size="20" /></button>
      </div>
      <Transition name="menu">
        <nav v-if="menuOpen" class="mobile-menu" aria-label="移动端导航">
          <RouterLink to="/" @click="menuOpen = false">逛今日好食</RouterLink><RouterLink to="/favorites" @click="menuOpen = false">我的收藏</RouterLink><RouterLink to="/orders" @click="menuOpen = false">我的订单</RouterLink><RouterLink to="/seller" @click="menuOpen = false">商家中心</RouterLink><RouterLink to="/admin" @click="menuOpen = false">平台管理</RouterLink>
        </nav>
      </Transition>
    </header>
    <div v-if="marketplace.user" class="account-strip"><span><UserRound :size="13" />{{ marketplace.user.displayName }}</span><span class="connection-state" :class="{ online: marketplace.connected }"><i />{{ marketplace.connected ? '消息已连接' : '正在连接' }}</span></div>
    <div v-if="marketplace.error" class="service-banner" role="alert"><span>{{ marketplace.error }}</span><button class="text-action" type="button" @click="refreshState"><RefreshCw :size="15" />重新连接</button></div>
    <main id="main-content" class="main-content" :aria-label="pageTitle"><div v-if="marketplace.loading" class="page-loading"><RefreshCw :size="24" class="spin" /><span>正在加载今日好食</span></div><RouterView v-else /></main>
    <footer class="site-footer">
      <div class="footer-main">
        <RouterLink class="brand-lockup footer-brand" to="/"><span class="brand-mark"><span>拾</span></span><span class="brand-type"><strong>拾惠</strong><small>好食不必浪费</small></span></RouterLink>
        <p>遇见今天的小余量，<br />也遇见刚刚好的生活。</p>
        <div class="footer-links"><RouterLink to="/seller">小店入驻</RouterLink><RouterLink to="/orders">订单与帮助</RouterLink><RouterLink to="/admin">平台管理</RouterLink></div>
      </div>
      <div class="footer-note"><span>拾起好食 · 珍惜日常</span><span>到店自提 · 到店付款 <Heart :size="13" fill="currentColor" /></span></div>
    </footer>
    <CartDrawer />
    <AuthDialog />
    <NotificationDialog :open="notificationsOpen" @close="notificationsOpen = false" />
    <div v-show="!notificationsOpen" class="toast-stack" role="status" aria-live="polite">
      <TransitionGroup name="toast">
        <div v-for="toast in marketplace.toasts" :key="toast.id" class="toast-message" :class="`toast-${toast.tone}`"><span class="toast-dot" /><span>{{ toast.message }}</span><button :aria-label="`关闭提示：${toast.message}`" type="button" @click="marketplace.toasts.splice(marketplace.toasts.findIndex((item) => item.id === toast.id), 1)"><X :size="14" /></button></div>
      </TransitionGroup>
    </div>
    <nav class="bottom-navigation" aria-label="移动端快捷导航">
      <RouterLink to="/" :class="{ active: route.path === '/' }"><span class="bottom-nav-glyph">⌂</span><small>逛好食</small></RouterLink>
      <RouterLink to="/favorites" :class="{ active: route.path === '/favorites' }"><Heart :size="19" /><small>收藏</small></RouterLink>
      <RouterLink to="/orders" :class="{ active: route.path === '/orders' }"><ShoppingBag :size="19" /><small>订单</small></RouterLink>
      <RouterLink to="/seller" :class="{ active: route.path === '/seller' }"><span class="bottom-nav-glyph">＋</span><small>小店</small></RouterLink>
    </nav>
  </div>
</template>
