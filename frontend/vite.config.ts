import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

// ADR-023 Kapitel 9: Der Admin liegt unter /admin, die Website (Theme) unter /.
export default defineConfig(({ mode }) => {
  // Backend, an das der Dev-Server weiterleitet (z. B. CMS_URL=http://localhost:8081 in .env.local)
  const cms = loadEnv(mode, process.cwd(), '').CMS_URL || 'http://localhost:8080'
  return {
    base: '/admin/',
    plugins: [react(), tailwindcss()],
    server: {
      proxy: {
        '/api': cms,
        '/media': cms,
        // Dateien der Themes
        '/themes': cms,
      },
    },
  }
})
