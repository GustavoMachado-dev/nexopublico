/*
 * Exports padrão das rotas. Cada página reexporta numa linha:
 * `export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";`
 * Rotas com regra própria de recarga (layouts, páginas estáticas) reexportam só o ErrorBoundary.
 */
export { ErrorBoundary } from "~/components/estados";
export { ifUrlChanged as shouldRevalidate } from "~/lib/revalidacao";
