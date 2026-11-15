import { useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/proximidade";
import { GRUPOS, LegendaGrupos, leituraSilhueta, MapaDispersao, MarcaGrupo, TabelaGrupos, TabelaPartidos } from "~/components/analises";
import { Selecao } from "~/components/controles";
import { Vazio } from "~/components/estados";
import { Alternancia, FiltroRapido } from "~/components/filtros";
import { BarrasHorizontais } from "~/components/graficos";
import { ComoCalculamos, NumeroResumo, Secao } from "~/components/ui";
import { buscarMapaProximidade } from "~/server/analises.server";
import { referencias } from "~/server/referencias.server";
import { comCache } from "~/lib/cache-cliente";
import { decimal, fracao, indice, nomeDeputado, numero } from "~/lib/formato";
import { MetaPagina } from "~/components/compartilhamento";
import { ComoCitar } from "~/components/citacao";
import { anosDaLegislatura, FONTES } from "~/lib/citacao";
import { useReferencias } from "~/lib/use-referencias";
import type { MapaProximidade } from "~/types/analises";

export async function loader({ request }: Route.LoaderArgs) {
  const legislatura = new URL(request.url).searchParams.get("legislatura");
  const [mapa, refs] = await Promise.all([buscarMapaProximidade(request, legislatura), referencias()]);
  return { mapa, legislaturas: refs.legislaturas.map((l) => l.id) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => comCache("analises/proximidade", args);

export default function Proximidade({ loaderData }: Route.ComponentProps) {
  const { mapa, legislaturas } = loaderData;
  const referencias = useReferencias();
  const [busca] = useSearchParams();
  const [partido, setPartido] = useState("");
  const [nome, setNome] = useState("");
  const [siglas, setSiglas] = useState(true);
  // Grupos escondidos pela legenda; valem só para o número de grupos em que foram escolhidos.
  const [escondidos, setEscondidos] = useState<{ k: number; grupos: ReadonlySet<number> }>({ k: 0, grupos: new Set() });

  const termo = nome.trim().toLocaleLowerCase("pt-BR");
  const filtrando = partido !== "" || termo.length >= 2;
  // Hooks antes de qualquer return antecipado (regras dos hooks). Memoizado: mantém a identidade estável entre os
  // re-renders de hover do mapa (não recria o filtro) e só recalcula quando partido/termo mudam.
  const destacado = useMemo(
    () =>
      filtrando
        ? (p: MapaProximidade["pontos"][number]) =>
            (partido ? p.deputado.partido === partido : true) &&
            (termo.length >= 2 ? nomeDeputado(p.deputado).toLocaleLowerCase("pt-BR").includes(termo) : true)
        : null,
    [filtrando, partido, termo],
  );
  const partidos = useMemo(
    () => [...new Set(mapa.pontos.map((p) => p.deputado.partido).filter((p): p is string => !!p))].sort((a, b) => a.localeCompare(b)),
    [mapa.pontos],
  );

  if (mapa.pontos.length === 0)
    return (
      <>
        <MetaPagina titulo="Mapa de proximidade de voto" />
        <Vazio titulo="Sem votações suficientes nesta legislatura" sugestao={null} />
      </>
    );

  // ?grupos=0 desliga as cores; sem o parâmetro, vale o número de grupos com maior silhueta.
  const pedido = busca.get("grupos");
  const k = pedido === "0" ? 0 : Number(pedido) || mapa.kSugerido;
  const posicao = mapa.agrupamentos.findIndex((a) => a.k === k);
  const agrupamento = posicao >= 0 ? posicao : null;
  const atual = agrupamento == null ? null : mapa.agrupamentos[agrupamento];
  const ocultos = escondidos.k === k ? escondidos.grupos : new Set<number>();
  const alternar = (g: number) => {
    const novos = new Set(ocultos);
    if (!novos.delete(g)) novos.add(g);
    setEscondidos({ k, grupos: novos });
  };
  const periodo = `${mapa.legislatura}ª legislatura`;

  return (
    <div className="space-y-6">
      <MetaPagina titulo="Mapa de proximidade de voto" />
      <Secao
        titulo="Mapa de proximidade de voto"
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Quais deputados votam de forma parecida nas votações nominais do Plenário. Cada ponto é um deputado, e a distância entre
            dois pontos aproxima o quanto eles discordam.
            <ComoCalculamos metrica="mapaProximidade" periodo={periodo} />
          </span>
        }
        acoes={
          legislaturas.length > 1 && (
            <FiltroRapido
              nome="legislatura"
              rotulo="Legislatura"
              rotuloVisivel={false}
              valor={String(mapa.legislatura)}
              opcoes={legislaturas.map((l) => ({ valor: String(l), texto: `${l}ª legislatura` }))}
            />
          )
        }
      >
        <div className="mb-3 flex flex-wrap items-end gap-x-4 gap-y-3">
          <div className="flex flex-col gap-1 text-sm">
            <span className="font-medium text-slate-700 dark:text-slate-300">Grupos de voto</span>
            <Alternancia
              rotulo="Grupos de voto"
              opcoes={[
                { chave: "0", texto: "Sem grupos", mudancas: { grupos: 0 }, ativa: k === 0 },
                ...mapa.agrupamentos.map((a) => ({
                  chave: String(a.k),
                  texto: `${a.k}${a.k === mapa.kSugerido ? " (sugerido)" : ""}`,
                  mudancas: { grupos: a.k === mapa.kSugerido ? null : a.k },
                  ativa: a.k === k,
                  titulo: `Silhueta ${indice(a.silhueta)}`,
                })),
              ]}
            />
          </div>
          <Selecao
            rotulo="Destacar partido"
            disposicao="coluna"
            todos="Nenhum"
            valor={partido}
            aoMudar={setPartido}
            opcoes={partidos.map((p) => ({ valor: p, texto: p }))}
          />
          <label className="flex flex-col gap-1 text-sm">
            <span className="font-medium text-slate-700 dark:text-slate-300">Destacar deputado</span>
            <input
              type="search"
              value={nome}
              onChange={(e) => setNome(e.target.value)}
              placeholder="Nome"
              className="campo w-44 py-1.5"
            />
          </label>
          <label className="flex items-center gap-2 pb-1.5 text-sm">
            <input type="checkbox" className="chave" checked={siglas} onChange={(e) => setSiglas(e.target.checked)} />
            Siglas dos partidos
          </label>
        </div>

        {atual && (
          <div className="mb-3 flex flex-wrap items-center gap-x-3 gap-y-2">
            <LegendaGrupos agrupamento={atual} ocultos={ocultos} alternar={alternar} />
            <span className="suave text-xs">
              Clique num grupo para escondê-lo. Os grupos saem só dos votos; as cores não representam partidos.
            </span>
          </div>
        )}

        <MapaDispersao mapa={mapa} agrupamento={agrupamento} ocultos={ocultos} destacado={destacado} siglas={siglas} />

        <dl className="mt-4 grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2 lg:grid-cols-4">
          <NumeroResumo rotulo="Deputados no mapa" valor={numero(mapa.deputados)} />
          <NumeroResumo rotulo="Votações nominais do Plenário" valor={numero(mapa.votacoes)} />
          <NumeroResumo
            rotulo="Variação mostrada no plano"
            valor={fracao(mapa.varianciaExplicada)}
            detalhe={`eixo 1: ${fracao(mapa.varianciaX)} · eixo 2: ${fracao(mapa.varianciaY)}`}
          />
          {atual && (
            <NumeroResumo rotulo={`Silhueta com ${atual.k} grupos`} valor={indice(atual.silhueta)} detalhe={leituraSilhueta(atual.silhueta)} />
          )}
        </dl>

        <div className="mt-5 grid gap-4 border-t border-slate-200 pt-4 text-sm leading-relaxed md:grid-cols-2 dark:border-slate-700">
          <div>
            <h3 className="font-semibold">Como ler</h3>
            <ul className="suave mt-1 list-disc space-y-1 pl-5">
              <li>
                Dois pontos próximos votaram igual na maior parte das votações em comum. Os eixos têm a mesma escala: 0,1 no gráfico
                equivale a cerca de 10 pontos percentuais de discordância.
              </li>
              <li>
                O eixo 1 é a direção que mais separa os deputados e mostra {fracao(mapa.varianciaX)} da variação. O eixo 2 é a
                segunda, com {fracao(mapa.varianciaY)}. Os eixos não têm nome nem sentido político pré-definido, e o sinal deles é
                arbitrário.
              </li>
              <li>As siglas marcam a posição média dos deputados de cada partido com pelo menos 6 deputados no mapa.</li>
              <li>Passe o mouse sobre um ponto para ver o deputado; clique para abrir o perfil.</li>
            </ul>
          </div>
          <div>
            <h3 className="font-semibold">Limitações</h3>
            <ul className="suave mt-1 list-disc space-y-1 pl-5">
              <li>
                O plano mostra {fracao(mapa.varianciaExplicada)} da variação. Os outros {fracao(1 - mapa.varianciaExplicada)} não
                aparecem: deputados próximos no plano podem divergir em votações que ele não representa.
              </li>
              <li>
                Entram só votações nominais do Plenário, contando votos Sim e Não. Abstenções, obstruções e votações simbólicas ficam
                de fora.
              </li>
              <li>Deputados que votaram em menos de 10% das votações (mínimo de 20) não aparecem.</li>
              <li>O partido é o atual de cada deputado na legislatura, não o da época de cada voto.</li>
            </ul>
          </div>
        </div>
      </Secao>

      <Secao
        titulo="Análise numérica"
        descricao="Os números por trás do mapa, calculados sobre a concordância nas votações e não sobre as posições no plano."
      >
        <div className="space-y-9">
          <div>
            <h3 className="flex flex-wrap items-center gap-1 font-semibold">
              Quantos grupos? <ComoCalculamos metrica="silhueta" periodo={periodo} />
            </h3>
            <p className="suave mt-0.5 mb-3 text-sm">
              Silhueta média para cada número de grupos testado: quanto maior, mais separados os grupos. O mapa mostra só 2 ou 3 grupos
              e sugere o de maior silhueta ({mapa.kSugerido}).
            </p>
            <BarrasHorizontais
              rotuloLargo
              barras={mapa.silhuetas.map((s) => ({
                chave: s.k,
                rotulo: `${s.k} grupos`,
                detalhe: [leituraSilhueta(s.valor), s.k === mapa.kSugerido ? "sugerido" : s.k > GRUPOS.length ? "fora do mapa" : null]
                  .filter(Boolean)
                  .join(" · "),
                valor: Math.max(0, s.valor),
                texto: indice(s.valor),
              }))}
            />
          </div>

          {atual && agrupamento != null ? (
            <div>
              <h3 className="flex flex-wrap items-center gap-1 font-semibold">
                Os {atual.k} grupos <ComoCalculamos metrica="agrupamento" periodo={periodo} />
                <ComoCalculamos metrica="concordanciaInterna" periodo={periodo} />
              </h3>
              <p className="suave mt-0.5 mb-3 text-sm">
                Concordância média entre pares de deputados: dentro do grupo (interna) e com cada um dos outros grupos. O deputado
                central é o que tem a menor distância média até os demais membros do grupo.
              </p>
              <TabelaGrupos mapa={mapa} agrupamento={agrupamento} />
            </div>
          ) : (
            <p className="suave text-sm">
              Escolha 2 ou 3 em <span className="font-medium">Grupos de voto</span> para ver a tabela dos grupos.
            </p>
          )}

          <div>
            <h3 className="flex flex-wrap items-center gap-1 font-semibold">
              Partidos <ComoCalculamos metrica="concordanciaInterna" periodo={periodo} />
            </h3>
            <p className="suave mt-0.5 mb-3 text-sm">
              Partidos com pelo menos 2 deputados no mapa, do maior para o menor. A média em cada eixo é a posição da sigla no mapa
              {atual && <>; a última coluna mostra como os deputados do partido se dividem entre os grupos</>}.
            </p>
            <TabelaPartidos mapa={mapa} agrupamento={agrupamento} />
          </div>
        </div>
      </Secao>

      <Secao titulo="Os mesmos dados em lista" descricao="Deputados por partido, com a posição no mapa e o grupo.">
        <details>
          <summary className="link cursor-pointer text-sm">Mostrar a lista ({numero(mapa.pontos.length)} deputados)</summary>
          <div className="mt-3 grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2 lg:grid-cols-3">
            {[...partidos, null].map((sigla) => {
              const membros = mapa.pontos.filter((p) => p.deputado.partido === sigla);
              if (membros.length === 0) return null;
              return (
                <div key={sigla ?? "-"}>
                  <div className="rotulo mb-1">{sigla ?? "Partido não informado"}</div>
                  <ul className="space-y-0.5">
                    {membros.map((p) => (
                      <li key={p.deputado.id}>
                        <Link to={`/deputados/${p.deputado.id}`} className="link">
                          {nomeDeputado(p.deputado)}
                        </Link>{" "}
                        <span className="suave text-xs tabular-nums">
                          ({decimal(p.x, 2)}; {decimal(p.y, 2)})
                        </span>
                        {agrupamento != null && (
                          <span className="suave ml-1 text-xs">
                            <MarcaGrupo grupo={p.grupos[agrupamento]} />
                          </span>
                        )}
                      </li>
                    ))}
                  </ul>
                </div>
              );
            })}
          </div>
        </details>
      </Secao>
      <ComoCitar titulo={`Mapa de proximidade de voto na ${mapa.legislatura}ª legislatura`} recursos={[...FONTES.votacoes, ...FONTES.deputados]} anos={anosDaLegislatura(referencias.legislaturas, mapa.legislatura)} efetivos={{ legislatura: mapa.legislatura }} />
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
