/**
 * Committees and legislative bodies: list with search and filters by kind and status.
 *
 * @module ~/routes/bodies
 * @layer presentation
 * @route /orgaos
 */
import { Link } from "react-router";
import type { Route } from "./+types/bodies";
import { FilterBar, CheckboxField, TextField, type FilterDefinition } from "~/components/filters";
import { ListingSection, type Column } from "~/components/table";
import { PageTitle } from "~/components/ui";
import { listBodies } from "~/server/bodies.server";
import { withCache } from "~/lib/client-cache";
import { number } from "~/lib/format";
import type { LegislativeBody } from "~/types/bodies";
import { PageMeta } from "~/components/sharing";

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  const page = await listBodies(request, {
    busca: search.get("busca"),
    ativos: search.get("ativos"),
    pagina: search.get("pagina"),
    itens: 30,
  });
  return { page: page };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("orgaos", args);

const columns: Column<LegislativeBody>[] = [
  {
    title: "Órgão",
    principal: true,
    cell: (o) => (
      <div className="max-w-2xl">
        <Link to={`/orgaos/${o.id}`} className="link">
          {o.sigla}
        </Link>
        <p className="muted line-clamp-2 text-xs">{o.nome}</p>
      </div>
    ),
  },
  { title: "Tipo", cell: (o) => o.tipo ?? "—" },
  { title: "Situação", cell: (o) => o.situacao ?? "—", className: "hidden lg:table-cell" },
  { title: "Membros", align: "right", cell: (o) => number(o.membrosAtuais) },
];

export default function LegislativeBodies({ loaderData }: Route.ComponentProps) {
  const { page: page } = loaderData;
  const filters: FilterDefinition[] = [
    { param: "busca", label: "Busca" },
    { param: "ativos", label: "Situação", text: (v) => (v === "false" ? "incluindo encerrados" : "só em funcionamento") },
  ];

  return (
    <>
      <PageMeta title="Comissões e órgãos" />
      <PageTitle
        title="Comissões e órgãos"
        description="Comissões permanentes e especiais, CPIs, a Mesa e outros órgãos da Câmara. Por padrão, só os em funcionamento e com membros."
        goBack={{ href: "/agenda", text: "Agenda" }}
      />
      <FilterBar filters={filters}>
        <TextField name="busca" label="Sigla ou nome" placeholder="Ex.: CCJC ou saúde" className="sm:col-span-2" />
        <CheckboxField name="ativos" value="false" label="Incluir encerrados" />
      </FilterBar>
      <ListingSection page={page} columns={columns} rowKey={(o) => o.id} caption="Órgãos" count={["órgão", "órgãos"]} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
