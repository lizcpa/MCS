import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/Login.vue'),
    meta: { title: '登录', public: true },
  },
  {
    path: '/',
    component: () => import('../layout/Layout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('../views/Dashboard.vue'),
        meta: { title: '看板', icon: 'DataLine', roles: ['ADMIN', 'AGENT', 'VIEWER'] },
      },
      {
        path: 'tickets',
        name: 'Tickets',
        component: () => import('../views/Tickets.vue'),
        meta: { title: '工单管理', icon: 'Tickets', roles: ['ADMIN', 'AGENT'] },
      },
      {
        path: 'reports',
        name: 'Reports',
        component: () => import('../views/Reports.vue'),
        meta: { title: '报表', icon: 'TrendCharts', roles: ['ADMIN', 'AGENT', 'VIEWER'] },
      },
      {
        path: 'chat',
        name: 'Chat',
        component: () => import('../views/Chat.vue'),
        meta: { title: '在线客服', icon: 'ChatDotRound', roles: ['ADMIN', 'AGENT'] },
      },
      {
        path: 'system/users',
        name: 'Users',
        component: () => import('../views/Users.vue'),
        meta: { title: '用户管理', icon: 'User', roles: ['ADMIN'] },
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('../views/NotFound.vue'),
    meta: { public: true },
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

// 直接从 localStorage 读取,避免 Pinia 初始化时序问题
function getLoginState() {
  try {
    const raw = localStorage.getItem('mcs_user')
    if (!raw) return { isLogin: false, role: '' }
    const data = JSON.parse(raw)
    return { isLogin: !!data.token, role: data.role || '' }
  } catch {
    return { isLogin: false, role: '' }
  }
}

router.beforeEach((to, from, next) => {
  const { isLogin, role } = getLoginState()

  // 公开页面直接放行
  if (to.meta.public) {
    if (to.path === '/login' && isLogin) {
      return next({ path: '/dashboard' })
    }
    return next()
  }

  // 非公开页面需要登录
  if (!isLogin) {
    return next({ path: '/login', query: { redirect: to.fullPath } })
  }

  // 角色权限检查:无权限时跳首页,但避免跳首页自身造成死循环
  if (to.meta.roles && !to.meta.roles.includes(role)) {
    if (to.path !== '/dashboard') {
      return next({ path: '/dashboard' })
    }
    // 已在 /dashboard 但仍无权限(角色异常),强制退出登录
    localStorage.removeItem('mcs_user')
    localStorage.removeItem('token')
    return next({ path: '/login' })
  }

  document.title = (to.meta.title ? to.meta.title + ' - ' : '') + 'MSCAI 后台'
  next()
})

export default router
