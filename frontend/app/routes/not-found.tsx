/**
 * Catch-all route: any unknown address answers 404 with the site's frame and a search box.
 *
 * @module ~/routes/not-found
 * @layer presentation
 * @route /*
 */
import { data } from "react-router";
import type { Route } from "./+types/not-found";
import { RouteError } from "~/components/states";
import { PageMeta } from "~/components/sharing";

/** Any path without a route: responds 404 (for search engine crawlers too). */
export function loader() {
  throw data({ title: "Página não encontrada" }, { status: 404 });
}

export default function NotFound() {
  return null;
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return (
    <>
      <PageMeta title="Página não encontrada" index={false} />
      <RouteError error={error} />
    </>
  );
}
