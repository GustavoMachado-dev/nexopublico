import { Link, useRouteLoaderData } from "react-router";
import type { loader as deputadoLoader } from "./layout";
import type { Route } from "./+types/proposicoes";
import { FilterBar, CheckboxField, SelectField, type FilterDefinition } from "~/components/filtros";
import { ListingSection, type Column } from "~/components/tabela";
import { MetricCard, Badge } from "~/components/ui";
import { listDeputyProposals } from "~/server/deputados.server";
import { withCache } from "~/lib/cache-cliente";
import { data, number, percentage } from "~/lib/formato";
import type { Authorship } from "~/types/deputados";
import { routeId } from "~/lib/url";
import { SOURCES } from "~/lib/citacao";
import { HowToCiteDeputy } from "~/components/deputado";

/** A deputy's most common authored proposal types (the full type list has over a hundred acronyms). */
const KINDS = [
  { valor: "PL", texto: "PL — Projeto de Lei" },
  { valor: "PLP", texto: "PLP — Projeto de Lei Complementar" },
  { valor: "PEC", texto: "PEC — Proposta de Emenda à Constituição" },
  { valor: "PDL", texto: "PDL — Projeto de Decreto Legislativo" },
  { valor: "PRC", texto: "PRC — Projeto de Resolução" },
  { valor: "REQ", texto: "REQ — Requerimento" },
  { valor: "RIC", texto: "RIC — Requerimento de Informação" },
  { valor: "INC", texto: "INC — Indicação" },
  { valor: "EMC", texto: "EMC — Emenda na Comissão" },
  { valor: "PRL", texto: "PRL — Parecer do Relator" },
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
  return { autorias: authorships };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("deputado/proposicoes", args);

const columns: Column<Authorship>[] = [
  {
    titulo: "Proposição",
    principal: true,
    celula: (a) => (
      <div className="max-w-2xl">
        <Link to={`/proposicoes/${a.proposicaoId}`} className="link">
          {a.titulo}
        </Link>
        {a.ordemAssinatura === 1 && a.proponente && (
          <span className="ml-2">
            <Badge>primeiro autor</Badge>
          </span>
        )}
        {a.ementa && <p className="suave line-clamp-2 text-xs">{a.ementa}</p>}
      </div>
    ),
    csv: (a) => a.titulo,
  },
  { titulo: "Ementa", celula: () => null, somenteCsv: true, csv: (a) => a.ementa },
  { titulo: "Apresentação", celula: (a) => <span className="tabular-nums">{data(a.apresentacao)}</span>, csv: (a) => a.apresentacao?.slice(0, 10) },
  { titulo: "Situação", celula: (a) => a.situacao ?? "—", classe: "hidden lg:table-cell", csv: (a) => a.situacao },
  { titulo: "Autoria", celula: (a) => (a.proponente ? "Proponente" : "Coautor"), csv: (a) => (a.proponente ? "proponente" : "coautor") },
];

export default function DeputyProposals({ loaderData, params }: Route.ComponentProps) {
  const { autorias: authorships } = loaderData;
  const profile = useRouteLoaderData<typeof deputadoLoader>("routes/deputado/layout")?.perfil;
  const m = profile?.metricas;
  const filters: FilterDefinition[] = [
    { param: "tipo", rotulo: "Tipo" },
    { param: "proponente", rotulo: "Autoria", texto: () => "só como proponente" },
  ];

  return (
    <div className="space-y-6">
      {m && (
        <div className="grade-12">
          <MetricCard
            className="s3"
            rotulo="Podem virar lei"
            valor={number(m.proposicoesApresentadas)}
            detalhe="PL, PLP, PEC, MPV e PDL como proponente"
            metrica="proposicoesApresentadas"
            periodo={`${profile.legislatura}ª legislatura`}
          />
          <MetricCard className="s3" rotulo="Viraram lei" valor={number(m.proposicoesTransformadas)} metrica="transformacaoLei" />
          <MetricCard
            className="s6"
            rotulo="Taxa de transformação em lei"
            valor={m.proposicoesApresentadas > 0 ? percentage((m.proposicoesTransformadas / m.proposicoesApresentadas) * 100) : "—"}
            metrica="transformacaoLei"
          />
        </div>
      )}

      <ListingSection
        titulo="Autoria"
        descricao="Tudo o que o deputado assinou, incluindo requerimentos, emendas e pareceres."
        pagina={authorships}
        colunas={columns}
        chave={(a) => a.proposicaoId}
        legenda="Proposições do deputado"
        contagem={["proposição", "proposições"]}
        csv={`proposicoes-${params.id}`}
        vazio={{ titulo: "Nenhuma proposição para estes filtros" }}
        acima={
          <FilterBar filtros={filters} manter={["legislatura"]}>
            <SelectField nome="tipo" rotulo="Tipo" opcoes={KINDS} />
            <CheckboxField nome="proponente" rotulo="Só como proponente" />
          </FilterBar>
        }
      />
      <HowToCiteDeputy assunto="proposições de autoria" recursos={SOURCES.proposicoes} anos={null} />
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
