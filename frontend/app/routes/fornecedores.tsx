import { Link } from "react-router";
import type { Route } from "./+types/fornecedores";
import { FilterBar, SelectField, TextField, type FilterDefinition, yearOptions, labelOf } from "~/components/filtros";
import { ListingSection, type Column } from "~/components/tabela";
import { PageTitle } from "~/components/ui";
import { listSuppliers } from "~/server/gastos.server";
import { latestYear, availableYears } from "~/server/referencias.server";
import { withCache } from "~/lib/cache-cliente";
import { category, cnpjCpf, currency, number } from "~/lib/formato";
import type { Supplier } from "~/types/gastos";
import { integer } from "~/lib/url";
import { useReferences } from "~/lib/use-referencias";
import { PageMeta } from "~/components/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { SOURCES } from "~/lib/citacao";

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
  return { pagina: page, ano: year, anos: years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("fornecedores", args);

export default function Suppliers({ loaderData }: Route.ComponentProps) {
  const { pagina: page, ano: year, anos: years } = loaderData;
  const refs = useReferences();
  const categoryOptions = refs.categoriasDespesa.map((c) => ({ valor: c.id, texto: category(c.nome) }));
  const filters: FilterDefinition[] = [
    { param: "busca", rotulo: "Busca" },
    { param: "categoria", rotulo: "Categoria", texto: (v) => labelOf(categoryOptions, v) },
  ];

  const columns: Column<Supplier>[] = [
    {
      titulo: "Fornecedor",
      principal: true,
      celula: (f) => (
        <Link to={`/fornecedores/${f.id}?ano=${year}`} className="link">
          {f.nome}
        </Link>
      ),
      csv: (f) => f.nome,
    },
    { titulo: "CNPJ/CPF", celula: (f) => <span className="tabular-nums">{cnpjCpf(f.cnpjCpf)}</span>, csv: (f) => f.cnpjCpf },
    { titulo: "Total recebido", alinhar: "direita", celula: (f) => currency(f.total), csv: (f) => f.total },
    { titulo: "Lançamentos", alinhar: "direita", celula: (f) => number(f.lancamentos), csv: (f) => f.lancamentos },
    { titulo: "Deputados", alinhar: "direita", celula: (f) => number(f.deputados), csv: (f) => f.deputados },
  ];

  return (
    <>
      <PageMeta titulo={`Fornecedores da cota em ${year}`} />
      <PageTitle
        titulo="Fornecedores da cota parlamentar"
        descricao="Empresas e pessoas que receberam pagamentos da cota, do maior para o menor valor no ano."
        voltar={{ href: "/gastos", texto: "Gastos" }}
      />
      <FilterBar filtros={filters}>
        <TextField nome="busca" rotulo="Nome ou CNPJ/CPF" placeholder="Ex.: posto ou 02012862" className="sm:col-span-2" />
        <SelectField nome="ano" rotulo="Ano" valor={String(year)} todos={null} opcoes={yearOptions(years)} colunas={4} />
        <SelectField nome="categoria" rotulo="Categoria" todos="Todas" opcoes={categoryOptions} className="sm:col-span-2" />
      </FilterBar>

      <ListingSection
        pagina={page}
        colunas={columns}
        chave={(f) => f.id}
        legenda="Fornecedores"
        contagem={["fornecedor", "fornecedores"]}
        csv={`fornecedores-${year}`}
      />
      <HowToCite titulo={`Fornecedores da cota em ${year}`} recursos={SOURCES.despesas} anos={[year]} efetivos={{ ano: year }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
