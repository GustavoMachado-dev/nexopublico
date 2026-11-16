import type { Route } from "./+types/trajetoria";
import { Empty } from "~/components/estados";
import { Section, Badge } from "~/components/ui";
import { withCache } from "~/lib/cache-cliente";
import { data } from "~/lib/formato";
import { fetchDeputyTrajectory } from "~/server/deputados.server";
import type { Mandate } from "~/types/deputados";
import { routeId } from "~/lib/url";
import { HowToCiteDeputy } from "~/components/deputado";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  return { mandatos: await fetchDeputyTrajectory(request, id) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("deputado/trajetoria", args);

type DatePeriod = Mandate & { mudouDePartido: string | null };

/**
 * A Câmara registra cada mudança de situação como um período; registros de um dia só (ex.: "Fim de
 * Mandato" no último dia) se repetem e ficam de fora, exceto quando são o único registro da legislatura.
 */
function organize(mandates: readonly Mandate[]): { legislatura: number; periodos: DatePeriod[] }[] {
  const sorted = [...mandates].sort(
    (a, b) => a.legislatura - b.legislatura || (a.inicio ?? "").localeCompare(b.inicio ?? ""),
  );
  const byTerm = new Map<number, Mandate[]>();
  for (const m of sorted) {
    const items = byTerm.get(m.legislatura) ?? [];
    items.push(m);
    byTerm.set(m.legislatura, items);
  }

  let previousParty: string | null = null;
  const groups: { legislatura: number; periodos: DatePeriod[] }[] = [];
  for (const [term, items] of byTerm) {
    const useful = items.filter((m) => m.inicio !== m.fim);
    const periods = (useful.length ? useful : items.slice(-1)).map((m) => {
      const changed = previousParty && m.partido && m.partido !== previousParty ? previousParty : null;
      if (m.partido) previousParty = m.partido;
      return { ...m, mudouDePartido: changed };
    });
    groups.push({ legislatura: term, periodos: periods });
  }
  return groups.reverse();
}

export default function Trajectory({ loaderData }: Route.ComponentProps) {
  const groups = organize(loaderData.mandatos);
  if (groups.length === 0) return <Empty titulo="Sem mandatos registrados" sugestao={null} />;

  return (
    <>
      <Section titulo="Trajetória na Câmara" descricao="Partido, UF e situação em cada legislatura, do mais recente ao mais antigo.">
        <ol className="relative ml-2 border-l border-slate-200 dark:border-slate-700">
          {groups.map((g) => (
            <li key={g.legislatura} className="mb-6 ml-5 last:mb-0">
              <span className="absolute -left-[7px] mt-1.5 size-3 rounded-full border-2 border-white bg-destaque-600 dark:border-slate-900 dark:bg-destaque-400" />
              <h3 className="font-semibold">{g.legislatura}ª legislatura</h3>
              <ul className="mt-1 space-y-1.5 text-sm">
                {g.periodos.map((p, i) => (
                  <li key={i} className="flex flex-wrap items-center gap-x-2 gap-y-1">
                    <span className="suave tabular-nums">
                      {data(p.inicio)} – {data(p.fim)}
                    </span>
                    <span className="font-medium">
                      {p.partido ?? "sem partido"} · {p.uf}
                    </span>
                    {p.situacao && <Badge>{p.situacao}</Badge>}
                    {p.condicao && p.condicao !== "Titular" && <Badge>{p.condicao}</Badge>}
                    {p.mudouDePartido && (
                      <Badge tom="aviso">
                        trocou {p.mudouDePartido} → {p.partido}
                      </Badge>
                    )}
                  </li>
                ))}
              </ul>
            </li>
          ))}
        </ol>
      </Section>
      <HowToCiteDeputy assunto="trajetória de mandatos e partidos" recursos={[]} anos={null} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
