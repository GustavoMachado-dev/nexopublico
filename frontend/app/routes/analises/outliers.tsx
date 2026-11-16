import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/outliers";
import { Empty } from "~/components/estados";
import { Alternation, FilterBar, SegmentedField, SelectField, type FilterDefinition, yearOptions } from "~/components/filtros";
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
import { ListingSection, type Column } from "~/components/tabela";
import { HowWeCalculate, SummaryNumber, Caveat, Section } from "~/components/ui";
import { fetchOutliers, listUnusualEntries } from "~/server/analises.server";
import { latestYear, availableYears } from "~/server/referencias.server";
import { withCache } from "~/lib/cache-cliente";
import { data, decimal, fraction, currency, compactCurrency, deputyName, number, partyState } from "~/lib/formato";
import { integer, externalLink } from "~/lib/url";
import type { UnusualEntry, OutlierMethod } from "~/types/analises";
import { PageMeta } from "~/components/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { SOURCES } from "~/lib/citacao";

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
  return { lab, lancamentos: entries, anos: years, criterio: criterion };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("analises/outliers", args);

const ORDERS = [
  { valor: "razao", texto: "Mais acima do limite" },
  { valor: "valor", texto: "Maior valor" },
  { valor: "data", texto: "Mais recentes" },
];

export default function Outliers({ loaderData }: Route.ComponentProps) {
  const { lab, lancamentos: entries, anos: years, criterio: criterion } = loaderData;
  const [search] = useSearchParams();
  const category = lab.categorias.find((c) => c.id === lab.categoria) ?? null;
  const notEvaluated = lab.categorias.filter((c) => c.limite == null);
  const names = new Map(lab.categorias.map((c) => [String(c.id), categoryName(c.nome)]));
  const method = METHODS[criterion.metodo];
  const filters: FilterDefinition[] = [
    { param: "categoria", rotulo: "Categoria", texto: (v) => names.get(v) ?? v },
    { param: "metodo", rotulo: "Método", texto: (v) => METHODS[v.toUpperCase() as OutlierMethod]?.curto ?? v },
    { param: "parametro", rotulo: "Parâmetro" },
    { param: "escala", rotulo: "Escala", texto: (v) => (v.toUpperCase() === "LOG" ? "Logarítmica" : "Valor") },
  ];
  const order = ORDERS.find((o) => o.valor === search.get("ordem"))?.valor ?? "razao";

  const columns: Column<UnusualEntry>[] = [
    { titulo: "Data", celula: (l) => data(l.data), csv: (l) => l.data },
    {
      titulo: "Deputado",
      principal: true,
      celula: (l) => (
        <span>
          <Link to={`/deputados/${l.deputado.id}?ano=${lab.ano}`} className="link">
            {deputyName(l.deputado)}
          </Link>{" "}
          <span className="suave text-xs">{partyState(l.deputado)}</span>
        </span>
      ),
      csv: (l) => deputyName(l.deputado),
    },
    { titulo: "Categoria", celula: (l) => categoryName(l.categoria), csv: (l) => l.categoria, classe: "max-w-56" },
    {
      titulo: "Fornecedor",
      celula: (l) =>
        l.fornecedorId ? (
          <Link to={`/fornecedores/${l.fornecedorId}?ano=${lab.ano}`} className="link">
            {l.fornecedor}
          </Link>
        ) : (
          (l.fornecedor ?? "—")
        ),
      csv: (l) => l.fornecedor,
      classe: "max-w-56",
    },
    { titulo: "Valor", alinhar: "direita", celula: (l) => <span className="font-medium">{currency(l.valor)}</span>, csv: (l) => l.valor },
    { titulo: "Limite da categoria", alinhar: "direita", celula: (l) => currency(l.limite), csv: (l) => l.limite },
    {
      titulo: "Vezes o limite",
      alinhar: "direita",
      celula: (l) => `${decimal(l.vezesLimite, 1)}×`,
      csv: (l) => l.vezesLimite,
    },
    {
      titulo: "Vezes a mediana",
      alinhar: "direita",
      celula: (l) => `${decimal(l.vezesMediana, 1)}×`,
      csv: (l) => l.vezesMediana,
      classe: "hidden xl:table-cell",
    },
    {
      titulo: "Documento",
      celula: (l) =>
        externalLink(l.urlDocumento) ? (
          <a href={externalLink(l.urlDocumento)} target="_blank" rel="noreferrer" className="link">
            {l.numDocumento || "Abrir"}
          </a>
        ) : (
          "—"
        ),
      csv: (l) => l.urlDocumento,
    },
  ];

  return (
    <div className="space-y-6">
      <PageMeta titulo="Laboratório de valores incomuns" />
      <Section
        titulo="Laboratório de valores incomuns na cota"
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Quais lançamentos fogem do padrão da própria categoria de despesa, e quanto a resposta depende do método escolhido.
            <HowWeCalculate metrica="laboratorioOutliers" periodo={String(lab.ano)} />
          </span>
        }
      >
        <FilterBar filtros={filters} manter={["ordem"]}>
          <SelectField nome="ano" rotulo="Ano" valor={String(lab.ano)} todos={null} opcoes={yearOptions(years)} colunas={4} />
          <SelectField
            nome="categoria"
            rotulo="Categoria"
            todos="Todas"
            opcoes={lab.categorias.map((c) => ({ valor: String(c.id), texto: categoryName(c.nome) }))}
          />
          <SegmentedField
            nome="metodo"
            rotulo="Método"
            valor={criterion.metodo}
            todos={null}
            opcoes={(Object.keys(METHODS) as OutlierMethod[]).map((m) => ({ valor: m, texto: METHODS[m].curto }))}
          />
          <SelectField
            nome="parametro"
            rotulo={method.rotuloParametro[0].toUpperCase() + method.rotuloParametro.slice(1)}
            valor={String(criterion.parametro)}
            todos={null}
            opcoes={method.parametros.map((p) => ({
              valor: String(p),
              texto: `${parameterText(criterion.metodo, p)}${p === method.padrao ? " (padrão)" : ""}`,
            }))}
          />
          <SegmentedField
            nome="escala"
            rotulo="Escala"
            valor={criterion.escala}
            todos={null}
            opcoes={[
              { valor: "VALOR", texto: "Valor" },
              { valor: "LOG", texto: "Logarítmica" },
            ]}
          />
        </FilterBar>

        <div className="grid gap-6 lg:grid-cols-2">
          <div>
            <h3 className="mb-1 text-sm font-semibold">
              Critério: {method.nome}, {method.rotuloParametro} {parameterText(criterion.metodo, criterion.parametro)}
              {criterion.metodo !== "PERCENTIL" && `, escala ${criterion.escala === "LOG" ? "logarítmica" : "de valor"}`}
            </h3>
            <CriterionExplanation criterio={criterion} />
            {isSiteRule(criterion) && (
              <p className="mt-2 text-sm">É o mesmo critério do selo “acima do padrão” mostrado nos gastos dos deputados.</p>
            )}
          </div>
          <dl className="grid grid-cols-2 gap-x-6 gap-y-3 text-sm">
            <SummaryNumber
              rotulo="Lançamentos avaliados"
              valor={number(lab.avaliados)}
              detalhe={lab.avaliados < lab.lancamentos ? `de ${number(lab.lancamentos)} no ano` : `em ${lab.ano}`}
            />
            <SummaryNumber
              rotulo="Incomuns"
              valor={number(lab.acima)}
              detalhe={`${fraction(lab.avaliados ? lab.acima / lab.avaliados : null)} dos avaliados`}
            />
            <SummaryNumber rotulo="Valor somado dos incomuns" valor={compactCurrency(lab.valorAcima)} detalhe={currency(lab.valorAcima)} />
            <SummaryNumber
              rotulo="Categorias não avaliadas"
              valor={number(notEvaluated.length)}
              detalhe={notEvaluated.length ? "menos de 30 lançamentos" : "todas têm amostra suficiente"}
            />
          </dl>
        </div>
        <Caveat className="mt-4">
          Valor incomum não indica irregularidade: é só um valor raro para a categoria. Confira o documento fiscal antes de qualquer
          conclusão.
        </Caveat>
      </Section>

      {lab.categorias.length === 0 ? (
        <Empty titulo={`Sem lançamentos da cota em ${lab.ano}`} sugestao="Escolha outro ano." />
      ) : (
        <>
          <Section titulo="Distribuição por categoria" descricao="Do maior para o menor número de lançamentos incomuns.">
            <CategoryDistribution lab={lab} />
          </Section>

          {category && (
            <Section
              titulo={`Histograma: ${categoryName(category.nome)}`}
              descricao={
                category.limite == null
                  ? "Categoria não avaliada: menos de 30 lançamentos no ano."
                  : `${number(category.acima)} de ${number(category.lancamentos)} lançamentos acima de ${currency(category.limite)}.`
              }
            >
              <dl className="mb-4 grid grid-cols-2 gap-x-6 gap-y-2 text-sm sm:grid-cols-5">
                <SummaryNumber rotulo="Mediana" valor={currency(category.mediana)} />
                <SummaryNumber rotulo="Metade central" valor={`${compactCurrency(category.q1)} a ${compactCurrency(category.q3)}`} />
                <SummaryNumber rotulo="MAD (em reais)" valor={currency(category.mad)} />
                <SummaryNumber rotulo="Maior lançamento" valor={currency(category.maximo)} />
                <SummaryNumber
                  rotulo="Limite"
                  valor={category.limite == null ? "—" : currency(category.limite)}
                  detalhe={category.observacao === "MAD_ZERO_USOU_P90" ? "MAD zero: usado o percentil 90" : undefined}
                />
              </dl>
              {lab.histograma.length > 0 && <CategoryHistogram categoria={category} faixas={lab.histograma} />}
            </Section>
          )}

          <ListingSection
            titulo={category ? `Lançamentos incomuns: ${categoryName(category.nome)}` : "Lançamentos incomuns"}
            descricao="Cada lançamento comparado com o limite e a mediana da própria categoria."
            pagina={entries}
            colunas={columns}
            chave={(l, i) => `${l.deputado.id}-${l.numDocumento}-${l.data}-${i}`}
            legenda="Lançamentos incomuns"
            contagem={["lançamento", "lançamentos"]}
            csv={`incomuns-${lab.ano}`}
            acoes={
              <Alternation
                rotulo="Ordenar"
                opcoes={ORDERS.map((o) => ({
                  chave: o.valor,
                  texto: o.texto,
                  mudancas: { ordem: o.valor === "razao" ? null : o.valor, pagina: null },
                  ativa: o.valor === order,
                }))}
              />
            }
            vazio={{ titulo: "Nenhum lançamento acima do limite", sugestao: "Experimente outro método ou um parâmetro menor." }}
          />

          <Section titulo="Limitações">
            <ul className="suave list-disc space-y-1 pl-5 text-sm">
              <li>
                O grupo de comparação é a categoria no ano inteiro. Uma despesa legítima e rara (um evento, uma compra anual) aparece como
                incomum do mesmo jeito.
              </li>
              <li>
                O resultado muda bastante com o método e a escala: compare antes de concluir. Na escala de valor, categorias assimétricas
                (como manutenção de escritório e combustíveis) têm muitos lançamentos marcados só por estarem na cauda natural.
              </li>
              <li>Só a cauda de cima é avaliada; valores negativos (estornos) e lançamentos de lideranças ficam de fora.</li>
              <li>
                A Câmara publica lançamentos com atraso: o ano corrente está incompleto, e os limites dele mudam a cada carga.
              </li>
            </ul>
          </Section>
        </>
      )}
      <HowToCite titulo={`Valores incomuns na cota parlamentar em ${lab.ano}`} recursos={[...SOURCES.deputados, ...SOURCES.despesas]} anos={[lab.ano]} efetivos={{ ano: lab.ano }} />
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
