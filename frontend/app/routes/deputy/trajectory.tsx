/**
 * Deputy trajectory tab: mandates, parties and situations over time.
 *
 * @module ~/routes/deputy/trajectory
 * @layer presentation
 * @route /deputados/:id/trajetoria
 */
import type { Route } from "./+types/trajectory";
import { Empty } from "~/components/states";
import { Section, Badge } from "~/components/ui";
import { withCache } from "~/lib/client-cache";
import { data } from "~/lib/format";
import { fetchDeputyTrajectory } from "~/server/deputies.server";
import type { Mandate } from "~/types/deputies";
import { routeId } from "~/lib/url";
import { DeputyMeta, HowToCiteDeputy } from "~/components/deputy";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  return { mandates: await fetchDeputyTrajectory(request, id) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("deputado/trajetoria", args);

type DatePeriod = Mandate & { changedParty: string | null };

/**
 * The Chamber records each status change as a period; single-day records (e.g. "Fim de Mandato" on the
 * last day) are repeated and left out, unless they are the only record of the legislative term.
 */
function organize(mandates: readonly Mandate[]): { term: number; periods: DatePeriod[] }[] {
  const sorted = [...mandates].sort((a, b) => a.legislatura - b.legislatura || (a.inicio ?? "").localeCompare(b.inicio ?? ""));
  const byTerm = new Map<number, Mandate[]>();
  for (const m of sorted) {
    const items = byTerm.get(m.legislatura) ?? [];
    items.push(m);
    byTerm.set(m.legislatura, items);
  }

  let previousParty: string | null = null;
  const groups: { term: number; periods: DatePeriod[] }[] = [];
  for (const [term, items] of byTerm) {
    const useful = items.filter((m) => m.inicio !== m.fim);
    const periods = (useful.length ? useful : items.slice(-1)).map((m) => {
      const changed = previousParty && m.partido && m.partido !== previousParty ? previousParty : null;
      if (m.partido) previousParty = m.partido;
      return { ...m, changedParty: changed };
    });
    groups.push({ term, periods });
  }
  return groups.reverse();
}

export default function Trajectory({ loaderData }: Route.ComponentProps) {
  const groups = organize(loaderData.mandates);
  const meta = <DeputyMeta tab="Trajetória" />;
  if (groups.length === 0)
    return (
      <>
        {meta}
        <Empty title="Sem mandatos registrados" suggestion={null} />
      </>
    );

  return (
    <>
      {meta}
      <Section title="Trajetória na Câmara" description="Partido, UF e situação em cada legislatura, do mais recente ao mais antigo.">
        <ol className="relative ml-2 border-l border-slate-200 dark:border-slate-700">
          {groups.map((g) => (
            <li key={g.term} className="mb-6 ml-5 last:mb-0">
              <span className="absolute -left-[7px] mt-1.5 size-3 rounded-full border-2 border-white bg-accent-600 dark:border-slate-900 dark:bg-accent-400" />
              <h3 className="font-semibold">{g.term}ª legislatura</h3>
              <ul className="mt-1 space-y-1.5 text-sm">
                {g.periods.map((p, i) => (
                  <li key={i} className="flex flex-wrap items-center gap-x-2 gap-y-1">
                    <span className="muted tabular-nums">
                      {data(p.inicio)} – {data(p.fim)}
                    </span>
                    <span className="font-medium">
                      {p.partido ?? "sem partido"} · {p.uf}
                    </span>
                    {p.situacao && <Badge>{p.situacao}</Badge>}
                    {p.condicao && p.condicao !== "Titular" && <Badge>{p.condicao}</Badge>}
                    {p.changedParty && (
                      <Badge tone="warning">
                        trocou {p.changedParty} → {p.partido}
                      </Badge>
                    )}
                  </li>
                ))}
              </ul>
            </li>
          ))}
        </ol>
      </Section>
      <HowToCiteDeputy subject="trajetória de mandatos e partidos" resources={[]} years={null} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
