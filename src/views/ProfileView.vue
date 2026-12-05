<script setup lang="ts">
import { computed, reactive, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import { roleNames } from '../auth'
import { activeRole, guestRole, marketplace, pushToast, saveProfile, signOut } from '../store/marketplace'

const router = useRouter()
const form = reactive({ username: '', displayName: '', currentPassword: '', newPassword: '', confirmation: '' })
const name = computed(() => marketplace.user?.displayName ?? '游客')
const avatar = computed(() => Array.from(name.value)[0])
const identity = computed(() => activeRole.value ? roleNames[activeRole.value] : '')
const credentialsChanged = computed(() => form.username.trim().toLowerCase() !== marketplace.user?.username || !!form.newPassword)

watch(() => marketplace.user?.id, resetProfile, { immediate: true })

function resetProfile() {
  Object.assign(form, {
    username: marketplace.user?.username ?? '', displayName: marketplace.user?.displayName ?? '',
    currentPassword: '', newPassword: '', confirmation: '',
  })
}
async function submit() {
  if (form.newPassword !== form.confirmation) {
    pushToast('两次输入的新密码不一致', 'error')
    return
  }
  const saved = await saveProfile({
    username: form.username.trim(), displayName: form.displayName.trim(),
    currentPassword: form.currentPassword || undefined, newPassword: form.newPassword || undefined,
  })
  if (saved) resetProfile()
}
async function leave() {
  await signOut()
  if (!marketplace.user) await router.replace('/login')
}
</script>

<template>
  <div class="page-shell profile-page">
    <header class="page-masthead">
      <h1><span class="marker-word">我的</span></h1>
    </header>
    <section class="profile-panel" aria-label="个人资料">
      <div class="profile-identity">
        <span class="profile-avatar" aria-hidden="true">{{ avatar }}</span>
        <div><h2>{{ name }}</h2><p>{{ identity }}{{ guestRole ? ' · 游客模式' : ` · @${marketplace.user?.username}` }}</p></div>
      </div>
      <template v-if="guestRole">
        <p>登录后即可使用自己的账号和业务记录。</p>
        <RouterLink :to="guestRole === 'MERCHANT' ? '/login?next=/seller' : '/login'" class="button button-primary">登录 / 注册 <AppIcon name="arrowRight" :size="16" /></RouterLink>
      </template>
      <p v-else-if="marketplace.reviewSession">当前通过管理员访问链接进入，账号资料由管理员本人管理。</p>
      <form v-else class="profile-form" @submit.prevent="submit">
        <label class="field-label">登录账号<input v-model.trim="form.username" name="username" autocomplete="username" required pattern="[a-zA-Z0-9_]{3,32}" minlength="3" maxlength="32" /></label>
        <label class="field-label">用户名<input v-model.trim="form.displayName" name="displayName" autocomplete="nickname" required maxlength="40" /></label>
        <label class="field-label">新密码<input v-model="form.newPassword" type="password" autocomplete="new-password" minlength="8" maxlength="72" placeholder="选填，至少 8 位" /></label>
        <label v-if="form.newPassword" class="field-label">确认新密码<input v-model="form.confirmation" type="password" autocomplete="new-password" required minlength="8" maxlength="72" /></label>
        <label v-if="credentialsChanged" class="field-label">当前密码<input v-model="form.currentPassword" type="password" autocomplete="current-password" required maxlength="72" /></label>
        <button type="submit" class="button button-primary" :disabled="marketplace.busy">保存资料</button>
      </form>
      <button type="button" class="text-action profile-signout" :disabled="marketplace.busy" @click="leave"><AppIcon name="logOut" :size="16" />{{ guestRole ? '退出游客模式' : '退出登录' }}</button>
    </section>
  </div>
</template>
