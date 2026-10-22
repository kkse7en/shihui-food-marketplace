<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ArrowRight, LoaderCircle, X } from 'lucide-vue-next'
import { useDialog } from '../composables/useDialog'
import { marketplace, signIn } from '../store/marketplace'
const register = ref(false)
const form = reactive({ username: '', password: '', displayName: '' })
const { dialog } = useDialog(computed(() => marketplace.authOpen), () => { if (!marketplace.busy) marketplace.authOpen = false })
async function submit() {
  if (await signIn(form.username, form.password, register.value ? form.displayName : undefined)) form.password = ''
}
</script>

<template>
  <Teleport to="body">
    <Transition name="overlay">
      <div v-if="marketplace.authOpen" class="modal-backdrop" @click.self="!marketplace.busy && (marketplace.authOpen = false)">
        <section ref="dialog" class="auth-sheet" role="dialog" aria-modal="true" :aria-label="register ? '注册拾惠' : '登录拾惠'" tabindex="-1">
          <button class="icon-button auth-close" aria-label="关闭登录" type="button" :disabled="marketplace.busy" @click="marketplace.authOpen = false"><X :size="20" /></button>
          <span class="section-kicker">SHI HUI</span>
          <h2>{{ register ? '加入拾惠' : '欢迎回来' }}<span class="masthead-dot">.</span></h2>
          <div class="segmented-control auth-tabs"><button type="button" :class="{ active: !register }" @click="register = false">登录</button><button type="button" :class="{ active: register }" @click="register = true">注册</button></div>
          <form class="auth-form" @submit.prevent="submit">
            <fieldset :disabled="marketplace.busy">
              <label v-if="register" class="field-label">昵称<input v-model.trim="form.displayName" autocomplete="nickname" required maxlength="40" /></label>
              <label class="field-label">账号<input v-model.trim="form.username" autocomplete="username" required pattern="[a-zA-Z0-9_]{3,32}" minlength="3" maxlength="32" title="3 至 32 位字母、数字或下划线" /></label>
              <label class="field-label">密码<input v-model="form.password" type="password" :autocomplete="register ? 'new-password' : 'current-password'" required minlength="8" maxlength="72" /></label>
              <button class="button button-primary" type="submit"><LoaderCircle v-if="marketplace.busy" class="spin" :size="16" /><span>{{ marketplace.busy ? '正在提交' : register ? '创建账号' : '登录' }}</span><ArrowRight v-if="!marketplace.busy" :size="16" /></button>
            </fieldset>
          </form>
        </section>
      </div>
    </Transition>
  </Teleport>
</template>
