/*
 * Default route exports. Each page re-exports them in one line:
 * `export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";`
 * Routes with their own revalidation rule (layouts, static pages) re-export only the ErrorBoundary.
 */
export { ErrorBoundary } from "~/components/estados";
export { ifUrlChanged as shouldRevalidate } from "~/lib/revalidacao";
