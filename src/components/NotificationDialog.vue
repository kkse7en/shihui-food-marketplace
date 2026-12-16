<script setup lang="ts">
import { ref, toRef, watch } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../icons/AppIcon.vue'
import { useDialog } from '../composables/useDialog'
import { api } from '../api'
import type { Notification } from '../types'
import { marketplace, pushToast, readNotifications, unreadCount } from '../store/marketplace'
import { formatDateTime } from '../utils/format'
const props = defineProps<{ open: boolean }>()
const emit = defineEmits<{ close: [] }>()
useDialog(toRef(props, 'open'), () => emit('close'))

const items = ref<Notification[]>([])
const loading = ref(false)
const hasMore = ref(false)
watch([() => props.open, () => marketplace.user?.id], ([open]) => {
  items.value = open ? marketplace.notifications : []
  hasMore.value = items.value.length === 100
}, { immediate: true })
watch(() => marketplace.notifications, latest => {
  if (!props.open) return
  const last = latest.at(-1)
  const older = last ? items.value.filter(item => item.sequenceNo < last.sequenceNo) : []
  items.value = [...latest, ...older]
  if (!older.length) hasMore.value = latest.length === 100
})

async function loadMore() {
  const last = items.value.at(-1)
  if (!last || loading.value) return
  loading.value = true
  try {
    const page = await api<Notification[]>('/notifications?before=' + last.sequenceNo)
    if (items.value.at(-1)?.id !== last.id) return
    items.value = [...items.value, ...page]
    hasMore.value = page.length === 100
  } catch { pushToast('无法加载更多消息，请重试', 'error') }
  finally { loading.value = false }
}

async function markRead() {
  const through = items.value[0]?.sequenceNo
  if (through && await readNotifications(through)) {
    for (const item of items.value) if (item.sequenceNo <= through) item.isRead = true
  }
}
</script>
<template>
  <Teleport to="body"><Transition name="overlay">
    <div v-if="open" class="modal-backdrop" @click.self="emit('close')">
      <section ref="dialog" tabindex="-1" class="notification-sheet" role="dialog" aria-modal="true" aria-label="消息中心">
        <header><h2><AppIcon name="bell" :size="20" />消息中心<span v-if="unreadCount" class="catalog-count">{{ unreadCount }}</span></h2><button class="icon-button" type="button" aria-label="关闭消息中心" @click="emit('close')"><AppIcon name="close" :size="20" replay /></button></header>
        <div class="notification-toolbar"><span class="connection-state" :class="{ online: marketplace.connected }"><i />{{ marketplace.connected ? '消息已连接' : '正在重连' }}</span><button class="text-action" type="button" :disabled="!unreadCount || marketplace.busy || loading" @click="markRead"><AppIcon name="checkAll" :size="16" replay />全部已读</button></div>
        <div v-if="items.length" class="notification-list">
          <RouterLink v-for="item in items" :key="item.id" :to="item.link" class="notification-item" :class="{ unread: !item.isRead }" @click="emit('close')"><strong>{{ item.title }}</strong><p>{{ item.message }}</p><time>{{ formatDateTime(item.createdAt) }}</time></RouterLink>
          <button v-if="hasMore" class="button button-paper history-more" type="button" :disabled="loading || marketplace.busy" @click="loadMore">加载更早消息</button>
        </div>
        <div v-else class="notification-empty"><AppIcon name="bell" :size="28" /><p>暂时没有新消息</p></div>
      </section>
    </div>
  </Transition></Teleport>
</template>
