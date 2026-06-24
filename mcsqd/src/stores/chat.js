import { defineStore } from 'pinia'
import SockJS from 'sockjs-client'
import { Client } from '@stomp/stompjs'
import { chatApi } from '../api/chat'

/**
 * WebSocket 聊天 store
 */
export const useChatStore = defineStore('chat', {
  state: () => ({
    stompClient: null,
    connected: false,
    connecting: false,
    /** 工单 → 消息列表 */
    messagesByTicket: {},
    /** 工单 → 未读消息数 */
    unreadCounts: {},
  }),
  getters: {
    /** 总未读数 */
    totalUnread: (state) => {
      return Object.values(state.unreadCounts).reduce((sum, c) => sum + c, 0)
    },
  },
  actions: {
    /** 建立 WebSocket 连接 */
    connect(token) {
      if (this.stompClient || this.connected) return

      this.connecting = true
      const client = new Client({
        webSocketFactory: () => new SockJS('/ws'),
        connectHeaders: { Authorization: `Bearer ${token}` },
        reconnectDelay: 3000,
        heartbeatIncoming: 4000,
        heartbeatOutgoing: 4000,
        debug: () => {},

        onConnect: () => {
          this.connected = true
          this.connecting = false
          // 订阅点对点队列
          client.subscribe('/user/queue/messages', (frame) => {
            try {
              const msg = JSON.parse(frame.body)
              this._handleIncoming(msg)
            } catch (e) {
              console.error('解析消息失败', e, frame.body)
            }
          })
          // 连接后拉一次未读数
          this.fetchUnreadCounts()
        },
        onDisconnect: () => { this.connected = false },
        onStompError: (frame) => { console.error('[STOMP ERROR]', frame.headers['message'], frame.body) },
        onWebSocketClose: () => { this.connected = false },
      })

      this.stompClient = client
      client.activate()
    },

    disconnect() {
      if (this.stompClient) {
        this.stompClient.deactivate()
        this.stompClient = null
      }
      this.connected = false
      this.connecting = false
      this.unreadCounts = {}
    },

    /** 发送聊天消息 */
    sendMessage({ ticketId, from, to, content, attachmentId, attachmentUrl, attachmentName, tempId }) {
      if (!this.connected || !this.stompClient) {
        throw new Error('WebSocket 未连接')
      }
      const payload = {
        ticketId, from, to, content,
        type: 'CHAT',
        timestamp: new Date().toISOString(),
      }
      if (tempId) payload.tempId = tempId
      if (attachmentId) payload.attachmentId = attachmentId
      if (attachmentUrl) payload.attachmentUrl = attachmentUrl
      if (attachmentName) payload.attachmentName = attachmentName
      this.stompClient.publish({
        destination: '/app/chat.send',
        body: JSON.stringify(payload),
      })
    },

    /** 发送已读回执 */
    sendReadReceipt(ticketId) {
      if (!this.connected || !this.stompClient) return
      this.stompClient.publish({
        destination: '/app/chat.send',
        body: JSON.stringify({ ticketId, type: 'READ_RECEIPT' }),
      })
    },

    /** 发送撤回消息 */
    sendRevoke(ticketId, messageId) {
      if (!this.connected || !this.stompClient) return
      this.stompClient.publish({
        destination: '/app/chat.send',
        body: JSON.stringify({ ticketId, messageId, type: 'REVOKE' }),
      })
    },

    /** 拉取未读数 */
    async fetchUnreadCounts() {
      try {
        const data = await chatApi.getUnreadCounts()
        this.unreadCounts = data || {}
      } catch { this.unreadCounts = {} }
    },

    /** 标记已读(REST + WebSocket) */
    async markAsRead(ticketId) {
      try {
        await chatApi.markAsRead(ticketId)
        this.unreadCounts = { ...this.unreadCounts, [ticketId]: 0 }
        this.sendReadReceipt(ticketId)
      } catch {}
    },

    setHistory(ticketId, messages) {
      this.messagesByTicket = { ...this.messagesByTicket, [ticketId]: messages || [] }
    },

    pushLocal(ticketId, msg) {
      if (!this.messagesByTicket[ticketId]) this.messagesByTicket[ticketId] = []
      this.messagesByTicket[ticketId] = [...this.messagesByTicket[ticketId], msg]
    },

    replaceLocal(ticketId, tempId, realMsg) {
      const list = this.messagesByTicket[ticketId]
      if (!list) return
      const idx = list.findIndex((m) => m.tempId === tempId)
      if (idx >= 0) {
        this.messagesByTicket[ticketId] = [
          ...list.slice(0, idx),
          { ...list[idx], ...realMsg, status: 'sent' },
          ...list.slice(idx + 1),
        ]
      } else {
        this.messagesByTicket[ticketId] = [...list, { ...realMsg, status: 'sent' }]
      }
    },

    markFailed(ticketId, tempId) {
      const list = this.messagesByTicket[ticketId]
      if (!list) return
      const idx = list.findIndex((m) => m.tempId === tempId)
      if (idx >= 0) {
        this.messagesByTicket[ticketId] = [
          ...list.slice(0, idx), { ...list[idx], status: 'failed' }, ...list.slice(idx + 1),
        ]
      }
    },

    // --- 内部 ---
    _handleIncoming(msg) {
      // AI 流式 chunk:追加到最后一条 AI 消息
      if (msg.type === 'AI_STREAM') {
        const ticketId = msg.ticketId
        if (!ticketId) return
        const list = this.messagesByTicket[ticketId]
        if (list && list.length > 0) {
          const lastIdx = list.length - 1
          const last = list[lastIdx]
          // 如果最后一条是正在流式输出的 AI 消息,追加内容
          if (last.isAi && last.streaming) {
            this.messagesByTicket[ticketId] = [
              ...list.slice(0, lastIdx),
              { ...last, content: last.content + msg.content },
            ]
            return
          }
        }
        // 否则创建一条新的流式 AI 消息
        this.pushLocal(ticketId, {
          ticketId, from: msg.from || 'AI-Assistant', to: msg.to,
          content: msg.content, type: 'CHAT', isAi: true,
          streaming: true, status: 'sent',
          timestamp: msg.timestamp || new Date().toISOString(),
        })
        return
      }

      // AI 完整消息(非流式):如果最后一条是流式消息,替换之
      if (msg.type === 'CHAT' && msg.isAi) {
        const ticketId = msg.ticketId
        if (!ticketId) return
        const list = this.messagesByTicket[ticketId]
        if (list && list.length > 0) {
          const lastIdx = list.length - 1
          const last = list[lastIdx]
          if (last.isAi && last.streaming) {
            this.messagesByTicket[ticketId] = [
              ...list.slice(0, lastIdx),
              { ...last, content: msg.content, streaming: false, status: 'sent', messageId: msg.messageId },
            ]
            return
          }
        }
        // 不是流式追加,直接 push
        this.pushLocal(ticketId, { ...msg, status: 'sent' })
        return
      }

      // 已读回执
      if (msg.type === 'READ_RECEIPT') {
        const ticketId = msg.ticketId
        const list = this.messagesByTicket[ticketId]
        if (list) {
          this.messagesByTicket[ticketId] = list.map(m =>
            m.from === msg.to ? { ...m, isRead: true } : m
          )
        }
        return
      }

      // 撤回
      if (msg.type === 'REVOKE') {
        const ticketId = msg.ticketId
        const list = this.messagesByTicket[ticketId]
        if (list && msg.messageId) {
          this.messagesByTicket[ticketId] = list.map(m =>
            m.messageId === msg.messageId || m.id === msg.messageId
              ? { ...m, isRevoked: true, content: '该消息已撤回' }
              : m
          )
        }
        return
      }

      // 普通消息
      const ticketId = msg.ticketId
      if (!ticketId) return

      if (msg.tempId) {
        const list = this.messagesByTicket[ticketId] || []
        const idx = list.findIndex((m) => m.tempId === msg.tempId)
        if (idx >= 0) {
          this.messagesByTicket[ticketId] = [
            ...list.slice(0, idx),
            { ...list[idx], ...msg, status: 'sent' },
            ...list.slice(idx + 1),
          ]
          return
        }
      }
      this.pushLocal(ticketId, { ...msg, status: 'sent' })
    },
  },
})
