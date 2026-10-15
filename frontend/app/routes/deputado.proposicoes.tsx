import { Link, useRouteLoaderData, useSearchParams } from "react-router";
import type { Route } from "./+types/deputado.proposicoes";
import type { loader as deputadoLoader } from "./deputado";
import { ErroRota, Vazio } from "~/components/estados";
import { BarraFiltros, CampoMarcar, CampoSelecao, filtrosAtivos } from "~/components/filtros";
import { Contagem, ExportarCsv, Paginacao, Tabela, type Coluna } from "~/components/tabela";
import { CartaoMetrica, Secao, Selo } from "~/components/ui";
import { listarProposicoesDeputado } from "~/server/deputados.server";
import { data, numero, percentual } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import type { Autoria } from "~/types/deputados";
import { idDaRota } from "~/lib/url";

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

export const shouldRevalidate = seUrlMudou;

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
  const perfil = useRouteLoaderData<typeof deputadoLoader>("routes/deputado")?.perfil;
  const [busca] = useSearchParams();
  const m = perfil?.metricas;
  const ativos = filtrosAtivos(busca, [
    { param: "tipo", rotulo: "Tipo" },
    { param: "proponente", rotulo: "Autoria", texto: () => "só como proponente" },
  ]);

  return (
    <div className="space-y-5">
      {m && (
        <div className="grid gap-3 sm:grid-cols-3">
          <CartaoMetrica
            rotulo="Podem virar lei"
            valor={numero(m.proposicoesApresentadas)}
            detalhe="PL, PLP, PEC, MPV e PDL como proponente"
            metrica="proposicoesApresentadas"
            periodo={`${perfil.legislatura}ª legislatura`}
          />
          <CartaoMetrica rotulo="Viraram lei" valor={numero(m.proposicoesTransformadas)} metrica="transformacaoLei" />
          <CartaoMetrica
            rotulo="Taxa de transformação em lei"
            valor={m.proposicoesApresentadas > 0 ? percentual((m.proposicoesTransformadas / m.proposicoesApresentadas) * 100) : "—"}
            metrica="transformacaoLei"
          />
        </div>
      )}

      <Secao
        titulo="Autoria"
        descricao="Tudo o que o deputado assinou, incluindo requerimentos, emendas e pareceres."
        acoes={<ExportarCsv itens={autorias.itens} colunas={colunas} arquivo={`proposicoes-${params.id}`} />}
      >
        <BarraFiltros ativos={ativos} manter={["legislatura"]}>
          <CampoSelecao nome="tipo" rotulo="Tipo" valor={busca.get("tipo")} opcoes={TIPOS} />
          <CampoMarcar nome="proponente" rotulo="Só como proponente" marcado={busca.get("proponente") === "true"} />
        </BarraFiltros>
        <div className="mb-2">
          <Contagem total={autorias.total} singular="proposição" plural="proposições" />
        </div>
        {autorias.itens.length === 0 ? (
          <Vazio titulo="Nenhuma proposição para estes filtros" />
        ) : (
          <Tabela itens={autorias.itens} colunas={colunas} chave={(a) => a.proposicaoId} legenda="Proposições do deputado" />
        )}
        <Paginacao pagina={autorias} />
      </Secao>
    </div>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
