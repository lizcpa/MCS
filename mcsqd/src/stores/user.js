import { defineStore } from 'pinia'

const STORAGE_KEY = 'mcs_user'

function loadFromStorage() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

export const useUserStore = defineStore('user', {
  state: () => {
    const cached = loadFromStorage()
    return {
      token: cached?.token || '',
      username: cached?.username || '',
      roles: cached?.roles || [],
      role: cached?.role || '',   // 单角色: ADMIN / AGENT / VIEWER
    }
  },
  getters: {
    isLogin: (state) => !!state.token,
    isAdmin: (state) => state.role === 'ADMIN',
    isAgent: (state) => state.role === 'AGENT',
    isViewer: (state) => state.role === 'VIEWER',
  },
  actions: {
    setUser(payload) {
      this.token = payload.token || ''
      this.username = payload.username || ''
      this.roles = payload.roles || []
      this.role = payload.role || ''
      localStorage.setItem(STORAGE_KEY, JSON.stringify({
        token: this.token, username: this.username, roles: this.roles, role: this.role,
      }))
      if (this.token) {
        localStorage.setItem('token', this.token)
      } else {
        localStorage.removeItem('token')
      }
    },
    logout() {
      this.token = ''
      this.username = ''
      this.roles = []
      this.role = ''
      localStorage.removeItem(STORAGE_KEY)
      localStorage.removeItem('token')
    },
  },
})
