import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    host: '127.0.0.1',
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': { target: process.env.BACKEND_URL ?? 'http://localhost:8080' },
      '/oauth2/authorization': { target: process.env.BACKEND_URL ?? 'http://localhost:8080' },
      '/login/oauth2/code': { target: process.env.BACKEND_URL ?? 'http://localhost:8080' },
      '/actuator/health': {
        target: process.env.BACKEND_URL ?? 'http://localhost:8080',
      },
    },
  },
})
