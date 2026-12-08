import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'

// Basispfad: im Dev-Server `/`, beim Packaging `/themes/{id}/` (setzt `blog-cms-theme package`).
export default defineConfig(({ mode }) => {
  // CMS, an das der Dev-Server /api und /media weiterleitet
  const cms = loadEnv(mode, process.cwd(), '').CMS_URL || 'http://localhost:8080'
  return {
    plugins: [react()],
    server: {
      port: 5174,
      proxy: {
        '/api': cms,
        '/media': cms,
      },
    },
  }
})
