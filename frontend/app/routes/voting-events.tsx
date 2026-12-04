/**
 * Voting events list: Plenary and committee voting events with filters by period, body and result.
 *
 * @module ~/routes/voting-events
 * @layer presentation
 * @route /votacoes
 */
import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/voting-events";
import { FilterBar, CheckboxField, PeriodField, SelectField, TextField, labelOf, type FilterDefinition } from "~/components/filters";
import { ListingSection, type Column } from "~/components/table";
import { Caveat, Badge, ResultBadge, PageTitle } from "~/components/ui";
import { RESULT_PARAMETER, RESULT_LABEL } from "~/lib/voting";
import { FollowButton } from "~/components/account";
import { listVotingEvents } from "~/server/voting.server";
import { availableYears, dataStatus } from "~/server/references.server";
import { withCache } from "~/lib/client-cache";
import { data } from "~/lib/format";
import { useLinkWithParameters } from "~/lib/use-parameters";
import type { VotingEvent } from "~/types/voting";
import { select } from "~/lib/url";
import { useReferences } from "~/lib/use-references";
import { FeedLink, PageMeta } from "~/components/sharing";

const RESULT_OPTIONS = (Object.keys(RESULT_LABEL) as (keyof typeof RESULT_LABEL)[]).map((r) => ({
  value: RESULT_PARAMETER[r],
  text: RESULT_LABEL[r],
}));

const PARAMETERS = ["dataInicio", "dataFim", "orgao", "resultado", "nominal", "apertadas", "busca", "proposicao", "pagina"] as const;

export async function loader({ request }: Route.LoaderArgs) {
  const parameters = select(new URL(request.url).searchParams, PARAMETERS);
  parameters.set("itens", "30");
  const [page, years, situation] = await Promise.all([
    listVotingEvents(request, parameters),
    availableYears("votacoes"),
    dataStatus().catch(() => null),
  ]);
  return { page: page, years: years, lastVotingEvent: situation?.datas.ultimaVotacao ?? null };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("votacoes", args);

const columns: Column<VotingEvent>[] = [
  { title: "Data", cell: (v) => <span className="tabular-nums">{data(v.data)}</span>, csv: (v) => v.data },
  { title: "Órgão", cell: (v) => v.orgao, csv: (v) => v.orgao },
  {
    title: "Votação",
    principal: true,
    cell: (v) => (
      <div className="max-w-2xl">
        <Link to={`/votacoes/${v.id}`} className="link">
          {v.proposicao?.titulo ?? `Votação ${v.id}`}
        </Link>
        {!v.nominal && (
          <span className="ml-2">
            <Badge>simbólica</Badge>
          </span>
        )}
        <p className="muted line-clamp-2 text-xs">{v.descricao}</p>
      </div>
    ),
    csv: (v) => v.proposicao?.titulo,
  },
  { title: "Descrição", cell: () => null, csvOnly: true, csv: (v) => v.descricao },
  { title: "Resultado", cell: (v) => <ResultBadge result={v.resultado} />, csv: (v) => (v.resultado ? RESULT_LABEL[v.resultado].toLowerCase() : "") },
  {
    title: "Placar",
    align: "right",
    cell: (v) =>
      v.nominal && v.placar ? (
        <span className="whitespace-nowrap">
          {v.placar.sim ?? 0} <span className="muted text-xs">sim</span> · {v.placar.nao ?? 0} <span className="muted text-xs">não</span>
        </span>
      ) : (
        <span className="muted">—</span>
      ),
    csv: (v) => (v.placar ? `${v.placar.sim ?? 0} sim / ${v.placar.nao ?? 0} não / ${v.placar.outros ?? 0} outros` : ""),
  },
];

export default function VotingEvents({ loaderData }: Route.ComponentProps) {
  const { page: page, years: years, lastVotingEvent: lastVotingEvent } = loaderData;
  const { comissoes: committees } = useReferences();
  const [search] = useSearchParams();
  const linkWith = useLinkWithParameters();
  const bodyOptions = [{ value: "PLEN", text: "PLEN — Plenário" }, ...committees.map((c) => ({ value: c.sigla ?? c.id, text: `${c.sigla} — ${c.nome}` }))];
  const filters: FilterDefinition[] = [
    { param: "busca", label: "Texto" },
    { param: "dataInicio", label: "De", text: data },
    { param: "dataFim", label: "Até", text: data },
    { param: "orgao", label: "Órgão" },
    { param: "resultado", label: "Resultado", text: (v) => labelOf(RESULT_OPTIONS, v) },
    { param: "nominal", label: "Tipo", text: () => "só nominais" },
    { param: "apertadas", label: "Margem", text: () => "só apertadas" },
    { param: "proposicao", label: "Proposição" },
  ];
  const withoutPeriod = !search.get("dataInicio") && !search.get("dataFim");

  return (
    <>
      <PageMeta title="Votações" feed={{ path: "/feeds/votacoes.xml", title: "Votações do Plenário" }} />
      <PageTitle
        title="Votações"
        description="Votações do Plenário e das comissões. As nominais registram o voto de cada deputado; as simbólicas, só o resultado."
        actions={
          <>
            <FollowButton kind="PLENARIO" description="Receber por e-mail as votações nominais novas do Plenário." />
            <FeedLink path="/feeds/votacoes.xml" description="As 50 votações mais recentes do Plenário." />
          </>
        }
      />

      <div className="mb-3 flex flex-wrap items-center gap-2 text-sm">
        <span className="muted">Período:</span>
        <Link to={linkWith({ dataInicio: null, dataFim: null })} className={withoutPeriod ? "chip border-accent-400" : "chip"}>
          Mais recentes
        </Link>
        {years.map((a) => {
          const active = search.get("dataInicio") === `${a}-01-01` && search.get("dataFim") === `${a}-12-31`;
          return (
            <Link key={a} to={linkWith({ dataInicio: `${a}-01-01`, dataFim: `${a}-12-31` })} className={active ? "chip border-accent-400" : "chip"}>
              {a}
            </Link>
          );
        })}
      </div>

      {withoutPeriod && (
        <p className="muted mb-3 text-xs">
          Sem período escolhido: os 90 dias até a votação mais recente da base
          {lastVotingEvent ? ` (${data(lastVotingEvent)})` : ""}; com texto ou proposição, 1 ano.
        </p>
      )}

      <FilterBar filters={filters}>
        <TextField name="busca" label="Texto na descrição" placeholder="Ex.: reforma" className="sm:col-span-2" />
        <PeriodField names={["dataInicio", "dataFim"]} label="Período" empty="Mais recentes" />
        <SelectField name="orgao" label="Órgão" options={bodyOptions} />
        <SelectField name="resultado" label="Resultado" options={RESULT_OPTIONS} />
        <CheckboxField name="nominal" label="Só nominais" />
        <CheckboxField name="apertadas" label="Só apertadas (até 10%)" />
      </FilterBar>

      <ListingSection
        page={page}
        columns={columns}
        rowKey={(v) => v.id}
        caption="Votações"
        count={["votação", "votações"]}
        csv="votacoes"
        empty={withoutPeriod ? { suggestion: "Nos últimos 90 dias não houve votações com estes filtros. Escolha um ano acima." } : undefined}
      >
        <Caveat className="mt-3">“Apertadas” são votações nominais decididas por até 10% dos votos.</Caveat>
      </ListingSection>
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
