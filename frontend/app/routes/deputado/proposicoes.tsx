import { Link, useRouteLoaderData } from "react-router";
import type { loader as deputadoLoader } from "./layout";
import type { Route } from "./+types/proposicoes";
import { BarraFiltros, CampoMarcar, CampoSelecao, type DefinicaoFiltro } from "~/components/filtros";
import { SecaoListagem, type Coluna } from "~/components/tabela";
import { CartaoMetrica, Selo } from "~/components/ui";
import { listarProposicoesDeputado } from "~/server/deputados.server";
import { comCache } from "~/lib/cache-cliente";
import { data, numero, percentual } from "~/lib/formato";
import type { Autoria } from "~/types/deputados";
import { idDaRota } from "~/lib/url";
import { FONTES } from "~/lib/citacao";
import { ComoCitarDeputado } from "~/components/deputado";

/** Tipos mais comuns de autoria de um deputado (a lista completa de tipos tem mais de cem siglas). */
const TIPOS = [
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
  const id = idDaRota(params.id);
  const busca = new URL(request.url).searchParams;
  const autorias = await listarProposicoesDeputado(request, id, {
    tipo: busca.get("tipo"),
    proponente: busca.get("proponente"),
    pagina: busca.get("pagina"),
    itens: 25,
  });
  return { autorias };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("deputado/proposicoes", args);

const colunas: Coluna<Autoria>[] = [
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
            <Selo>primeiro autor</Selo>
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

export default function ProposicoesDoDeputado({ loaderData, params }: Route.ComponentProps) {
  const { autorias } = loaderData;
  const perfil = useRouteLoaderData<typeof deputadoLoader>("routes/deputado/layout")?.perfil;
  const m = perfil?.metricas;
  const filtros: DefinicaoFiltro[] = [
    { param: "tipo", rotulo: "Tipo" },
    { param: "proponente", rotulo: "Autoria", texto: () => "só como proponente" },
  ];

  return (
    <div className="space-y-5">
      {m && (
        <div className="grade-12">
          <CartaoMetrica
            className="s3"
            rotulo="Podem virar lei"
            valor={numero(m.proposicoesApresentadas)}
            detalhe="PL, PLP, PEC, MPV e PDL como proponente"
            metrica="proposicoesApresentadas"
            periodo={`${perfil.legislatura}ª legislatura`}
          />
          <CartaoMetrica className="s3" rotulo="Viraram lei" valor={numero(m.proposicoesTransformadas)} metrica="transformacaoLei" />
          <CartaoMetrica
            className="s6"
            rotulo="Taxa de transformação em lei"
            valor={m.proposicoesApresentadas > 0 ? percentual((m.proposicoesTransformadas / m.proposicoesApresentadas) * 100) : "—"}
            metrica="transformacaoLei"
          />
        </div>
      )}

      <SecaoListagem
        titulo="Autoria"
        descricao="Tudo o que o deputado assinou, incluindo requerimentos, emendas e pareceres."
        pagina={autorias}
        colunas={colunas}
        chave={(a) => a.proposicaoId}
        legenda="Proposições do deputado"
        contagem={["proposição", "proposições"]}
        csv={`proposicoes-${params.id}`}
        vazio={{ titulo: "Nenhuma proposição para estes filtros" }}
        acima={
          <BarraFiltros filtros={filtros} manter={["legislatura"]}>
            <CampoSelecao nome="tipo" rotulo="Tipo" opcoes={TIPOS} />
            <CampoMarcar nome="proponente" rotulo="Só como proponente" />
          </BarraFiltros>
        }
      />
      <ComoCitarDeputado assunto="proposições de autoria" recursos={FONTES.proposicoes} anos={null} />
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
