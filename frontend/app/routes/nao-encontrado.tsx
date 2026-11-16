import { data } from "react-router";
import type { Route } from "./+types/nao-encontrado";
import { RouteError } from "~/components/estados";
import { PageMeta } from "~/components/compartilhamento";

/** Qualquer caminho sem rota: responde 404 (também para robôs de busca). */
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
