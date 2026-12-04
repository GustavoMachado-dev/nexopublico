/**
 * Global search results page, and the resource the search box queries for suggestions.
 *
 * @module ~/routes/search
 * @layer presentation
 * @route /busca
 */
import { Link } from "react-router";
import type { Route } from "./+types/search";
import { GlobalSearch } from "~/components/global-search";
import { Empty } from "~/components/states";
import { PageTitle } from "~/components/ui";
import { withCache } from "~/lib/client-cache";
import { SEARCH_GROUPS } from "~/lib/search";
import { globalSearch } from "~/server/references.server";
import { integer } from "~/lib/url";
import { PageMeta } from "~/components/sharing";

/** Results page and, through a fetcher, the global search suggestions. */
export async function loader({ request }: Route.LoaderArgs) {
  const url = new URL(request.url);
  const q = (url.searchParams.get("q") ?? "").trim().slice(0, 100);
  const limit = Math.min(integer(url.searchParams.get("limite")) ?? 10, 20);
  if (q.length < 2) return { q, search: null };
  return { q, search: await globalSearch(request, q, limit) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("busca", args);

export default function SearchPage({ loaderData }: Route.ComponentProps) {
  const { q, search: search } = loaderData;
  const groups = search ? SEARCH_GROUPS.filter((g) => search[g.key].length > 0) : [];

  return (
    <>
      <PageMeta title={q ? `“${q}” — Busca` : "Busca"} index={false} />
      <PageTitle
        title={q ? `Resultados para “${q}”` : "Busca"}
        description="Deputados, proposições (também pela identificação, ex.: PL 1234/2024), partidos, órgãos, frentes e fornecedores. A busca tolera acentos e pequenos erros de digitação."
      />
      <div className="mb-6 max-w-2xl">
        <GlobalSearch large autoFocus={!q} />
      </div>

      {q.length > 0 && q.length < 2 && <p className="muted">Digite ao menos 2 letras.</p>}
      {search && groups.length === 0 && (
        <Empty title={`Nada encontrado para “${q}”`} suggestion="Confira a grafia ou tente um termo mais curto." />
      )}

      <div className="grid gap-6 md:grid-cols-2">
        {groups.map((g) => (
          <section key={g.key} className="card p-3 sm:p-6">
            <h2 className="label mb-3">{g.title}</h2>
            <ul className="space-y-2">
              {search![g.key].map((i) => (
                <li key={i.id}>
                  <Link to={g.href(i)} className="link">
                    {g.key === "deputados" ? i.nome : (i.sigla ?? i.nome)}
                  </Link>
                  {g.key !== "deputados" && i.sigla && <p className="muted line-clamp-2 text-sm">{i.nome}</p>}
                </li>
              ))}
            </ul>
          </section>
        ))}
      </div>
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
