import { data } from "react-router";
import type { Route } from "./+types/nao-encontrado";
import { ErroRota } from "~/components/estados";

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
      <title>Página não encontrada — NexoPúblico</title>
      <ErroRota error={error} />
    </>
  );
}
