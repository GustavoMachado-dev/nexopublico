import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/votacoes";
import { ErroRota, Vazio } from "~/components/estados";
import { BarraFiltros, CampoMarcar, CampoSelecao, CampoTexto, filtrosAtivos } from "~/components/filtros";
import { Contagem, ExportarCsv, Paginacao, Tabela, type Coluna } from "~/components/tabela";
import { CopiarLink, Ressalva, Secao, Selo, SeloResultado, TituloPagina } from "~/components/ui";
import { listarVotacoes } from "~/server/votacoes.server";
import { anosDisponiveis, referencias } from "~/server/referencias.server";
import { data } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import { useLinkComParametros } from "~/lib/use-parametros";
import type { Votacao } from "~/types/votacoes";
import { selecionar } from "~/lib/url";

const PARAMETROS = ["dataInicio", "dataFim", "orgao", "resultado", "nominal", "apertadas", "busca", "proposicao", "pagina"] as const;

export async function loader({ request }: Route.LoaderArgs) {
  const parametros = selecionar(new URL(request.url).searchParams, PARAMETROS);
  parametros.set("itens", "30");
  const [pagina, anos, refs] = await Promise.all([
    listarVotacoes(request, parametros),
    anosDisponiveis(request, "votacoes"),
    referencias(request),
  ]);
  return { pagina, anos, comissoes: refs.comissoes };
}

export const shouldRevalidate = seUrlMudou;

const colunas: Coluna<Votacao>[] = [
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
            <Selo>simbólica</Selo>
          </span>
        )}
        <p className="suave line-clamp-2 text-xs">{v.descricao}</p>
      </div>
    ),
    csv: (v) => v.proposicao?.titulo,
  },
  { titulo: "Descrição", celula: () => null, somenteCsv: true, csv: (v) => v.descricao },
  { titulo: "Resultado", celula: (v) => <SeloResultado aprovada={v.aprovada} />, csv: (v) => (v.aprovada == null ? "" : v.aprovada ? "aprovada" : "rejeitada") },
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

export default function Votacoes({ loaderData }: Route.ComponentProps) {
  const { pagina, anos, comissoes } = loaderData;
  const [busca] = useSearchParams();
  const linkCom = useLinkComParametros();
  const opcoesOrgao = [{ valor: "PLEN", texto: "PLEN — Plenário" }, ...comissoes.map((c) => ({ valor: c.sigla ?? c.id, texto: `${c.sigla} — ${c.nome}` }))];
  const ativos = filtrosAtivos(busca, [
    { param: "busca", rotulo: "Texto" },
    { param: "dataInicio", rotulo: "De", texto: data },
    { param: "dataFim", rotulo: "Até", texto: data },
    { param: "orgao", rotulo: "Órgão" },
    { param: "resultado", rotulo: "Resultado" },
    { param: "nominal", rotulo: "Tipo", texto: () => "só nominais" },
    { param: "apertadas", rotulo: "Margem", texto: () => "só apertadas" },
    { param: "proposicao", rotulo: "Proposição" },
  ]);
  const semPeriodo = !busca.get("dataInicio") && !busca.get("dataFim");

  return (
    <>
      <title>Votações — NexoPúblico</title>
      <TituloPagina
        titulo="Votações"
        descricao="Votações do Plenário e das comissões. As nominais registram o voto de cada deputado; as simbólicas, só o resultado."
        acoes={<CopiarLink />}
      />

      <div className="mb-3 flex flex-wrap items-center gap-2 text-sm">
        <span className="suave">Período:</span>
        <Link to={linkCom({ dataInicio: null, dataFim: null })} className={semPeriodo ? "chip border-destaque-400" : "chip"}>
          Últimos 90 dias
        </Link>
        {anos.map((a) => {
          const ativo = busca.get("dataInicio") === `${a}-01-01` && busca.get("dataFim") === `${a}-12-31`;
          return (
            <Link key={a} to={linkCom({ dataInicio: `${a}-01-01`, dataFim: `${a}-12-31` })} className={ativo ? "chip border-destaque-400" : "chip"}>
              {a}
            </Link>
          );
        })}
      </div>

      <BarraFiltros ativos={ativos}>
        <CampoTexto nome="busca" rotulo="Texto na descrição" valor={busca.get("busca")} placeholder="Ex.: reforma" className="sm:col-span-2" />
        <CampoTexto nome="dataInicio" rotulo="De" tipo="date" valor={busca.get("dataInicio")} />
        <CampoTexto nome="dataFim" rotulo="Até" tipo="date" valor={busca.get("dataFim")} />
        <CampoSelecao nome="orgao" rotulo="Órgão" valor={busca.get("orgao")} opcoes={opcoesOrgao} />
        <CampoSelecao
          nome="resultado"
          rotulo="Resultado"
          valor={busca.get("resultado")}
          opcoes={[
            { valor: "aprovada", texto: "Aprovada" },
            { valor: "rejeitada", texto: "Rejeitada" },
          ]}
        />
        <CampoMarcar nome="nominal" rotulo="Só nominais" marcado={busca.get("nominal") === "true"} />
        <CampoMarcar nome="apertadas" rotulo="Só apertadas (até 10%)" marcado={busca.get("apertadas") === "true"} />
      </BarraFiltros>

      <Secao
        titulo={<Contagem total={pagina.total} singular="votação" plural="votações" />}
        acoes={<ExportarCsv itens={pagina.itens} colunas={colunas} arquivo="votacoes" />}
      >
        {pagina.itens.length === 0 ? (
          <Vazio sugestao={semPeriodo ? "Nos últimos 90 dias não houve votações com estes filtros. Escolha um ano acima." : undefined} />
        ) : (
          <Tabela itens={pagina.itens} colunas={colunas} chave={(v) => v.id} legenda="Votações" />
        )}
        <Paginacao pagina={pagina} />
        <Ressalva className="mt-3">O intervalo máximo de uma busca é de um ano. “Apertadas” são votações nominais decididas por até 10% dos votos.</Ressalva>
      </Secao>
    </>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
