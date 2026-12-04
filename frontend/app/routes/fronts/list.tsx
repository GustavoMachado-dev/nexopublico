/**
 * Parliamentary fronts list: search and sorting by size.
 *
 * @module ~/routes/fronts/list
 * @layer presentation
 * @route /frentes
 */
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
  return { page: page };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("frentes", args);

const columns: Column<ParliamentaryFront>[] = [
  {
    title: "Frente",
    principal: true,
    cell: (f) => (
      <Link to={`/frentes/${f.id}`} className="link">
        {f.titulo}
      </Link>
    ),
    csv: (f) => f.titulo,
  },
  { title: "Coordenação", cell: (f) => f.coordenador ?? "—", csv: (f) => f.coordenador },
  { title: "Deputados", align: "right", cell: (f) => number(f.membros), csv: (f) => f.membros },
];

export default function ParliamentaryFronts({ loaderData }: Route.ComponentProps) {
  const { page: page } = loaderData;
  const refs = useReferences();
  const filters: FilterDefinition[] = [
    { param: "busca", label: "Busca" },
    { param: "legislatura", label: "Legislatura", text: (v) => `${v}ª` },
  ];

  return (
    <>
      <PageMeta title="Frentes parlamentares" />
      <FilterBar filters={filters}>
        <TextField name="busca" label="Título" placeholder="Ex.: saúde" className="sm:col-span-2" />
        <SelectField
          name="legislatura"
          label="Legislatura"
          all="Atual"
          options={refs.legislaturas.map((l) => ({ value: String(l.id), text: `${l.id}ª` }))}
        />
      </FilterBar>
      <ListingSection page={page} columns={columns} rowKey={(f) => f.id} caption="Frentes" count={["frente", "frentes"]} csv="frentes" />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
