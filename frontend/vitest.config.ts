import { defineConfig } from "vitest/config";

// Testes das funções puras de app/lib. Sem o plugin do React Router, que só serve ao build das páginas.
export default defineConfig({
  resolve: { tsconfigPaths: true },
  test: { include: ["app/**/*.test.ts"] },
});
