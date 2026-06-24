import axios from 'axios'
import { ElMessage } from 'element-plus'

// 后端 baseURL:注意后端没加 /api 全局前缀,所以这里直接是 host:port
// 如果将来要加前缀,改这里 + 后端加上对应 RequestMapping 即可
const request = axios.create({
  baseURL: '/api',
  timeout: 15000,
})

// 请求拦截器:自动塞 JWT
request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (err) => Promise.reject(err)
)

// 响应拦截器:统一错误处理
request.interceptors.response.use(
  (resp) => {
    // 业务码非 0/200 视为错误(我们的后端是 200 + JSON body,这里只兜底)
    return resp.data
  },
  (err) => {
    const status = err?.response?.status
    const msg = err?.response?.data?.details
      || err?.response?.data?.message
      || err?.response?.data?.error
      || err.message
    if (status === 401) {
      ElMessage.error('登录已过期,请重新登录')
      localStorage.removeItem('token')
      // 用 setTimeout 避免和当前组件栈冲突
      setTimeout(() => { window.location.href = '/login' }, 500)
    } else if (status === 403) {
      ElMessage.error('没有权限')
    } else if (status >= 500) {
      ElMessage.error('服务器错误: ' + msg)
    } else if (msg) {
      ElMessage.error(msg)
    }
    return Promise.reject(err)
  }
)

export default request
