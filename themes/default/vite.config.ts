import { defaultClientConditions, defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'

// Basispfad: im Dev-Server `/`, beim Packaging `/themes/{id}/` (setzt `blog-cms-theme package`).
export default defineConfig(({ mode }) => {
  // CMS, an das der Dev-Server /api und /media weiterleitet
  const cms = loadEnv(mode, process.cwd(), '').CMS_URL || 'http://localhost:8080'
  return {
    plugins: [react()],
    // Im Repository die Quellen des Kits statt dist/; Zeilen mit blog-cms:workspace entfallen in neuen Themes
    resolve: { conditions: ['source', ...defaultClientConditions] }, // blog-cms:workspace
    server: {
      port: 5174,
      proxy: {
        '/api': cms,
        '/media': cms,
      },
    },
  }
})
