import type { Route } from "./+types/fornecedor";
import { DeputyLink } from "~/components/deputado";
import { Empty } from "~/components/estados";
import { HorizontalBars, MonthlyColumns } from "~/components/graficos";
import { ExportCsv, Table, type Column } from "~/components/tabela";
import { MetricCard, Section, PageTitle } from "~/components/ui";
import { QuickFilter, yearOptions } from "~/components/filtros";
import { fetchSupplier } from "~/server/gastos.server";
import { availableYears } from "~/server/referencias.server";
import { withCache } from "~/lib/cache-cliente";
import { category, cnpjCpf, isCpf, currency, compactCurrency, number } from "~/lib/formato";
import type { DeputySpending } from "~/types/gastos";
import { routeId } from "~/lib/url";
import { previewImage, PageMeta } from "~/components/compartilhamento";
import { previewDescription, supplierPreview } from "~/lib/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { SOURCES } from "~/lib/citacao";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const year = new URL(request.url).searchParams.get("ano");
  const [supplier, years] = await Promise.all([fetchSupplier(request, id, year), availableYears("despesas")]);
  return { fornecedor: supplier, anos: years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("fornecedor", args);

/** The API returns at most the 100 deputies who paid the supplier the most. */
const DEPUTY_LIMIT = 100;

const columns: Column<DeputySpending>[] = [
  { titulo: "Deputado", principal: true, celula: (g) => <DeputyLink deputy={g.deputado} />, csv: (g) => g.deputado.nome },
  { titulo: "Partido", celula: () => null, somenteCsv: true, csv: (g) => g.deputado.partido },
  { titulo: "UF", celula: () => null, somenteCsv: true, csv: (g) => g.deputado.uf },
  { titulo: "Lançamentos", alinhar: "direita", celula: (g) => number(g.lancamentos), csv: (g) => g.lancamentos },
  { titulo: "Total pago", alinhar: "direita", celula: (g) => currency(g.total), csv: (g) => g.total },
];

export default function SupplierPage({ loaderData }: Route.ComponentProps) {
  const { fornecedor: f, anos: years } = loaderData;
  const preview = supplierPreview(f);

  return (
    <>
      <PageMeta
        titulo={`${f.nome} — fornecedor da cota`}
        index={!isCpf(f.cnpjCpf)}
        descricao={previewDescription(preview)}
        image={previewImage("fornecedores", f.id, preview, { ano: f.ano })}
      />
      <PageTitle
        overline="Fornecedor da cota parlamentar"
        titulo={f.nome}
        descricao={`CNPJ/CPF ${cnpjCpf(f.cnpjCpf)}`}
        goBack={{ href: `/fornecedores?ano=${f.ano}`, texto: "Fornecedores" }}
        actions={
          <QuickFilter
            name="ano"
            label="Ano"
            value={String(f.ano)}
            options={yearOptions(years)}
            colunas={4}
          />
        }
      />

      {f.lancamentos === 0 ? (
        <Section>
          <Empty titulo={`Nenhum pagamento em ${f.ano}`} sugestao="Escolha outro ano." />
        </Section>
      ) : (
        <div className="space-y-6">
          <div className="grade-12">
            <MetricCard className="s3" label={`Recebido em ${f.ano}`} value={compactCurrency(f.total)} detail={currency(f.total)} metric="gasto" period={String(f.ano)} />
            <MetricCard className="s3" label="Lançamentos" value={number(f.lancamentos)} detail={`média de ${currency(f.total / f.lancamentos)}`} />
            <MetricCard
              className="s6"
              label="Deputados que pagaram"
              value={f.porDeputado.length >= DEPUTY_LIMIT ? `${DEPUTY_LIMIT}+` : number(f.porDeputado.length)}
              detail={f.porDeputado.length >= DEPUTY_LIMIT ? `a lista mostra os ${DEPUTY_LIMIT} que mais pagaram` : undefined}
            />
          </div>

          <div className="grid gap-6 lg:grid-cols-2">
            <Section titulo={`Por mês em ${f.ano}`}>
              <MonthlyColumns series={f.serieMensal} format={currency} formatAxis={compactCurrency} />
            </Section>
            <Section titulo="Por categoria">
              <HorizontalBars
                wideLabel
                bars={f.porCategoria.map((c) => ({ chave: c.id, rotulo: category(c.nome), valor: c.total, texto: compactCurrency(c.total) }))}
              />
            </Section>
          </div>

          <Section
            titulo="Deputados que pagaram"
            descricao="Do maior para o menor valor no ano."
            actions={<ExportCsv itens={f.porDeputado} colunas={columns} file={`fornecedor-${f.id}-${f.ano}`} />}
          >
            <Table itens={f.porDeputado} colunas={columns} chave={(g) => g.deputado.id} legenda="Deputados que pagaram" />
          </Section>
        </div>
      )}
      <HowToCite titulo={`${f.nome} — fornecedor da cota em ${f.ano}`} resources={[...SOURCES.deputados, ...SOURCES.despesas]} years={[f.ano]} effective={{ ano: f.ano }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
