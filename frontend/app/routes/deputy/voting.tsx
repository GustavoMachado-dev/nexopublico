/**
 * Deputy votes tab: roll-call votes with the party and Government guidance and the divergences.
 *
 * @module ~/routes/deputy/voting
 * @layer presentation
 * @route /deputados/:id/votacoes
 */
import { Link } from "react-router";
import type { Route } from "./+types/voting";
import { FilterBar, CheckboxField, SelectField, type FilterDefinition, yearOptions } from "~/components/filters";
import { VoteMark } from "~/components/charts";
import { ListingSection, type Column } from "~/components/table";
import { HowWeCalculate, Caveat, Badge, ResultBadge } from "~/components/ui";
import { RESULT_LABEL } from "~/lib/voting";
import { listDeputyVotes } from "~/server/deputies.server";
import { availableYears } from "~/server/references.server";
import { withCache } from "~/lib/client-cache";
import { data } from "~/lib/format";
import { SHARED_CAVEATS } from "~/lib/metrics";
import type { DeputyVote } from "~/types/deputies";
import { routeId } from "~/lib/url";
import { DeputyMeta, HowToCiteDeputy } from "~/components/deputy";
import { SOURCES } from "~/lib/citation";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = routeId(params.id);
  const search = new URL(request.url).searchParams;
  const [votes, years] = await Promise.all([
    listDeputyVotes(request, id, {
      ano: search.get("ano"),
      divergencias: search.get("divergencias"),
      pagina: search.get("pagina"),
      itens: 25,
    }),
    availableYears("votacoes"),
  ]);
  return { votes, years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("deputado/votacoes", args);

const columns: Column<DeputyVote>[] = [
  { title: "Data", cell: (v) => <span className="tabular-nums">{data(v.data)}</span>, csv: (v) => v.data },
  {
    title: "Votação",
    principal: true,
    cell: (v) => (
      <div className="max-w-xl">
        <Link to={`/votacoes/${v.votacaoId}`} className="link">
          {v.proposicao?.titulo ?? `Votação ${v.votacaoId}`}
        </Link>
        <span className="muted ml-2 text-xs">{v.orgao}</span>
        <p className="muted line-clamp-2 text-xs">{v.descricao}</p>
      </div>
    ),
    csv: (v) => v.proposicao?.titulo ?? v.votacaoId,
  },
  { title: "Descrição", cell: () => null, csvOnly: true, csv: (v) => v.descricao },
  {
    title: "Voto",
    cell: (v) => (
      <div className="flex flex-col items-start gap-1">
        <VoteMark vote={v.voto} />
        {v.divergiuDoPartido && <Badge tone="warning">divergiu do partido</Badge>}
      </div>
    ),
    csv: (v) => v.voto,
  },
  { title: "Partido orientou", cell: (v) => <VoteMark vote={v.orientacaoPartido} />, csv: (v) => v.orientacaoPartido },
  { title: "Governo orientou", cell: (v) => <VoteMark vote={v.orientacaoGoverno} />, csv: (v) => v.orientacaoGoverno },
  { title: "Divergiu do partido", cell: () => null, csvOnly: true, csv: (v) => (v.divergiuDoPartido ? "sim" : "não") },
  {
    title: "Resultado",
    className: "hidden lg:table-cell",
    cell: (v) => <ResultBadge result={v.resultado} />,
    csv: (v) => (v.resultado ? RESULT_LABEL[v.resultado].toLowerCase() : ""),
  },
];

export default function DeputyVotes({ loaderData, params }: Route.ComponentProps) {
  const { votes, years } = loaderData;
  const filters: FilterDefinition[] = [
    { param: "ano", label: "Ano" },
    { param: "divergencias", label: "Votos", text: () => "só onde divergiu do partido" },
  ];

  return (
    <>
      <DeputyMeta tab="Votações" />
      <ListingSection
        title="Votos nas votações nominais"
        description={
          <span className="inline-flex flex-wrap items-center gap-1">
            O voto do deputado ao lado das orientações do partido e do Governo.
            <HowWeCalculate metric="fidelidadePartidaria" />
          </span>
        }
        page={votes}
        columns={columns}
        rowKey={(v) => v.votacaoId}
        highlight={(v) => v.divergiuDoPartido}
        caption="Votos do deputado"
        count={["voto", "votos"]}
        csv={`votos-${params.id}`}
        empty={{ title: "Nenhum voto para estes filtros" }}
        above={
          <FilterBar filters={filters} keep={["legislatura"]}>
            <SelectField name="ano" label="Ano" all="Toda a legislatura" options={yearOptions(years)} />
            <CheckboxField name="divergencias" label="Só onde divergiu do partido" />
          </FilterBar>
        }
      >
        <Caveat className="mt-3">
          {SHARED_CAVEATS.plenaryOrientations} {SHARED_CAVEATS.symbolicVotes}
        </Caveat>
      </ListingSection>
      <HowToCiteDeputy subject="votos em votações nominais" resources={SOURCES.votacoes} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
