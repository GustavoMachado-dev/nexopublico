import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/gastos";
import { Empty } from "~/components/estados";
import { FilterBar, SelectField, type FilterDefinition, yearOptions, acronymOptions, labelOf } from "~/components/filtros";
import { HorizontalBars, MonthlyColumns } from "~/components/graficos";
import { DotChart, Histogram, StateMap } from "~/components/comparacao";
import { MetricCard, CopyLink, Caveat, Section, PageTitle } from "~/components/ui";
import { fetchSpendingOverview } from "~/server/gastos.server";
import { latestYear, availableYears } from "~/server/referencias.server";
import { withCache } from "~/lib/cache-cliente";
import { category, FULL_MONTHS, currency, compactCurrency, wholeCurrency, deputyName, number, partyState } from "~/lib/formato";
import { useLinkWithParameters } from "~/lib/use-parametros";
import { integer } from "~/lib/url";
import { useReferences } from "~/lib/use-referencias";
import { PageMeta } from "~/components/compartilhamento";
import { IconSuppliers } from "~/components/icones";
import { HowToCite } from "~/components/citacao";
import { SOURCES } from "~/lib/citacao";
import { Embed } from "~/components/incorporar";

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  // With the year in the URL, the queries go out without waiting for the default year.
  const year = integer(search.get("ano")) ?? (await latestYear("despesas"));
  const filters = {
    ano: year,
    mes: search.get("mes"),
    partido: search.get("partido"),
    uf: search.get("uf"),
    categoria: search.get("categoria"),
  };
  const [overview, years] = await Promise.all([fetchSpendingOverview(request, filters), availableYears("despesas")]);
  return { panorama: overview, anos: years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("gastos", args);

export default function Spending({ loaderData }: Route.ComponentProps) {
  const { panorama: p, anos: years } = loaderData;
  const refs = useReferences();
  const [search] = useSearchParams();
  const linkWith = useLinkWithParameters();
  const period = p.mes ? `${FULL_MONTHS[p.mes - 1]} de ${p.ano}` : String(p.ano);
  const currentCategory = integer(search.get("categoria"));

  const categoryOptions = refs.categoriasDespesa.map((c) => ({ valor: c.id, texto: category(c.nome) }));
  const stateOptions = refs.ufs.map((u) => ({ valor: u.id, texto: u.nome }));
  const monthOptions = FULL_MONTHS.map((m, i) => ({ valor: String(i + 1), texto: m }));
  const filters: FilterDefinition[] = [
    { param: "mes", rotulo: "Mês", texto: (v) => labelOf(monthOptions, v) },
    { param: "partido", rotulo: "Partido" },
    { param: "uf", rotulo: "UF" },
    { param: "categoria", rotulo: "Categoria", texto: (v) => labelOf(categoryOptions, v) },
  ];
  const filtered = Boolean(search.get("partido") || search.get("uf") || search.get("categoria"));
  const showMap = !search.get("uf") && p.porUf.length > 0;

  return (
    <>
      <PageMeta titulo={`Gastos da cota parlamentar em ${period}`} />
      <PageTitle
        titulo="Gastos da cota parlamentar"
        descricao="A cota paga despesas do mandato: passagens, combustível, divulgação, escritório, alimentação e outras. Valores líquidos, já descontadas as glosas."
        actions={
          <>
            <Link to={`/fornecedores?ano=${p.ano}${currentCategory ? `&categoria=${currentCategory}` : ""}`} className="botao">
              <IconSuppliers /> Fornecedores
            </Link>
            <CopyLink />
          </>
        }
      />

      <FilterBar filters={filters}>
        <SelectField name="ano" label="Ano" value={String(p.ano)} all={null} options={yearOptions(years)} colunas={4} />
        <SelectField name="mes" label="Mês" all="Ano inteiro" options={monthOptions} />
        <SelectField name="partido" label="Partido" options={acronymOptions(refs.partidos)} />
        <SelectField name="uf" label="UF" all="Todas" options={stateOptions} />
        <SelectField name="categoria" label="Categoria" all="Todas" options={categoryOptions} className="sm:col-span-2" />
      </FilterBar>

      {p.lancamentos === 0 ? (
        <Section>
          <Empty />
        </Section>
      ) : (
        <div className="space-y-6">
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <MetricCard label={`Total em ${period}`} value={compactCurrency(p.total)} detail={wholeCurrency(p.total)} metric="gasto" period={period} />
            <MetricCard label="Média por deputado" value={compactCurrency(p.mediaPorDeputado)} detail={`entre ${number(p.deputados)} deputados com gastos`} />
            <MetricCard label="Lançamentos" value={number(p.lancamentos)} detail={`média de ${currency(p.total / p.lancamentos)}`} />
            <MetricCard label="Deputados" value={number(p.deputados)} detail="com ao menos um lançamento" />
          </div>

          {!p.mes && (
            <Section
              titulo={`Gasto por mês em ${p.ano}`}
              descricao="Pelo mês de competência (o mês da cota a que o lançamento pertence; a nota fiscal pode ser de outro mês). Meses recentes podem estar incompletos."
            >
              <MonthlyColumns
                series={p.serieMensal}
                format={currency}
                formatAxis={compactCurrency}
                formatShort={(v) => `${(v / 1e6).toLocaleString("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 })} mi`}
              />
              <Embed path="/incorporar/gastos" effective={{ ano: p.ano }} titulo={`Gastos da cota parlamentar por mês em ${p.ano}`} height={420} />
            </Section>
          )}

          <div className="grid gap-6 lg:grid-cols-2">
            <Section titulo="Por categoria" descricao="Clique para filtrar a página pela categoria.">
              <HorizontalBars
                bars={p.porCategoria.slice(0, 12).map((c) => ({
                  chave: c.id,
                  rotulo: (
                    <Link
                      to={linkWith({ categoria: currentCategory === c.id ? null : c.id })}
                      preventScrollReset
                      className={currentCategory === c.id ? "font-semibold text-destaque-700 dark:text-destaque-300" : "hover:underline"}
                    >
                      {category(c.nome)}
                    </Link>
                  ),
                  valor: c.total,
                  texto: compactCurrency(c.total),
                }))}
              />
            </Section>

            <Section
              titulo="Por partido"
              descricao="Média por deputado, para não favorecer bancadas grandes. A escala começa perto da menor média, para mostrar a diferença; pontos maiores são bancadas maiores."
            >
              <DotChart
                points={[...p.porPartido]
                  .filter((x) => x.deputados >= 2)
                  .sort((a, b) => b.mediaPorDeputado - a.mediaPorDeputado)
                  .slice(0, 15)
                  .map((x) => ({
                    chave: x.partido,
                    rotulo: x.partido,
                    detalhe: `${number(x.deputados)} dep.`,
                    valor: x.mediaPorDeputado,
                    peso: x.deputados,
                    href: linkWith({ partido: x.partido }),
                  }))}
                reference={{ valor: p.mediaPorDeputado, rotulo: "Média da Câmara" }}
                format={compactCurrency}
                formatAxis={(v) => `R$ ${number(Math.round(v / 1000))} mil`}
              />
            </Section>
          </div>

          {/* Deputies 6 + map by state 6; with a state in the filter, the map is hidden and deputies fill the row. */}
          <div className="grid gap-6 lg:grid-cols-2">
            <Section
              className={showMap ? "" : "lg:col-span-2"}
              titulo="Deputados que mais gastaram"
              descricao={`${filtered ? "Com os filtros aplicados" : `Em ${period}`}: quantos deputados gastaram em cada faixa de valor, e os que mais gastaram.`}
            >
              <Histogram
                values={p.porDeputado.map((g) => g.total)}
                formatRange={(v) => `${number(Math.round(v / 1000))} mil`}
                unit="deputados"
              />
              {p.porDeputado.length >= 15 && (
                <p className="mt-3 text-sm">
                  Mediana: <span className="font-semibold tabular-nums">{compactCurrency(median(p.porDeputado.map((g) => g.total)))}</span>. Os 15
                  que mais gastaram ficam entre{" "}
                  <span className="font-semibold tabular-nums">{compactCurrency(p.porDeputado[14].total)}</span> e{" "}
                  <span className="font-semibold tabular-nums">{compactCurrency(p.porDeputado[0].total)}</span>.
                </p>
              )}
              <ol className="mt-6 flex flex-col gap-1 text-sm">
                {p.maioresDeputados.slice(0, 5).map((g, i) => (
                  <li key={g.deputado.id} className="flex items-baseline justify-between gap-3">
                    <span className="min-w-0 truncate">
                      <span className="suave tabular-nums">{i + 1}.</span>{" "}
                      <Link to={`/deputados/${g.deputado.id}`} className="hover:underline">
                        {deputyName(g.deputado)}
                      </Link>{" "}
                      <span className="suave text-xs">{partyState(g.deputado)}</span>
                    </span>
                    <span className="font-medium tabular-nums">{compactCurrency(g.total)}</span>
                  </li>
                ))}
              </ol>
              <Link to={`/deputados?ordenarPor=gasto`} className="link mt-3 inline-block text-sm">
                Lista completa, ordenada por gasto
              </Link>
            </Section>

            {showMap && (
              <Section
                titulo={`Média por deputado em cada UF${filtered ? ", com os filtros aplicados" : ""}`}
                descricao="Cada quadrado é uma UF, na posição aproximada do mapa; do verde (menor média) ao vermelho (maior), em cinco faixas iguais. Clique para filtrar a página pela UF."
              >
                <StateMap
                  states={p.porUf.map((u) => ({ uf: u.uf, valor: u.mediaPorDeputado, deputados: u.deputados }))}
                  href={(stateCode) => linkWith({ uf: stateCode })}
                  format={compactCurrency}
                  formatShort={(v) => `${number(Math.round(v / 1000))} mil`}
                />
              </Section>
            )}
          </div>

          <Caveat>
            Lançamentos de lideranças partidárias não entram nos totais por deputado. Partido e UF são os do deputado na data
            de cada despesa: quem trocou de partido aparece nos dois.
          </Caveat>
        </div>
      )}
      <HowToCite titulo={`Gastos da cota parlamentar em ${period}`} resources={[...SOURCES.deputados, ...SOURCES.despesas]} years={[p.ano]} effective={{ ano: p.ano }} />
    </>
  );
}

/** Median of a list of values (mean of the two middle values when the count is even). */
function median(values: number[]): number {
  const o = [...values].sort((a, b) => a - b);
  const m = Math.floor(o.length / 2);
  return o.length % 2 ? o[m] : (o[m - 1] + o[m]) / 2;
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
