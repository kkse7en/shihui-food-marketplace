<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import { useDialog } from '../composables/useDialog'
import { roleHome, roleNames } from '../auth'
import { activeRole, cartCount, customerOrders, favoriteIds, guestRole, marketplace, pushToast, saveProfile, signOut } from '../store/marketplace'
import type { IconName } from '../icons'

const router = useRouter()
const editing = ref(false)
const changingPassword = ref(false)
const avatarLoading = ref(false)
const form = reactive({ username: '', displayName: '', avatar: '', currentPassword: '', newPassword: '', confirmation: '' })
const name = computed(() => marketplace.user?.displayName ?? (guestRole.value === 'ADMIN' ? '管理员访客' : '游客'))
const avatar = computed(() => Array.from(name.value)[0])
const identity = computed(() => activeRole.value ? roleNames[activeRole.value] : '')
const credentialsChanged = computed(() => form.username.trim().toLowerCase() !== marketplace.user?.username || changingPassword.value)
const links = computed<{ path: string; label: string; icon: IconName; tone: string; count?: number }[]>(() => {
  if (activeRole.value === 'CUSTOMER') return [
    { path: '/favorites', label: '我的收藏', icon: 'heart', tone: 'peach', count: favoriteIds.value.length },
    { path: '/orders', label: '我的订单', icon: 'clipboardCheck', tone: 'blue', count: customerOrders.value.length },
    { path: '/cart', label: '购物袋', icon: 'shoppingBag', tone: 'green', count: cartCount.value },
  ]
  if (activeRole.value === 'MERCHANT') return [{ path: '/seller', label: '商家工作台', icon: 'store', tone: 'green' }]
  return [{ path: '/admin', label: '平台管理', icon: 'shieldCheck', tone: 'green' }]
})

let avatarRequest = 0
function closeEditor() {
  avatarRequest += 1
  avatarLoading.value = false
  editing.value = false
  changingPassword.value = false
  form.currentPassword = form.newPassword = form.confirmation = ''
}
useDialog(editing, closeEditor)
watch(() => marketplace.user?.id, closeEditor)

function editProfile() {
  if (!marketplace.user) return
  Object.assign(form, {
    username: marketplace.user.username, displayName: marketplace.user.displayName,
    avatar: marketplace.user.avatar ?? '', currentPassword: '', newPassword: '', confirmation: '',
  })
  changingPassword.value = false
  editing.value = true
}

async function selectAvatar(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  input.value = ''
  if (!['image/jpeg', 'image/png', 'image/webp', 'image/avif', 'image/gif'].includes(file.type) || file.size > 10 * 1024 * 1024) {
    pushToast('请选择 10 MB 以内的 JPG、PNG、WebP、AVIF 或 GIF 图片', 'error')
    return
  }
  const request = ++avatarRequest
  const url = URL.createObjectURL(file)
  avatarLoading.value = true
  try {
    const image = new Image()
    image.src = url
    await image.decode()
    if (request !== avatarRequest) return
    const side = Math.min(image.naturalWidth, image.naturalHeight)
    const canvas = document.createElement('canvas')
    canvas.width = canvas.height = 160
    const context = canvas.getContext('2d', { alpha: false })
    if (!side || !context) throw new Error('无法读取图片')
    context.fillStyle = '#ffffff'
    context.fillRect(0, 0, 160, 160)
    context.drawImage(image, (image.naturalWidth - side) / 2, (image.naturalHeight - side) / 2, side, side, 0, 0, 160, 160)
    form.avatar = canvas.toDataURL('image/jpeg', .8)
  } catch {
    if (request === avatarRequest) pushToast('无法读取这张图片，请换一张试试', 'error')
  } finally {
    URL.revokeObjectURL(url)
    if (request === avatarRequest) avatarLoading.value = false
  }
}

async function submit() {
  if (avatarLoading.value) return
  if (changingPassword.value && form.newPassword !== form.confirmation) {
    pushToast('两次输入的新密码不一致', 'error')
    return
  }
  const saved = await saveProfile({
    username: form.username.trim(), displayName: form.displayName.trim(),
    avatar: form.avatar === (marketplace.user?.avatar ?? '') ? undefined : form.avatar,
    currentPassword: credentialsChanged.value ? form.currentPassword : undefined,
    newPassword: changingPassword.value ? form.newPassword : undefined,
  })
  if (saved) closeEditor()
}

async function leave() {
  await signOut()
  if (!marketplace.user) await router.replace('/login')
}
</script>

<template>
  <div class="page-shell profile-page">
    <header class="page-masthead"><h1><span class="marker-word">我的</span></h1></header>
    <div class="profile-stack">
      <section class="profile-panel profile-identity" aria-label="个人资料">
        <span class="profile-avatar" aria-hidden="true"><img v-if="marketplace.user?.avatar" :src="marketplace.user.avatar" alt="" /><template v-else>{{ avatar }}</template></span>
        <div class="profile-name">
          <h2>{{ name }}</h2>
          <p v-if="marketplace.user"><span class="profile-login-name" :title="marketplace.user.username">@{{ marketplace.user.username }}</span><span>· {{ identity }}</span></p>
          <p v-else>{{ guestRole === 'ADMIN' ? '演示后台' : `${identity} · 游客模式` }}</p>
        </div>
        <button v-if="marketplace.user && !marketplace.reviewSession" type="button" class="button button-paper profile-edit" @click="editProfile">编辑资料 <AppIcon name="chevronRight" :size="15" /></button>
        <RouterLink v-else-if="guestRole" class="button button-paper profile-edit" :to="guestRole === 'ADMIN' ? '/login?admin=account' : { name: 'login', query: { next: roleHome(guestRole) } }">{{ guestRole === 'ADMIN' ? '账号登录' : '登录 / 注册' }}</RouterLink>
      </section>

      <nav class="profile-links" aria-label="常用功能" v-reveal>
        <RouterLink v-for="item in links" :key="item.path" :to="item.path" class="profile-row">
          <span class="profile-row-icon" :data-tone="item.tone"><AppIcon :name="item.icon" :size="19" replay /></span>
          <strong>{{ item.label }}</strong>
          <span v-if="item.count" class="profile-row-count">{{ item.count }}</span>
          <AppIcon name="chevronRight" :size="16" />
        </RouterLink>
      </nav>
      <button type="button" class="profile-row profile-signout" :disabled="marketplace.busy" @click="leave">
        <span class="profile-row-icon" data-tone="peach"><AppIcon name="logOut" :size="18" /></span>
        <strong>{{ guestRole === 'ADMIN' ? '退出演示' : guestRole ? '退出游客模式' : '退出登录' }}</strong>
        <AppIcon name="chevronRight" :size="16" />
      </button>
    </div>

    <Teleport to="body">
      <Transition name="overlay">
        <div v-if="editing" class="modal-backdrop" @click.self="closeEditor">
          <section ref="dialog" class="profile-editor" role="dialog" aria-modal="true" aria-labelledby="profile-editor-title" tabindex="-1">
            <header><h2 id="profile-editor-title">编辑资料</h2><button class="icon-button" type="button" aria-label="关闭编辑资料" @click="closeEditor"><AppIcon name="close" /></button></header>
            <form class="profile-form" @submit.prevent="submit">
              <div class="profile-avatar-edit">
                <span class="profile-avatar" aria-hidden="true"><img v-if="form.avatar" :src="form.avatar" alt="" /><template v-else>{{ Array.from(form.displayName)[0] || avatar }}</template></span>
                <div class="profile-avatar-actions">
                  <label class="button button-paper avatar-upload">{{ avatarLoading ? '正在读取' : '更换头像' }}<input type="file" accept="image/jpeg,image/png,image/webp,image/avif,image/gif" :disabled="avatarLoading" @change="selectAvatar" /></label>
                  <button v-if="form.avatar" class="text-action" type="button" :disabled="avatarLoading" @click="form.avatar = ''">移除</button>
                </div>
              </div>
              <label class="field-label">用户名<input v-model.trim="form.displayName" name="displayName" autocomplete="nickname" required maxlength="40" /></label>
              <label class="field-label">登录账号<input v-model.trim="form.username" name="username" autocomplete="username" required pattern="[a-zA-Z0-9_]{3,32}" minlength="3" maxlength="32" /></label>
              <button class="text-action password-switch" type="button" :aria-expanded="changingPassword" aria-controls="profile-password-fields" @click="changingPassword = !changingPassword"><AppIcon name="lock" :size="15" />{{ changingPassword ? '取消修改密码' : '修改密码' }}</button>
              <label v-if="credentialsChanged" class="field-label">当前密码<input v-model="form.currentPassword" type="password" autocomplete="current-password" required maxlength="72" /></label>
              <div v-if="changingPassword" id="profile-password-fields" class="profile-password-fields">
                <label class="field-label">新密码<input v-model="form.newPassword" type="password" autocomplete="new-password" required minlength="8" maxlength="72" placeholder="至少 8 位" /></label>
                <label class="field-label">确认新密码<input v-model="form.confirmation" type="password" autocomplete="new-password" required minlength="8" maxlength="72" /></label>
              </div>
              <button type="submit" class="button button-primary profile-save" :disabled="marketplace.busy || avatarLoading">保存资料</button>
            </form>
          </section>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>
