import { Link } from "react-router";
import type { Route } from "./+types/busca";
import { BuscaGlobal } from "~/components/busca-global";
import { Vazio } from "~/components/estados";
import { TituloPagina } from "~/components/ui";
import { comCache } from "~/lib/cache-cliente";
import { GRUPOS_BUSCA } from "~/lib/busca";
import { buscarGlobal } from "~/server/referencias.server";
import { inteiro } from "~/lib/url";
import { MetaPagina } from "~/components/compartilhamento";

/** Página de resultados e, via fetcher, as sugestões da busca global. */
export async function loader({ request }: Route.LoaderArgs) {
  const url = new URL(request.url);
  const q = (url.searchParams.get("q") ?? "").trim().slice(0, 100);
  const limite = Math.min(inteiro(url.searchParams.get("limite")) ?? 10, 20);
  if (q.length < 2) return { q, busca: null };
  return { q, busca: await buscarGlobal(request, q, limite) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("busca", args);

export default function PaginaBusca({ loaderData }: Route.ComponentProps) {
  const { q, busca } = loaderData;
  const grupos = busca ? GRUPOS_BUSCA.filter((g) => busca[g.chave].length > 0) : [];

  return (
    <>
      <MetaPagina titulo={q ? `“${q}” — Busca` : "Busca"} indexar={false} />
      <TituloPagina
        titulo={q ? `Resultados para “${q}”` : "Busca"}
        descricao="Deputados, proposições (também pela identificação, ex.: PL 1234/2024), partidos, órgãos, frentes e fornecedores. A busca tolera acentos e pequenos erros de digitação."
      />
      <div className="mb-6 max-w-2xl">
        <BuscaGlobal grande autoFocus={!q} />
      </div>

      {q.length > 0 && q.length < 2 && <p className="suave">Digite ao menos 2 letras.</p>}
      {busca && grupos.length === 0 && (
        <Vazio titulo={`Nada encontrado para “${q}”`} sugestao="Confira a grafia ou tente um termo mais curto." />
      )}

      <div className="grid gap-6 md:grid-cols-2">
        {grupos.map((g) => (
          <section key={g.chave} className="cartao p-3 sm:p-6">
            <h2 className="rotulo mb-3">{g.titulo}</h2>
            <ul className="space-y-2">
              {busca![g.chave].map((i) => (
                <li key={i.id}>
                  <Link to={g.href(i)} className="link">
                    {g.chave === "deputados" ? i.nome : (i.sigla ?? i.nome)}
                  </Link>
                  {g.chave !== "deputados" && i.sigla && <p className="suave line-clamp-2 text-sm">{i.nome}</p>}
                </li>
              ))}
            </ul>
          </section>
        ))}
      </div>
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
