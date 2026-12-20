/**
 * Unusual-value lab: the allowance expenses above each category's threshold, under a method the visitor chooses.
 *
 * @module ~/routes/analyses/outliers
 * @layer presentation
 * @route /analises/outliers
 */
import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/outliers";
import { Empty } from "~/components/states";
import { Alternation, FilterBar, SegmentedField, SelectField, type FilterDefinition, yearOptions } from "~/components/filters";
import {
  criterionFromUrl,
  CategoryDistribution,
  isSiteRule,
  CriterionExplanation,
  CategoryHistogram,
  METHODS,
  categoryName,
  parameterText,
} from "~/components/outliers";
import { ListingSection, type Column } from "~/components/table";
import { HowWeCalculate, SummaryNumber, Caveat, Section } from "~/components/ui";
import { fetchOutliers, listUnusualEntries } from "~/server/analyses.server";
import { latestYear, availableYears } from "~/server/references.server";
import { withCache } from "~/lib/client-cache";
import { data, decimal, fraction, currency, compactCurrency, deputyName, number, partyState } from "~/lib/format";
import { integer, externalLink } from "~/lib/url";
import type { UnusualEntry, OutlierMethod } from "~/types/analyses";
import { PageMeta } from "~/components/sharing";
import { HowToCite } from "~/components/citation";
import { SOURCES } from "~/lib/citation";

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  const year = integer(search.get("ano")) ?? (await latestYear("despesas"));
  const criterion = criterionFromUrl(search);
  const category = integer(search.get("categoria")) ?? null;
  const parameters = { ano: year, categoria: category, ...criterion };
  const [lab, entries, years] = await Promise.all([
    fetchOutliers(request, parameters),
    listUnusualEntries(request, {
      ...parameters,
      ordem: search.get("ordem"),
      pagina: search.get("pagina"),
      itens: search.get("itens"),
    }),
    availableYears("despesas"),
  ]);
  return { lab, entries, years, criterion };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("analises/outliers", args);

const ORDERS = [
  { valor: "razao", texto: "Mais acima do limite" },
  { valor: "valor", texto: "Maior valor" },
  { valor: "data", texto: "Mais recentes" },
];

export default function Outliers({ loaderData }: Route.ComponentProps) {
  const { lab, entries, years, criterion } = loaderData;
  const [search] = useSearchParams();
  const category = lab.categorias.find((c) => c.id === lab.categoria) ?? null;
  const notEvaluated = lab.categorias.filter((c) => c.limite == null);
  const names = new Map(lab.categorias.map((c) => [String(c.id), categoryName(c.nome)]));
  const method = METHODS[criterion.metodo];
  const filters: FilterDefinition[] = [
    { param: "categoria", label: "Categoria", text: (v) => names.get(v) ?? v },
    { param: "metodo", label: "Método", text: (v) => METHODS[v.toUpperCase() as OutlierMethod]?.short ?? v },
    { param: "parametro", label: "Parâmetro" },
    { param: "escala", label: "Escala", text: (v) => (v.toUpperCase() === "LOG" ? "Logarítmica" : "Valor") },
  ];
  const order = ORDERS.find((o) => o.valor === search.get("ordem"))?.valor ?? "razao";

  const columns: Column<UnusualEntry>[] = [
    { title: "Data", cell: (l) => data(l.data), csv: (l) => l.data },
    {
      title: "Deputado",
      principal: true,
      cell: (l) => (
        <span>
          <Link to={`/deputados/${l.deputado.id}?ano=${lab.ano}`} className="link">
            {deputyName(l.deputado)}
          </Link>{" "}
          <span className="muted text-xs">{partyState(l.deputado)}</span>
        </span>
      ),
      csv: (l) => deputyName(l.deputado),
    },
    { title: "Categoria", cell: (l) => categoryName(l.categoria), csv: (l) => l.categoria, className: "max-w-56" },
    {
      title: "Fornecedor",
      cell: (l) =>
        l.fornecedorId ? (
          <Link to={`/fornecedores/${l.fornecedorId}?ano=${lab.ano}`} className="link">
            {l.fornecedor}
          </Link>
        ) : (
          (l.fornecedor ?? "—")
        ),
      csv: (l) => l.fornecedor,
      className: "max-w-56",
    },
    { title: "Valor", align: "right", cell: (l) => <span className="font-medium">{currency(l.valor)}</span>, csv: (l) => l.valor },
    { title: "Limite da categoria", align: "right", cell: (l) => currency(l.limite), csv: (l) => l.limite },
    {
      title: "Vezes o limite",
      align: "right",
      cell: (l) => `${decimal(l.vezesLimite, 1)}×`,
      csv: (l) => l.vezesLimite,
    },
    {
      title: "Vezes a mediana",
      align: "right",
      cell: (l) => `${decimal(l.vezesMediana, 1)}×`,
      csv: (l) => l.vezesMediana,
      className: "hidden xl:table-cell",
    },
    {
      title: "Documento",
      cell: (l) =>
        externalLink(l.urlDocumento) ? (
          <a href={externalLink(l.urlDocumento)} target="_blank" rel="noreferrer" className="link">
            {l.numDocumento || "Abrir"}
            <span className="sr-only">
              {/\.pdf($|\?)/i.test(l.urlDocumento ?? "") ? " (documento em PDF, abre em nova aba)" : " (documento, abre em nova aba)"}
            </span>
          </a>
        ) : (
          "—"
        ),
      csv: (l) => l.urlDocumento,
    },
  ];

  return (
    <div className="space-y-6">
      <PageMeta title="Laboratório de valores incomuns" />
      <Section
        title="Laboratório de valores incomuns na cota"
        description={
          <span className="inline-flex flex-wrap items-center gap-1">
            Quais lançamentos fogem do padrão da própria categoria de despesa, e quanto a resposta depende do método escolhido.
            <HowWeCalculate metric="laboratorioOutliers" period={String(lab.ano)} />
          </span>
        }
      >
        <FilterBar filters={filters} keep={["ordem"]}>
          <SelectField name="ano" label="Ano" value={String(lab.ano)} all={null} options={yearOptions(years)} columns={4} />
          <SelectField
            name="categoria"
            label="Categoria"
            all="Todas"
            options={lab.categorias.map((c) => ({ value: String(c.id), text: categoryName(c.nome) }))}
          />
          <SegmentedField
            name="metodo"
            label="Método"
            value={criterion.metodo}
            all={null}
            options={(Object.keys(METHODS) as OutlierMethod[]).map((m) => ({ value: m, text: METHODS[m].short }))}
          />
          <SelectField
            name="parametro"
            label={method.parameterLabel[0].toUpperCase() + method.parameterLabel.slice(1)}
            value={String(criterion.parametro)}
            all={null}
            options={method.parameters.map((p) => ({
              value: String(p),
              text: `${parameterText(criterion.metodo, p)}${p === method.defaultValue ? " (padrão)" : ""}`,
            }))}
          />
          <SegmentedField
            name="escala"
            label="Escala"
            value={criterion.escala}
            all={null}
            options={[
              { value: "VALOR", text: "Valor" },
              { value: "LOG", text: "Logarítmica" },
            ]}
          />
        </FilterBar>

        <div className="grid gap-6 lg:grid-cols-2">
          <div>
            <h3 className="mb-1 text-sm font-semibold">
              Critério: {method.name}, {method.parameterLabel} {parameterText(criterion.metodo, criterion.parametro)}
              {criterion.metodo !== "PERCENTIL" && `, escala ${criterion.escala === "LOG" ? "logarítmica" : "de valor"}`}
            </h3>
            <CriterionExplanation criterion={criterion} />
            {isSiteRule(criterion) && <p className="mt-2 text-sm">É o mesmo critério do selo “acima do padrão” mostrado nos gastos dos deputados.</p>}
          </div>
          <dl className="grid grid-cols-2 gap-x-6 gap-y-3 text-sm">
            <SummaryNumber
              label="Lançamentos avaliados"
              value={number(lab.avaliados)}
              detail={lab.avaliados < lab.lancamentos ? `de ${number(lab.lancamentos)} no ano` : `em ${lab.ano}`}
            />
            <SummaryNumber
              label="Incomuns"
              value={number(lab.acima)}
              detail={`${fraction(lab.avaliados ? lab.acima / lab.avaliados : null)} dos avaliados`}
            />
            <SummaryNumber label="Valor somado dos incomuns" value={compactCurrency(lab.valorAcima)} detail={currency(lab.valorAcima)} />
            <SummaryNumber
              label="Categorias não avaliadas"
              value={number(notEvaluated.length)}
              detail={notEvaluated.length ? "menos de 30 lançamentos" : "todas têm amostra suficiente"}
            />
          </dl>
        </div>
        <Caveat className="mt-4">
          Valor incomum não indica irregularidade: é só um valor raro para a categoria. Confira o documento fiscal antes de qualquer conclusão.
        </Caveat>
      </Section>

      {lab.categorias.length === 0 ? (
        <Empty title={`Sem lançamentos da cota em ${lab.ano}`} suggestion="Escolha outro ano." />
      ) : (
        <>
          <Section title="Distribuição por categoria" description="Do maior para o menor número de lançamentos incomuns.">
            <CategoryDistribution lab={lab} />
          </Section>

          {category && (
            <Section
              title={`Histograma: ${categoryName(category.nome)}`}
              description={
                category.limite == null
                  ? "Categoria não avaliada: menos de 30 lançamentos no ano."
                  : `${number(category.acima)} de ${number(category.lancamentos)} lançamentos acima de ${currency(category.limite)}.`
              }
            >
              <dl className="mb-4 grid grid-cols-2 gap-x-6 gap-y-2 text-sm sm:grid-cols-5">
                <SummaryNumber label="Mediana" value={currency(category.mediana)} />
                <SummaryNumber label="Metade central" value={`${compactCurrency(category.q1)} a ${compactCurrency(category.q3)}`} />
                <SummaryNumber label="MAD (em reais)" value={currency(category.mad)} />
                <SummaryNumber label="Maior lançamento" value={currency(category.maximo)} />
                <SummaryNumber
                  label="Limite"
                  value={category.limite == null ? "—" : currency(category.limite)}
                  detail={category.observacao === "MAD_ZERO_USOU_P90" ? "MAD zero: usado o percentil 90" : undefined}
                />
              </dl>
              {lab.histograma.length > 0 && <CategoryHistogram category={category} bins={lab.histograma} />}
            </Section>
          )}

          <ListingSection
            title={category ? `Lançamentos incomuns: ${categoryName(category.nome)}` : "Lançamentos incomuns"}
            description="Cada lançamento comparado com o limite e a mediana da própria categoria."
            page={entries}
            columns={columns}
            rowKey={(l, i) => `${l.deputado.id}-${l.numDocumento}-${l.data}-${i}`}
            caption="Lançamentos incomuns"
            count={["lançamento", "lançamentos"]}
            csv={`incomuns-${lab.ano}`}
            actions={
              <Alternation
                label="Ordenar"
                options={ORDERS.map((o) => ({
                  paramKey: o.valor,
                  text: o.texto,
                  changes: { ordem: o.valor === "razao" ? null : o.valor, pagina: null },
                  active: o.valor === order,
                }))}
              />
            }
            empty={{ title: "Nenhum lançamento acima do limite", suggestion: "Experimente outro método ou um parâmetro menor." }}
          />

          <Section title="Limitações">
            <ul className="muted list-disc space-y-1 pl-5 text-sm">
              <li>
                O grupo de comparação é a categoria no ano inteiro. Uma despesa legítima e rara (um evento, uma compra anual) aparece como incomum do
                mesmo jeito.
              </li>
              <li>
                O resultado muda bastante com o método e a escala: compare antes de concluir. Na escala de valor, categorias assimétricas (como
                manutenção de escritório e combustíveis) têm muitos lançamentos marcados só por estarem na cauda natural.
              </li>
              <li>Só a cauda de cima é avaliada; valores negativos (estornos) e lançamentos de lideranças ficam de fora.</li>
              <li>A Câmara publica lançamentos com atraso: o ano corrente está incompleto, e os limites dele mudam a cada carga.</li>
            </ul>
          </Section>
        </>
      )}
      <HowToCite
        title={`Valores incomuns na cota parlamentar em ${lab.ano}`}
        resources={[...SOURCES.deputados, ...SOURCES.despesas]}
        years={[lab.ano]}
        effective={{ ano: lab.ano }}
      />
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
