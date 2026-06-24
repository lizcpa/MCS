import request from './request'

/**
 * 工单相关 API
 */
export const ticketApi = {
  /** 分页查询(支持多条件) */
  pageQuery: (params) => request.get('/tickets', { params }),
  /** 工单详情 */
  getDetail: (id) => request.get(`/tickets/${id}`),
  /** 修改工单状态 */
  updateStatus: (id, status) => request.put(`/tickets/${id}/status`, { status }),
  /** 新建工单 */
  create: (data) => request.post('/tickets', data),
  /** 删除工单 */
  delete: (id) => request.delete(`/tickets/${id}`),
  /** 切换 AI 自动回复开关 */
  toggleAiAutoReply: (id, enabled) => request.put(`/tickets/${id}/ai-auto-reply`, null, { params: { enabled } }),
  /** 分配工单 */
  assign: (id, assigneeId) => request.put(`/tickets/${id}/assign`, null, { params: { assigneeId } }),

  // ===== 评论 =====
  /** 获取评论列表 */
  getComments: (id) => request.get(`/tickets/${id}/comments`),
  /** 添加评论 */
  addComment: (id, data) => request.post(`/tickets/${id}/comments`, data),

  // ===== 标签 =====
  /** 获取所有标签 */
  listTags: () => request.get('/tickets/tags'),
  /** 更新工单标签 */
  updateTags: (id, tagNames) => request.put(`/tickets/${id}/tags`, tagNames),

  // ===== 附件 =====
  /** 获取附件列表 */
  getAttachments: (id) => request.get(`/tickets/${id}/attachments`),
  /** 上传附件 */
  uploadAttachment: (id, file) => {
    const formData = new FormData()
    formData.append('file', file)
    return request.post(`/tickets/${id}/attachments`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },
  /** 删除附件 */
  deleteAttachment: (attachmentId) => request.delete(`/tickets/attachments/${attachmentId}`),
}
