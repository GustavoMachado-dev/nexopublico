/**
 * Supplier page: amounts received from the allowance by deputy, category and month.
 *
 * @module ~/routes/supplier
 * @layer presentation
 * @route /fornecedores/:id
 */
import type { Route } from "./+types/supplier";
import { DeputyLink } from "~/components/deputy";
import { Empty } from "~/components/states";
import { HorizontalBars, MonthlyColumns } from "~/components/charts";
import { ExportCsv, Table, type Column } from "~/components/table";
import { MetricCard, Section, PageTitle } from "~/components/ui";
import { QuickFilter, yearOptions } from "~/components/filters";
import { fetchSupplier } from "~/server/spending.server";
import { availableYears } from "~/server/references.server";
import { withCache } from "~/lib/client-cache";
import { category, cnpjCpf, isCpf, currency, compactCurrency, number } from "~/lib/format";
import type { DeputySpending } from "~/types/spending";
import { routeId } from "~/lib/url";
import { previewImage, PageMeta } from "~/components/sharing";
import { previewDescription, supplierPreview } from "~/lib/sharing";
import { HowToCite } from "~/components/citation";
import { SOURCES } from "~/lib/citation";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const year = new URL(request.url).searchParams.get("ano");
  const [supplier, years] = await Promise.all([fetchSupplier(request, id, year), availableYears("despesas")]);
  return { supplier: supplier, years: years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("fornecedor", args);

/** The API returns at most the 100 deputies who paid the supplier the most. */
const DEPUTY_LIMIT = 100;

const columns: Column<DeputySpending>[] = [
  { title: "Deputado", principal: true, cell: (g) => <DeputyLink deputy={g.deputado} />, csv: (g) => g.deputado.nome },
  { title: "Partido", cell: () => null, csvOnly: true, csv: (g) => g.deputado.partido },
  { title: "UF", cell: () => null, csvOnly: true, csv: (g) => g.deputado.uf },
  { title: "Lançamentos", align: "right", cell: (g) => number(g.lancamentos), csv: (g) => g.lancamentos },
  { title: "Total pago", align: "right", cell: (g) => currency(g.total), csv: (g) => g.total },
];

export default function SupplierPage({ loaderData }: Route.ComponentProps) {
  const { supplier: f, years: years } = loaderData;
  const preview = supplierPreview(f);

  return (
    <>
      <PageMeta
        title={`${f.nome} — fornecedor da cota`}
        index={!isCpf(f.cnpjCpf)}
        description={previewDescription(preview)}
        image={previewImage("fornecedores", f.id, preview, { ano: f.ano })}
      />
      <PageTitle
        overline="Fornecedor da cota parlamentar"
        title={f.nome}
        description={`CNPJ/CPF ${cnpjCpf(f.cnpjCpf)}`}
        goBack={{ href: `/fornecedores?ano=${f.ano}`, text: "Fornecedores" }}
        actions={<QuickFilter name="ano" label="Ano" value={String(f.ano)} options={yearOptions(years)} columns={4} />}
      />

      {f.lancamentos === 0 ? (
        <Section>
          <Empty title={`Nenhum pagamento em ${f.ano}`} suggestion="Escolha outro ano." />
        </Section>
      ) : (
        <div className="space-y-6">
          <div className="grid-12">
            <MetricCard
              className="s3"
              label={`Recebido em ${f.ano}`}
              value={compactCurrency(f.total)}
              detail={currency(f.total)}
              metric="gasto"
              period={String(f.ano)}
            />
            <MetricCard className="s3" label="Lançamentos" value={number(f.lancamentos)} detail={`média de ${currency(f.total / f.lancamentos)}`} />
            <MetricCard
              className="s6"
              label="Deputados que pagaram"
              value={f.porDeputado.length >= DEPUTY_LIMIT ? `${DEPUTY_LIMIT}+` : number(f.porDeputado.length)}
              detail={f.porDeputado.length >= DEPUTY_LIMIT ? `a lista mostra os ${DEPUTY_LIMIT} que mais pagaram` : undefined}
            />
          </div>

          <div className="grid gap-6 lg:grid-cols-2">
            <Section title={`Por mês em ${f.ano}`}>
              <MonthlyColumns series={f.serieMensal} format={currency} formatAxis={compactCurrency} />
            </Section>
            <Section title="Por categoria">
              <HorizontalBars
                wideLabel
                bars={f.porCategoria.map((c) => ({ key: c.id, label: category(c.nome), value: c.total, text: compactCurrency(c.total) }))}
              />
            </Section>
          </div>

          <Section
            title="Deputados que pagaram"
            description="Do maior para o menor valor no ano."
            actions={<ExportCsv items={f.porDeputado} columns={columns} file={`fornecedor-${f.id}-${f.ano}`} />}
          >
            <Table items={f.porDeputado} columns={columns} rowKey={(g) => g.deputado.id} caption="Deputados que pagaram" />
          </Section>
        </div>
      )}
      <HowToCite
        title={`${f.nome} — fornecedor da cota em ${f.ano}`}
        resources={[...SOURCES.deputados, ...SOURCES.despesas]}
        years={[f.ano]}
        effective={{ ano: f.ano }}
      />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
