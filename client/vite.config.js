import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 运行期可用环境变量覆盖（不传时与交付默认值完全一致：5173 → 8000）。
// 用途：本机同时跑多份工程（如并行调试两套前端/后端）时，避免端口与代理互相抢占。
const port = Number(process.env.VITE_PORT) || 5173
const apiTarget = process.env.VITE_API_TARGET || 'http://127.0.0.1:8000'

export default defineConfig({
  plugins: [vue()],
  server: {
    port,
    proxy: {
      '/api': apiTarget,
      '/uploads': apiTarget
    }
  }
})
