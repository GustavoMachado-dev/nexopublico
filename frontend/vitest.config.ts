import { defineConfig } from "vitest/config";

// Unit tests live in test/, mirroring app/ (test/lib/format.test.ts tests app/lib/format.ts) and importing through ~/.
// No React Router plugin: it is only needed to build the pages.
export default defineConfig({
  resolve: { tsconfigPaths: true },
  test: { include: ["test/**/*.test.ts", "test/**/*.test.tsx", "tools/**/*.test.mjs"] },
});
