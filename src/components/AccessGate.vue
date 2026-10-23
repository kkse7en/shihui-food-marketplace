<script setup lang="ts">
import { LockKeyhole, LogIn } from 'lucide-vue-next'
import { marketplace } from '../store/marketplace'
defineProps<{ admin?: boolean }>()
</script>
<template>
  <section class="access-gate">
    <LockKeyhole :size="30" :stroke-width="1.5" />
    <h1>{{ marketplace.user ? '需要平台管理员权限' : '登录后继续' }}</h1>
    <button v-if="!marketplace.user" class="button button-primary" type="button" @click="marketplace.authOpen = true"><LogIn :size="16" />登录 / 注册</button>
    <RouterLink v-else class="button button-paper" :to="marketplace.user?.role === 'ADMIN' ? '/admin' : marketplace.user?.role === 'MERCHANT' ? '/seller' : '/'">返回首页</RouterLink>
  </section>
</template>
