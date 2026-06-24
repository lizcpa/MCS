import request from './request'

/**
 * 聊天相关 API
 */
export const chatApi = {
  /** 拉取工单历史消息 */
  getHistory: (ticketId) => request.get(`/tickets/${ticketId}/messages`),

  /** 上传聊天附件(图片/文件) */
  uploadFile: (ticketId, file) => {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('ticketId', ticketId)
    return request.post('/messages/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },

  /** 标记某工单消息为已读 */
  markAsRead: (ticketId) => request.put('/messages/read', null, { params: { ticketId } }),

  /** 获取当前用户在各工单的未读消息数 */
  getUnreadCounts: () => request.get('/messages/unread-count'),

  /**
   * SSE 流式 AI 回复。
   * 返回 EventSource,调用方监听 message/done/error 事件。
   */
  streamAiReply: (ticketId, toUser, token) => {
    const params = new URLSearchParams({ ticketId: String(ticketId), toUser })
    const url = `/api/ai/stream?${params.toString()}`
    const es = new EventSource(url)
    return es
  },
}
