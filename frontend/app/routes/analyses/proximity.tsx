/**
 * Voting proximity map: deputies placed by vote agreement, with statistical voting groups.
 *
 * @module ~/routes/analyses/proximity
 * @layer presentation
 * @route /analises
 */
import { useEffect, useMemo, useRef, useState } from "react";
import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/proximity";
import { GROUPS, GroupLegend, silhouetteReading, ScatterMap, GroupMark, GroupsTable, PartiesTable } from "~/components/analyses";
import { SingleSelect } from "~/components/controls";
import { Empty } from "~/components/states";
import { Alternation, QuickFilter } from "~/components/filters";
import { HorizontalBars } from "~/components/charts";
import { HowWeCalculate, SummaryNumber, Section } from "~/components/ui";
import { fetchProximityMap } from "~/server/analyses.server";
import { references } from "~/server/references.server";
import { withCache } from "~/lib/client-cache";
import { decimal, fraction, index, deputyName, number } from "~/lib/format";
import { PageMeta } from "~/components/sharing";
import { HowToCite } from "~/components/citation";
import { termYears, SOURCES } from "~/lib/citation";
import { useReferences } from "~/lib/use-references";
import { packPoints, unpackPoints } from "~/lib/proximity";
import type { ProximityMap } from "~/types/analyses";

export async function loader({ request }: Route.LoaderArgs) {
  const term = new URL(request.url).searchParams.get("legislatura");
  const [{ pontos, ...map }, refs] = await Promise.all([fetchProximityMap(request, term), references()]);
  // Points go in columns: a list of objects would cost about twice as much in the page's serialized data.
  return { map, points: packPoints(pontos), terms: refs.legislaturas.map((l) => l.id) };
}

// New cache name since the points went into columns: an entry saved by the previous version has the old shape.
export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("analises/proximidade-colunas", args);

export default function Proximity({ loaderData }: Route.ComponentProps) {
  const { terms } = loaderData;
  const map = useMemo(() => ({ ...loaderData.map, pontos: unpackPoints(loaderData.points) }), [loaderData.map, loaderData.points]);
  const references = useReferences();
  const [search] = useSearchParams();
  const [party, setParty] = useState("");
  const [name, setName] = useState("");
  const [acronyms, setAcronyms] = useState(true);
  // The text list (569 deputies on the usual map) is only built when opened: it is most of the page's markup otherwise.
  const list = useRef<HTMLDetailsElement>(null);
  const [listOpen, setListOpen] = useState(false);
  // Opened before hydration: the toggle event came before React was listening.
  useEffect(() => {
    if (list.current?.open) setListOpen(true);
  }, []);
  // Groups hidden via the legend; they only apply to the number of groups for which they were chosen.
  const [hidden, setHidden] = useState<{ k: number; groups: ReadonlySet<number> }>({ k: 0, groups: new Set() });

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
        <PageMeta title="Mapa de proximidade de voto" />
        <Empty title="Sem votações suficientes nesta legislatura" suggestion={null} />
      </>
    );

  // ?grupos=0 turns the colors off; without the parameter, the number of groups with the highest silhouette applies.
  const input = search.get("grupos");
  const k = input === "0" ? 0 : Number(input) || map.kSugerido;
  const position = map.agrupamentos.findIndex((a) => a.k === k);
  const grouping = position >= 0 ? position : null;
  const current = grouping == null ? null : map.agrupamentos[grouping];
  const hiddenItems = hidden.k === k ? hidden.groups : new Set<number>();
  const toggle = (g: number) => {
    const newItems = new Set(hiddenItems);
    if (!newItems.delete(g)) newItems.add(g);
    setHidden({ k, groups: newItems });
  };
  const period = `${map.legislatura}ª legislatura`;

  return (
    <div className="space-y-6">
      <PageMeta title="Mapa de proximidade de voto" />
      <Section
        title="Mapa de proximidade de voto"
        description={
          <span className="inline-flex flex-wrap items-center gap-1">
            Quais deputados votam de forma parecida nas votações nominais do Plenário. Cada ponto é um deputado, e a distância entre dois pontos
            aproxima o quanto eles discordam.
            <HowWeCalculate metric="mapaProximidade" period={period} />
          </span>
        }
        actions={
          terms.length > 1 && (
            <QuickFilter
              name="legislatura"
              label="Legislatura"
              visibleLabel={false}
              value={String(map.legislatura)}
              options={terms.map((l) => ({ value: String(l), text: `${l}ª legislatura` }))}
            />
          )
        }
      >
        <div className="mb-3 flex flex-wrap items-end gap-x-4 gap-y-3">
          <div className="flex flex-col gap-1 text-sm">
            <span className="font-medium text-slate-700 dark:text-slate-300">Grupos de voto</span>
            <Alternation
              label="Grupos de voto"
              options={[
                { paramKey: "0", text: "Sem grupos", changes: { grupos: 0 }, active: k === 0 },
                ...map.agrupamentos.map((a) => ({
                  paramKey: String(a.k),
                  text: `${a.k}${a.k === map.kSugerido ? " (sugerido)" : ""}`,
                  changes: { grupos: a.k === map.kSugerido ? null : a.k },
                  active: a.k === k,
                  title: `Silhueta ${index(a.silhueta)}`,
                })),
              ]}
            />
          </div>
          <SingleSelect
            label="Destacar partido"
            arrangement="column"
            all="Nenhum"
            value={party}
            onValueChange={setParty}
            options={parties.map((p) => ({ value: p, text: p }))}
          />
          <label className="flex flex-col gap-1 text-sm">
            <span className="font-medium text-slate-700 dark:text-slate-300">Destacar deputado</span>
            <input type="search" value={name} onChange={(e) => setName(e.target.value)} placeholder="Nome" className="field w-44 py-1.5" />
          </label>
          <label className="flex items-center gap-2 pb-1.5 text-sm">
            <input type="checkbox" className="switch" checked={acronyms} onChange={(e) => setAcronyms(e.target.checked)} />
            Siglas dos partidos
          </label>
        </div>

        {current && (
          <div className="mb-3 flex flex-wrap items-center gap-x-3 gap-y-2">
            <GroupLegend grouping={current} hiddenItems={hiddenItems} toggle={toggle} />
            <span className="muted text-xs">Clique num grupo para escondê-lo. Os grupos saem só dos votos; as cores não representam partidos.</span>
          </div>
        )}

        <ScatterMap map={map} grouping={grouping} hiddenItems={hiddenItems} highlighted={highlighted} acronyms={acronyms} />

        <dl className="mt-4 grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2 lg:grid-cols-4">
          <SummaryNumber label="Deputados no mapa" value={number(map.deputados)} />
          <SummaryNumber label="Votações nominais do Plenário" value={number(map.votacoes)} />
          <SummaryNumber
            label="Variação mostrada no plano"
            value={fraction(map.varianciaExplicada)}
            detail={`eixo 1: ${fraction(map.varianciaX)} · eixo 2: ${fraction(map.varianciaY)}`}
          />
          {current && (
            <SummaryNumber label={`Silhueta com ${current.k} grupos`} value={index(current.silhueta)} detail={silhouetteReading(current.silhueta)} />
          )}
        </dl>

        <div className="mt-5 grid gap-4 border-t border-slate-200 pt-4 text-sm leading-relaxed md:grid-cols-2 dark:border-slate-700">
          <div>
            <h3 className="font-semibold">Como ler</h3>
            <ul className="muted mt-1 list-disc space-y-1 pl-5">
              <li>
                Dois pontos próximos votaram igual na maior parte das votações em comum. Os eixos têm a mesma escala: 0,1 no gráfico equivale a cerca
                de 10 pontos percentuais de discordância.
              </li>
              <li>
                O eixo 1 é a direção que mais separa os deputados e mostra {fraction(map.varianciaX)} da variação. O eixo 2 é a segunda, com{" "}
                {fraction(map.varianciaY)}. Os eixos não têm nome nem sentido político pré-definido, e o sinal deles é arbitrário.
              </li>
              <li>As siglas marcam a posição média dos deputados de cada partido com pelo menos 6 deputados no mapa.</li>
              <li>
                Passe o mouse sobre um ponto para ver o deputado; clique para abrir o perfil. Na tela de toque, toque perto de um ponto para ver o
                deputado e o link para o perfil. Pelo teclado ou leitor de tela, use a{" "}
                <a href="#lista" className="link">
                  lista mais abaixo
                </a>
                .
              </li>
              <li>No celular, o mapa pode ficar de pé, com o eixo 1 na vertical; a escala continua a mesma nos dois eixos.</li>
            </ul>
          </div>
          <div>
            <h3 className="font-semibold">Limitações</h3>
            <ul className="muted mt-1 list-disc space-y-1 pl-5">
              <li>
                O plano mostra {fraction(map.varianciaExplicada)} da variação. Os outros {fraction(1 - map.varianciaExplicada)} não aparecem:
                deputados próximos no plano podem divergir em votações que ele não representa.
              </li>
              <li>Entram só votações nominais do Plenário, contando votos Sim e Não. Abstenções, obstruções e votações simbólicas ficam de fora.</li>
              <li>Deputados que votaram em menos de 10% das votações (mínimo de 20) não aparecem.</li>
              <li>O partido é o atual de cada deputado na legislatura, não o da época de cada voto.</li>
            </ul>
          </div>
        </div>
      </Section>

      <Section
        title="Análise numérica"
        description="Os números por trás do mapa, calculados sobre a concordância nas votações e não sobre as posições no plano."
      >
        <div className="space-y-9">
          <div>
            <h3 className="flex flex-wrap items-center gap-1 font-semibold">
              Quantos grupos? <HowWeCalculate metric="silhueta" period={period} />
            </h3>
            <p className="muted mt-0.5 mb-3 text-sm">
              Silhueta média para cada número de grupos testado: quanto maior, mais separados os grupos. O mapa mostra só 2 ou 3 grupos e sugere o de
              maior silhueta ({map.kSugerido}).
            </p>
            <HorizontalBars
              wideLabel
              bars={map.silhuetas.map((s) => ({
                key: s.k,
                label: `${s.k} grupos`,
                detail: [silhouetteReading(s.valor), s.k === map.kSugerido ? "sugerido" : s.k > GROUPS.length ? "fora do mapa" : null]
                  .filter(Boolean)
                  .join(" · "),
                value: Math.max(0, s.valor),
                text: index(s.valor),
              }))}
            />
          </div>

          {current && grouping != null ? (
            <div>
              <h3 className="flex flex-wrap items-center gap-1 font-semibold">
                Os {current.k} grupos <HowWeCalculate metric="agrupamento" period={period} />
                <HowWeCalculate metric="concordanciaInterna" period={period} />
              </h3>
              <p className="muted mt-0.5 mb-3 text-sm">
                Concordância média entre pares de deputados: dentro do grupo (interna) e com cada um dos outros grupos. O deputado central é o que tem
                a menor distância média até os demais membros do grupo.
              </p>
              <GroupsTable map={map} grouping={grouping} />
            </div>
          ) : (
            <p className="muted text-sm">
              Escolha 2 ou 3 em <span className="font-medium">Grupos de voto</span> para ver a tabela dos grupos.
            </p>
          )}

          <div>
            <h3 className="flex flex-wrap items-center gap-1 font-semibold">
              Partidos <HowWeCalculate metric="concordanciaInterna" period={period} />
            </h3>
            <p className="muted mt-0.5 mb-3 text-sm">
              Partidos com pelo menos 2 deputados no mapa, do maior para o menor. A média em cada eixo é a posição da sigla no mapa
              {current && <>; a última coluna mostra como os deputados do partido se dividem entre os grupos</>}.
            </p>
            <PartiesTable map={map} grouping={grouping} />
          </div>
        </div>
      </Section>

      <Section
        id="lista"
        title="Os mesmos dados em lista"
        description="Deputados por partido, com a posição no mapa, as votações de cada um e o grupo."
      >
        <details ref={list} onToggle={(e) => setListOpen(e.currentTarget.open)}>
          <summary className="link cursor-pointer text-sm">Mostrar a lista ({number(map.pontos.length)} deputados)</summary>
          <div className="mt-3 grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2 lg:grid-cols-3">
            {listOpen &&
              [...parties, null].map((acronym) => {
                const members = map.pontos.filter((p) => p.deputado.partido === acronym);
                if (members.length === 0) return null;
                return (
                  <div key={acronym ?? "-"}>
                    <div className="label mb-1">{acronym ?? "Partido não informado"}</div>
                    <ul className="space-y-0.5">
                      {members.map((p) => (
                        <li key={p.deputado.id}>
                          <Link to={`/deputados/${p.deputado.id}`} className="link">
                            {deputyName(p.deputado)}
                          </Link>{" "}
                          <span className="muted text-xs tabular-nums">
                            ({decimal(p.x, 2)}; {decimal(p.y, 2)}) · {number(p.votacoes)} votações
                          </span>
                          {grouping != null && (
                            <span className="muted ml-1 text-xs">
                              <GroupMark group={p.grupos[grouping]} />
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
      <HowToCite
        title={`Mapa de proximidade de voto na ${map.legislatura}ª legislatura`}
        resources={[...SOURCES.votacoes, ...SOURCES.deputados]}
        years={termYears(references.legislaturas, map.legislatura)}
        effective={{ legislatura: map.legislatura }}
      />
    </div>
  );
}

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
