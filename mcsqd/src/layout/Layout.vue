<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '../stores/user'
import { useChatStore } from '../stores/chat'
import { ElMessageBox, ElMessage } from 'element-plus'
import {
  Fold, Expand, ArrowDown, Avatar, SwitchButton,
  DataLine, Tickets, TrendCharts, ChatDotRound, User,
} from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const chatStore = useChatStore()

// 图标字符串 -> 组件映射
const iconMap = { DataLine, Tickets, TrendCharts, ChatDotRound, User }

const collapsed = ref(false)

const toggleCollapse = () => {
  collapsed.value = !collapsed.value
}

const currentTitle = computed(() => route.meta?.title || '')

// 角色名称映射
const ROLE_LABELS = { ADMIN: '管理员', AGENT: '客服', VIEWER: '观察员' }

// 菜单结构:根据当前角色过滤
const menus = computed(() => {
  const currentRole = userStore.role
  return router.getRoutes()
    .filter((r) => r.path === '/' && r.children)
    .flatMap((r) => r.children)
    .filter((r) => {
      const allowedRoles = r.meta?.roles
      if (!allowedRoles) return true
      return allowedRoles.includes(currentRole)
    })
    .map((r) => ({
      path: r.path,
      name: r.name,
      title: r.meta?.title,
      icon: r.meta?.icon,
    }))
})

const activeMenu = computed(() => route.path)
const handleSelect = (path) => {
  if (path !== route.path) router.push(path)
}

const handleLogout = async () => {
  try {
    await ElMessageBox.confirm('确定退出登录?', '提示', {
      confirmButtonText: '退出', cancelButtonText: '取消', type: 'warning',
    })
    chatStore.disconnect()
    userStore.logout()
    ElMessage.success('已退出')
    router.push('/login')
  } catch { /* 取消 */ }
}

onMounted(() => {
  if (userStore.isLogin && userStore.token && !chatStore.stompClient) {
    chatStore.connect(userStore.token)
  }
})

watch(
  () => userStore.isLogin,
  (v) => {
    if (v && userStore.token && !chatStore.stompClient) {
      chatStore.connect(userStore.token)
    }
  }
)
</script>

<template>
  <el-container class="app-layout">
    <!-- 左侧菜单 -->
    <el-aside
      :width="collapsed ? '64px' : '220px'"
      :class="['app-aside', { 'is-collapsed': collapsed }]"
    >
      <div class="app-logo">
        <span v-if="!collapsed" class="logo-text">MSCAI 后台</span>
        <span v-else class="logo-text">M</span>
      </div>
      <el-menu
        :default-active="activeMenu"
        :collapse="collapsed"
        :collapse-transition="false"
        class="app-menu el-menu--dark"
        background-color="#001529"
        text-color="#c0c4cc"
        active-text-color="#fff"
        @select="handleSelect"
      >
        <el-menu-item
          v-for="m in menus"
          :key="m.path"
          :index="'/' + m.path"
        >
          <el-icon><component :is="iconMap[m.icon]" /></el-icon>
          <template #title>{{ m.title }}</template>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <!-- 顶部 -->
      <el-header class="app-header" height="56px">
        <div class="header-left">
          <el-icon class="collapse-btn" @click="toggleCollapse">
            <component :is="collapsed ? Expand : Fold" />
          </el-icon>
          <span class="breadcrumb-text">{{ currentTitle }}</span>
        </div>
        <div class="header-right">
          <el-dropdown trigger="click">
            <div class="user-info">
              <el-avatar :size="28" :icon="Avatar" />
              <span class="user-name">{{ userStore.username || '未登录' }}</span>
              <el-icon><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>
                  角色: {{ ROLE_LABELS[userStore.role] || userStore.role || '-' }}
                </el-dropdown-item>
                <el-dropdown-item divided @click="handleLogout">
                  <el-icon><SwitchButton /></el-icon>
                  退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <!-- 内容区 -->
      <el-main class="app-main">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.fade-enter-active, .fade-leave-active { transition: opacity 0.2s; }
.fade-enter-from, .fade-leave-to { opacity: 0; }
</style>
