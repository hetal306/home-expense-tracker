import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    // The browser only talks to Vite, which passes /api on to Spring Boot. Same origin, so no CORS setup.
    proxy: { '/api': 'http://localhost:8080' },
  },
  test: {
    environment: 'jsdom',
    setupFiles: './src/test/setup.ts',
    // West of UTC, where a date read as UTC midnight shows up as the day before if it is formatted in local time.
    env: { TZ: 'America/New_York' },
  },
})
