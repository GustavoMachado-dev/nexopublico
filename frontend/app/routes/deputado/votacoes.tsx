import { Link } from "react-router";
import type { Route } from "./+types/votacoes";
import { FilterBar, CheckboxField, SelectField, type FilterDefinition, yearOptions } from "~/components/filtros";
import { VoteMark } from "~/components/graficos";
import { ListingSection, type Column } from "~/components/tabela";
import { HowWeCalculate, Caveat, Badge, ResultBadge } from "~/components/ui";
import { RESULT_LABEL } from "~/lib/votacao";
import { listDeputyVotes } from "~/server/deputados.server";
import { availableYears } from "~/server/referencias.server";
import { withCache } from "~/lib/cache-cliente";
import { data } from "~/lib/formato";
import type { DeputyVote } from "~/types/deputados";
import { routeId } from "~/lib/url";
import { HowToCiteDeputy } from "~/components/deputado";
import { SOURCES } from "~/lib/citacao";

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
  return { votos: votes, anos: years };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("deputado/votacoes", args);

const columns: Column<DeputyVote>[] = [
  { titulo: "Data", celula: (v) => <span className="tabular-nums">{data(v.data)}</span>, csv: (v) => v.data },
  {
    titulo: "Votação",
    principal: true,
    celula: (v) => (
      <div className="max-w-xl">
        <Link to={`/votacoes/${v.votacaoId}`} className="link">
          {v.proposicao?.titulo ?? `Votação ${v.votacaoId}`}
        </Link>
        <span className="suave ml-2 text-xs">{v.orgao}</span>
        <p className="suave line-clamp-2 text-xs">{v.descricao}</p>
      </div>
    ),
    csv: (v) => v.proposicao?.titulo ?? v.votacaoId,
  },
  { titulo: "Descrição", celula: () => null, somenteCsv: true, csv: (v) => v.descricao },
  {
    titulo: "Voto",
    celula: (v) => (
      <div className="flex flex-col items-start gap-1">
        <VoteMark voto={v.voto} />
        {v.divergiuDoPartido && <Badge tom="aviso">divergiu do partido</Badge>}
      </div>
    ),
    csv: (v) => v.voto,
  },
  { titulo: "Partido orientou", celula: (v) => <VoteMark voto={v.orientacaoPartido} />, csv: (v) => v.orientacaoPartido },
  { titulo: "Governo orientou", celula: (v) => <VoteMark voto={v.orientacaoGoverno} />, csv: (v) => v.orientacaoGoverno },
  { titulo: "Divergiu do partido", celula: () => null, somenteCsv: true, csv: (v) => (v.divergiuDoPartido ? "sim" : "não") },
  { titulo: "Resultado", classe: "hidden lg:table-cell", celula: (v) => <ResultBadge resultado={v.resultado} />, csv: (v) => (v.resultado ? RESULT_LABEL[v.resultado].toLowerCase() : "") },
];

export default function DeputyVotes({ loaderData, params }: Route.ComponentProps) {
  const { votos: votes, anos: years } = loaderData;
  const filters: FilterDefinition[] = [
    { param: "ano", rotulo: "Ano" },
    { param: "divergencias", rotulo: "Votos", texto: () => "só onde divergiu do partido" },
  ];

  return (
    <>
      <ListingSection
        titulo="Votos nas votações nominais"
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            O voto do deputado ao lado das orientações do partido e do Governo.
            <HowWeCalculate metrica="fidelidadePartidaria" />
          </span>
        }
        pagina={votes}
        colunas={columns}
        chave={(v) => v.votacaoId}
        destacar={(v) => v.divergiuDoPartido}
        legenda="Votos do deputado"
        contagem={["voto", "votos"]}
        csv={`votos-${params.id}`}
        vazio={{ titulo: "Nenhum voto para estes filtros" }}
        acima={
          <FilterBar filtros={filters} manter={["legislatura"]}>
            <SelectField nome="ano" rotulo="Ano" todos="Toda a legislatura" opcoes={yearOptions(years)} />
            <CheckboxField nome="divergencias" rotulo="Só onde divergiu do partido" />
          </FilterBar>
        }
      >
        <Caveat className="mt-3">
          Orientações de partido e do Governo só existem no Plenário. Votações simbólicas não têm voto individual e não
          aparecem aqui.
        </Caveat>
      </ListingSection>
      <HowToCiteDeputy assunto="votos em votações nominais" recursos={SOURCES.votacoes} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
