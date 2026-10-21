import { data } from "react-router";
import type { Route } from "./+types/nao-encontrado";
import { ErroRota } from "~/components/estados";
import { MetaPagina } from "~/components/compartilhamento";

/** Qualquer caminho sem rota: responde 404 (também para robôs de busca). */
export function loader() {
  throw data({ title: "Página não encontrada" }, { status: 404 });
}

export default function NaoEncontrado() {
  return null;
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return (
    <>
      <MetaPagina titulo="Página não encontrada" indexar={false} />
      <ErroRota error={error} />
    </>
  );
}
