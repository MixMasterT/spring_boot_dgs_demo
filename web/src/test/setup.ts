import '@testing-library/jest-dom/vitest'; // adds DOM matchers such as toBeInTheDocument()
import { cleanup } from '@testing-library/react';
import { afterEach } from 'vitest';

// Unmount whatever a test rendered, so tests can't see each other's DOM.
afterEach(() => {
  cleanup();
});
