<script setup lang="ts">
import { toRef } from 'vue'
import { Bell, CheckCheck, X } from 'lucide-vue-next'
import { useDialog } from '../composables/useDialog'
import { marketplace, readNotifications, unreadCount } from '../store/marketplace'
const props = defineProps<{ open: boolean }>()
const emit = defineEmits<{ close: [] }>()
const { dialog } = useDialog(toRef(props, 'open'), () => emit('close'))
</script>
<template>
  <Teleport to="body"><Transition name="overlay">
    <div v-if="open" class="modal-backdrop" @click.self="emit('close')">
      <section ref="dialog" tabindex="-1" class="notification-sheet" role="dialog" aria-modal="true" aria-label="消息中心">
        <header><h2><Bell :size="20" />消息中心<span v-if="unreadCount" class="catalog-count">{{ unreadCount }}</span></h2><button class="icon-button" type="button" aria-label="关闭消息中心" @click="emit('close')"><X :size="20" /></button></header>
        <div class="notification-toolbar"><span class="connection-state" :class="{ online: marketplace.connected }"><i />{{ marketplace.connected ? '消息已连接' : '正在重连' }}</span><button class="text-action" type="button" :disabled="!unreadCount || marketplace.busy" @click="readNotifications"><CheckCheck :size="16" />全部已读</button></div>
        <div v-if="marketplace.notifications.length" class="notification-list">
          <RouterLink v-for="item in marketplace.notifications" :key="item.id" :to="item.link" class="notification-item" :class="{ unread: !item.isRead }" @click="emit('close')"><strong>{{ item.title }}</strong><p>{{ item.message }}</p><time>{{ item.createdAt.replace('T', ' ').slice(0, 16) }}</time></RouterLink>
        </div>
        <div v-else class="notification-empty"><Bell :size="28" /><p>暂时没有新消息</p></div>
      </section>
    </div>
  </Transition></Teleport>
</template>
