import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  // sockjs-client 内部用到了 Node 的 global,需要 polyfill 成 window
  define: {
    global: 'window',
  },
  optimizeDeps: {
    // 强制把 sockjs-client 预构建进 deps,避免 ESM 兼容问题
    include: ['sockjs-client', '@stomp/stompjs'],
  },
  server: {
    host: '0.0.0.0',
    hmr: {
      protocol: 'ws',
      host: 'localhost',
    },
    proxy: {
      // REST API 代理
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, ''),
      },
      // WebSocket (SockJS) 代理
      '/ws': {
        target: 'http://localhost:8080',
        ws: true,
        changeOrigin: true,
      },
    },
  },
})
