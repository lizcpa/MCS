<script setup>
import { ref, watch, onMounted, nextTick, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../stores/user'
import { useChatStore } from '../stores/chat'
import { chatApi } from '../api/chat'

const props = defineProps({
  ticketId: { type: Number, required: true },
  defaultTo: { type: String, default: '' },
  aiAutoReply: { type: Boolean, default: false },
})

const emit = defineEmits(['human-takeover'])

const userStore = useUserStore()
const chatStore = useChatStore()

const toUser = ref(props.defaultTo || '')
const inputText = ref('')
const listRef = ref(null)
const fileInputRef = ref(null)
const uploading = ref(false)
const aiStreaming = ref(false)

const messages = computed(() => chatStore.messagesByTicket[props.ticketId] || [])

async function loadHistory() {
  try {
    const data = await chatApi.getHistory(props.ticketId)
    chatStore.setHistory(props.ticketId, data || [])
  } catch { chatStore.setHistory(props.ticketId, []) }
  await nextTick()
  scrollToBottom()
}

function scrollToBottom() {
  if (listRef.value) listRef.value.scrollTop = listRef.value.scrollHeight
}

function formatTime(t) {
  if (!t) return ''
  const d = new Date(t)
  if (isNaN(d.getTime())) return t
  const pad = (n) => String(n).padStart(2, '0')
  return `${pad(d.getHours())}:${pad(d.getMinutes())}`
}

async function send() {
  const content = inputText.value.trim()
  if (!content) return
  if (!toUser.value.trim()) { ElMessage.warning('请先填写聊天对象用户名'); return }
  if (!chatStore.connected) { ElMessage.warning('聊天未连接'); return }

  const tempId = `local-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`
  chatStore.pushLocal(props.ticketId, {
    tempId, ticketId: props.ticketId, from: userStore.username,
    to: toUser.value.trim(), content, timestamp: new Date().toISOString(), status: 'sending',
  })
  inputText.value = ''
  nextTick(scrollToBottom)

  try {
    chatStore.sendMessage({
      ticketId: props.ticketId, from: userStore.username,
      to: toUser.value.trim(), content, tempId,
    })
    if (props.aiAutoReply) emit('human-takeover')
    setTimeout(() => {
      const list = chatStore.messagesByTicket[props.ticketId] || []
      const m = list.find((m) => m.tempId === tempId)
      if (m && m.status === 'sending') chatStore.replaceLocal(props.ticketId, tempId, { ...m, status: 'sent' })
    }, 1500)
  } catch (e) {
    chatStore.markFailed(props.ticketId, tempId)
    ElMessage.error(e.message || '发送失败')
  }
}

// 上传文件/图片
async function handleFileSelect(e) {
  const file = e.target?.files?.[0] || e.raw
  if (!file) return
  if (!toUser.value.trim()) { ElMessage.warning('请先填写聊天对象'); return }

  uploading.value = true
  try {
    const att = await chatApi.uploadFile(props.ticketId, file)
    const tempId = `local-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`

    chatStore.pushLocal(props.ticketId, {
      tempId, ticketId: props.ticketId, from: userStore.username,
      to: toUser.value.trim(), content: `[文件] ${att.fileName}`,
      attachmentId: att.id, attachmentUrl: att.url, attachmentName: att.fileName,
      timestamp: new Date().toISOString(), status: 'sending',
    })
    nextTick(scrollToBottom)

    chatStore.sendMessage({
      ticketId: props.ticketId, from: userStore.username,
      to: toUser.value.trim(), content: `[文件] ${att.fileName}`,
      attachmentId: att.id, attachmentUrl: att.url, attachmentName: att.fileName,
      tempId,
    })

    setTimeout(() => {
      const list = chatStore.messagesByTicket[props.ticketId] || []
      const m = list.find((m) => m.tempId === tempId)
      if (m && m.status === 'sending') chatStore.replaceLocal(props.ticketId, tempId, { ...m, status: 'sent' })
    }, 1500)
  } catch { ElMessage.error('上传失败') }
  finally { uploading.value = false; if (fileInputRef.value) fileInputRef.value.value = '' }
}

// 撤回消息
function handleRevoke(msg) {
  if (!msg.messageId && !msg.id) return
  chatStore.sendRevoke(props.ticketId, msg.messageId || msg.id)
}

// 标记已读(打开面板时)
async function markRead() {
  if (props.ticketId) await chatStore.markAsRead(props.ticketId)
}

// 手动触发 AI 流式回复
function triggerAiStream() {
  if (!props.ticketId || !toUser.value.trim() || aiStreaming.value) return
  aiStreaming.value = true

  // 先在本地插入一条空的流式 AI 消息
  chatStore.pushLocal(props.ticketId, {
    ticketId: props.ticketId, from: 'AI-Assistant', to: toUser.value.trim(),
    content: '', type: 'CHAT', isAi: true, streaming: true, status: 'sent',
    timestamp: new Date().toISOString(),
  })
  nextTick(scrollToBottom)

  // 通过 SSE 接收流式数据
  const es = chatApi.streamAiReply(props.ticketId, toUser.value.trim(), userStore.token)

  es.addEventListener('done', (e) => {
    aiStreaming.value = false
    es.close()
    nextTick(scrollToBottom)
  })

  es.addEventListener('error', () => {
    aiStreaming.value = false
    es.close()
  })
}

function openUrl(url) { window.open(url) }

function isImage(url) {
  if (!url) return false
  return /\.(jpg|jpeg|png|gif|bmp|webp|svg)(\?.*)?$/i.test(url)
}

function avatarColor(name) {
  if (!name) return '#909399'
  const colors = ['#f56c6c', '#67c23a', '#409eff', '#e6a23c', '#9c27b0', '#00bcd4', '#ff5722']
  let hash = 0
  for (let i = 0; i < name.length; i++) hash = (hash * 31 + name.charCodeAt(i)) | 0
  return colors[Math.abs(hash) % colors.length]
}
function avatarChar(name) { return (name || '?').slice(0, 1).toUpperCase() }

watch(() => props.ticketId, () => {
  toUser.value = props.defaultTo || ''
  loadHistory()
  markRead()
}, { immediate: true })

watch(() => messages.value.length, () => nextTick(scrollToBottom))

onMounted(() => {
  if (!chatStore.connected && !chatStore.connecting && userStore.token) chatStore.connect(userStore.token)
})
</script>

<template>
  <div class="chat-panel">
    <div class="chat-header">
      <span class="title">与 <b>{{ toUser || '(未指定)' }}</b> 对话</span>
      <span class="meta">
        <span class="status" :class="{ connected: chatStore.connected }">
          {{ chatStore.connected ? '● 在线' : '○ 离线' }}
        </span>
      </span>
    </div>

    <div class="chat-to">
      <span class="label">聊天对象:</span>
      <el-input v-model="toUser" size="small" placeholder="对方用户名" style="width: 200px" />
    </div>

    <div ref="listRef" class="chat-list">
      <div v-if="!messages.length" class="empty">暂无消息,开始聊天吧</div>
      <div v-for="(m, i) in messages" :key="m.id || m.tempId || i"
        :class="['msg-row', { mine: m.from === userStore.username }]">
        <!-- 对方(左) -->
        <template v-if="m.from !== userStore.username">
          <div class="avatar" :style="{ background: m.isAi || m.from === 'AI-Assistant' ? '#8b5cf6' : avatarColor(m.from) }">
            {{ m.isAi || m.from === 'AI-Assistant' ? 'AI' : avatarChar(m.from) }}
          </div>
          <div class="bubble-wrap left">
            <div class="meta">
              {{ m.isAi || m.from === 'AI-Assistant' ? 'AI 助手' : m.from }} · {{ formatTime(m.timestamp || m.createdAt) }}
            </div>
            <div v-if="m.isRevoked" class="bubble other revoked">该消息已撤回</div>
            <div v-else class="bubble other">
              <span v-if="m.isAi || m.from === 'AI-Assistant'" class="ai-badge">AI</span>
              <!-- 图片消息 -->
              <template v-if="m.attachmentUrl && isImage(m.attachmentUrl)">
                <img :src="'/api' + m.attachmentUrl" class="chat-image" @click="openUrl('/api' + m.attachmentUrl)" />
              </template>
              <!-- 文件消息 -->
              <template v-else-if="m.attachmentUrl">
                <a :href="'/api' + m.attachmentUrl" target="_blank" class="file-link">{{ m.attachmentName || m.content }}</a>
              </template>
              <template v-else>{{ m.content }}<span v-if="m.streaming" class="streaming-cursor">|</span></template>
            </div>
          </div>
        </template>
        <!-- 我(右) -->
        <template v-else>
          <div class="bubble-wrap right">
            <div class="meta">
              {{ formatTime(m.timestamp || m.createdAt) }}
              <span v-if="m.status === 'sending'">· 发送中…</span>
              <span v-else-if="m.status === 'failed'">· 发送失败</span>
              <span v-else-if="m.isRead">· 已读</span>
              <span v-else-if="m.status === 'sent'">· 已送达</span>
            </div>
            <div v-if="m.isRevoked" class="bubble me revoked">该消息已撤回</div>
            <div v-else :class="['bubble', 'me', { failed: m.status === 'failed' }]">
              <!-- 图片消息 -->
              <template v-if="m.attachmentUrl && isImage(m.attachmentUrl)">
                <img :src="'/api' + m.attachmentUrl" class="chat-image" @click="openUrl('/api' + m.attachmentUrl)" />
              </template>
              <!-- 文件消息 -->
              <template v-else-if="m.attachmentUrl">
                <a :href="'/api' + m.attachmentUrl" target="_blank" class="file-link">{{ m.attachmentName || m.content }}</a>
              </template>
              <template v-else>{{ m.content }}</template>
              <!-- 撤回按钮 -->
              <span v-if="m.status === 'sent' && !m.isRevoked && (m.messageId || m.id)" class="revoke-btn" @click="handleRevoke(m)">撤回</span>
            </div>
          </div>
          <div class="avatar" :style="{ background: avatarColor(m.from) }">{{ avatarChar(m.from) }}</div>
        </template>
      </div>
    </div>

    <div class="chat-input">
      <input ref="fileInputRef" type="file" style="display:none" @change="handleFileSelect" />
      <el-button size="small" :loading="uploading" :disabled="!chatStore.connected" @click="fileInputRef?.click()">+</el-button>
      <el-button size="small" type="success" :loading="aiStreaming" :disabled="!chatStore.connected || aiStreaming" @click="triggerAiStream">AI</el-button>
      <el-input v-model="inputText" type="textarea" :rows="2"
        placeholder="输入消息,Enter 发送" :disabled="!chatStore.connected"
        @keydown.enter.exact.prevent="send" />
      <el-button type="primary" :disabled="!inputText.trim() || !chatStore.connected" @click="send">发送</el-button>
    </div>
  </div>
</template>

<style scoped>
.chat-panel { display: flex; flex-direction: column; border: 1px solid #e5e7eb; border-radius: 6px; background: #fff; height: 460px; overflow: hidden; }
.chat-header { padding: 10px 14px; border-bottom: 1px solid #e5e7eb; display: flex; justify-content: space-between; align-items: center; font-size: 13px; background: #fafbfc; }
.chat-header .title b { color: #2563eb; }
.chat-header .status { color: #f56c6c; font-size: 12px; }
.chat-header .status.connected { color: #67c23a; }
.chat-to { padding: 8px 14px; display: flex; align-items: center; gap: 8px; border-bottom: 1px solid #e5e7eb; background: #fff; }
.chat-to .label { font-size: 12px; color: #6b7280; }
.chat-list { flex: 1; overflow-y: auto; padding: 14px; background: #f5f7fa; min-height: 200px; }
.chat-list .empty { text-align: center; color: #a3acbd; padding: 60px 0; font-size: 13px; }
.msg-row { display: flex; gap: 10px; margin-bottom: 16px; align-items: flex-start; }
.msg-row.mine { flex-direction: row-reverse; }
.avatar { width: 36px; height: 36px; border-radius: 6px; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 14px; font-weight: 600; flex-shrink: 0; box-shadow: 0 1px 2px rgba(0,0,0,0.1); }
.bubble-wrap { max-width: 70%; display: flex; flex-direction: column; gap: 4px; }
.bubble-wrap.left { align-items: flex-start; }
.bubble-wrap.right { align-items: flex-end; }
.bubble-wrap .meta { font-size: 11px; color: #909399; padding: 0 4px; }
.bubble-wrap.right .meta { text-align: right; }
.bubble { padding: 9px 13px; border-radius: 8px; font-size: 14px; line-height: 1.5; word-break: break-word; white-space: pre-wrap; box-shadow: 0 1px 2px rgba(0,0,0,0.06); position: relative; }
.bubble.other { background: #fff; color: #303133; border: 1px solid #ebeef5; }
.bubble.me { background: #95ec69; color: #1a1a1a; }
.bubble.me.failed { background: #fde2e2; color: #c45656; }
.bubble.revoked { color: #909399; font-style: italic; font-size: 12px; background: #f5f5f5; border: 1px dashed #d0d0d0; }
.ai-badge { display: inline-block; background: #8b5cf6; color: #fff; font-size: 10px; font-weight: 600; padding: 1px 5px; border-radius: 3px; margin-right: 4px; vertical-align: middle; }
.chat-image { max-width: 200px; max-height: 160px; border-radius: 4px; cursor: pointer; display: block; }
.file-link { color: #2563eb; text-decoration: underline; font-size: 13px; }
.revoke-btn { display: inline-block; margin-left: 8px; font-size: 11px; color: #909399; cursor: pointer; }
.revoke-btn:hover { color: #f56c6c; }
.streaming-cursor { animation: blink 0.6s infinite; color: #8b5cf6; font-weight: bold; }
@keyframes blink { 0%, 100% { opacity: 1; } 50% { opacity: 0; } }
.chat-input { display: flex; gap: 8px; padding: 10px 14px; border-top: 1px solid #e5e7eb; background: #fff; align-items: flex-end; }
.chat-input :deep(.el-textarea) { flex: 1; }
</style>
