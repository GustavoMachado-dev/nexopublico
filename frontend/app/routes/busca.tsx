import { Link } from "react-router";
import type { Route } from "./+types/busca";
import { GlobalSearch } from "~/components/busca-global";
import { Empty } from "~/components/estados";
import { PageTitle } from "~/components/ui";
import { withCache } from "~/lib/cache-cliente";
import { SEARCH_GROUPS } from "~/lib/busca";
import { globalSearch } from "~/server/referencias.server";
import { integer } from "~/lib/url";
import { PageMeta } from "~/components/compartilhamento";

/** Results page and, through a fetcher, the global search suggestions. */
export async function loader({ request }: Route.LoaderArgs) {
  const url = new URL(request.url);
  const q = (url.searchParams.get("q") ?? "").trim().slice(0, 100);
  const limit = Math.min(integer(url.searchParams.get("limite")) ?? 10, 20);
  if (q.length < 2) return { q, busca: null };
  return { q, busca: await globalSearch(request, q, limit) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("busca", args);

export default function SearchPage({ loaderData }: Route.ComponentProps) {
  const { q, busca: search } = loaderData;
  const groups = search ? SEARCH_GROUPS.filter((g) => search[g.chave].length > 0) : [];

  return (
    <>
      <PageMeta titulo={q ? `“${q}” — Busca` : "Busca"} indexar={false} />
      <PageTitle
        titulo={q ? `Resultados para “${q}”` : "Busca"}
        descricao="Deputados, proposições (também pela identificação, ex.: PL 1234/2024), partidos, órgãos, frentes e fornecedores. A busca tolera acentos e pequenos erros de digitação."
      />
      <div className="mb-6 max-w-2xl">
        <GlobalSearch grande autoFocus={!q} />
      </div>

      {q.length > 0 && q.length < 2 && <p className="suave">Digite ao menos 2 letras.</p>}
      {search && groups.length === 0 && (
        <Empty titulo={`Nada encontrado para “${q}”`} sugestao="Confira a grafia ou tente um termo mais curto." />
      )}

      <div className="grid gap-6 md:grid-cols-2">
        {groups.map((g) => (
          <section key={g.chave} className="cartao p-3 sm:p-6">
            <h2 className="rotulo mb-3">{g.titulo}</h2>
            <ul className="space-y-2">
              {search![g.chave].map((i) => (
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
