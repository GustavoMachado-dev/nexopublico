import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/analises.gargalos";
import { ErroRota, Vazio } from "~/components/estados";
import { BarraFiltros, CampoSelecao, filtrosAtivos } from "~/components/filtros";
import { ComoCalculamos, Secao } from "~/components/ui";
import { buscarGargalos } from "~/server/analises.server";
import { anoMaisRecente, anosDisponiveis } from "~/server/referencias.server";
import { numero } from "~/lib/formato";
import { seUrlMudou } from "~/lib/revalidacao";
import { inteiro } from "~/lib/url";

const TIPOS = [
  { valor: "PL", texto: "PL" },
  { valor: "PLP", texto: "PLP" },
  { valor: "PEC", texto: "PEC" },
  { valor: "PDL", texto: "PDL" },
  { valor: "MPV", texto: "MPV" },
];

export async function loader({ request }: Route.LoaderArgs) {
  const busca = new URL(request.url).searchParams;
  const [anoPadrao, anos] = await Promise.all([
    anoMaisRecente(request, "proposicoes_tramitacoes"),
    anosDisponiveis(request, "proposicoes_tramitacoes"),
  ]);
  const ano = inteiro(busca.get("ano")) ?? anoPadrao;
  const gargalos = await buscarGargalos(request, {
    ano,
    tipo: busca.get("tipo"),
    minimoPassagens: busca.get("minimoPassagens"),
  });
  return { gargalos, ano, anos };
}

export const shouldRevalidate = seUrlMudou;

export default function Gargalos({ loaderData }: Route.ComponentProps) {
  const { gargalos, ano, anos } = loaderData;
  const [busca] = useSearchParams();
  const ordenados = [...gargalos].sort((a, b) => b.medianaDias - a.medianaDias);
  const maximo = Math.max(...ordenados.map((g) => g.p90Dias), 1);
  const ativos = filtrosAtivos(busca, [
    { param: "tipo", rotulo: "Tipo" },
    { param: "minimoPassagens", rotulo: "Mínimo de passagens" },
  ]);

  return (
    <>
      <title>Gargalos da tramitação — NexoPúblico</title>
      <Secao
        titulo={`Onde as proposições ficam paradas (${ano})`}
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Tempo que as proposições passaram em cada órgão antes de seguir adiante. A barra escura vai até a mediana; a clara, até o
            percentil 90 (o tempo das 10% mais demoradas). <ComoCalculamos metrica="gargalos" periodo={String(ano)} />
          </span>
        }
      >
        <BarraFiltros ativos={ativos}>
          <CampoSelecao nome="ano" rotulo="Ano" valor={String(ano)} todos={null} opcoes={anos.map((a) => ({ valor: String(a), texto: String(a) }))} />
          <CampoSelecao nome="tipo" rotulo="Tipo" valor={busca.get("tipo")} todos="Podem virar lei" opcoes={TIPOS} />
          <CampoSelecao
            nome="minimoPassagens"
            rotulo="Mínimo de passagens"
            valor={busca.get("minimoPassagens")}
            todos="20 (padrão)"
            opcoes={[5, 10, 50, 100].map((n) => ({ valor: String(n), texto: String(n) }))}
          />
        </BarraFiltros>

        {ordenados.length === 0 ? (
          <Vazio sugestao="Diminua o mínimo de passagens ou escolha outro ano." />
        ) : (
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
        )}
      </Secao>
    </>
  );
}

export function ErrorBoundary({ error }: Route.ErrorBoundaryProps) {
  return <ErroRota error={error} />;
}
