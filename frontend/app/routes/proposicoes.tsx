import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/proposicoes";
import { BarraFiltros, CampoPeriodo, CampoSelecao, CampoTexto, opcoesSiglas, rotuloDe, type DefinicaoFiltro } from "~/components/filtros";
import { SecaoListagem, type Coluna } from "~/components/tabela";
import { ComoCalculamos, Selo, TituloPagina } from "~/components/ui";
import { BotaoSeguir } from "~/components/conta";
import { listarProposicoes } from "~/server/proposicoes.server";
import { comCache } from "~/lib/cache-cliente";
import { data, numero } from "~/lib/formato";
import type { Proposicao } from "~/types/proposicoes";
import { selecionar } from "~/lib/url";
import { useReferencias } from "~/lib/use-referencias";
import { LinkFeed, MetaPagina } from "~/components/compartilhamento";

const PARAMETROS = [
  "q",
  "tipo",
  "ano",
  "numero",
  "autor",
  "partidoAutor",
  "tema",
  "situacao",
  "orgao",
  "paradaHaDias",
  "apresentacaoInicio",
  "apresentacaoFim",
  "ordenarPor",
  "pagina",
] as const;

const TIPOS = [
  { valor: "PL", texto: "PL — Projeto de Lei" },
  { valor: "PLP", texto: "PLP — Lei Complementar" },
  { valor: "PEC", texto: "PEC — Emenda à Constituição" },
  { valor: "MPV", texto: "MPV — Medida Provisória" },
  { valor: "PDL", texto: "PDL — Decreto Legislativo" },
  { valor: "PRC", texto: "PRC — Resolução" },
  { valor: "REQ", texto: "REQ — Requerimento" },
  { valor: "RIC", texto: "RIC — Requerimento de Informação" },
  { valor: "INC", texto: "INC — Indicação" },
];

export async function loader({ request }: Route.LoaderArgs) {
  const parametros = selecionar(new URL(request.url).searchParams, PARAMETROS);
  parametros.set("itens", "25");
  return { pagina: await listarProposicoes(request, parametros) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("proposicoes", args);

const colunas: Coluna<Proposicao>[] = [
  {
    titulo: "Proposição",
    principal: true,
    celula: (p) => (
      <div className="max-w-2xl">
        <Link to={`/proposicoes/${p.id}`} className="link">
          {p.titulo}
        </Link>
        {p.primeiroAutor && <span className="suave ml-2 text-xs">{p.primeiroAutor}</span>}
        {p.ementa && <p className="suave line-clamp-2 text-xs">{p.ementa}</p>}
      </div>
    ),
    csv: (p) => p.titulo,
  },
  { titulo: "Ementa", celula: () => null, somenteCsv: true, csv: (p) => p.ementa },
  { titulo: "Autor", celula: () => null, somenteCsv: true, csv: (p) => p.primeiroAutor },
  { titulo: "Apresentação", celula: (p) => <span className="tabular-nums">{data(p.apresentacao)}</span>, csv: (p) => p.apresentacao?.slice(0, 10) },
  {
    titulo: "Situação",
    classe: "hidden lg:table-cell",
    celula: (p) => (
      <div className="max-w-56">
        <div>{p.situacao ?? "—"}</div>
        {p.orgaoAtual && <div className="suave text-xs">{p.orgaoAtual}</div>}
      </div>
    ),
    csv: (p) => p.situacao,
  },
  { titulo: "Órgão atual", celula: () => null, somenteCsv: true, csv: (p) => p.orgaoAtual },
  {
    titulo: "Parada há",
    alinhar: "direita",
    celula: (p) =>
      p.diasSemMovimentacao == null ? (
        "—"
      ) : (
        <span className={p.diasSemMovimentacao > 365 ? "font-medium" : ""}>{numero(p.diasSemMovimentacao)} dias</span>
      ),
    csv: (p) => p.diasSemMovimentacao,
  },
];

export default function Proposicoes({ loaderData }: Route.ComponentProps) {
  const { pagina } = loaderData;
  const refs = useReferencias();
  const [busca] = useSearchParams();
  const opcoesTema = refs.temas.map((t) => ({ valor: t.id, texto: t.nome }));
  const opcoesSituacao = refs.situacoesProposicao.filter((s) => !s.nome.startsWith("<")).map((s) => ({ valor: s.id, texto: s.nome }));
  const opcoesOrgao = refs.comissoes.map((c) => ({ valor: c.id, texto: `${c.sigla} — ${c.nome}` }));
  const filtros: DefinicaoFiltro[] = [
    { param: "q", rotulo: "Texto" },
    { param: "tipo", rotulo: "Tipo" },
    { param: "ano", rotulo: "Ano" },
    { param: "numero", rotulo: "Número" },
    { param: "autor", rotulo: "Autor (id)" },
    { param: "partidoAutor", rotulo: "Partido do autor" },
    { param: "tema", rotulo: "Tema", texto: (v) => rotuloDe(opcoesTema, v) },
    { param: "situacao", rotulo: "Situação", texto: (v) => rotuloDe(opcoesSituacao, v) },
    { param: "orgao", rotulo: "Órgão", texto: (v) => rotuloDe(opcoesOrgao, v).split(" — ")[0] },
    { param: "paradaHaDias", rotulo: "Parada há", texto: (v) => `${v}+ dias` },
    { param: "apresentacaoInicio", rotulo: "Apresentada de", texto: data },
    { param: "apresentacaoFim", rotulo: "Apresentada até", texto: data },
  ];
  const tema = busca.get("tema");
  const feedTema = tema && /^\d{1,6}$/.test(tema) ? `/feeds/temas/${tema}.xml` : null;
  const ordenarPor = busca.get("ordenarPor") ?? (busca.get("q") ? "relevancia" : "apresentacao");

  return (
    <>
      <MetaPagina titulo="Proposições" feed={feedTema ? { caminho: feedTema, titulo: "Proposições deste tema" } : undefined} />
      <TituloPagina
        titulo="Proposições"
        descricao="Projetos de lei, emendas à Constituição, medidas provisórias e demais proposições. Sem tipo escolhido, aparecem só as que podem virar lei."
        acoes={
          feedTema ? (
            <>
              <BotaoSeguir tipo="TEMA" alvo={tema!} descricao={`Receber por e-mail as proposições novas sobre ${rotuloDe(opcoesTema, tema!)}.`} />
              <LinkFeed caminho={feedTema} descricao="As 50 proposições mais recentes deste tema." />
            </>
          ) : undefined
        }
      />

      <BarraFiltros filtros={filtros} manter={[]}>
        <CampoTexto
          nome="q"
          rotulo="Busca na ementa"
          placeholder={'Ex.: "saúde mental" -escola'}
          maxLength={200}
          className="sm:col-span-2 md:col-span-3 lg:col-span-2 xl:col-span-3"
        />
        <CampoSelecao nome="tipo" rotulo="Tipo" todos="Podem virar lei" opcoes={TIPOS} />
        <CampoTexto nome="ano" rotulo="Ano" tipo="number" placeholder="Ex.: 2024" />
        <CampoTexto nome="numero" rotulo="Número" tipo="number" />
        <CampoSelecao nome="tema" rotulo="Tema" opcoes={opcoesTema} />
        <CampoSelecao nome="partidoAutor" rotulo="Partido do autor" opcoes={opcoesSiglas(refs.partidos)} />
        <CampoSelecao nome="situacao" rotulo="Situação" todos="Todas" opcoes={opcoesSituacao} />
        <CampoSelecao nome="orgao" rotulo="Está no órgão" opcoes={opcoesOrgao} />
        <CampoTexto nome="paradaHaDias" rotulo="Parada há mais de (dias)" tipo="number" />
        <CampoPeriodo nomes={["apresentacaoInicio", "apresentacaoFim"]} rotulo="Apresentada em" rotulosNativos={["Apresentada de", "até"]} />
        <CampoSelecao
          nome="ordenarPor"
          rotulo="Ordenar por"
          valor={ordenarPor}
          todos={null}
          opcoes={[
            ...(busca.get("q") ? [{ valor: "relevancia", texto: "Relevância" }] : []),
            { valor: "apresentacao", texto: "Mais recentes" },
            { valor: "ultimaTramitacao", texto: "Última movimentação" },
          ]}
        />
        {busca.get("autor") && <input type="hidden" name="autor" value={busca.get("autor")!} />}
      </BarraFiltros>

      <SecaoListagem
        pagina={pagina}
        colunas={colunas}
        chave={(p) => p.id}
        legenda="Proposições"
        contagem={["proposição", "proposições"]}
        csv="proposicoes"
        acoes={
          <span className="suave inline-flex items-center gap-1 text-xs">
            Tempo parado <ComoCalculamos metrica="tramitacao" />
          </span>
        }
        acima={
          busca.get("q") && (
            <p className="suave mb-3 text-xs">
              Dica: use aspas para frases exatas (<Selo>"reforma tributária"</Selo>) e hífen para excluir palavras (<Selo>-emenda</Selo>).
            </p>
          )
        }
      />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
