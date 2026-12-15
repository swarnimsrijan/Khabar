import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// The app only talks to the API gateway. In development Vite proxies /v1 to
// it, so the browser sees one origin and no CORS setup is needed.
const gateway = process.env.KHABAR_GATEWAY_URL ?? 'http://127.0.0.1:8080'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue(), vueDevTools()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    host: '127.0.0.1',
    port: 5173,
    strictPort: true,
    proxy: {
      '/v1': { target: gateway, changeOrigin: false },
    },
  },
  preview: {
    host: '127.0.0.1',
  },
})
