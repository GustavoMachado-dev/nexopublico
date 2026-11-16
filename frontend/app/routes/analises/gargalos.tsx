import { Link } from "react-router";
import type { Route } from "./+types/gargalos";
import { Empty } from "~/components/estados";
import { FilterBar, SelectField, type FilterDefinition, yearOptions } from "~/components/filtros";
import { Legend } from "~/components/graficos";
import { HowWeCalculate, Section } from "~/components/ui";
import { fetchBottlenecks } from "~/server/analises.server";
import { latestYear, availableYears } from "~/server/referencias.server";
import { withCache } from "~/lib/cache-cliente";
import { number } from "~/lib/formato";
import { integer } from "~/lib/url";
import { PageMeta } from "~/components/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { SOURCES } from "~/lib/citacao";

const KINDS = [
  { valor: "PL", texto: "PL" },
  { valor: "PLP", texto: "PLP" },
  { valor: "PEC", texto: "PEC" },
  { valor: "PDL", texto: "PDL" },
  { valor: "MPV", texto: "MPV" },
];

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  // With the year in the URL, the query goes out without waiting for the default year.
  const year = integer(search.get("ano")) ?? (await latestYear("proposicoes_tramitacoes"));
  const [bottlenecks, years] = await Promise.all([
    fetchBottlenecks(request, { ano: year, tipo: search.get("tipo"), minimoPassagens: search.get("minimoPassagens") }),
    availableYears("proposicoes_tramitacoes"),
  ]);
  return { gargalos: bottlenecks, ano: year, anos: years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("analises/gargalos", args);

export default function Bottlenecks({ loaderData }: Route.ComponentProps) {
  const { gargalos: bottlenecks, ano: year, anos: years } = loaderData;
  const sorted = [...bottlenecks].sort((a, b) => b.medianaDias - a.medianaDias);
  const max = Math.max(...sorted.map((g) => g.p90Dias), 1);
  const filters: FilterDefinition[] = [
    { param: "tipo", rotulo: "Tipo" },
    { param: "minimoPassagens", rotulo: "Mínimo de passagens" },
  ];

  return (
    <>
      <PageMeta titulo="Gargalos da tramitação" />
      <Section
        titulo={`Onde as proposições ficam paradas (${year})`}
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Tempo que as proposições passaram em cada órgão antes de seguir adiante, do órgão com a maior mediana para o de menor.
            <HowWeCalculate metrica="gargalos" periodo={String(year)} />
          </span>
        }
      >
        <FilterBar filtros={filters}>
          <SelectField nome="ano" rotulo="Ano" valor={String(year)} todos={null} opcoes={yearOptions(years)} colunas={4} />
          <SelectField nome="tipo" rotulo="Tipo" todos="Podem virar lei" opcoes={KINDS} />
          <SelectField
            nome="minimoPassagens"
            rotulo="Mínimo de passagens"
            todos="20 (padrão)"
            opcoes={[5, 10, 50, 100].map((n) => ({ valor: String(n), texto: String(n) }))}
          />
        </FilterBar>

        {sorted.length === 0 ? (
          <Empty sugestao="Diminua o mínimo de passagens ou escolha outro ano." />
        ) : (
          <>
            <Legend
              className="mb-3"
              itens={[
                { cor: "bg-destaque-600 dark:bg-destaque-400", rotulo: "Mediana: metade das passagens durou até aqui" },
                { cor: "bg-destaque-200 dark:bg-destaque-900", rotulo: "Percentil 90: 90% das passagens duraram até aqui" },
              ]}
            />
            <ol className="space-y-3">
              {sorted.map((g) => (
                <li key={g.orgao.id} className="grid gap-x-4 gap-y-1 text-sm sm:grid-cols-[minmax(0,16rem)_1fr]">
                  <div className="min-w-0">
                    <Link to={`/orgaos/${g.orgao.id}`} className="link">
                      {g.orgao.sigla}
                    </Link>
                    <p className="suave truncate text-xs" title={g.orgao.nome}>
                      {g.orgao.nome}
                    </p>
                  </div>
                  <div>
                    <div className="relative h-4 rounded-sm bg-slate-100 dark:bg-slate-800" aria-hidden="true">
                      <div className="absolute inset-y-0 left-0 rounded-sm bg-destaque-200 dark:bg-destaque-900" style={{ width: `${(g.p90Dias / max) * 100}%` }} />
                      <div className="absolute inset-y-0 left-0 rounded-sm bg-destaque-600 dark:bg-destaque-400" style={{ width: `${(g.medianaDias / max) * 100}%` }} />
                    </div>
                    <p className="suave mt-0.5 text-xs tabular-nums">
                      <span className="font-medium text-slate-900 dark:text-slate-100">mediana {number(Math.round(g.medianaDias))} dias</span> · 90% até{" "}
                      {number(Math.round(g.p90Dias))} dias · {number(g.passagens)} passagens · {number(g.paradasAgora)} paradas agora
                    </p>
                  </div>
                </li>
              ))}
            </ol>
            <p className="suave mt-3 text-xs">
              Escala comum a todos os órgãos: a barra mais longa é o maior percentil 90 ({number(Math.round(max))} dias). “Paradas
              agora” conta as proposições cuja última movimentação foi para o órgão.
            </p>
          </>
        )}
      </Section>
      <HowToCite titulo={`Gargalos da tramitação em ${year}`} recursos={SOURCES.proposicoes} anos={[year]} efetivos={{ ano: year }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
