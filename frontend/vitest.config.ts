import { defineConfig } from "vitest/config";

// Tests for the pure functions in app/lib and for rendering isolated components. No React Router plugin: it is only
// needed to build the pages.
export default defineConfig({
  resolve: { tsconfigPaths: true },
  test: { include: ["app/**/*.test.ts", "app/**/*.test.tsx", "tools/**/*.test.mjs"] },
});
