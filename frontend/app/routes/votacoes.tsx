import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/votacoes";
import { FilterBar, CheckboxField, PeriodField, SelectField, TextField, labelOf, type FilterDefinition } from "~/components/filtros";
import { ListingSection, type Column } from "~/components/tabela";
import { Caveat, Badge, ResultBadge, PageTitle } from "~/components/ui";
import { RESULT_PARAMETER, RESULT_LABEL } from "~/lib/votacao";
import { FollowButton } from "~/components/conta";
import { listVotingEvents } from "~/server/votacoes.server";
import { availableYears, dataStatus } from "~/server/referencias.server";
import { withCache } from "~/lib/cache-cliente";
import { data } from "~/lib/formato";
import { useLinkWithParameters } from "~/lib/use-parametros";
import type { VotingEvent } from "~/types/votacoes";
import { select } from "~/lib/url";
import { useReferences } from "~/lib/use-referencias";
import { FeedLink, PageMeta } from "~/components/compartilhamento";

const RESULT_OPTIONS = (Object.keys(RESULT_LABEL) as (keyof typeof RESULT_LABEL)[]).map((r) => ({
  valor: RESULT_PARAMETER[r],
  texto: RESULT_LABEL[r],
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
  return { pagina: page, anos: years, ultimaVotacao: situation?.datas.ultimaVotacao ?? null };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("votacoes", args);

const columns: Column<VotingEvent>[] = [
  { titulo: "Data", celula: (v) => <span className="tabular-nums">{data(v.data)}</span>, csv: (v) => v.data },
  { titulo: "Órgão", celula: (v) => v.orgao, csv: (v) => v.orgao },
  {
    titulo: "Votação",
    principal: true,
    celula: (v) => (
      <div className="max-w-2xl">
        <Link to={`/votacoes/${v.id}`} className="link">
          {v.proposicao?.titulo ?? `Votação ${v.id}`}
        </Link>
        {!v.nominal && (
          <span className="ml-2">
            <Badge>simbólica</Badge>
          </span>
        )}
        <p className="suave line-clamp-2 text-xs">{v.descricao}</p>
      </div>
    ),
    csv: (v) => v.proposicao?.titulo,
  },
  { titulo: "Descrição", celula: () => null, somenteCsv: true, csv: (v) => v.descricao },
  { titulo: "Resultado", celula: (v) => <ResultBadge resultado={v.resultado} />, csv: (v) => (v.resultado ? RESULT_LABEL[v.resultado].toLowerCase() : "") },
  {
    titulo: "Placar",
    alinhar: "direita",
    celula: (v) =>
      v.nominal && v.placar ? (
        <span className="whitespace-nowrap">
          {v.placar.sim ?? 0} <span className="suave text-xs">sim</span> · {v.placar.nao ?? 0} <span className="suave text-xs">não</span>
        </span>
      ) : (
        <span className="suave">—</span>
      ),
    csv: (v) => (v.placar ? `${v.placar.sim ?? 0} sim / ${v.placar.nao ?? 0} não / ${v.placar.outros ?? 0} outros` : ""),
  },
];

export default function VotingEvents({ loaderData }: Route.ComponentProps) {
  const { pagina: page, anos: years, ultimaVotacao: lastVotingEvent } = loaderData;
  const { comissoes: committees } = useReferences();
  const [search] = useSearchParams();
  const linkWith = useLinkWithParameters();
  const bodyOptions = [{ valor: "PLEN", texto: "PLEN — Plenário" }, ...committees.map((c) => ({ valor: c.sigla ?? c.id, texto: `${c.sigla} — ${c.nome}` }))];
  const filters: FilterDefinition[] = [
    { param: "busca", rotulo: "Texto" },
    { param: "dataInicio", rotulo: "De", texto: data },
    { param: "dataFim", rotulo: "Até", texto: data },
    { param: "orgao", rotulo: "Órgão" },
    { param: "resultado", rotulo: "Resultado", texto: (v) => labelOf(RESULT_OPTIONS, v) },
    { param: "nominal", rotulo: "Tipo", texto: () => "só nominais" },
    { param: "apertadas", rotulo: "Margem", texto: () => "só apertadas" },
    { param: "proposicao", rotulo: "Proposição" },
  ];
  const withoutPeriod = !search.get("dataInicio") && !search.get("dataFim");

  return (
    <>
      <PageMeta titulo="Votações" feed={{ caminho: "/feeds/votacoes.xml", titulo: "Votações do Plenário" }} />
      <PageTitle
        titulo="Votações"
        descricao="Votações do Plenário e das comissões. As nominais registram o voto de cada deputado; as simbólicas, só o resultado."
        acoes={
          <>
            <FollowButton tipo="PLENARIO" descricao="Receber por e-mail as votações nominais novas do Plenário." />
            <FeedLink caminho="/feeds/votacoes.xml" descricao="As 50 votações mais recentes do Plenário." />
          </>
        }
      />

      <div className="mb-3 flex flex-wrap items-center gap-2 text-sm">
        <span className="suave">Período:</span>
        <Link to={linkWith({ dataInicio: null, dataFim: null })} className={withoutPeriod ? "chip border-destaque-400" : "chip"}>
          Mais recentes
        </Link>
        {years.map((a) => {
          const active = search.get("dataInicio") === `${a}-01-01` && search.get("dataFim") === `${a}-12-31`;
          return (
            <Link key={a} to={linkWith({ dataInicio: `${a}-01-01`, dataFim: `${a}-12-31` })} className={active ? "chip border-destaque-400" : "chip"}>
              {a}
            </Link>
          );
        })}
      </div>

      {withoutPeriod && (
        <p className="suave mb-3 text-xs">
          Sem período escolhido: os 90 dias até a votação mais recente da base
          {lastVotingEvent ? ` (${data(lastVotingEvent)})` : ""}; com texto ou proposição, 1 ano.
        </p>
      )}

      <FilterBar filtros={filters}>
        <TextField nome="busca" rotulo="Texto na descrição" placeholder="Ex.: reforma" className="sm:col-span-2" />
        <PeriodField nomes={["dataInicio", "dataFim"]} rotulo="Período" vazio="Mais recentes" />
        <SelectField nome="orgao" rotulo="Órgão" opcoes={bodyOptions} />
        <SelectField nome="resultado" rotulo="Resultado" opcoes={RESULT_OPTIONS} />
        <CheckboxField nome="nominal" rotulo="Só nominais" />
        <CheckboxField nome="apertadas" rotulo="Só apertadas (até 10%)" />
      </FilterBar>

      <ListingSection
        pagina={page}
        colunas={columns}
        chave={(v) => v.id}
        legenda="Votações"
        contagem={["votação", "votações"]}
        csv="votacoes"
        vazio={withoutPeriod ? { sugestao: "Nos últimos 90 dias não houve votações com estes filtros. Escolha um ano acima." } : undefined}
      >
        <Caveat className="mt-3">“Apertadas” são votações nominais decididas por até 10% dos votos.</Caveat>
      </ListingSection>
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
