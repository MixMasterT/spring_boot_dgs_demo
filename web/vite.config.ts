import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Inside Docker Compose the API is reachable as http://api:8080 (set in compose.yml).
const api = process.env.API_URL ?? 'http://localhost:8080';

export default defineConfig({
  plugins: [react()],
  server: {
    host: true, // listen on all interfaces, so the port is reachable from outside the container
    port: 5173,
    strictPort: true,
    // File-change events don't always cross the Mac -> Docker bind mount; polling is reliable.
    watch: { usePolling: true, interval: 300 },
    // Same-origin setup: the browser only ever talks to localhost:5173, and Vite forwards
    // these paths to Spring. Cookies, SameSite=Strict and CSRF all behave as on one server.
    // changeOrigin: false keeps the browser's Host header (localhost:5173), so anything
    // Spring builds from it points back at this server, not at the internal api:8080.
    proxy: {
      '/graphql': { target: api, changeOrigin: false },
      '/graphiql': { target: api, changeOrigin: false },
      '/login': { target: api, changeOrigin: false },
      '/logout': { target: api, changeOrigin: false },
    },
  },
});
