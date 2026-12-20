/**
 * Deputy spending tab (the deputy page's index): allowance expenses by month and category, with unusual values
 * flagged.
 *
 * @module ~/routes/deputy/spending
 * @layer presentation
 * @route /deputados/:id
 */
import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/spending";
import { Empty } from "~/components/states";
import { FilterBar, SelectField, type FilterDefinition, yearOptions } from "~/components/filters";
import { HorizontalBars, MonthlyColumns } from "~/components/charts";
import { IconDocument } from "~/components/icons";
import { ExportCsv, PaginatedTable, type Column } from "~/components/table";
import { MetricCard, HowWeCalculate, Caveat, Section, Badge } from "~/components/ui";
import { fetchDeputySpending } from "~/server/deputies.server";
import { latestYear, availableYears } from "~/server/references.server";
import { withCache } from "~/lib/client-cache";
import { category, cnpjCpf, data, FULL_MONTHS, currency, compactCurrency, number, percentage } from "~/lib/format";
import { useLinkWithParameters } from "~/lib/use-parameters";
import type { Entry } from "~/types/deputies";
import { routeId, integer, externalLink } from "~/lib/url";
import { SOURCES } from "~/lib/citation";
import { DeputyMeta, HowToCiteDeputy } from "~/components/deputy";
import { Embed } from "~/components/embed";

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
  return { spending, years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("deputado/gastos", args);

/** Screen-reader note of a Chamber document link: it opens in a new tab, and most are PDFs. */
const newTabNote = (url: string | null) => (/\.pdf($|\?)/i.test(url ?? "") ? "(PDF, abre em nova aba)" : "(abre em nova aba)");

const columns: Column<Entry>[] = [
  { title: "Data", cell: (l) => <span className="tabular-nums">{data(l.data)}</span>, csv: (l) => l.data },
  {
    title: "Fornecedor",
    principal: true,
    cell: (l) => (
      <div>
        <div className="font-medium">{l.fornecedor ?? "—"}</div>
        <div className="muted text-xs tabular-nums">{cnpjCpf(l.cnpjCpf)}</div>
      </div>
    ),
    csv: (l) => l.fornecedor,
  },
  { title: "CNPJ/CPF", cell: () => null, csvOnly: true, csv: (l) => l.cnpjCpf },
  { title: "Categoria", cell: (l) => category(l.categoria), className: "hidden lg:table-cell", csv: (l) => l.categoria },
  {
    title: "Valor",
    align: "right",
    cell: (l) => (
      <div>
        <div className="font-medium">{currency(l.valorLiquido)}</div>
        {l.acimaDoPadrao && <Badge tone="warning">acima do padrão</Badge>}
        {!!l.valorGlosa && l.valorGlosa > 0 && <div className="muted text-xs">glosa {currency(l.valorGlosa)}</div>}
      </div>
    ),
    csv: (l) => l.valorLiquido,
  },
  { title: "Acima do padrão", cell: () => null, csvOnly: true, csv: (l) => (l.acimaDoPadrao ? "sim" : "não") },
  {
    title: "Documento",
    cell: (l) =>
      externalLink(l.urlDocumento) ? (
        <a href={externalLink(l.urlDocumento)} target="_blank" rel="noreferrer" className="link inline-flex items-center gap-1 text-xs">
          <IconDocument className="size-3.5" /> {l.numDocumento ? `nº ${l.numDocumento}` : "ver nota"}
          <span className="sr-only"> {newTabNote(l.urlDocumento)}</span>
        </a>
      ) : (
        <span className="muted text-xs">{l.numDocumento ? `nº ${l.numDocumento}` : "—"}</span>
      ),
    csv: (l) => l.urlDocumento,
  },
];

export default function DeputySpendingPanel({ loaderData }: Route.ComponentProps) {
  const { spending: g, years } = loaderData;
  const [search] = useSearchParams();
  const linkWith = useLinkWithParameters();
  const period = g.periodo.mes ? `${FULL_MONTHS[g.periodo.mes - 1]} de ${g.periodo.ano}` : String(g.periodo.ano);
  const currentCategory = integer(search.get("categoria"));
  const categoryName = g.porCategoria.find((c) => c.id === currentCategory)?.nome;
  const largest = g.porCategoria[0];
  const relation = g.resumo.medianaCamaraAnual ? (g.resumo.totalLiquido / g.resumo.medianaCamaraAnual) * 100 : null;

  const monthOptions = FULL_MONTHS.map((m, i) => ({ value: String(i + 1), text: m }));
  const filters: FilterDefinition[] = [
    { param: "mes", label: "Mês", text: (v) => FULL_MONTHS[Number(v) - 1] ?? v },
    { param: "categoria", label: "Categoria", text: () => (categoryName ? category(categoryName) : "selecionada") },
  ];

  return (
    // Filters 3 + results 9 (the three figures in 3 + 3 + 3).
    <div className="grid-12">
      <DeputyMeta />
      <div className="col-span-12 xl:col-span-3">
        <div className="xl:sticky xl:top-20">
          <FilterBar filters={filters} keep={["legislatura", "categoria"]} vertical>
            <SelectField name="ano" label="Ano" value={String(g.periodo.ano)} all={null} options={yearOptions(years)} columns={4} />
            <SelectField name="mes" label="Mês" all="Ano inteiro" options={monthOptions} />
          </FilterBar>
        </div>
      </div>

      <div className="col-span-12 flex flex-col gap-6 xl:col-span-9">
        <div className="grid gap-6 sm:grid-cols-3">
          <MetricCard
            label={`Total em ${period}`}
            value={compactCurrency(g.resumo.totalLiquido)}
            detail={`${currency(g.resumo.totalLiquido)} · ${number(g.resumo.lancamentos)} lançamentos`}
            metric="gasto"
            period={period}
          />
          <MetricCard
            label="Mediana da Câmara"
            value={g.resumo.medianaCamaraAnual != null ? compactCurrency(g.resumo.medianaCamaraAnual) : "—"}
            detail={
              g.periodo.mes
                ? "Sem comparação no filtro de mês"
                : relation != null
                  ? `Em ${g.periodo.ano}; foram gastos ${percentage(relation, 0)} dela`
                  : undefined
            }
          />
          <MetricCard
            label="Maior categoria"
            value={<span className="block text-base leading-snug">{largest ? category(largest.nome) : "—"}</span>}
            detail={
              largest && g.resumo.totalLiquido > 0
                ? `${currency(largest.total)} · ${percentage((largest.total / g.resumo.totalLiquido) * 100, 0)} do total`
                : undefined
            }
          />
        </div>

        {g.porMes.some((m) => m.total > 0) && (
          <Section title={`Gasto por mês em ${g.periodo.ano}`} description={<MonthsSummary byMonth={g.porMes} />}>
            <MonthlyColumns
              series={g.porMes}
              format={currency}
              formatAxis={compactCurrency}
              formatShort={(v) => `${number(Math.round(v / 1000))} mil`}
              highlightedMonth={g.periodo.mes}
              monthHref={(month) => linkWith({ mes: g.periodo.mes === month ? null : month })}
            />
          </Section>
        )}

        {g.porCategoria.length === 0 ? (
          <Section>
            <Empty title={`Sem lançamentos em ${period}`} suggestion="Escolha outro ano ou mês." />
          </Section>
        ) : (
          <>
            <Section title="Por categoria" description="Clique numa categoria para ver só os lançamentos dela.">
              <HorizontalBars
                wideLabel
                bars={g.porCategoria.map((c) => ({
                  key: c.id,
                  label: (
                    <Link
                      to={linkWith({ categoria: currentCategory === c.id ? null : c.id })}
                      preventScrollReset
                      className={`hover:underline ${currentCategory === c.id ? "font-semibold text-accent-700 dark:text-accent-300" : ""}`}
                    >
                      {category(c.nome)}
                    </Link>
                  ),
                  value: c.total,
                  text: currency(c.total),
                }))}
              />
              <Embed
                path={`/incorporar/deputados/${g.deputado.id}/gastos`}
                effective={{ ano: g.periodo.ano }}
                title={`${g.deputado.nome}: gastos da cota por categoria em ${g.periodo.ano}`}
                height={180 + 34 * g.porCategoria.length}
              />
            </Section>

            <Section
              title={categoryName ? `Lançamentos — ${category(categoryName)}` : "Lançamentos"}
              description={
                <span className="inline-flex items-center gap-1">
                  Lançamentos marcados como “acima do padrão” têm valor incomum para a categoria; isso não indica irregularidade.{" "}
                  <HowWeCalculate metric="acimaDoPadrao" />
                </span>
              }
              actions={<ExportCsv items={g.lancamentos.itens} columns={columns} file={`gastos-${g.deputado.id}-${g.periodo.ano}`} />}
            >
              <PaginatedTable
                page={g.lancamentos}
                columns={columns}
                rowKey={(_, i) => i}
                highlight={(l) => l.acimaDoPadrao}
                caption="Lançamentos da cota"
              />
              <Caveat className="mt-3">
                Valores líquidos (documento menos glosa). Cada lançamento leva ao documento fiscal publicado pela Câmara.
              </Caveat>
            </Section>
          </>
        )}
        <HowToCiteDeputy
          subject={`gastos da cota parlamentar em ${g.periodo.ano}`}
          resources={SOURCES.despesas}
          years={[g.periodo.ano]}
          effective={{ ano: g.periodo.ano }}
        />
      </div>
    </div>
  );
}

interface MonthsSummaryProps {
  byMonth: { mes: number; total: number }[];
}

/** Mean of the months with spending and the highest month, written above the chart. */
function MonthsSummary({ byMonth }: MonthsSummaryProps) {
  const withSpending = byMonth.filter((m) => m.total > 0);
  const mean = withSpending.reduce((s, m) => s + m.total, 0) / withSpending.length;
  const largest = withSpending.reduce((a, b) => (b.total > a.total ? b : a));

  return (
    <>
      Média dos {number(withSpending.length)} meses com gasto: <span className="font-medium tabular-nums">{currency(mean)}</span>. Maior mês:{" "}
      {FULL_MONTHS[largest.mes - 1].toLowerCase()}, <span className="font-medium tabular-nums">{currency(largest.total)}</span>. Clique num mês para
      ver só os lançamentos dele.
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
