import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Dev server proxies API + WebSocket calls to the Spring Boot backend on :10010,
// so the browser talks to a single origin and no CORS config is needed.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:10010',
        changeOrigin: true,
      },
      '/ws': {
        target: 'http://localhost:10010',
        changeOrigin: true,
        ws: true,
      },
    },
  },
});
