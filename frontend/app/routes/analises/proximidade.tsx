import { useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/proximidade";
import { GROUPS, GroupLegend, silhouetteReading, ScatterMap, GroupMark, GroupsTable, PartiesTable } from "~/components/analises";
import { Selection } from "~/components/controles";
import { Empty } from "~/components/estados";
import { Alternation, QuickFilter } from "~/components/filtros";
import { HorizontalBars } from "~/components/graficos";
import { HowWeCalculate, SummaryNumber, Section } from "~/components/ui";
import { fetchProximityMap } from "~/server/analises.server";
import { references } from "~/server/referencias.server";
import { withCache } from "~/lib/cache-cliente";
import { decimal, fraction, index, deputyName, number } from "~/lib/formato";
import { PageMeta } from "~/components/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { termYears, SOURCES } from "~/lib/citacao";
import { useReferences } from "~/lib/use-referencias";
import type { ProximityMap } from "~/types/analises";

export async function loader({ request }: Route.LoaderArgs) {
  const term = new URL(request.url).searchParams.get("legislatura");
  const [map, refs] = await Promise.all([fetchProximityMap(request, term), references()]);
  return { mapa: map, legislaturas: refs.legislaturas.map((l) => l.id) };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("analises/proximidade", args);

export default function Proximity({ loaderData }: Route.ComponentProps) {
  const { mapa: map, legislaturas: terms } = loaderData;
  const references = useReferences();
  const [search] = useSearchParams();
  const [party, setParty] = useState("");
  const [name, setName] = useState("");
  const [acronyms, setAcronyms] = useState(true);
  // Groups hidden via the legend; they only apply to the number of groups for which they were chosen.
  const [hidden, setHidden] = useState<{ k: number; grupos: ReadonlySet<number> }>({ k: 0, grupos: new Set() });

  const searchTerm = name.trim().toLocaleLowerCase("pt-BR");
  const filtering = party !== "" || searchTerm.length >= 2;
  // Hooks before any early return (rules of hooks). Memoized: keeps a stable identity across the map's hover
  // re-renders (does not recreate the filter) and only recomputes when party/search term change.
  const highlighted = useMemo(
    () =>
      filtering
        ? (p: ProximityMap["pontos"][number]) =>
            (party ? p.deputado.partido === party : true) &&
            (searchTerm.length >= 2 ? deputyName(p.deputado).toLocaleLowerCase("pt-BR").includes(searchTerm) : true)
        : null,
    [filtering, party, searchTerm],
  );
  const parties = useMemo(
    () => [...new Set(map.pontos.map((p) => p.deputado.partido).filter((p): p is string => !!p))].sort((a, b) => a.localeCompare(b)),
    [map.pontos],
  );

  if (map.pontos.length === 0)
    return (
      <>
        <PageMeta titulo="Mapa de proximidade de voto" />
        <Empty titulo="Sem votações suficientes nesta legislatura" sugestao={null} />
      </>
    );

  // ?grupos=0 turns the colors off; without the parameter, the number of groups with the highest silhouette applies.
  const input = search.get("grupos");
  const k = input === "0" ? 0 : Number(input) || map.kSugerido;
  const position = map.agrupamentos.findIndex((a) => a.k === k);
  const grouping = position >= 0 ? position : null;
  const current = grouping == null ? null : map.agrupamentos[grouping];
  const hiddenItems = hidden.k === k ? hidden.grupos : new Set<number>();
  const toggle = (g: number) => {
    const newItems = new Set(hiddenItems);
    if (!newItems.delete(g)) newItems.add(g);
    setHidden({ k, grupos: newItems });
  };
  const period = `${map.legislatura}ª legislatura`;

  return (
    <div className="space-y-6">
      <PageMeta titulo="Mapa de proximidade de voto" />
      <Section
        titulo="Mapa de proximidade de voto"
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Quais deputados votam de forma parecida nas votações nominais do Plenário. Cada ponto é um deputado, e a distância entre
            dois pontos aproxima o quanto eles discordam.
            <HowWeCalculate metrica="mapaProximidade" periodo={period} />
          </span>
        }
        acoes={
          terms.length > 1 && (
            <QuickFilter
              nome="legislatura"
              rotulo="Legislatura"
              rotuloVisivel={false}
              valor={String(map.legislatura)}
              opcoes={terms.map((l) => ({ valor: String(l), texto: `${l}ª legislatura` }))}
            />
          )
        }
      >
        <div className="mb-3 flex flex-wrap items-end gap-x-4 gap-y-3">
          <div className="flex flex-col gap-1 text-sm">
            <span className="font-medium text-slate-700 dark:text-slate-300">Grupos de voto</span>
            <Alternation
              rotulo="Grupos de voto"
              opcoes={[
                { chave: "0", texto: "Sem grupos", mudancas: { grupos: 0 }, ativa: k === 0 },
                ...map.agrupamentos.map((a) => ({
                  chave: String(a.k),
                  texto: `${a.k}${a.k === map.kSugerido ? " (sugerido)" : ""}`,
                  mudancas: { grupos: a.k === map.kSugerido ? null : a.k },
                  ativa: a.k === k,
                  titulo: `Silhueta ${index(a.silhueta)}`,
                })),
              ]}
            />
          </div>
          <Selection
            rotulo="Destacar partido"
            disposicao="coluna"
            todos="Nenhum"
            valor={party}
            aoMudar={setParty}
            opcoes={parties.map((p) => ({ valor: p, texto: p }))}
          />
          <label className="flex flex-col gap-1 text-sm">
            <span className="font-medium text-slate-700 dark:text-slate-300">Destacar deputado</span>
            <input
              type="search"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Nome"
              className="campo w-44 py-1.5"
            />
          </label>
          <label className="flex items-center gap-2 pb-1.5 text-sm">
            <input type="checkbox" className="chave" checked={acronyms} onChange={(e) => setAcronyms(e.target.checked)} />
            Siglas dos partidos
          </label>
        </div>

        {current && (
          <div className="mb-3 flex flex-wrap items-center gap-x-3 gap-y-2">
            <GroupLegend agrupamento={current} ocultos={hiddenItems} alternar={toggle} />
            <span className="suave text-xs">
              Clique num grupo para escondê-lo. Os grupos saem só dos votos; as cores não representam partidos.
            </span>
          </div>
        )}

        <ScatterMap mapa={map} agrupamento={grouping} ocultos={hiddenItems} destacado={highlighted} siglas={acronyms} />

        <dl className="mt-4 grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2 lg:grid-cols-4">
          <SummaryNumber rotulo="Deputados no mapa" valor={number(map.deputados)} />
          <SummaryNumber rotulo="Votações nominais do Plenário" valor={number(map.votacoes)} />
          <SummaryNumber
            rotulo="Variação mostrada no plano"
            valor={fraction(map.varianciaExplicada)}
            detalhe={`eixo 1: ${fraction(map.varianciaX)} · eixo 2: ${fraction(map.varianciaY)}`}
          />
          {current && (
            <SummaryNumber rotulo={`Silhueta com ${current.k} grupos`} valor={index(current.silhueta)} detalhe={silhouetteReading(current.silhueta)} />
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
                O eixo 1 é a direção que mais separa os deputados e mostra {fraction(map.varianciaX)} da variação. O eixo 2 é a
                segunda, com {fraction(map.varianciaY)}. Os eixos não têm nome nem sentido político pré-definido, e o sinal deles é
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
                O plano mostra {fraction(map.varianciaExplicada)} da variação. Os outros {fraction(1 - map.varianciaExplicada)} não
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
      </Section>

      <Section
        titulo="Análise numérica"
        descricao="Os números por trás do mapa, calculados sobre a concordância nas votações e não sobre as posições no plano."
      >
        <div className="space-y-9">
          <div>
            <h3 className="flex flex-wrap items-center gap-1 font-semibold">
              Quantos grupos? <HowWeCalculate metrica="silhueta" periodo={period} />
            </h3>
            <p className="suave mt-0.5 mb-3 text-sm">
              Silhueta média para cada número de grupos testado: quanto maior, mais separados os grupos. O mapa mostra só 2 ou 3 grupos
              e sugere o de maior silhueta ({map.kSugerido}).
            </p>
            <HorizontalBars
              rotuloLargo
              barras={map.silhuetas.map((s) => ({
                chave: s.k,
                rotulo: `${s.k} grupos`,
                detalhe: [silhouetteReading(s.valor), s.k === map.kSugerido ? "sugerido" : s.k > GROUPS.length ? "fora do mapa" : null]
                  .filter(Boolean)
                  .join(" · "),
                valor: Math.max(0, s.valor),
                texto: index(s.valor),
              }))}
            />
          </div>

          {current && grouping != null ? (
            <div>
              <h3 className="flex flex-wrap items-center gap-1 font-semibold">
                Os {current.k} grupos <HowWeCalculate metrica="agrupamento" periodo={period} />
                <HowWeCalculate metrica="concordanciaInterna" periodo={period} />
              </h3>
              <p className="suave mt-0.5 mb-3 text-sm">
                Concordância média entre pares de deputados: dentro do grupo (interna) e com cada um dos outros grupos. O deputado
                central é o que tem a menor distância média até os demais membros do grupo.
              </p>
              <GroupsTable mapa={map} agrupamento={grouping} />
            </div>
          ) : (
            <p className="suave text-sm">
              Escolha 2 ou 3 em <span className="font-medium">Grupos de voto</span> para ver a tabela dos grupos.
            </p>
          )}

          <div>
            <h3 className="flex flex-wrap items-center gap-1 font-semibold">
              Partidos <HowWeCalculate metrica="concordanciaInterna" periodo={period} />
            </h3>
            <p className="suave mt-0.5 mb-3 text-sm">
              Partidos com pelo menos 2 deputados no mapa, do maior para o menor. A média em cada eixo é a posição da sigla no mapa
              {current && <>; a última coluna mostra como os deputados do partido se dividem entre os grupos</>}.
            </p>
            <PartiesTable mapa={map} agrupamento={grouping} />
          </div>
        </div>
      </Section>

      <Section titulo="Os mesmos dados em lista" descricao="Deputados por partido, com a posição no mapa e o grupo.">
        <details>
          <summary className="link cursor-pointer text-sm">Mostrar a lista ({number(map.pontos.length)} deputados)</summary>
          <div className="mt-3 grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2 lg:grid-cols-3">
            {[...parties, null].map((acronym) => {
              const members = map.pontos.filter((p) => p.deputado.partido === acronym);
              if (members.length === 0) return null;
              return (
                <div key={acronym ?? "-"}>
                  <div className="rotulo mb-1">{acronym ?? "Partido não informado"}</div>
                  <ul className="space-y-0.5">
                    {members.map((p) => (
                      <li key={p.deputado.id}>
                        <Link to={`/deputados/${p.deputado.id}`} className="link">
                          {deputyName(p.deputado)}
                        </Link>{" "}
                        <span className="suave text-xs tabular-nums">
                          ({decimal(p.x, 2)}; {decimal(p.y, 2)})
                        </span>
                        {grouping != null && (
                          <span className="suave ml-1 text-xs">
                            <GroupMark grupo={p.grupos[grouping]} />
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
      </Section>
      <HowToCite titulo={`Mapa de proximidade de voto na ${map.legislatura}ª legislatura`} recursos={[...SOURCES.votacoes, ...SOURCES.deputados]} anos={termYears(references.legislaturas, map.legislatura)} efetivos={{ legislatura: map.legislatura }} />
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
