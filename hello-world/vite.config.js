import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  // Where the Spring Boot API runs while you develop.
  //   npm run dev        -> http://localhost:8080 (your local backend)
  //   npm run dev:live   -> the deployed backend, set in .env.live
  // BACKEND_URL in the shell overrides both.
  const env = loadEnv(mode, process.cwd(), '');
  const backend = env.BACKEND_URL || 'http://localhost:8080';

  // changeOrigin makes the request carry the backend's own host name, which a hosted
  // service such as Render needs to route it. secure verifies its HTTPS certificate.
  const proxyTo = extra => ({ target: backend, changeOrigin: true, secure: true, ...extra });

  // GET /login and GET /logout are React pages/links, only the POSTs belong to Spring Boot.
  const postOnly = proxyTo({ bypass: req => (req.method === 'GET' ? '/index.html' : undefined) });

  return {
    plugins: [react()],
    server: {
      port: 5173,
      // Everything goes through this one origin, so the Spring session cookie works unchanged.
      proxy: {
        '/api': proxyTo(),
        '/login': postOnly,
        '/logout': postOnly,
      },
    },
  };
});
