import { Link } from "react-router";
import type { Route } from "./+types/votacoes";
import { BarraFiltros, CampoMarcar, CampoSelecao, type DefinicaoFiltro, opcoesAnos } from "~/components/filtros";
import { MarcaVoto } from "~/components/graficos";
import { SecaoListagem, type Coluna } from "~/components/tabela";
import { ComoCalculamos, Ressalva, Selo, SeloResultado } from "~/components/ui";
import { ROTULO_RESULTADO } from "~/lib/votacao";
import { listarVotosDeputado } from "~/server/deputados.server";
import { anosDisponiveis } from "~/server/referencias.server";
import { comCache } from "~/lib/cache-cliente";
import { data } from "~/lib/formato";
import type { VotoDeputado } from "~/types/deputados";
import { idDaRota } from "~/lib/url";
import { ComoCitarDeputado } from "~/components/deputado";
import { FONTES } from "~/lib/citacao";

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
    anosDisponiveis("votacoes"),
  ]);
  return { votos, anos };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("deputado/votacoes", args);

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
  { titulo: "Resultado", classe: "hidden lg:table-cell", celula: (v) => <SeloResultado resultado={v.resultado} />, csv: (v) => (v.resultado ? ROTULO_RESULTADO[v.resultado].toLowerCase() : "") },
];

export default function VotosDoDeputado({ loaderData, params }: Route.ComponentProps) {
  const { votos, anos } = loaderData;
  const filtros: DefinicaoFiltro[] = [
    { param: "ano", rotulo: "Ano" },
    { param: "divergencias", rotulo: "Votos", texto: () => "só onde divergiu do partido" },
  ];

  return (
    <>
      <SecaoListagem
        titulo="Votos nas votações nominais"
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            O voto do deputado ao lado das orientações do partido e do Governo.
            <ComoCalculamos metrica="fidelidadePartidaria" />
          </span>
        }
        pagina={votos}
        colunas={colunas}
        chave={(v) => v.votacaoId}
        destacar={(v) => v.divergiuDoPartido}
        legenda="Votos do deputado"
        contagem={["voto", "votos"]}
        csv={`votos-${params.id}`}
        vazio={{ titulo: "Nenhum voto para estes filtros" }}
        acima={
          <BarraFiltros filtros={filtros} manter={["legislatura"]}>
            <CampoSelecao nome="ano" rotulo="Ano" todos="Toda a legislatura" opcoes={opcoesAnos(anos)} />
            <CampoMarcar nome="divergencias" rotulo="Só onde divergiu do partido" />
          </BarraFiltros>
        }
      >
        <Ressalva className="mt-3">
          Orientações de partido e do Governo só existem no Plenário. Votações simbólicas não têm voto individual e não
          aparecem aqui.
        </Ressalva>
      </SecaoListagem>
      <ComoCitarDeputado assunto="votos em votações nominais" recursos={FONTES.votacoes} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
