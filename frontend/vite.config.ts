import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    proxy: {
      '/api': 'http://localhost:8080',
      // Nur Dateien unter /media/… – die Admin-Route /media gehört der SPA
      '^/media/': 'http://localhost:8080',
    },
  },
})
