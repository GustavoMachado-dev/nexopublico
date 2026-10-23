import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/votacoes";
import { BarraFiltros, CampoMarcar, CampoPeriodo, CampoSelecao, CampoTexto, rotuloDe, type DefinicaoFiltro } from "~/components/filtros";
import { SecaoListagem, type Coluna } from "~/components/tabela";
import { Ressalva, Selo, SeloResultado, TituloPagina } from "~/components/ui";
import { PARAMETRO_RESULTADO, ROTULO_RESULTADO } from "~/lib/votacao";
import { BotaoSeguir } from "~/components/conta";
import { listarVotacoes } from "~/server/votacoes.server";
import { anosDisponiveis, situacaoDados } from "~/server/referencias.server";
import { comCache } from "~/lib/cache-cliente";
import { data } from "~/lib/formato";
import { useLinkComParametros } from "~/lib/use-parametros";
import type { Votacao } from "~/types/votacoes";
import { selecionar } from "~/lib/url";
import { useReferencias } from "~/lib/use-referencias";
import { LinkFeed, MetaPagina } from "~/components/compartilhamento";

const OPCOES_RESULTADO = (Object.keys(ROTULO_RESULTADO) as (keyof typeof ROTULO_RESULTADO)[]).map((r) => ({
  valor: PARAMETRO_RESULTADO[r],
  texto: ROTULO_RESULTADO[r],
}));

const PARAMETROS = ["dataInicio", "dataFim", "orgao", "resultado", "nominal", "apertadas", "busca", "proposicao", "pagina"] as const;

export async function loader({ request }: Route.LoaderArgs) {
  const parametros = selecionar(new URL(request.url).searchParams, PARAMETROS);
  parametros.set("itens", "30");
  const [pagina, anos, situacao] = await Promise.all([
    listarVotacoes(request, parametros),
    anosDisponiveis("votacoes"),
    situacaoDados().catch(() => null),
  ]);
  return { pagina, anos, ultimaVotacao: situacao?.datas.ultimaVotacao ?? null };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("votacoes", args);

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
  { titulo: "Resultado", celula: (v) => <SeloResultado resultado={v.resultado} />, csv: (v) => (v.resultado ? ROTULO_RESULTADO[v.resultado].toLowerCase() : "") },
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
  const { pagina, anos, ultimaVotacao } = loaderData;
  const { comissoes } = useReferencias();
  const [busca] = useSearchParams();
  const linkCom = useLinkComParametros();
  const opcoesOrgao = [{ valor: "PLEN", texto: "PLEN — Plenário" }, ...comissoes.map((c) => ({ valor: c.sigla ?? c.id, texto: `${c.sigla} — ${c.nome}` }))];
  const filtros: DefinicaoFiltro[] = [
    { param: "busca", rotulo: "Texto" },
    { param: "dataInicio", rotulo: "De", texto: data },
    { param: "dataFim", rotulo: "Até", texto: data },
    { param: "orgao", rotulo: "Órgão" },
    { param: "resultado", rotulo: "Resultado", texto: (v) => rotuloDe(OPCOES_RESULTADO, v) },
    { param: "nominal", rotulo: "Tipo", texto: () => "só nominais" },
    { param: "apertadas", rotulo: "Margem", texto: () => "só apertadas" },
    { param: "proposicao", rotulo: "Proposição" },
  ];
  const semPeriodo = !busca.get("dataInicio") && !busca.get("dataFim");

  return (
    <>
      <MetaPagina titulo="Votações" feed={{ caminho: "/feeds/votacoes.xml", titulo: "Votações do Plenário" }} />
      <TituloPagina
        titulo="Votações"
        descricao="Votações do Plenário e das comissões. As nominais registram o voto de cada deputado; as simbólicas, só o resultado."
        acoes={
          <>
            <BotaoSeguir tipo="PLENARIO" descricao="Receber por e-mail as votações nominais novas do Plenário." />
            <LinkFeed caminho="/feeds/votacoes.xml" descricao="As 50 votações mais recentes do Plenário." />
          </>
        }
      />

      <div className="mb-3 flex flex-wrap items-center gap-2 text-sm">
        <span className="suave">Período:</span>
        <Link to={linkCom({ dataInicio: null, dataFim: null })} className={semPeriodo ? "chip border-destaque-400" : "chip"}>
          Mais recentes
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

      {semPeriodo && (
        <p className="suave mb-3 text-xs">
          Sem período escolhido: os 90 dias até a votação mais recente da base
          {ultimaVotacao ? ` (${data(ultimaVotacao)})` : ""}; com texto ou proposição, 1 ano.
        </p>
      )}

      <BarraFiltros filtros={filtros}>
        <CampoTexto nome="busca" rotulo="Texto na descrição" placeholder="Ex.: reforma" className="sm:col-span-2" />
        <CampoPeriodo nomes={["dataInicio", "dataFim"]} rotulo="Período" vazio="Mais recentes" />
        <CampoSelecao nome="orgao" rotulo="Órgão" opcoes={opcoesOrgao} />
        <CampoSelecao nome="resultado" rotulo="Resultado" opcoes={OPCOES_RESULTADO} />
        <CampoMarcar nome="nominal" rotulo="Só nominais" />
        <CampoMarcar nome="apertadas" rotulo="Só apertadas (até 10%)" />
      </BarraFiltros>

      <SecaoListagem
        pagina={pagina}
        colunas={colunas}
        chave={(v) => v.id}
        legenda="Votações"
        contagem={["votação", "votações"]}
        csv="votacoes"
        vazio={semPeriodo ? { sugestao: "Nos últimos 90 dias não houve votações com estes filtros. Escolha um ano acima." } : undefined}
      >
        <Ressalva className="mt-3">“Apertadas” são votações nominais decididas por até 10% dos votos.</Ressalva>
      </SecaoListagem>
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
