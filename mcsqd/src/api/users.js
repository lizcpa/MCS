import request from './request'

export const userApi = {
  /** 分页查询用户 */
  pageQuery(params) {
    return request.get('/users', { params })
  },

  /** 创建用户 */
  create(data) {
    return request.post('/users', data)
  },

  /** 更新用户 */
  update(id, data) {
    return request.put(`/users/${id}`, data)
  },

  /** 分配角色 */
  assignRole(id, role) {
    return request.put(`/users/${id}/role`, null, { params: { role } })
  },

  /** 重置密码 */
  resetPassword(id, newPassword) {
    return request.put(`/users/${id}/password`, null, { params: { newPassword } })
  },

  /** 启用/禁用用户 */
  toggleStatus(id, enabled) {
    return request.put(`/users/${id}/status`, null, { params: { enabled } })
  },

  /** 删除用户 */
  delete(id) {
    return request.delete(`/users/${id}`)
  },
}
