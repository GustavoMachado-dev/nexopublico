import { Link } from "react-router";
import type { Route } from "./+types/gargalos";
import { Vazio } from "~/components/estados";
import { BarraFiltros, CampoSelecao, type DefinicaoFiltro, opcoesAnos } from "~/components/filtros";
import { Legenda } from "~/components/graficos";
import { ComoCalculamos, Secao } from "~/components/ui";
import { buscarGargalos } from "~/server/analises.server";
import { anoMaisRecente, anosDisponiveis } from "~/server/referencias.server";
import { comCache } from "~/lib/cache-cliente";
import { numero } from "~/lib/formato";
import { inteiro } from "~/lib/url";
import { MetaPagina } from "~/components/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { FONTES } from "~/lib/citacao";

const TIPOS = [
  { valor: "PL", texto: "PL" },
  { valor: "PLP", texto: "PLP" },
  { valor: "PEC", texto: "PEC" },
  { valor: "PDL", texto: "PDL" },
  { valor: "MPV", texto: "MPV" },
];

export async function loader({ request }: Route.LoaderArgs) {
  const busca = new URL(request.url).searchParams;
  // Com o ano na URL, a consulta sai sem esperar o ano padrão.
  const ano = inteiro(busca.get("ano")) ?? (await anoMaisRecente("proposicoes_tramitacoes"));
  const [gargalos, anos] = await Promise.all([
    buscarGargalos(request, { ano, tipo: busca.get("tipo"), minimoPassagens: busca.get("minimoPassagens") }),
    anosDisponiveis("proposicoes_tramitacoes"),
  ]);
  return { gargalos, ano, anos };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("analises/gargalos", args);

export default function Gargalos({ loaderData }: Route.ComponentProps) {
  const { gargalos, ano, anos } = loaderData;
  const ordenados = [...gargalos].sort((a, b) => b.medianaDias - a.medianaDias);
  const maximo = Math.max(...ordenados.map((g) => g.p90Dias), 1);
  const filtros: DefinicaoFiltro[] = [
    { param: "tipo", rotulo: "Tipo" },
    { param: "minimoPassagens", rotulo: "Mínimo de passagens" },
  ];

  return (
    <>
      <MetaPagina titulo="Gargalos da tramitação" />
      <Secao
        titulo={`Onde as proposições ficam paradas (${ano})`}
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Tempo que as proposições passaram em cada órgão antes de seguir adiante, do órgão com a maior mediana para o de menor.
            <ComoCalculamos metrica="gargalos" periodo={String(ano)} />
          </span>
        }
      >
        <BarraFiltros filtros={filtros}>
          <CampoSelecao nome="ano" rotulo="Ano" valor={String(ano)} todos={null} opcoes={opcoesAnos(anos)} colunas={4} />
          <CampoSelecao nome="tipo" rotulo="Tipo" todos="Podem virar lei" opcoes={TIPOS} />
          <CampoSelecao
            nome="minimoPassagens"
            rotulo="Mínimo de passagens"
            todos="20 (padrão)"
            opcoes={[5, 10, 50, 100].map((n) => ({ valor: String(n), texto: String(n) }))}
          />
        </BarraFiltros>

        {ordenados.length === 0 ? (
          <Vazio sugestao="Diminua o mínimo de passagens ou escolha outro ano." />
        ) : (
          <>
            <Legenda
              className="mb-3"
              itens={[
                { cor: "bg-destaque-600 dark:bg-destaque-400", rotulo: "Mediana: metade das passagens durou até aqui" },
                { cor: "bg-destaque-200 dark:bg-destaque-900", rotulo: "Percentil 90: 90% das passagens duraram até aqui" },
              ]}
            />
            <ol className="space-y-3">
              {ordenados.map((g) => (
                <li key={g.orgao.id} className="grid gap-x-4 gap-y-1 text-sm sm:grid-cols-[minmax(0,16rem)_1fr]">
                  <div className="min-w-0">
                    <Link to={`/orgaos/${g.orgao.id}`} className="link">
                      {g.orgao.sigla}
                    </Link>
                    <p className="suave truncate text-xs" title={g.orgao.nome}>
                      {g.orgao.nome}
                    </p>
                  </div>
                  <div>
                    <div className="relative h-4 rounded-sm bg-slate-100 dark:bg-slate-800" aria-hidden="true">
                      <div className="absolute inset-y-0 left-0 rounded-sm bg-destaque-200 dark:bg-destaque-900" style={{ width: `${(g.p90Dias / maximo) * 100}%` }} />
                      <div className="absolute inset-y-0 left-0 rounded-sm bg-destaque-600 dark:bg-destaque-400" style={{ width: `${(g.medianaDias / maximo) * 100}%` }} />
                    </div>
                    <p className="suave mt-0.5 text-xs tabular-nums">
                      <span className="font-medium text-slate-900 dark:text-slate-100">mediana {numero(Math.round(g.medianaDias))} dias</span> · 90% até{" "}
                      {numero(Math.round(g.p90Dias))} dias · {numero(g.passagens)} passagens · {numero(g.paradasAgora)} paradas agora
                    </p>
                  </div>
                </li>
              ))}
            </ol>
            <p className="suave mt-3 text-xs">
              Escala comum a todos os órgãos: a barra mais longa é o maior percentil 90 ({numero(Math.round(maximo))} dias). “Paradas
              agora” conta as proposições cuja última movimentação foi para o órgão.
            </p>
          </>
        )}
      </Secao>
      <ComoCitar titulo={`Gargalos da tramitação em ${ano}`} recursos={FONTES.proposicoes} anos={[ano]} efetivos={{ ano }} />
    </>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
