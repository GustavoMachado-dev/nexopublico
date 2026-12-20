/**
 * Front overlap: pairs of parliamentary fronts that share members (Jaccard index).
 *
 * @module ~/routes/fronts/overlap
 * @layer presentation
 * @route /frentes/sobreposicao
 */
import { useState } from "react";
import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/overlap";
import { Empty } from "~/components/states";
import { Alternation, QuickFilter } from "~/components/filters";
import { HorizontalBars, SequentialScale } from "~/components/charts";
import { HEAT_TEXT, heatColor } from "~/lib/colors";
import { HowWeCalculate, SummaryNumber, Section } from "~/components/ui";
import { fetchFrontOverlap } from "~/server/analyses.server";
import { references } from "~/server/references.server";
import { withCache } from "~/lib/client-cache";
import { fraction, index, number, frontTitle } from "~/lib/format";
import type { Overlap } from "~/types/analyses";
import type { ParliamentaryFrontRef } from "~/types/common";
import { PageMeta } from "~/components/sharing";
import { HowToCite } from "~/components/citation";
import { SOURCES } from "~/lib/citation";

/** Pairs requested from the API: the most overlapping ones, the basis of the matrix, the bars and the search. */
const PAIRS = 150;
const MATRIX_SIZES = [10, 15, 20] as const;
const BARS = 25;

export async function loader({ request }: Route.LoaderArgs) {
  const term = new URL(request.url).searchParams.get("legislatura");
  const [pairs, refs] = await Promise.all([fetchFrontOverlap(request, term, PAIRS), references()]);
  return {
    pairs,
    term: term ? Number(term) : refs.legislaturaAtual,
    terms: refs.legislaturas.map((l) => l.id),
  };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("frentes/sobreposicao", args);

/** Fraction of the smaller front's members who are also in the larger one (1 = the smaller is contained in it). */
const containment = (p: Overlap) => p.membrosEmComum / Math.min(p.membrosA, p.membrosB);

export default function FrontOverlap({ loaderData }: Route.ComponentProps) {
  const { pairs, term, terms } = loaderData;
  const [search] = useSearchParams();
  const [searchTerm, setSearchTerm] = useState("");
  const size = MATRIX_SIZES.find((t) => String(t) === search.get("matriz")) ?? MATRIX_SIZES[0];
  const byContainment = search.get("ordem") === "contencao";
  const period = `${term}ª legislatura`;

  const termPicker = terms.length > 1 && (
    <QuickFilter
      name="legislatura"
      label="Legislatura"
      visibleLabel={false}
      value={String(term)}
      options={terms.map((l) => ({ value: String(l), text: `${l}ª legislatura` }))}
    />
  );

  if (pairs.length === 0)
    return (
      <>
        <PageMeta title="Sobreposição de frentes" />
        <Section title="Sobreposição de frentes" actions={termPicker}>
          <Empty title="Sem frentes suficientes para comparar nesta legislatura" suggestion={null} />
        </Section>
      </>
    );

  const normalize = (s: string) =>
    s
      .normalize("NFD")
      .replace(/\p{Diacritic}/gu, "")
      .toLocaleLowerCase("pt-BR");
  const filter = normalize(searchTerm.trim());
  const house = (f: ParliamentaryFrontRef) => filter.length < 2 || normalize(f.titulo).includes(filter);
  const filteredItems = pairs.filter((p) => house(p.frenteA) || house(p.frenteB));

  const frequency = new Map<number, { front: ParliamentaryFrontRef; times: number }>();
  for (const p of filteredItems) {
    for (const f of [p.frenteA, p.frenteB]) {
      const current = frequency.get(f.id) ?? { front: f, times: 0 };
      current.times += 1;
      frequency.set(f.id, current);
    }
  }
  const fronts = [...frequency.values()]
    .sort((a, b) => b.times - a.times)
    .slice(0, size)
    .map((x) => x.front);
  const pairIndex = new Map(pairs.map((p) => [key(p.frenteA.id, p.frenteB.id), p]));
  const min = Math.min(...pairs.map((p) => p.jaccard));
  // The heat scale runs from the lowest to the highest index shown: on a 0-to-1 scale, the pairs (all above the
  // minimum) would end up the same color.
  const max = Math.max(...pairs.map((p) => p.jaccard));
  const heat = (v: number) => (max > min ? (v - min) / (max - min) : 0.5);
  const sorted = [...filteredItems].sort((a, b) => (byContainment ? containment(b) - containment(a) : b.jaccard - a.jaccard));
  const contained = pairs.filter((p) => containment(p) >= 0.9).length;

  return (
    <div className="space-y-6">
      <PageMeta title="Sobreposição de frentes" />
      <Section
        title="Sobreposição de frentes"
        description={
          <span className="inline-flex flex-wrap items-center gap-1">
            Quais frentes parlamentares reúnem praticamente os mesmos deputados.
            <HowWeCalculate metric="sobreposicaoFrentes" period={period} />
          </span>
        }
        actions={termPicker}
      >
        <div className="grid gap-4 text-sm leading-relaxed md:grid-cols-2">
          <div>
            <h3 className="font-semibold">O que a análise mostra</h3>
            <p className="muted mt-1">
              Uma frente parlamentar é uma associação registrada na Câmara em torno de um tema ou setor, e cada deputado pode aderir a várias. Quando
              duas frentes têm quase os mesmos membros, elas têm a mesma base de apoio. Isso costuma acontecer com frentes do mesmo setor, ou quando
              uma trata de um recorte do tema da outra. A análise ajuda a identificar esses blocos e as frentes que repetem a composição de outras.
            </p>
          </div>
          <div>
            <h3 className="font-semibold">Como ler os números</h3>
            <ul className="muted mt-1 list-disc space-y-1 pl-5">
              <li>
                <span className="font-medium text-slate-800 dark:text-slate-200">Índice de Jaccard</span> (0 a 1): membros em comum ÷ membros das duas
                frentes juntas. Fica alto só quando as duas frentes são parecidas no total.
              </li>
              <li>
                <span className="font-medium text-slate-800 dark:text-slate-200">Da menor na maior</span>: parte dos membros da frente menor que
                também está na maior. Perto de 100%, a menor está quase contida na maior, mesmo que o Jaccard seja baixo por causa da diferença de
                tamanho.
              </li>
              <li>Ser membro significa ter aderido à frente. A adesão não mede atuação nem votos.</li>
            </ul>
          </div>
        </div>
        <dl className="mt-4 grid gap-x-6 gap-y-3 border-t border-slate-200 pt-4 text-sm sm:grid-cols-3 dark:border-slate-700">
          <SummaryNumber label="Pares analisados" value={number(pairs.length)} detail="os mais sobrepostos, entre frentes com 20 membros ou mais" />
          <SummaryNumber label="Maior índice de Jaccard" value={index(max)} detail={pairTitle(pairs[0])} />
          <SummaryNumber
            label="Pares com a menor quase contida na maior"
            value={number(contained)}
            detail="90% ou mais dos membros da menor também estão na maior"
          />
        </dl>
      </Section>

      <div className="flex flex-wrap items-end gap-x-4 gap-y-3">
        <label className="flex flex-col gap-1 text-sm">
          <span className="font-medium text-slate-700 dark:text-slate-300">Filtrar por frente</span>
          <input
            type="search"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            placeholder="Ex.: agropecuária, saúde"
            className="field w-64 py-1.5"
          />
        </label>
        <div className="flex flex-col gap-1 text-sm">
          <span className="font-medium text-slate-700 dark:text-slate-300">Frentes no mapa de calor</span>
          <Alternation
            label="Frentes no mapa de calor"
            options={MATRIX_SIZES.map((t) => ({
              paramKey: String(t),
              text: String(t),
              changes: { matriz: t === MATRIX_SIZES[0] ? null : t },
              active: t === size,
            }))}
          />
        </div>
        <div className="flex flex-col gap-1 text-sm">
          <span className="font-medium text-slate-700 dark:text-slate-300">Ordenar pares por</span>
          <Alternation
            label="Ordenar pares por"
            options={[
              { paramKey: "jaccard", text: "Índice de Jaccard", changes: { ordem: null }, active: !byContainment },
              { paramKey: "contencao", text: "Da menor na maior", changes: { ordem: "contencao" }, active: byContainment },
            ]}
          />
        </div>
        {filter.length >= 2 && (
          <p className="muted pb-1.5 text-sm">
            {number(filteredItems.length)} de {number(pairs.length)} pares envolvem frentes com “{searchTerm.trim()}” no nome.
          </p>
        )}
      </div>

      {filteredItems.length === 0 ? (
        <Empty title="Nenhum par com essa frente entre os mais sobrepostos" suggestion="Tente outro termo." />
      ) : (
        <>
          <Section
            title="Mapa de calor"
            description={`As ${number(fronts.length)} frentes que mais aparecem entre os pares${filter.length >= 2 ? " filtrados" : ""}. Cada célula é o índice de Jaccard do par, do verde (menor índice mostrado) ao vermelho (maior): quanto mais quente, mais membros em comum.`}
          >
            <div className="mb-3">
              <SequentialScale label="Índice de Jaccard" min={min} max={max} color={(v) => heatColor(heat(v))} format={index} />
            </div>
            <div className="overflow-x-auto" tabIndex={0} role="region" aria-label="Mapa de calor">
              <table className="border-separate border-spacing-0.5 text-xs">
                <caption className="sr-only">Mapa de calor: índice de Jaccard e membros em comum de cada par de frentes</caption>
                <thead>
                  <tr>
                    <th />
                    {fronts.map((f, i) => (
                      <th key={f.id} scope="col" className="w-12 text-center font-semibold" title={f.titulo}>
                        <Link to={`/frentes/${f.id}`} className="block rounded hover:underline" aria-label={f.titulo}>
                          {i + 1}
                        </Link>
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {fronts.map((line, i) => (
                    <tr key={line.id}>
                      <th scope="row" className="max-w-72 pr-2 text-left font-normal">
                        <Link to={`/frentes/${line.id}`} className="line-clamp-1 hover:underline" title={line.titulo}>
                          <span className="font-semibold">{i + 1}.</span> {frontTitle(line.titulo)}
                        </Link>
                      </th>
                      {fronts.map((column) => {
                        if (column.id === line.id) return <td key={column.id} className="h-10 w-12 rounded bg-slate-100 dark:bg-slate-800" />;
                        const pair = pairIndex.get(key(line.id, column.id));
                        return (
                          <td
                            key={column.id}
                            className="h-10 w-12 rounded text-center tabular-nums"
                            style={pair ? { backgroundColor: heatColor(heat(pair.jaccard)), color: HEAT_TEXT } : undefined}
                            title={
                              pair
                                ? `${line.titulo} × ${column.titulo}: Jaccard ${index(pair.jaccard)}, ${number(pair.membrosEmComum)} em comum, ${fraction(containment(pair), 0)} da menor na maior`
                                : `Abaixo de ${index(min)}`
                            }
                          >
                            {pair ? (
                              <>
                                {index(pair.jaccard)}
                                <span className="sr-only">, {number(pair.membrosEmComum)} em comum</span>
                              </>
                            ) : (
                              <>
                                <span className="muted" aria-hidden="true">
                                  ·
                                </span>
                                <span className="sr-only">abaixo de {index(min)}</span>
                              </>
                            )}
                          </td>
                        );
                      })}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <p className="muted mt-3 text-xs">
              Células com “·”: índice abaixo de {index(min)}, fora dos {number(pairs.length)} pares mais sobrepostos. Passe o mouse sobre uma célula
              para ver os membros em comum.
            </p>
          </Section>

          <Section
            title={byContainment ? "Pares em que a menor frente está mais contida na maior" : "Pares com mais membros em comum"}
            description={`Os ${number(Math.min(BARS, sorted.length))} primeiros. Entre parênteses, o número de membros de cada frente.`}
          >
            <HorizontalBars
              wideLabel
              bars={sorted.slice(0, BARS).map((p) => ({
                key: key(p.frenteA.id, p.frenteB.id),
                label: (
                  <span className="whitespace-normal">
                    <Link to={`/frentes/${p.frenteA.id}`} className="hover:underline">
                      {frontTitle(p.frenteA.titulo)}
                    </Link>{" "}
                    <span className="muted text-xs tabular-nums">({number(p.membrosA)})</span> <span className="muted">×</span>{" "}
                    <Link to={`/frentes/${p.frenteB.id}`} className="hover:underline">
                      {frontTitle(p.frenteB.titulo)}
                    </Link>{" "}
                    <span className="muted text-xs tabular-nums">({number(p.membrosB)})</span>
                  </span>
                ),
                detail: byContainment
                  ? `${number(p.membrosEmComum)} em comum · Jaccard ${index(p.jaccard)}`
                  : `${number(p.membrosEmComum)} em comum · ${fraction(containment(p), 0)} da menor na maior`,
                value: byContainment ? containment(p) : p.jaccard,
                text: byContainment ? fraction(containment(p), 0) : `Jaccard ${index(p.jaccard)}`,
              }))}
            />
          </Section>
        </>
      )}
      <HowToCite title={`Sobreposição de frentes na ${term}ª legislatura`} resources={SOURCES.frentes} effective={{ legislatura: term }} />
    </div>
  );
}

const key = (a: number, b: number) => (a < b ? `${a}-${b}` : `${b}-${a}`);

const pairTitle = (p: Overlap) => `${frontTitle(p.frenteA.titulo)} × ${frontTitle(p.frenteB.titulo)}`;

export { ErrorBoundary, shouldRevalidate } from "~/lib/route";
