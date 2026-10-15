import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/proposicoes";
import { ErroRota, Vazio } from "~/components/estados";
import { BarraFiltros, CampoSelecao, CampoTexto, filtrosAtivos, opcoesSiglas, rotuloDe } from "~/components/filtros";
import { Contagem, ExportarCsv, Paginacao, Tabela, type Coluna } from "~/components/tabela";
import { ComoCalculamos, CopiarLink, Secao, Selo, TituloPagina } from "~/components/ui";
import { referencias } from "~/server/referencias.server";
import { listarProposicoes } from "~/server/proposicoes.server";
import { data, numero } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import type { Proposicao } from "~/types/proposicoes";
import { selecionar } from "~/lib/url";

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
  const [pagina, refs] = await Promise.all([listarProposicoes(request, parametros), referencias(request)]);
  return { pagina, refs };
}

export const shouldRevalidate = seUrlMudou;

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
  const { pagina, refs } = loaderData;
  const [busca] = useSearchParams();
  const opcoesTema = refs.temas.map((t) => ({ valor: t.id, texto: t.nome }));
  const opcoesSituacao = refs.situacoesProposicao.filter((s) => !s.nome.startsWith("<")).map((s) => ({ valor: s.id, texto: s.nome }));
  const opcoesOrgao = refs.comissoes.map((c) => ({ valor: c.id, texto: `${c.sigla} — ${c.nome}` }));
  const ativos = filtrosAtivos(busca, [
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
  ]);
  const ordenarPor = busca.get("ordenarPor") ?? (busca.get("q") ? "relevancia" : "apresentacao");

  return (
    <>
      <title>Proposições — NexoPúblico</title>
      <TituloPagina
        titulo="Proposições"
        descricao="Projetos de lei, emendas à Constituição, medidas provisórias e demais proposições. Sem tipo escolhido, aparecem só as que podem virar lei."
        acoes={<CopiarLink />}
      />

      <BarraFiltros ativos={ativos} manter={[]}>
        <CampoTexto
          nome="q"
          rotulo="Busca na ementa"
          valor={busca.get("q")}
          placeholder={'Ex.: "saúde mental" -escola'}
          maxLength={200}
          className="sm:col-span-2 md:col-span-3 lg:col-span-2 xl:col-span-3"
        />
        <CampoSelecao nome="tipo" rotulo="Tipo" valor={busca.get("tipo")} todos="Podem virar lei" opcoes={TIPOS} />
        <CampoTexto nome="ano" rotulo="Ano" tipo="number" valor={busca.get("ano")} placeholder="Ex.: 2024" />
        <CampoTexto nome="numero" rotulo="Número" tipo="number" valor={busca.get("numero")} />
        <CampoSelecao nome="tema" rotulo="Tema" valor={busca.get("tema")} opcoes={opcoesTema} />
        <CampoSelecao nome="partidoAutor" rotulo="Partido do autor" valor={busca.get("partidoAutor")} opcoes={opcoesSiglas(refs.partidos)} />
        <CampoSelecao nome="situacao" rotulo="Situação" valor={busca.get("situacao")} todos="Todas" opcoes={opcoesSituacao} />
        <CampoSelecao nome="orgao" rotulo="Está no órgão" valor={busca.get("orgao")} opcoes={opcoesOrgao} />
        <CampoTexto nome="paradaHaDias" rotulo="Parada há mais de (dias)" tipo="number" valor={busca.get("paradaHaDias")} />
        <CampoTexto nome="apresentacaoInicio" rotulo="Apresentada de" tipo="date" valor={busca.get("apresentacaoInicio")} />
        <CampoTexto nome="apresentacaoFim" rotulo="até" tipo="date" valor={busca.get("apresentacaoFim")} />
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

      <Secao
        titulo={<Contagem total={pagina.total} singular="proposição" plural="proposições" />}
        acoes={
          <>
            <span className="suave inline-flex items-center gap-1 text-xs">
              Tempo parado <ComoCalculamos metrica="tramitacao" />
            </span>
            <ExportarCsv itens={pagina.itens} colunas={colunas} arquivo="proposicoes" />
          </>
        }
      >
        {busca.get("q") && (
          <p className="suave mb-3 text-xs">
            Dica: use aspas para frases exatas (<Selo>"reforma tributária"</Selo>) e hífen para excluir palavras (<Selo>-emenda</Selo>).
          </p>
        )}
        {pagina.itens.length === 0 ? <Vazio /> : <Tabela itens={pagina.itens} colunas={colunas} chave={(p) => p.id} legenda="Proposições" />}
        <Paginacao pagina={pagina} />
      </Secao>
    </>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
