import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/deputado.votacoes";
import { ErroRota, Vazio } from "~/components/estados";
import { BarraFiltros, CampoMarcar, CampoSelecao, filtrosAtivos } from "~/components/filtros";
import { MarcaVoto } from "~/components/graficos";
import { Contagem, ExportarCsv, Paginacao, Tabela, type Coluna } from "~/components/tabela";
import { ComoCalculamos, Ressalva, Secao, Selo, SeloResultado } from "~/components/ui";
import { listarVotosDeputado } from "~/server/deputados.server";
import { anosDisponiveis } from "~/server/referencias.server";
import { data } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import type { VotoDeputado } from "~/types/deputados";
import { idDaRota } from "~/lib/url";

export async function loader({ request, params }: Route.LoaderArgs) {
  const id = idDaRota(params.id);
  const busca = new URL(request.url).searchParams;
  const [votos, anos] = await Promise.all([
    listarVotosDeputado(request, id, {
      ano: busca.get("ano"),
      divergencias: busca.get("divergencias"),
      pagina: busca.get("pagina"),
      itens: 25,
    }),
    anosDisponiveis(request, "votacoes"),
  ]);
  return { votos, anos };
}

export const shouldRevalidate = seUrlMudou;

const colunas: Coluna<VotoDeputado>[] = [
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
        <MarcaVoto voto={v.voto} />
        {v.divergiuDoPartido && <Selo tom="aviso">divergiu do partido</Selo>}
      </div>
    ),
    csv: (v) => v.voto,
  },
  { titulo: "Partido orientou", celula: (v) => <MarcaVoto voto={v.orientacaoPartido} />, csv: (v) => v.orientacaoPartido },
  { titulo: "Governo orientou", celula: (v) => <MarcaVoto voto={v.orientacaoGoverno} />, csv: (v) => v.orientacaoGoverno },
  { titulo: "Divergiu do partido", celula: () => null, somenteCsv: true, csv: (v) => (v.divergiuDoPartido ? "sim" : "não") },
  { titulo: "Resultado", classe: "hidden lg:table-cell", celula: (v) => <SeloResultado aprovada={v.aprovada} />, csv: (v) => (v.aprovada == null ? "" : v.aprovada ? "aprovada" : "rejeitada") },
];

export default function VotosDoDeputado({ loaderData, params }: Route.ComponentProps) {
  const { votos, anos } = loaderData;
  const [busca] = useSearchParams();
  const ativos = filtrosAtivos(busca, [
    { param: "ano", rotulo: "Ano" },
    { param: "divergencias", rotulo: "Votos", texto: () => "só onde divergiu do partido" },
  ]);

  return (
    <Secao
      titulo="Votos nas votações nominais"
      descricao={
        <span className="inline-flex flex-wrap items-center gap-1">
          O voto do deputado ao lado das orientações do partido e do Governo.
          <ComoCalculamos metrica="fidelidadePartidaria" />
        </span>
      }
      acoes={<ExportarCsv itens={votos.itens} colunas={colunas} arquivo={`votos-${params.id}`} />}
    >
      <BarraFiltros ativos={ativos} manter={["legislatura"]}>
        <CampoSelecao nome="ano" rotulo="Ano" valor={busca.get("ano")} todos="Toda a legislatura" opcoes={anos.map((a) => ({ valor: String(a), texto: String(a) }))} />
        <CampoMarcar nome="divergencias" rotulo="Só onde divergiu do partido" marcado={busca.get("divergencias") === "true"} />
      </BarraFiltros>

      <div className="mb-2">
        <Contagem total={votos.total} singular="voto" plural="votos" />
      </div>
      {votos.itens.length === 0 ? (
        <Vazio titulo="Nenhum voto para estes filtros" />
      ) : (
        <Tabela itens={votos.itens} colunas={colunas} chave={(v) => v.votacaoId} destacar={(v) => v.divergiuDoPartido} legenda="Votos do deputado" />
      )}
      <Paginacao pagina={votos} />
      <Ressalva className="mt-3">
        Orientações de partido e do Governo só existem no Plenário. Votações simbólicas não têm voto individual e não
        aparecem aqui.
      </Ressalva>
    </Secao>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
