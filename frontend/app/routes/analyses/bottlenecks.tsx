/**
 * Proceeding bottlenecks: how long proposals stay in each legislative body before moving on.
 *
 * @module ~/routes/analyses/bottlenecks
 * @layer presentation
 * @route /analises/gargalos
 */
import { Link } from "react-router";
import type { Route } from "./+types/bottlenecks";
import { Empty } from "~/components/states";
import { FilterBar, SelectField, type FilterDefinition, yearOptions } from "~/components/filters";
import { Legend } from "~/components/charts";
import { HowWeCalculate, Section } from "~/components/ui";
import { fetchBottlenecks } from "~/server/analyses.server";
import { latestYear, availableYears } from "~/server/references.server";
import { withCache } from "~/lib/client-cache";
import { number } from "~/lib/format";
import { integer } from "~/lib/url";
import { PageMeta } from "~/components/sharing";
import { HowToCite } from "~/components/citation";
import { SOURCES } from "~/lib/citation";

const KINDS = [
  { value: "PL", text: "PL" },
  { value: "PLP", text: "PLP" },
  { value: "PEC", text: "PEC" },
  { value: "PDL", text: "PDL" },
  { value: "MPV", text: "MPV" },
];

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  // With the year in the URL, the query goes out without waiting for the default year.
  const year = integer(search.get("ano")) ?? (await latestYear("proposicoes_tramitacoes"));
  const [bottlenecks, years] = await Promise.all([
    fetchBottlenecks(request, { ano: year, tipo: search.get("tipo"), minimoPassagens: search.get("minimoPassagens") }),
    availableYears("proposicoes_tramitacoes"),
  ]);
  return { bottlenecks, year, years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("analises/gargalos", args);

export default function Bottlenecks({ loaderData }: Route.ComponentProps) {
  const { bottlenecks, year, years } = loaderData;
  const sorted = [...bottlenecks].sort((a, b) => b.medianaDias - a.medianaDias);
  const max = Math.max(...sorted.map((g) => g.p90Dias), 1);
  const filters: FilterDefinition[] = [
    { param: "tipo", label: "Tipo" },
    { param: "minimoPassagens", label: "Mínimo de passagens" },
  ];

  return (
    <>
      <PageMeta title="Gargalos da tramitação" />
      <Section
        title={`Onde as proposições ficam paradas (${year})`}
        description={
          <span className="inline-flex flex-wrap items-center gap-1">
            Tempo que as proposições passaram em cada órgão antes de seguir adiante, do órgão com a maior mediana para o de menor.
            <HowWeCalculate metric="gargalos" period={String(year)} />
          </span>
        }
      >
        <FilterBar filters={filters}>
          <SelectField name="ano" label="Ano" value={String(year)} all={null} options={yearOptions(years)} columns={4} />
          <SelectField name="tipo" label="Tipo" all="Podem virar lei" options={KINDS} />
          <SelectField
            name="minimoPassagens"
            label="Mínimo de passagens"
            all="20 (padrão)"
            options={[5, 10, 50, 100].map((n) => ({ value: String(n), text: String(n) }))}
          />
        </FilterBar>

        {sorted.length === 0 ? (
          <Empty suggestion="Diminua o mínimo de passagens ou escolha outro ano." />
        ) : (
          <>
            <Legend
              className="mb-3"
              items={[
                { color: "bg-accent-600 dark:bg-accent-400", label: "Mediana: metade das passagens durou até aqui" },
                {
                  color: "border-2 border-accent-600 bg-accent-50 dark:border-accent-300 dark:bg-accent-950",
                  label: "Percentil 90: 90% das passagens duraram até aqui",
                },
              ]}
            />
            <ol className="space-y-3">
              {sorted.map((g) => (
                <li key={g.orgao.id} className="grid gap-x-4 gap-y-1 text-sm sm:grid-cols-[minmax(0,16rem)_1fr]">
                  <div className="min-w-0">
                    <Link to={`/orgaos/${g.orgao.id}`} className="link">
                      {g.orgao.sigla}
                    </Link>
                    <p className="muted text-xs">{g.orgao.nome}</p>
                  </div>
                  <div>
                    <div className="relative h-4 rounded-sm bg-slate-100 dark:bg-slate-800" aria-hidden="true">
                      <div
                        className="absolute inset-y-0 left-0 rounded-sm border-2 border-accent-600 bg-accent-50 dark:border-accent-300 dark:bg-accent-950"
                        style={{ width: `${(g.p90Dias / max) * 100}%` }}
                      />
                      <div
                        className="absolute inset-y-0 left-0 rounded-sm bg-accent-600 dark:bg-accent-400"
                        style={{ width: `${(g.medianaDias / max) * 100}%` }}
                      />
                    </div>
                    <p className="muted mt-0.5 text-xs tabular-nums">
                      <span className="font-medium text-slate-900 dark:text-slate-100">mediana {number(Math.round(g.medianaDias))} dias</span> · 90%
                      até {number(Math.round(g.p90Dias))} dias · {number(g.passagens)} passagens · {number(g.paradasAgora)} paradas agora
                    </p>
                  </div>
                </li>
              ))}
            </ol>
            <p className="muted mt-3 text-xs">
              Escala comum a todos os órgãos: a barra mais longa é o maior percentil 90 ({number(Math.round(max))} dias). “Paradas agora” conta as
              proposições cuja última movimentação foi para o órgão.
            </p>
          </>
        )}
      </Section>
      <HowToCite title={`Gargalos da tramitação em ${year}`} resources={SOURCES.proposicoes} years={[year]} effective={{ ano: year }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
