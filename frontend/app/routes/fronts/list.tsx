import { Link } from "react-router";
import type { Route } from "./+types/list";
import { FilterBar, SelectField, TextField, type FilterDefinition } from "~/components/filters";
import { ListingSection, type Column } from "~/components/table";
import { listFronts } from "~/server/fronts.server";
import { withCache } from "~/lib/client-cache";
import { number } from "~/lib/format";
import { useReferences } from "~/lib/use-references";
import type { ParliamentaryFront } from "~/types/fronts";
import { PageMeta } from "~/components/sharing";

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  const page = await listFronts(request, {
    legislatura: search.get("legislatura"),
    busca: search.get("busca"),
    pagina: search.get("pagina"),
    itens: 30,
  });
  return { pagina: page };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("frentes", args);

const columns: Column<ParliamentaryFront>[] = [
  {
    titulo: "Frente",
    principal: true,
    celula: (f) => (
      <Link to={`/frentes/${f.id}`} className="link">
        {f.titulo}
      </Link>
    ),
    csv: (f) => f.titulo,
  },
  { titulo: "Coordenação", celula: (f) => f.coordenador ?? "—", csv: (f) => f.coordenador },
  { titulo: "Deputados", alinhar: "direita", celula: (f) => number(f.membros), csv: (f) => f.membros },
];

export default function ParliamentaryFronts({ loaderData }: Route.ComponentProps) {
  const { pagina: page } = loaderData;
  const refs = useReferences();
  const filters: FilterDefinition[] = [
    { param: "busca", rotulo: "Busca" },
    { param: "legislatura", rotulo: "Legislatura", texto: (v) => `${v}ª` },
  ];

  return (
    <>
      <PageMeta titulo="Frentes parlamentares" />
      <FilterBar filters={filters}>
        <TextField name="busca" label="Título" placeholder="Ex.: saúde" className="sm:col-span-2" />
        <SelectField
          name="legislatura"
          label="Legislatura"
          all="Atual"
          options={refs.legislaturas.map((l) => ({ valor: String(l.id), texto: `${l.id}ª` }))}
        />
      </FilterBar>
      <ListingSection pagina={page} colunas={columns} chave={(f) => f.id} legenda="Frentes" contagem={["frente", "frentes"]} csv="frentes" />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
