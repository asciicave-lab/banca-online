import { defineConfig } from 'vite'

// En desarrollo, las llamadas a /api van al API Gateway (puerto 8080).
export default defineConfig({
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
