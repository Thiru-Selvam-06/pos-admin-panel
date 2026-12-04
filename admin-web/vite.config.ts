import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  return {
    plugins: [react()],
    test: {
      environment: 'jsdom',
      globals: true,
      setupFiles: ['./src/test/setup.ts'],
      env: env,
    },
    build: {
      rollupOptions: {
        output: {
          manualChunks: (id) => {
            // Split large vendor libraries into separate chunks
            if (id.includes('node_modules')) {
              if (id.includes('react') || id.includes('react-dom') || id.includes('react-router')) {
                return 'vendor-react';
              }
              if (id.includes('firebase')) {
                return 'vendor-firebase';
              }
              if (id.includes('recharts')) {
                return 'vendor-charts';
              }
              return 'vendor'; // All other node_modules
            }
          },
        },
      },
      chunkSizeWarningLimit: 600, // Warn if any chunk exceeds 600 kB
    },
  };
});
