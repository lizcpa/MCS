<script setup>
import { reactive, ref, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User as UserIcon } from '@element-plus/icons-vue'
import { useUserStore } from '../stores/user'
import request from '../api/request'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const formRef = ref()
const submitting = ref(false)

const form = reactive({
  username: 'admin',
  password: 'admin123',
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

// 已登录就别再进登录页
onMounted(() => {
  if (userStore.isLogin) {
    router.replace('/dashboard')
  }
})

const handleLogin = async () => {
  if (!formRef.value) return
  // Element Plus 的 validate() 返回 Promise<boolean>,用 Promise 风格更清晰
  let valid
  try {
    valid = await formRef.value.validate()
  } catch {
    return // 校验失败,Element Plus 已显示红字
  }
  if (!valid) return

  submitting.value = true
  try {
    const data = await request.post('/auth/login', {
      username: form.username,
      password: form.password,
    })
    userStore.setUser(data)   // Pinia + localStorage
    ElMessage.success('登录成功')
    const redirect = route.query.redirect || '/dashboard'
    router.push(redirect)
  } catch (e) {
    // 拦截器已经弹过 ElMessage.error,这里不用再处理
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="login-box">
      <h2 class="login-title">MSCAI 后台管理系统</h2>
      <p class="login-sub">智能客服 · 数据看板 · 实时通讯</p>
      <el-form ref="formRef" :model="form" :rules="rules" size="large" @submit.prevent="handleLogin">
        <el-form-item prop="username">
          <el-input
            v-model="form.username"
            placeholder="用户名"
            :prefix-icon="UserIcon"
            autocomplete="username"
          />
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="密码"
            show-password
            autocomplete="current-password"
          />
        </el-form-item>
        <el-form-item>
          <el-button
            type="primary"
            :loading="submitting"
            native-type="submit"
            style="width:100%"
            @click="handleLogin"
          >
            登录
          </el-button>
        </el-form-item>
      </el-form>
      <p class="login-tip">默认账号: admin/admin123 · agent/agent123 · viewer/viewer123</p>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}
.login-box {
  width: 400px;
  padding: 40px;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 20px 60px rgba(0,0,0,0.2);
}
.login-title { margin: 0 0 8px; font-size: 22px; text-align: center; color: #1f2937; }
.login-sub { margin: 0 0 28px; text-align: center; color: #8b95a5; font-size: 13px; }
.login-tip { margin: 8px 0 0; text-align: center; color: #a3acbd; font-size: 12px; }
</style>
