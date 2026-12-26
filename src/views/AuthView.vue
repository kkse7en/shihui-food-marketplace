<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import type { IconName } from '../icons'
import brandMark from '../assets/shihui-mark.png'
import { useDragSwitch } from '../composables/useDragSwitch'
import { marketplace, refreshState, setGuestRole, signIn, signInForReview } from '../store/marketplace'
import { roleHome, roleNames } from '../auth'
import type { Account } from '../types'

const roles: { id: Account['role']; label: string; icon: IconName }[] = [
  { id: 'CUSTOMER', label: '顾客', icon: 'shoppingBag' },
  { id: 'MERCHANT', label: '商家', icon: 'store' },
  { id: 'ADMIN', label: '管理员', icon: 'shieldCheck' },
]

const proofs = [
  { value: '附近', label: '发现小店' },
  { value: '今日', label: '新鲜余量' },
  { value: '自提', label: '到店领取' },
]

const route = useRoute()
const router = useRouter()
const reviewToken = /^#review=([a-f0-9]{64})$/.exec(route.hash)?.[1]
const initialRole: Account['role'] = reviewToken || route.query.admin === 'account' || route.query.next === '/admin' ? 'ADMIN' : route.query.next === '/seller' ? 'MERCHANT' : 'CUSTOMER'
const role = ref<Account['role']>(initialRole)
const register = ref(false)
const reveal = ref(false)
const error = ref('')
const form = reactive({ username: '', password: '', displayName: '', confirmation: '' })
const review = computed(() => role.value === 'ADMIN' && reviewToken)
const title = computed(() => role.value === 'ADMIN' ? '管理员入口' : register.value ? '初次见面' : '好食在等你')
const picker = ref<HTMLElement | null>(null)
const drag = useDragSwitch({
  track: picker,
  items: () => [...(picker.value?.querySelectorAll('label') ?? [])],
  active: () => roles.findIndex(item => item.id === role.value),
  onSelect(index) {
    const next = roles[index]
    if (next && next.id !== role.value) resetMode(next.id, register.value)
  },
})

function resetMode(next: Account['role'], registering: boolean) {
  if (marketplace.busy) return
  role.value = next
  register.value = next !== 'ADMIN' && registering
  form.password = form.confirmation = error.value = ''
  reveal.value = false
}

async function submit() {
  if (marketplace.busy) return
  error.value = ''
  if (register.value && form.password !== form.confirmation) {
    error.value = '两次输入的密码不一致'
    return
  }
  const result = review.value
    ? await signInForReview(review.value)
    : await signIn(form.username.trim(), form.password, role.value, register.value ? form.displayName.trim() : undefined)
  if (!result.ok || !marketplace.user) {
    error.value = result.message
    return
  }
  const home = roleHome(marketplace.user.role)
  const next = typeof route.query.next === 'string' ? route.query.next.split('?')[0] : ''
  const allowed = marketplace.user.role === 'CUSTOMER' ? ['/', '/cart', '/favorites', '/orders', '/profile'] : [home, '/profile']
  await router.replace(next && allowed.includes(next) ? next : home)
}

async function enterGuest() {
  setGuestRole(role.value)
  marketplace.authOpen = false
  await router.replace(roleHome(role.value))
}
</script>

<template>
  <main class="auth-page" id="main-content" :data-role="role.toLowerCase()">
    <div class="auth-shell">
      <aside class="auth-story" aria-hidden="true">
        <div class="auth-story-copy">
          <p class="auth-eyebrow"><i />每日余量 · 到店自提</p>
          <h1>今天的好味道，<br />不该被扔掉<span class="auth-period">。</span></h1>
          <p class="auth-lede">附近小店每天把没卖完的好食留给你。价格更轻，味道不变。</p>
        </div>
        <ul class="auth-proof">
          <li v-for="item in proofs" :key="item.label"><strong>{{ item.value }}</strong><span>{{ item.label }}</span></li>
        </ul>
      </aside>
      <section class="auth-panel">
        <a class="auth-brand-row" href="/login" aria-label="拾惠登录">
          <img class="brand-mark" :src="brandMark" width="38" height="38" alt="" />
          <span class="brand-type"><strong>拾惠</strong><small>每日余量好食</small></span>
        </a>
        <div class="auth-form-heading">
          <h2 id="auth-title">{{ title }}</h2>
          <button v-if="role !== 'ADMIN'" class="auth-mode-switch" type="button" :disabled="marketplace.busy" @click="resetMode(role, !register)">
            {{ register ? '返回登录' : '注册账号' }} <AppIcon name="arrowRight" :size="15" replay />
          </button>
        </div>
        <fieldset ref="picker" class="auth-role-picker" :class="{ 'is-dragging': drag.dragging.value }"
          :disabled="marketplace.busy" @pointerdown="drag.onPointerDown" @pointermove="drag.onPointerMove"
          @pointerup="drag.finish" @pointercancel="drag.cancel" @lostpointercapture="drag.cancel" @click.capture="drag.onClickCapture">
          <legend class="sr-only">选择登录身份</legend>
          <span class="switch-lens" aria-hidden="true" />
          <label v-for="item in roles" :key="item.id" :class="{ selected: role === item.id }">
            <input type="radio" name="role" :value="item.id" :checked="role === item.id" @change="resetMode(item.id, register)" />
            <AppIcon :name="item.icon" :size="17" :stroke="1.8" replay /><span>{{ item.label }}</span>
          </label>
        </fieldset>
        <div v-if="marketplace.error && !error" class="auth-error" role="alert">
          <AppIcon name="alert" :size="16" /><span>{{ marketplace.error }}</span>
          <button type="button" @click="refreshState()">重试</button>
        </div>
        <form class="entry-form" :aria-busy="marketplace.busy" @submit.prevent="submit">
          <fieldset :disabled="marketplace.busy">
            <label v-if="register" class="field-label" for="auth-display-name">称呼
              <input id="auth-display-name" v-model.trim="form.displayName" name="displayName" autocomplete="nickname" required maxlength="40" placeholder="怎么称呼你" />
            </label>
            <template v-if="!review">
              <label class="field-label" for="auth-username">账号
                <input id="auth-username" v-model.trim="form.username" name="username" autocomplete="username" autocapitalize="none" spellcheck="false" required pattern="[a-zA-Z0-9_]{3,32}" minlength="3" maxlength="32" :placeholder="register ? '3—32 位字母、数字或下划线' : '输入你的账号'" title="3 至 32 位字母、数字或下划线" />
              </label>
              <div class="field-label">
                <label for="auth-password">密码</label>
                <div class="password-field">
                  <input id="auth-password" v-model="form.password" name="password" :type="reveal ? 'text' : 'password'" :autocomplete="register ? 'new-password' : 'current-password'" required minlength="8" maxlength="72" :placeholder="register ? '至少 8 位字符' : '输入你的密码'" :aria-describedby="error ? 'auth-error' : undefined" />
                  <button type="button" :aria-label="reveal ? '隐藏密码' : '显示密码'" :aria-pressed="reveal" @pointerdown.prevent @click="reveal = !reveal">
                    <AppIcon :name="reveal ? 'eyeOff' : 'eye'" :size="19" />
                  </button>
                </div>
              </div>
            </template>
            <label v-if="register" class="field-label" for="auth-confirmation">确认密码
              <input id="auth-confirmation" v-model="form.confirmation" name="confirmation" type="password" autocomplete="new-password" required minlength="8" maxlength="72" placeholder="再输入一次密码" />
            </label>
            <p v-if="error" id="auth-error" class="auth-error" role="alert"><AppIcon name="alert" :size="16" /><span>{{ error }}</span></p>
            <button class="button button-primary auth-submit" type="submit">
              <span class="auth-submit-label">
                <AppIcon v-if="marketplace.busy" name="loader" :size="18" />
                {{ marketplace.busy ? '正在验证' : review ? '进入管理员端' : register ? `注册${roleNames[role]}账号` : '登录拾惠' }}
              </span>
              <AppIcon v-if="!marketplace.busy" name="arrowRight" :size="18" replay />
            </button>
          </fieldset>
        </form>
        <button v-if="!register && !review" type="button" class="button auth-guest" :disabled="marketplace.busy" @click="enterGuest">{{ role === 'ADMIN' ? '游客预览后台' : `以${roleNames[role]}游客身份体验` }}</button>
        <p v-if="register && role === 'MERCHANT'" class="entry-footnote">注册后完善门店资料，审核通过即可开店。</p>
      </section>
    </div>
  </main>
</template>
