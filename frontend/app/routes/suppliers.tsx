/**
 * Allowance suppliers list: search by name or CNPJ/CPF and filter by category.
 *
 * @module ~/routes/suppliers
 * @layer presentation
 * @route /fornecedores
 */
import { Link } from "react-router";
import type { Route } from "./+types/suppliers";
import { FilterBar, SelectField, TextField, type FilterDefinition, yearOptions, labelOf } from "~/components/filters";
import { ListingSection, type Column } from "~/components/table";
import { PageTitle } from "~/components/ui";
import { listSuppliers } from "~/server/spending.server";
import { latestYear, availableYears } from "~/server/references.server";
import { withCache } from "~/lib/client-cache";
import { category, cnpjCpf, currency, number } from "~/lib/format";
import type { Supplier } from "~/types/spending";
import { integer } from "~/lib/url";
import { useReferences } from "~/lib/use-references";
import { PageMeta } from "~/components/sharing";
import { HowToCite } from "~/components/citation";
import { SOURCES } from "~/lib/citation";

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  // With the year in the URL, the query goes out without waiting for the default year.
  const year = integer(search.get("ano")) ?? (await latestYear("despesas"));
  const [page, years] = await Promise.all([
    listSuppliers(request, {
      ano: year,
      busca: search.get("busca"),
      categoria: search.get("categoria"),
      pagina: search.get("pagina"),
      itens: 30,
    }),
    availableYears("despesas"),
  ]);
  return { page: page, year: year, years: years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("fornecedores", args);

export default function Suppliers({ loaderData }: Route.ComponentProps) {
  const { page: page, year: year, years: years } = loaderData;
  const refs = useReferences();
  const categoryOptions = refs.categoriasDespesa.map((c) => ({ value: c.id, text: category(c.nome) }));
  const filters: FilterDefinition[] = [
    { param: "busca", label: "Busca" },
    { param: "categoria", label: "Categoria", text: (v) => labelOf(categoryOptions, v) },
  ];

  const columns: Column<Supplier>[] = [
    {
      title: "Fornecedor",
      principal: true,
      cell: (f) => (
        <Link to={`/fornecedores/${f.id}?ano=${year}`} className="link">
          {f.nome}
        </Link>
      ),
      csv: (f) => f.nome,
    },
    { title: "CNPJ/CPF", cell: (f) => <span className="tabular-nums">{cnpjCpf(f.cnpjCpf)}</span>, csv: (f) => f.cnpjCpf },
    { title: "Total recebido", align: "right", cell: (f) => currency(f.total), csv: (f) => f.total },
    { title: "Lançamentos", align: "right", cell: (f) => number(f.lancamentos), csv: (f) => f.lancamentos },
    { title: "Deputados", align: "right", cell: (f) => number(f.deputados), csv: (f) => f.deputados },
  ];

  return (
    <>
      <PageMeta title={`Fornecedores da cota em ${year}`} />
      <PageTitle
        title="Fornecedores da cota parlamentar"
        description="Empresas e pessoas que receberam pagamentos da cota, do maior para o menor valor no ano."
        goBack={{ href: "/gastos", text: "Gastos" }}
      />
      <FilterBar filters={filters}>
        <TextField name="busca" label="Nome ou CNPJ/CPF" placeholder="Ex.: posto ou 02012862" className="sm:col-span-2" />
        <SelectField name="ano" label="Ano" value={String(year)} all={null} options={yearOptions(years)} columns={4} />
        <SelectField name="categoria" label="Categoria" all="Todas" options={categoryOptions} className="sm:col-span-2" />
      </FilterBar>

      <ListingSection
        page={page}
        columns={columns}
        rowKey={(f) => f.id}
        caption="Fornecedores"
        count={["fornecedor", "fornecedores"]}
        csv={`fornecedores-${year}`}
      />
      <HowToCite title={`Fornecedores da cota em ${year}`} resources={SOURCES.despesas} years={[year]} effective={{ ano: year }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
