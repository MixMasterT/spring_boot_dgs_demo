import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// Unit tests run in jsdom, a simulated browser DOM in Node: no real browser, no backend.
export default defineConfig({
  plugins: [react()],
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
  },
});
