<script setup lang="ts">
import { RouterLink } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import { marketplace } from '../store/marketplace'
defineProps<{ admin?: boolean }>()
</script>
<template>
  <section class="access-gate">
    <AppIcon name="lock" :size="30" :stroke="1.5" />
    <h1>{{ marketplace.user ? '需要平台管理员权限' : '登录后继续' }}</h1>
    <button v-if="!marketplace.user" class="button button-primary" type="button" @click="marketplace.authOpen = true"><AppIcon name="logIn" :size="16" replay />登录 / 注册</button>
    <RouterLink v-else class="button button-paper" :to="marketplace.user?.role === 'ADMIN' ? '/admin' : marketplace.user?.role === 'MERCHANT' ? '/seller' : '/'">返回首页</RouterLink>
  </section>
</template>
