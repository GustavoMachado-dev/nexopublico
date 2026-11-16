import type { ReactNode } from "react";
import { Link, useNavigate } from "react-router";
import type { Route } from "./+types/comparar";
import { Avatar } from "~/components/deputado";
import { IconClose } from "~/components/icones";
import { DeputyPicker } from "~/components/seletor-deputado";
import { HowWeCalculate, CopyLink, Section, PageTitle, IndicatorValue } from "~/components/ui";
import { fetchDistribution, compareDeputies } from "~/server/deputados.server";
import { fractionBelow } from "~/lib/estatistica";
import { latestYear } from "~/server/referencias.server";
import { withCache } from "~/lib/cache-cliente";
import { category, compactCurrency, deputyName, number, percentage } from "~/lib/formato";
import type { MetricKey } from "~/lib/metricas";
import { useLinkWithParameters } from "~/lib/use-parametros";
import type { Distribution, ComparedSpending, Profile } from "~/types/deputados";
import { integer } from "~/lib/url";
import { PageMeta } from "~/components/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { SOURCES } from "~/lib/citacao";

const MAX = 4;
/** Series colors (one per deputy, never a party's). */
const SERIES = ["bg-serie-1", "bg-serie-2", "bg-serie-3", "bg-serie-4"];

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  const ids = [...new Set(search.getAll("ids").map(integer).filter((i): i is number => i !== undefined))].slice(0, MAX);
  if (ids.length < 2) return { ids, comparacao: null, distribuicao: null };

  const year = await latestYear("despesas");
  const comparison = await compareDeputies(request, ids, search.get("legislatura"), year);
  // For each deputy's position among all deputies of the legislative term; without it, only the values.
  const distribution = await fetchDistribution(comparison.legislatura).catch(() => null);
  return { ids, comparacao: comparison, distribuicao: distribution };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("comparar", args);

type Row = {
  rotulo: string;
  metrica?: MetricKey;
  valor: (p: Profile) => number | null;
  texto: (p: Profile) => ReactNode;
  /** Values of all deputies of the legislative term, for each one's position. */
  distribuicao?: (d: Distribution) => number[];
  /** The Chamber's median, formatted (the same for every compared deputy). */
  mediana?: (p: Profile) => string | null;
};

const pct = (v: number | null) => (v == null ? null : percentage(v));

const ROWS: Row[] = [
  {
    rotulo: "Gasto da cota (legislatura)",
    metrica: "gasto",
    valor: (p) => p.metricas.gasto,
    texto: (p) => compactCurrency(p.metricas.gasto),
    distribuicao: (d) => d.gasto,
    mediana: (p) => (p.comparacao.camara.gasto == null ? null : compactCurrency(p.comparacao.camara.gasto)),
  },
  {
    rotulo: "Presença em votações",
    metrica: "presencaVotacoes",
    valor: (p) => p.metricas.presencaVotacoes.percentual,
    texto: (p) => <IndicatorValue indicator={p.metricas.presencaVotacoes} />,
    distribuicao: (d) => d.presencaVotacoes,
    mediana: (p) => pct(p.comparacao.camara.presencaVotacoes),
  },
  {
    rotulo: "Fidelidade partidária",
    metrica: "fidelidadePartidaria",
    valor: (p) => p.metricas.fidelidadePartidaria.percentual,
    texto: (p) => <IndicatorValue indicator={p.metricas.fidelidadePartidaria} />,
    distribuicao: (d) => d.fidelidadePartidaria,
    mediana: (p) => pct(p.comparacao.camara.fidelidadePartidaria),
  },
  {
    rotulo: "Alinhamento com o governo",
    metrica: "alinhamentoGoverno",
    valor: (p) => p.metricas.alinhamentoGoverno.percentual,
    texto: (p) => <IndicatorValue indicator={p.metricas.alinhamentoGoverno} />,
    distribuicao: (d) => d.alinhamentoGoverno,
    mediana: (p) => pct(p.comparacao.camara.alinhamentoGoverno),
  },
  {
    rotulo: "Presença em reuniões",
    metrica: "presencaReunioes",
    valor: (p) => p.metricas.presencaReunioes.percentual,
    texto: (p) => <IndicatorValue indicator={p.metricas.presencaReunioes} />,
    distribuicao: (d) => d.presencaReunioes,
    mediana: (p) => pct(p.comparacao.camara.presencaReunioes),
  },
  {
    rotulo: "Proposições apresentadas",
    metrica: "proposicoesApresentadas",
    valor: (p) => p.metricas.proposicoesApresentadas,
    texto: (p) => number(p.metricas.proposicoesApresentadas),
    distribuicao: (d) => d.proposicoesApresentadas,
    mediana: (p) => (p.comparacao.camara.proposicoesApresentadas == null ? null : number(p.comparacao.camara.proposicoesApresentadas)),
  },
  {
    rotulo: "Viraram lei",
    metrica: "transformacaoLei",
    valor: (p) => p.metricas.proposicoesTransformadas,
    texto: (p) => number(p.metricas.proposicoesTransformadas),
  },
  { rotulo: "Frentes parlamentares", valor: (p) => p.frentes, texto: (p) => number(p.frentes) },
  { rotulo: "Comissões atuais", valor: (p) => p.comissoesAtuais, texto: (p) => number(p.comissoesAtuais) },
];

export default function Compare({ loaderData }: Route.ComponentProps) {
  const { ids, comparacao: comparison, distribuicao: distribution } = loaderData;
  const linkWith = useLinkWithParameters();
  const navigate = useNavigate();
  const add = (id: number) => navigate(linkWith({ ids: [...ids, id] }), { preventScrollReset: true });
  const remove = (id: number) => linkWith({ ids: ids.filter((i) => i !== id) });

  // In URL order (the API may return them in another order).
  const deputies = comparison
    ? ids.map((id) => comparison.deputados.find((d) => d.id === id)).filter((d): d is Profile => d != null)
    : [];

  return (
    <>
      <PageMeta titulo="Comparar deputados" />
      <PageTitle
        titulo="Comparar deputados"
        descricao="Escolha de 2 a 4 deputados para ver métricas lado a lado, gastos por categoria e quanto votaram igual."
        goBack={{ href: "/deputados", texto: "Deputados" }}
        actions={ids.length >= 2 ? <CopyLink text="Copiar link da comparação" /> : undefined}
      />

      <div className="mb-6 flex flex-wrap items-end gap-4">
        {ids.length < MAX && <DeputyPicker onChoose={add} remove={ids} />}
        {ids.length < 2 && (
          <p className="suave text-sm">
            {ids.length === 0 ? "Escolha o primeiro deputado." : "Escolha mais um deputado para comparar."}
          </p>
        )}
      </div>

      {comparison && deputies.length >= 2 && (
        <div className="space-y-6">
          <Section titulo="Métricas lado a lado" descricao={`${comparison.legislatura}ª legislatura.`}>
            <div className="overflow-x-auto">
              <table className="w-full min-w-[36rem] text-sm">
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
                            <span className="suave text-xs">
                              {d.mandatoAtual?.partido}-{d.mandatoAtual?.uf}
                            </span>
                            <span className={`ml-2 inline-block size-2.5 rounded-sm ${SERIES[i]}`} aria-hidden="true" />
                          </div>
                          <Link to={remove(d.id)} preventScrollReset className="suave ml-auto rounded p-0.5 hover:bg-slate-100 dark:hover:bg-slate-800" title="Remover da comparação">
                            <IconClose className="size-3.5" />
                            <span className="sr-only">Remover {d.nome}</span>
                          </Link>
                        </div>
                      </th>
                    ))}
                    <th scope="col" className="suave px-3 pb-3 text-left align-bottom text-xs font-medium">
                      Mediana da Câmara
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {ROWS.map((l) => {
                    const all = distribution && l.distribuicao ? l.distribuicao(distribution) : null;
                    return (
                      <tr key={l.rotulo} className="border-t border-slate-200 dark:border-slate-700">
                        <th scope="row" className="py-2.5 pr-3 text-left font-medium">
                          <span className="inline-flex items-center gap-1">
                            {l.rotulo} {l.metrica && <HowWeCalculate metric={l.metrica} />}
                          </span>
                        </th>
                        {deputies.map((d) => {
                          const v = l.valor(d);
                          return (
                            <td key={d.id} className="px-3 py-2.5 tabular-nums">
                              <span className="font-medium">{l.texto(d)}</span>
                              {all && all.length > 0 && v != null && (
                                <span className="suave block text-xs">maior que {percentage(fractionBelow(all, v) * 100, 0)} dos deputados</span>
                              )}
                            </td>
                          );
                        })}
                        <td className="suave px-3 py-2.5 tabular-nums">{l.mediana?.(deputies[0]) ?? "—"}</td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
            <p className="suave mt-3 text-xs">
              Abaixo de cada valor, a posição entre os deputados da legislatura (a mesma base da mediana da Câmara):
              diferenças pequenas entre os comparados podem não mudar quase nada nessa posição.
            </p>
          </Section>

          <Section
            titulo="Quanto votaram igual"
            descricao={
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
                          <span className="suave text-xs">
                            votaram igual em {number(Math.round((c.concordancia / 100) * c.votacoesEmComum))} de {number(c.votacoesEmComum)}{" "}
                            votações em comum
                          </span>
                        </div>
                        <div className="mt-2 h-2 rounded-full bg-slate-100 dark:bg-slate-800" aria-hidden="true">
                          <div className="h-full rounded-full bg-destaque-500" style={{ width: `${c.concordancia}%` }} />
                        </div>
                      </>
                    ) : (
                      <p className="suave mt-1 text-sm">Sem votações em comum no período.</p>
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
          titulo="Comparação de deputados"
          resources={[...SOURCES.deputados, ...SOURCES.despesas, ...SOURCES.votacoes]}
          years={comparison.ano != null ? [comparison.ano] : undefined}
          effective={{ legislatura: comparison.legislatura, ano: comparison.ano }}
        />
      )}
    </>
  );
}

/** Bars grouped by category: one bar per deputy, in the largest categories by combined total. */
function GroupedSpending({ deputies: deputies, spending: spending, year: year }: { deputies: Profile[]; spending: ComparedSpending[]; year: number }) {
  const byDeputy = new Map(spending.map((g) => [g.deputadoId, g]));
  const totalOf = (id: number) => byDeputy.get(id)?.porCategoria.reduce((sum, c) => sum + c.total, 0) ?? 0;
  const totals = new Map<number, { nome: string; total: number }>();
  for (const g of spending) {
    for (const c of g.porCategoria) {
      const current = totals.get(c.id) ?? { nome: c.nome, total: 0 };
      current.total += c.total;
      totals.set(c.id, current);
    }
  }
  const categories = [...totals.entries()].sort((a, b) => b[1].total - a[1].total).slice(0, 6);
  const max = Math.max(...spending.flatMap((g) => g.porCategoria.map((c) => c.total)), 1);

  return (
    <Section
      titulo={`Gastos por categoria em ${year}`}
      descricao="As seis categorias com mais gasto somando os deputados comparados. Ao lado de cada valor, a parte que a categoria representa no gasto total do deputado."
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
        <p className="suave text-sm">Nenhum gasto em {year}.</p>
      ) : (
        <ul className="space-y-4">
          {categories.map(([id, c]) => (
            <li key={id}>
              <div className="mb-1 text-sm font-medium">{category(c.nome)}</div>
              <div className="space-y-1">
                {deputies.map((d, i) => {
                  const value = byDeputy.get(d.id)?.porCategoria.find((x) => x.id === id)?.total ?? 0;
                  return (
                    <div key={d.id} className="flex items-center gap-2">
                      <div className="h-3 flex-1 rounded-sm bg-slate-100 dark:bg-slate-800">
                        <div className={`h-full rounded-sm ${SERIES[i]}`} style={{ width: `${(value / max) * 100}%` }} />
                      </div>
                      <span className="w-40 shrink-0 text-right text-xs whitespace-nowrap tabular-nums">
                        <span className="sr-only">{d.nome}: </span>
                        <span className="font-medium">{compactCurrency(value)}</span>
                        {totalOf(d.id) > 0 && <span className="suave"> · {percentage((value / totalOf(d.id)) * 100, 0)}</span>}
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

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
