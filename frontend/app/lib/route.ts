/**
 * Default route exports. Each page re-exports them in one line:
 * `export { ErrorBoundary, shouldRevalidate } from "~/lib/route";`
 * Routes with their own revalidation rule (layouts, static pages) re-export only the ErrorBoundary.
 *
 * @module ~/lib/route
 * @layer presentation
 */

/**
 * Default route exports. Each page re-exports them in one line:
 * `export { ErrorBoundary, shouldRevalidate } from "~/lib/route";`
 * Routes with their own revalidation rule (layouts, static pages) re-export only the ErrorBoundary.
 */
export { ErrorBoundary } from "~/components/states";
export { ifUrlChanged as shouldRevalidate } from "~/lib/revalidation";
