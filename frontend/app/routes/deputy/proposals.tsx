/**
 * Deputy proposals tab: authored and co-signed legislative proposals, with filters.
 *
 * @module ~/routes/deputy/proposals
 * @layer presentation
 * @route /deputados/:id/proposicoes
 */
import { Link, useRouteLoaderData } from "react-router";
import type { loader as deputyLoader } from "./layout";
import type { Route } from "./+types/proposals";
import { FilterBar, CheckboxField, SelectField, type FilterDefinition } from "~/components/filters";
import { ListingSection, type Column } from "~/components/table";
import { MetricCard, Badge } from "~/components/ui";
import { listDeputyProposals } from "~/server/deputies.server";
import { withCache } from "~/lib/client-cache";
import { data, number, percentage } from "~/lib/format";
import type { Authorship } from "~/types/deputies";
import { routeId } from "~/lib/url";
import { SOURCES } from "~/lib/citation";
import { DeputyMeta, HowToCiteDeputy } from "~/components/deputy";

/** A deputy's most common authored proposal types (the full type list has over a hundred acronyms). */
const KINDS = [
  { value: "PL", text: "PL — Projeto de Lei" },
  { value: "PLP", text: "PLP — Projeto de Lei Complementar" },
  { value: "PEC", text: "PEC — Proposta de Emenda à Constituição" },
  { value: "PDL", text: "PDL — Projeto de Decreto Legislativo" },
  { value: "PRC", text: "PRC — Projeto de Resolução" },
  { value: "REQ", text: "REQ — Requerimento" },
  { value: "RIC", text: "RIC — Requerimento de Informação" },
  { value: "INC", text: "INC — Indicação" },
  { value: "EMC", text: "EMC — Emenda na Comissão" },
  { value: "PRL", text: "PRL — Parecer do Relator" },
];

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const search = new URL(request.url).searchParams;
  const authorships = await listDeputyProposals(request, id, {
    tipo: search.get("tipo"),
    proponente: search.get("proponente"),
    pagina: search.get("pagina"),
    itens: 25,
  });
  return { authorships };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("deputado/proposicoes", args);

const columns: Column<Authorship>[] = [
  {
    title: "Proposição",
    principal: true,
    cell: (a) => (
      <div className="max-w-2xl">
        <Link to={`/proposicoes/${a.proposicaoId}`} className="link">
          {a.titulo}
        </Link>
        {a.ordemAssinatura === 1 && a.proponente && (
          <span className="ml-2">
            <Badge>primeiro autor</Badge>
          </span>
        )}
        {a.ementa && <p className="muted line-clamp-2 text-xs">{a.ementa}</p>}
      </div>
    ),
    csv: (a) => a.titulo,
  },
  { title: "Ementa", cell: () => null, csvOnly: true, csv: (a) => a.ementa },
  { title: "Apresentação", cell: (a) => <span className="tabular-nums">{data(a.apresentacao)}</span>, csv: (a) => a.apresentacao?.slice(0, 10) },
  { title: "Situação", cell: (a) => a.situacao ?? "—", className: "hidden lg:table-cell", csv: (a) => a.situacao },
  { title: "Autoria", cell: (a) => (a.proponente ? "Proponente" : "Coautor"), csv: (a) => (a.proponente ? "proponente" : "coautor") },
];

export default function DeputyProposals({ loaderData, params }: Route.ComponentProps) {
  const { authorships } = loaderData;
  const profile = useRouteLoaderData<typeof deputyLoader>("routes/deputy/layout")?.profile;
  const m = profile?.metricas;
  const filters: FilterDefinition[] = [
    { param: "tipo", label: "Tipo" },
    { param: "proponente", label: "Autoria", text: () => "só como proponente" },
  ];

  return (
    <div className="space-y-6">
      <DeputyMeta tab="Proposições" />
      {m && (
        <div className="grid-12">
          <MetricCard
            className="s3"
            label="Podem virar lei"
            value={number(m.proposicoesApresentadas)}
            detail="PL, PLP, PEC, MPV e PDL como proponente"
            metric="proposicoesApresentadas"
            period={`${profile.legislatura}ª legislatura`}
          />
          <MetricCard className="s3" label="Viraram lei" value={number(m.proposicoesTransformadas)} metric="transformacaoLei" />
          <MetricCard
            className="s6"
            label="Taxa de transformação em lei"
            value={m.proposicoesApresentadas > 0 ? percentage((m.proposicoesTransformadas / m.proposicoesApresentadas) * 100) : "—"}
            metric="transformacaoLei"
          />
        </div>
      )}

      <ListingSection
        title="Autoria"
        description={`Tudo o que ${profile?.nome ?? "este mandato"} assinou, incluindo requerimentos, emendas e pareceres.`}
        page={authorships}
        columns={columns}
        rowKey={(a) => a.proposicaoId}
        caption={`Proposições de ${profile?.nome ?? "este mandato"}`}
        count={["proposição", "proposições"]}
        csv={`proposicoes-${params.id}`}
        empty={{ title: "Nenhuma proposição para estes filtros" }}
        above={
          <FilterBar filters={filters} keep={["legislatura"]}>
            <SelectField name="tipo" label="Tipo" options={KINDS} />
            <CheckboxField name="proponente" label="Só como proponente" />
          </FilterBar>
        }
      />
      <HowToCiteDeputy subject="proposições de autoria" resources={SOURCES.proposicoes} years={null} />
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
