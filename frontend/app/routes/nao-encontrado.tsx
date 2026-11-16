import { data } from "react-router";
import type { Route } from "./+types/nao-encontrado";
import { RouteError } from "~/components/estados";
import { PageMeta } from "~/components/compartilhamento";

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
      <PageMeta titulo="Página não encontrada" indexar={false} />
      <RouteError error={error} />
    </>
  );
}
