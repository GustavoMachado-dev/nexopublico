/**
 * Deputy comparison: profiles, metrics, vote agreement and spending by category of up to four deputies.
 *
 * @module ~/routes/compare
 * @layer presentation
 * @route /deputados/comparar
 */
import type { ReactNode } from "react";
import { Link, useNavigate } from "react-router";
import type { Route } from "./+types/compare";
import { Avatar } from "~/components/deputy";
import { IconClose } from "~/components/icons";
import { DeputyPicker } from "~/components/deputy-picker";
import { HowWeCalculate, CopyLink, Section, PageTitle, IndicatorValue } from "~/components/ui";
import { fetchDistribution, compareDeputies } from "~/server/deputies.server";
import { fractionBelow } from "~/lib/statistics";
import { latestYear } from "~/server/references.server";
import { withCache } from "~/lib/client-cache";
import { category, compactCurrency, deputyName, number, percentage } from "~/lib/format";
import type { MetricKey } from "~/lib/metrics";
import { useLinkWithParameters } from "~/lib/use-parameters";
import type { Distribution, ComparedSpending, Profile } from "~/types/deputies";
import { integer } from "~/lib/url";
import { PageMeta } from "~/components/sharing";
import { HowToCite } from "~/components/citation";
import { SOURCES } from "~/lib/citation";

const MAX = 4;
/** Series colors (one per deputy, never a party's). */
const SERIES = ["bg-series-1", "bg-series-2", "bg-series-3", "bg-series-4"];

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  const ids = [
    ...new Set(
      search
        .getAll("ids")
        .map(integer)
        .filter((i): i is number => i !== undefined),
    ),
  ].slice(0, MAX);
  if (ids.length < 2) return { ids, comparison: null, distribution: null };

  const year = await latestYear("despesas");
  const comparison = await compareDeputies(request, ids, search.get("legislatura"), year);
  // For each deputy's position among all deputies of the legislative term; without it, only the values.
  const distribution = await fetchDistribution(comparison.legislatura).catch(() => null);
  return { ids, comparison, distribution };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("comparar", args);

type Row = {
  label: string;
  metric?: MetricKey;
  value: (p: Profile) => number | null;
  text: (p: Profile) => ReactNode;
  /** Values of all deputies of the legislative term, for each one's position. */
  distribution?: (d: Distribution) => number[];
  /** The Chamber's median, formatted (the same for every compared deputy). */
  median?: (p: Profile) => string | null;
};

const pct = (v: number | null) => (v == null ? null : percentage(v));

const ROWS: Row[] = [
  {
    label: "Gasto da cota (legislatura)",
    metric: "gasto",
    value: (p) => p.metricas.gasto,
    text: (p) => compactCurrency(p.metricas.gasto),
    distribution: (d) => d.gasto,
    median: (p) => (p.comparacao.camara.gasto == null ? null : compactCurrency(p.comparacao.camara.gasto)),
  },
  {
    label: "Presença em votações",
    metric: "presencaVotacoes",
    value: (p) => p.metricas.presencaVotacoes.percentual,
    text: (p) => <IndicatorValue indicator={p.metricas.presencaVotacoes} />,
    distribution: (d) => d.presencaVotacoes,
    median: (p) => pct(p.comparacao.camara.presencaVotacoes),
  },
  {
    label: "Fidelidade partidária",
    metric: "fidelidadePartidaria",
    value: (p) => p.metricas.fidelidadePartidaria.percentual,
    text: (p) => <IndicatorValue indicator={p.metricas.fidelidadePartidaria} />,
    distribution: (d) => d.fidelidadePartidaria,
    median: (p) => pct(p.comparacao.camara.fidelidadePartidaria),
  },
  {
    label: "Alinhamento com o governo",
    metric: "alinhamentoGoverno",
    value: (p) => p.metricas.alinhamentoGoverno.percentual,
    text: (p) => <IndicatorValue indicator={p.metricas.alinhamentoGoverno} />,
    distribution: (d) => d.alinhamentoGoverno,
    median: (p) => pct(p.comparacao.camara.alinhamentoGoverno),
  },
  {
    label: "Presença em reuniões",
    metric: "presencaReunioes",
    value: (p) => p.metricas.presencaReunioes.percentual,
    text: (p) => <IndicatorValue indicator={p.metricas.presencaReunioes} />,
    distribution: (d) => d.presencaReunioes,
    median: (p) => pct(p.comparacao.camara.presencaReunioes),
  },
  {
    label: "Proposições apresentadas",
    metric: "proposicoesApresentadas",
    value: (p) => p.metricas.proposicoesApresentadas,
    text: (p) => number(p.metricas.proposicoesApresentadas),
    distribution: (d) => d.proposicoesApresentadas,
    median: (p) => (p.comparacao.camara.proposicoesApresentadas == null ? null : number(p.comparacao.camara.proposicoesApresentadas)),
  },
  {
    label: "Viraram lei",
    metric: "transformacaoLei",
    value: (p) => p.metricas.proposicoesTransformadas,
    text: (p) => number(p.metricas.proposicoesTransformadas),
  },
  { label: "Frentes parlamentares", value: (p) => p.frentes, text: (p) => number(p.frentes) },
  { label: "Comissões atuais", value: (p) => p.comissoesAtuais, text: (p) => number(p.comissoesAtuais) },
];

export default function Compare({ loaderData }: Route.ComponentProps) {
  const { ids, comparison, distribution } = loaderData;
  const linkWith = useLinkWithParameters();
  const navigate = useNavigate();
  const add = (id: number) => navigate(linkWith({ ids: [...ids, id] }), { preventScrollReset: true });
  const remove = (id: number) => linkWith({ ids: ids.filter((i) => i !== id) });

  // In URL order (the API may return them in another order).
  const deputies = comparison ? ids.map((id) => comparison.deputados.find((d) => d.id === id)).filter((d): d is Profile => d != null) : [];

  return (
    <>
      <PageMeta title="Comparar deputados" />
      <PageTitle
        title="Comparar deputados"
        description="Escolha de 2 a 4 deputados para ver métricas lado a lado, gastos por categoria e quanto votaram igual."
        goBack={{ href: "/deputados", text: "Deputados" }}
        actions={ids.length >= 2 ? <CopyLink text="Copiar link da comparação" /> : undefined}
      />

      <div className="mb-6 flex flex-wrap items-end gap-4">
        {ids.length < MAX && <DeputyPicker onChoose={add} remove={ids} />}
        {ids.length < 2 && (
          <p className="muted text-sm">{ids.length === 0 ? "Escolha o primeiro deputado." : "Escolha mais um deputado para comparar."}</p>
        )}
      </div>

      {comparison && deputies.length >= 2 && (
        <div className="space-y-6">
          <Section title="Métricas lado a lado" description={`${comparison.legislatura}ª legislatura.`}>
            <div className="overflow-x-auto" tabIndex={0} role="region" aria-label="Métricas lado a lado">
              <table className="w-full min-w-[36rem] text-sm">
                <caption className="sr-only">Métricas lado a lado</caption>
                <thead>
                  <tr>
                    <th className="w-56" />
                    {deputies.map((d, i) => (
                      <th key={d.id} scope="col" className="px-3 pb-3 text-left align-bottom font-normal">
                        <div className="flex items-start gap-2">
                          <Avatar name={d.nome} photoUrl={d.urlFoto} size="p" />
                          <div className="min-w-0">
                            <Link to={`/deputados/${d.id}`} className="link block">
                              {d.nome}
                            </Link>
                            <span className="muted text-xs">
                              {d.mandatoAtual?.partido}-{d.mandatoAtual?.uf}
                            </span>
                            <span className={`ml-2 inline-block size-2.5 rounded-sm ${SERIES[i]}`} aria-hidden="true" />
                          </div>
                          <Link
                            to={remove(d.id)}
                            preventScrollReset
                            className="muted ml-auto rounded p-0.5 hover:bg-slate-100 dark:hover:bg-slate-800"
                            title="Remover da comparação"
                          >
                            <IconClose className="size-3.5" />
                            <span className="sr-only">Remover {d.nome}</span>
                          </Link>
                        </div>
                      </th>
                    ))}
                    <th scope="col" className="muted px-3 pb-3 text-left align-bottom text-xs font-medium">
                      Mediana da Câmara
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {ROWS.map((l) => {
                    const all = distribution && l.distribution ? l.distribution(distribution) : null;
                    return (
                      <tr key={l.label} className="border-t border-slate-200 dark:border-slate-700">
                        <th scope="row" className="py-2.5 pr-3 text-left font-medium">
                          <span className="inline-flex items-center gap-1">
                            {l.label} {l.metric && <HowWeCalculate metric={l.metric} />}
                          </span>
                        </th>
                        {deputies.map((d) => {
                          const v = l.value(d);
                          return (
                            <td key={d.id} className="px-3 py-2.5 tabular-nums">
                              <span className="font-medium">{l.text(d)}</span>
                              {all && all.length > 0 && v != null && (
                                <span className="muted block text-xs">maior que {percentage(fractionBelow(all, v) * 100, 0)} dos deputados</span>
                              )}
                            </td>
                          );
                        })}
                        <td className="muted px-3 py-2.5 tabular-nums">{l.median?.(deputies[0]) ?? "—"}</td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
            <p className="muted mt-3 text-xs">
              Abaixo de cada valor, a posição entre os deputados da legislatura (a mesma base da mediana da Câmara): diferenças pequenas entre os
              comparados podem não mudar quase nada nessa posição.
            </p>
          </Section>

          <Section
            title="Quanto votaram igual"
            description={
              <span className="inline-flex items-center gap-1">
                Votações nominais do Plenário em que os dois votaram Sim ou Não. <HowWeCalculate metric="proximidade" />
              </span>
            }
          >
            <ul className="grid gap-3 sm:grid-cols-2">
              {comparison.concordancia.map((c) => {
                const a = deputies.find((d) => d.id === c.deputadoA);
                const b = deputies.find((d) => d.id === c.deputadoB);
                return (
                  <li key={`${c.deputadoA}-${c.deputadoB}`} className="rounded-lg border border-slate-200 p-3 dark:border-slate-700">
                    <div className="text-sm">
                      {a ? deputyName(a) : c.deputadoA} e {b ? deputyName(b) : c.deputadoB}
                    </div>
                    {c.concordancia != null ? (
                      <>
                        <div className="mt-1 flex items-baseline gap-2">
                          <span className="text-2xl font-semibold tabular-nums">{percentage(c.concordancia)}</span>
                          <span className="muted text-xs">
                            votaram igual em {number(Math.round((c.concordancia / 100) * c.votacoesEmComum))} de {number(c.votacoesEmComum)} votações
                            em comum
                          </span>
                        </div>
                        <div className="mt-2 h-2 rounded-full bg-slate-100 dark:bg-slate-800" aria-hidden="true">
                          <div className="h-full rounded-full bg-accent-500" style={{ width: `${c.concordancia}%` }} />
                        </div>
                      </>
                    ) : (
                      <p className="muted mt-1 text-sm">Sem votações em comum no período.</p>
                    )}
                  </li>
                );
              })}
            </ul>
          </Section>

          {comparison.ano && <GroupedSpending deputies={deputies} spending={comparison.gastos} year={comparison.ano} />}
        </div>
      )}
      {comparison && (
        <HowToCite
          title="Comparação de deputados"
          resources={[...SOURCES.deputados, ...SOURCES.despesas, ...SOURCES.votacoes]}
          years={comparison.ano != null ? [comparison.ano] : undefined}
          effective={{ legislatura: comparison.legislatura, ano: comparison.ano }}
        />
      )}
    </>
  );
}

interface GroupedSpendingProps {
  deputies: Profile[];
  spending: ComparedSpending[];
  year: number;
}

/** Bars grouped by category: one bar per deputy, in the largest categories by combined total. */
function GroupedSpending({ deputies, spending, year }: GroupedSpendingProps) {
  const byDeputy = new Map(spending.map((g) => [g.deputadoId, g]));
  const totalOf = (id: number) => byDeputy.get(id)?.porCategoria.reduce((sum, c) => sum + c.total, 0) ?? 0;
  const totals = new Map<number, { name: string; total: number }>();
  for (const g of spending) {
    for (const c of g.porCategoria) {
      const current = totals.get(c.id) ?? { name: c.nome, total: 0 };
      current.total += c.total;
      totals.set(c.id, current);
    }
  }
  const categories = [...totals.entries()].sort((a, b) => b[1].total - a[1].total).slice(0, 6);
  const max = Math.max(...spending.flatMap((g) => g.porCategoria.map((c) => c.total)), 1);

  return (
    <Section
      title={`Gastos por categoria em ${year}`}
      description="As seis categorias com mais gasto somando os deputados comparados. Ao lado de cada valor, a parte que a categoria representa no gasto total do deputado."
    >
      <div className="mb-4 flex flex-wrap gap-x-4 gap-y-1 text-xs">
        {deputies.map((d, i) => (
          <span key={d.id} className="flex items-center gap-1.5">
            <span className={`inline-block size-2.5 rounded-sm ${SERIES[i]}`} aria-hidden="true" />
            {d.nome}: <span className="font-medium tabular-nums">{compactCurrency(totalOf(d.id))}</span>
          </span>
        ))}
      </div>
      {categories.length === 0 ? (
        <p className="muted text-sm">Nenhum gasto em {year}.</p>
      ) : (
        <ul className="space-y-4">
          {categories.map(([id, c]) => (
            <li key={id}>
              <div className="mb-1 text-sm font-medium">{category(c.name)}</div>
              <div className="space-y-1">
                {deputies.map((d, i) => {
                  const value = byDeputy.get(d.id)?.porCategoria.find((x) => x.id === id)?.total ?? 0;
                  return (
                    // The deputy's name beside each bar: the series color is never the only cue (WCAG 1.4.1). On a phone the
                    // name and the value share a line above the bar.
                    <div
                      key={d.id}
                      className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-x-2 sm:grid-cols-[minmax(0,10rem)_minmax(0,1fr)_10rem]"
                    >
                      <span className="text-xs leading-tight">{deputyName(d)}</span>
                      <div className="col-span-2 row-start-2 h-3 rounded-sm bg-slate-100 sm:col-span-1 sm:col-start-2 sm:row-start-1 dark:bg-slate-800">
                        <div className={`h-full rounded-sm ${SERIES[i]}`} style={{ width: `${(value / max) * 100}%` }} />
                      </div>
                      <span className="text-right text-xs whitespace-nowrap tabular-nums sm:col-start-3">
                        <span className="font-medium">{compactCurrency(value)}</span>
                        {totalOf(d.id) > 0 && <span className="muted"> · {percentage((value / totalOf(d.id)) * 100, 0)}</span>}
                      </span>
                    </div>
                  );
                })}
              </div>
            </li>
          ))}
        </ul>
      )}
    </Section>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
