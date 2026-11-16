import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/gastos";
import { Empty } from "~/components/estados";
import { FilterBar, SelectField, type FilterDefinition, yearOptions } from "~/components/filtros";
import { HorizontalBars, MonthlyColumns } from "~/components/graficos";
import { IconDocument } from "~/components/icones";
import { ExportCsv, PaginatedTable, type Column } from "~/components/tabela";
import { MetricCard, HowWeCalculate, Caveat, Section, Badge } from "~/components/ui";
import { fetchDeputySpending } from "~/server/deputados.server";
import { latestYear, availableYears } from "~/server/referencias.server";
import { withCache } from "~/lib/cache-cliente";
import { category, cnpjCpf, data, FULL_MONTHS, currency, compactCurrency, number, percentage } from "~/lib/formato";
import { useLinkWithParameters } from "~/lib/use-parametros";
import type { Entry } from "~/types/deputados";
import { routeId, integer, externalLink } from "~/lib/url";
import { SOURCES } from "~/lib/citacao";
import { HowToCiteDeputy } from "~/components/deputado";
import { Embed } from "~/components/incorporar";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const search = new URL(request.url).searchParams;
  // With the year in the URL, the query goes out without waiting for the default year.
  const year = integer(search.get("ano")) ?? (await latestYear("despesas"));
  const [spending, years] = await Promise.all([
    fetchDeputySpending(request, id, {
      ano: year,
      mes: search.get("mes"),
      categoria: search.get("categoria"),
      pagina: search.get("pagina"),
      itens: 25,
    }),
    availableYears("despesas"),
  ]);
  return { gastos: spending, anos: years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("deputado/gastos", args);

const columns: Column<Entry>[] = [
  { titulo: "Data", celula: (l) => <span className="tabular-nums">{data(l.data)}</span>, csv: (l) => l.data },
  {
    titulo: "Fornecedor",
    principal: true,
    celula: (l) => (
      <div>
        <div className="font-medium">{l.fornecedor ?? "—"}</div>
        <div className="suave text-xs tabular-nums">{cnpjCpf(l.cnpjCpf)}</div>
      </div>
    ),
    csv: (l) => l.fornecedor,
  },
  { titulo: "CNPJ/CPF", celula: () => null, somenteCsv: true, csv: (l) => l.cnpjCpf },
  { titulo: "Categoria", celula: (l) => category(l.categoria), classe: "hidden lg:table-cell", csv: (l) => l.categoria },
  {
    titulo: "Valor",
    alinhar: "direita",
    celula: (l) => (
      <div>
        <div className="font-medium">{currency(l.valorLiquido)}</div>
        {l.acimaDoPadrao && <Badge tom="aviso">acima do padrão</Badge>}
        {!!l.valorGlosa && l.valorGlosa > 0 && <div className="suave text-xs">glosa {currency(l.valorGlosa)}</div>}
      </div>
    ),
    csv: (l) => l.valorLiquido,
  },
  { titulo: "Acima do padrão", celula: () => null, somenteCsv: true, csv: (l) => (l.acimaDoPadrao ? "sim" : "não") },
  {
    titulo: "Documento",
    celula: (l) =>
      externalLink(l.urlDocumento) ? (
        <a href={externalLink(l.urlDocumento)} target="_blank" rel="noreferrer" className="link inline-flex items-center gap-1 text-xs">
          <IconDocument className="size-3.5" /> {l.numDocumento ? `nº ${l.numDocumento}` : "ver nota"}
        </a>
      ) : (
        <span className="suave text-xs">{l.numDocumento ? `nº ${l.numDocumento}` : "—"}</span>
      ),
    csv: (l) => l.urlDocumento,
  },
];

export default function DeputySpendingPanel({ loaderData }: Route.ComponentProps) {
  const { gastos: g, anos: years } = loaderData;
  const [search] = useSearchParams();
  const linkWith = useLinkWithParameters();
  const period = g.periodo.mes ? `${FULL_MONTHS[g.periodo.mes - 1]} de ${g.periodo.ano}` : String(g.periodo.ano);
  const currentCategory = integer(search.get("categoria"));
  const categoryName = g.porCategoria.find((c) => c.id === currentCategory)?.nome;
  const largest = g.porCategoria[0];
  const relation = g.resumo.medianaCamaraAnual ? (g.resumo.totalLiquido / g.resumo.medianaCamaraAnual) * 100 : null;

  const monthOptions = FULL_MONTHS.map((m, i) => ({ valor: String(i + 1), texto: m }));
  const filters: FilterDefinition[] = [
    { param: "mes", rotulo: "Mês", texto: (v) => FULL_MONTHS[Number(v) - 1] ?? v },
    { param: "categoria", rotulo: "Categoria", texto: () => (categoryName ? category(categoryName) : "selecionada") },
  ];

  return (
    // Filters 3 + results 9 (the three figures in 3 + 3 + 3).
    <div className="grade-12">
      <div className="col-span-12 xl:col-span-3">
        <div className="xl:sticky xl:top-20">
          <FilterBar filtros={filters} manter={["legislatura", "categoria"]} vertical>
        <SelectField
          nome="ano"
          rotulo="Ano"
          valor={String(g.periodo.ano)}
          todos={null}
          opcoes={yearOptions(years)}
          colunas={4}
        />
            <SelectField nome="mes" rotulo="Mês" todos="Ano inteiro" opcoes={monthOptions} />
          </FilterBar>
        </div>
      </div>

      <div className="col-span-12 flex flex-col gap-6 xl:col-span-9">
        <div className="grid gap-6 sm:grid-cols-3">
          <MetricCard
            rotulo={`Total em ${period}`}
            valor={compactCurrency(g.resumo.totalLiquido)}
            detalhe={`${currency(g.resumo.totalLiquido)} · ${number(g.resumo.lancamentos)} lançamentos`}
            metrica="gasto"
            periodo={period}
          />
          <MetricCard
            rotulo="Mediana da Câmara"
            valor={g.resumo.medianaCamaraAnual != null ? compactCurrency(g.resumo.medianaCamaraAnual) : "—"}
            detalhe={
              g.periodo.mes
                ? "Sem comparação no filtro de mês"
                : relation != null
                  ? `Em ${g.periodo.ano}; o deputado gastou ${percentage(relation, 0)} dela`
                  : undefined
            }
          />
          <MetricCard
            rotulo="Maior categoria"
            valor={<span className="block text-base leading-snug">{largest ? category(largest.nome) : "—"}</span>}
            detalhe={
              largest && g.resumo.totalLiquido > 0
                ? `${currency(largest.total)} · ${percentage((largest.total / g.resumo.totalLiquido) * 100, 0)} do total`
                : undefined
            }
          />
        </div>

        {g.porMes.some((m) => m.total > 0) && (
          <Section titulo={`Gasto por mês em ${g.periodo.ano}`} descricao={<MonthsSummary porMes={g.porMes} />}>
            <MonthlyColumns
              serie={g.porMes}
              formatar={currency}
              formatarEixo={compactCurrency}
              formatarCurto={(v) => `${number(Math.round(v / 1000))} mil`}
              mesDestacado={g.periodo.mes}
              hrefMes={(month) => linkWith({ mes: g.periodo.mes === month ? null : month })}
            />
          </Section>
        )}

        {g.porCategoria.length === 0 ? (
          <Section>
            <Empty titulo={`Sem lançamentos em ${period}`} sugestao="Escolha outro ano ou mês." />
          </Section>
        ) : (
          <>
            <Section titulo="Por categoria" descricao="Clique numa categoria para ver só os lançamentos dela.">
              <HorizontalBars
                rotuloLargo
                barras={g.porCategoria.map((c) => ({
                  chave: c.id,
                  rotulo: (
                    <Link
                      to={linkWith({ categoria: currentCategory === c.id ? null : c.id })}
                      preventScrollReset
                      className={`hover:underline ${currentCategory === c.id ? "font-semibold text-destaque-700 dark:text-destaque-300" : ""}`}
                    >
                      {category(c.nome)}
                    </Link>
                  ),
                  valor: c.total,
                  texto: currency(c.total),
                }))}
              />
              <Embed
                caminho={`/incorporar/deputados/${g.deputado.id}/gastos`}
                efetivos={{ ano: g.periodo.ano }}
                titulo={`${g.deputado.nome}: gastos da cota por categoria em ${g.periodo.ano}`}
                altura={180 + 34 * g.porCategoria.length}
              />
            </Section>

            <Section
              titulo={categoryName ? `Lançamentos — ${category(categoryName)}` : "Lançamentos"}
              descricao={
                <span className="inline-flex items-center gap-1">
                  Lançamentos marcados como “acima do padrão” têm valor incomum para a categoria; isso não indica
                  irregularidade. <HowWeCalculate metrica="acimaDoPadrao" />
                </span>
              }
              acoes={
                <ExportCsv itens={g.lancamentos.itens} colunas={columns} arquivo={`gastos-${g.deputado.id}-${g.periodo.ano}`} />
              }
            >
              <PaginatedTable
                pagina={g.lancamentos}
                colunas={columns}
                chave={(_, i) => i}
                destacar={(l) => l.acimaDoPadrao}
                legenda="Lançamentos da cota"
              />
              <Caveat className="mt-3">
                Valores líquidos (documento menos glosa). Cada lançamento leva ao documento fiscal publicado pela Câmara.
              </Caveat>
            </Section>
          </>
        )}
        <HowToCiteDeputy assunto={`gastos da cota parlamentar em ${g.periodo.ano}`} recursos={SOURCES.despesas} anos={[g.periodo.ano]} efetivos={{ ano: g.periodo.ano }} />
      </div>
    </div>
  );
}

/** Mean of the months with spending and the highest month, written above the chart. */
function MonthsSummary({ porMes: byMonth }: { porMes: { mes: number; total: number }[] }) {
  const withSpending = byMonth.filter((m) => m.total > 0);
  const mean = withSpending.reduce((s, m) => s + m.total, 0) / withSpending.length;
  const largest = withSpending.reduce((a, b) => (b.total > a.total ? b : a));
  return (
    <>
      Média dos {number(withSpending.length)} meses com gasto: <span className="font-medium tabular-nums">{currency(mean)}</span>. Maior mês:{" "}
      {FULL_MONTHS[largest.mes - 1].toLowerCase()}, <span className="font-medium tabular-nums">{currency(largest.total)}</span>. Clique num mês
      para ver só os lançamentos dele.
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
