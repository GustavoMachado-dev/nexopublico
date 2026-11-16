import { Link } from "react-router";
import type { Route } from "./+types/orgaos";
import { FilterBar, CheckboxField, TextField, type FilterDefinition } from "~/components/filtros";
import { ListingSection, type Column } from "~/components/tabela";
import { PageTitle } from "~/components/ui";
import { listBodies } from "~/server/orgaos.server";
import { withCache } from "~/lib/cache-cliente";
import { number } from "~/lib/formato";
import type { LegislativeBody } from "~/types/orgaos";
import { PageMeta } from "~/components/compartilhamento";

export async function loader({ request }: Route.LoaderArgs) {
  const search = new URL(request.url).searchParams;
  const page = await listBodies(request, {
    busca: search.get("busca"),
    ativos: search.get("ativos"),
    pagina: search.get("pagina"),
    itens: 30,
  });
  return { pagina: page };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("orgaos", args);

const columns: Column<LegislativeBody>[] = [
  {
    titulo: "Órgão",
    principal: true,
    celula: (o) => (
      <div className="max-w-2xl">
        <Link to={`/orgaos/${o.id}`} className="link">
          {o.sigla}
        </Link>
        <p className="suave line-clamp-2 text-xs">{o.nome}</p>
      </div>
    ),
  },
  { titulo: "Tipo", celula: (o) => o.tipo ?? "—" },
  { titulo: "Situação", celula: (o) => o.situacao ?? "—", classe: "hidden lg:table-cell" },
  { titulo: "Membros", alinhar: "direita", celula: (o) => number(o.membrosAtuais) },
];

export default function LegislativeBodies({ loaderData }: Route.ComponentProps) {
  const { pagina: page } = loaderData;
  const filters: FilterDefinition[] = [
    { param: "busca", rotulo: "Busca" },
    { param: "ativos", rotulo: "Situação", texto: (v) => (v === "false" ? "incluindo encerrados" : "só em funcionamento") },
  ];

  return (
    <>
      <PageMeta titulo="Comissões e órgãos" />
      <PageTitle
        titulo="Comissões e órgãos"
        descricao="Comissões permanentes e especiais, CPIs, a Mesa e outros órgãos da Câmara. Por padrão, só os em funcionamento e com membros."
        voltar={{ href: "/agenda", texto: "Agenda" }}
      />
      <FilterBar filtros={filters}>
        <TextField nome="busca" rotulo="Sigla ou nome" placeholder="Ex.: CCJC ou saúde" className="sm:col-span-2" />
        <CheckboxField nome="ativos" valor="false" rotulo="Incluir encerrados" />
      </FilterBar>
      <ListingSection pagina={page} colunas={columns} chave={(o) => o.id} legenda="Órgãos" contagem={["órgão", "órgãos"]} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
