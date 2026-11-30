import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Where the Spring Boot app runs while you develop. Override with BACKEND_URL if needed.
const backend = process.env.BACKEND_URL || 'http://localhost:8080';

// GET /login and GET /logout are React pages/links, only the POSTs belong to Spring Boot.
const postOnly = {
  target: backend,
  bypass: req => (req.method === 'GET' ? '/index.html' : undefined),
};

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    // Everything goes through this one origin, so the Spring session cookie works unchanged.
    proxy: {
      '/api': backend,
      '/login': postOnly,
      '/logout': postOnly,
    },
  },
});
