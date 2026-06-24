<script setup>
import { useRouter } from 'vue-router'
const router = useRouter()
</script>

<template>
  <div class="not-found">
    <h1>404</h1>
    <p>页面飞走了</p>
    <el-button type="primary" @click="router.push('/')">回首页</el-button>
  </div>
</template>

<style scoped>
.not-found {
  height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  background: #f0f2f5;
}
.not-found h1 { margin: 0; font-size: 96px; color: #8b95a5; font-weight: 700; }
.not-found p { margin: 0; color: #5b6b7b; }
</style>
