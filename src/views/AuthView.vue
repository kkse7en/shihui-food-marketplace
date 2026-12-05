<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { createElement } from 'react'
import { createRoot } from 'react-dom/client'
import type { Root } from 'react-dom/client'
import LoginPage from '../auth/LoginPage'
import { marketplace, refreshState, setGuestRole, signIn, signInForReview } from '../store/marketplace'
import { roleHome } from '../auth'
import type { Account } from '../types'

const host = ref<HTMLDivElement>()
const route = useRoute()
const router = useRouter()
let root: Root | undefined
const reviewToken = /^#review=([a-f0-9]{64})$/.exec(route.hash)?.[1]
const adminAccount = route.query.admin === 'account' && !reviewToken
const initialRole: Account['role'] = reviewToken || adminAccount || route.query.next === '/admin' ? 'ADMIN' : route.query.next === '/seller' ? 'MERCHANT' : 'CUSTOMER'
async function authenticate(username: string, password: string, role: Account['role'], displayName?: string) {
  const result = await signIn(username, password, role, displayName)
  if (!result.ok || !marketplace.user) return result
  const home = roleHome(marketplace.user.role)
  const next = typeof route.query.next === 'string' ? route.query.next.split('?')[0] : ''
  const allowed = marketplace.user.role === 'CUSTOMER' ? ['/', '/cart', '/favorites', '/orders', '/profile'] : [home, '/profile']
  await router.replace(next && allowed.includes(next) ? next : home)
  return result
}
async function enterReview() {
  if (!reviewToken) return { ok: false, message: '请使用管理员专用的访问链接' }
  const result = await signInForReview(reviewToken)
  if (result.ok) await router.replace('/admin')
  return result
}
async function enterGuest(role: Account['role']) {
  setGuestRole(role)
  marketplace.authOpen = false
  await router.replace(roleHome(role))
}
function render() {
  root?.render(createElement(LoginPage, {
    initialRole, adminAccount, busy: marketplace.busy, serviceError: marketplace.error,
    retry: () => { void refreshState() }, authenticate, enterGuest,
    enterReview: reviewToken ? enterReview : undefined,
  }))
}
onMounted(() => { if (host.value) { root = createRoot(host.value); render() } })
watch(() => [marketplace.busy, marketplace.error], render)
onBeforeUnmount(() => { root?.unmount(); root = undefined })
</script>

<template><div ref="host" class="auth-react-root" /></template>
