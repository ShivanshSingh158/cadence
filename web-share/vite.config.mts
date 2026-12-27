import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import react from '@vitejs/plugin-react';
import tailwindcss from '@tailwindcss/vite';
import { defineConfig, type Plugin } from 'vite';

const __dirname = path.dirname(fileURLToPath(import.meta.url));

/**
 * Copies static legacy/shared files into dist/ so updates/latest.json remains
 * the single source of truth for AGENTS.md and api/*.js serverless functions,
 * while /download, /changelog, /404.html, and App Links continue working.
 */
function copySharedAssets(): Plugin {
  const files = [
    ['updates/latest.json', 'updates/latest.json'],
    ['config/remote_v1.json', 'config/remote_v1.json'],
    ['.well-known/assetlinks.json', '.well-known/assetlinks.json'],
    ['discovery/latest_v2.json', 'discovery/latest_v2.json'],
    ['discovery/latest_v2.json.gz', 'discovery/latest_v2.json.gz'],
    ['status/api_status.json', 'status/api_status.json'],
    ['icon.svg', 'icon.svg'],
    ['404.html', '404.html'],
  ] as const;

  return {
    name: 'copy-shared-assets',
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        const cleanUrl = (req.url || '').split('?')[0];
        const match = files.find(([, destRel]) => `/${destRel}` === cleanUrl);
        if (!match) return next();
        const src = path.resolve(__dirname, match[0]);
        if (!fs.existsSync(src)) return next();
        const ext = path.extname(src).toLowerCase();
        const contentType =
          ext === '.json'
            ? 'application/json; charset=utf-8'
            : ext === '.svg'
            ? 'image/svg+xml'
            : ext === '.html'
            ? 'text/html; charset=utf-8'
            : 'application/octet-stream';
        res.setHeader('Content-Type', contentType);
        res.setHeader('Cache-Control', 'no-store');
        fs.createReadStream(src).pipe(res);
      });
    },
    closeBundle() {
      const distDir = path.resolve(__dirname, 'dist');
      for (const [srcRel, destRel] of files) {
        const src = path.resolve(__dirname, srcRel);
        const dest = path.resolve(distDir, destRel);
        if (!fs.existsSync(src)) continue;
        fs.mkdirSync(path.dirname(dest), { recursive: true });
        fs.copyFileSync(src, dest);
      }
    },
  };
}

export default defineConfig({
  plugins: [react(), tailwindcss(), copySharedAssets()],
  build: {
    outDir: 'dist',
    emptyOutDir: true,
    sourcemap: false,
    target: 'es2022',
    rollupOptions: {
      output: {
        manualChunks: {
          'react-vendor': ['react', 'react-dom'],
          'motion-vendor': ['motion', 'lenis', 'lucide-react'],
        },
      },
    },
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'https://cadenceplay.vercel.app',
        changeOrigin: true,
      },
      '/updates': {
        target: 'https://cadenceplay.vercel.app',
        changeOrigin: true,
      },
    },
  },
});
