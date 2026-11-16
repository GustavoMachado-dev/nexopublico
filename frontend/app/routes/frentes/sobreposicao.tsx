import { useState } from "react";
import { Link, useSearchParams } from "react-router";
import type { Route } from "./+types/sobreposicao";
import { Empty } from "~/components/estados";
import { Alternation, QuickFilter } from "~/components/filtros";
import { HorizontalBars, SequentialScale } from "~/components/graficos";
import { heatColor, heatText } from "~/lib/cores";
import { HowWeCalculate, SummaryNumber, Section } from "~/components/ui";
import { fetchFrontOverlap } from "~/server/analises.server";
import { references } from "~/server/referencias.server";
import { withCache } from "~/lib/cache-cliente";
import { fraction, index, number, frontTitle } from "~/lib/formato";
import type { Overlap } from "~/types/analises";
import type { ParliamentaryFrontRef } from "~/types/comum";
import { PageMeta } from "~/components/compartilhamento";
import { HowToCite } from "~/components/citacao";
import { SOURCES } from "~/lib/citacao";

/** Pairs requested from the API: the most overlapping ones, the basis of the matrix, the bars and the search. */
const PAIRS = 150;
const MATRIX_SIZES = [10, 15, 20] as const;
const BARS = 25;

export async function loader({ request }: Route.LoaderArgs) {
  const term = new URL(request.url).searchParams.get("legislatura");
  const [pairs, refs] = await Promise.all([fetchFrontOverlap(request, term, PAIRS), references()]);
  return {
    pares: pairs,
    legislatura: term ? Number(term) : refs.legislaturaAtual,
    legislaturas: refs.legislaturas.map((l) => l.id),
  };
}

export const clientLoader = (args: Route.ClientLoaderArgs) => withCache("frentes/sobreposicao", args);

/** Fraction of the smaller front's members who are also in the larger one (1 = the smaller is contained in it). */
const containment = (p: Overlap) => p.membrosEmComum / Math.min(p.membrosA, p.membrosB);

export default function FrontOverlap({ loaderData }: Route.ComponentProps) {
  const { pares: pairs, legislatura: term, legislaturas: terms } = loaderData;
  const [search] = useSearchParams();
  const [searchTerm, setSearchTerm] = useState("");
  const size = MATRIX_SIZES.find((t) => String(t) === search.get("matriz")) ?? MATRIX_SIZES[0];
  const byContainment = search.get("ordem") === "contencao";
  const period = `${term}ª legislatura`;

  const termPicker = terms.length > 1 && (
    <QuickFilter
      nome="legislatura"
      rotulo="Legislatura"
      rotuloVisivel={false}
      valor={String(term)}
      opcoes={terms.map((l) => ({ valor: String(l), texto: `${l}ª legislatura` }))}
    />
  );

  if (pairs.length === 0)
    return (
      <>
        <PageMeta titulo="Sobreposição de frentes" />
        <Section titulo="Sobreposição de frentes" acoes={termPicker}>
          <Empty titulo="Sem frentes suficientes para comparar nesta legislatura" sugestao={null} />
        </Section>
      </>
    );

  const normalize = (s: string) => s.normalize("NFD").replace(/\p{Diacritic}/gu, "").toLocaleLowerCase("pt-BR");
  const filter = normalize(searchTerm.trim());
  const house = (f: ParliamentaryFrontRef) => filter.length < 2 || normalize(f.titulo).includes(filter);
  const filteredItems = pairs.filter((p) => house(p.frenteA) || house(p.frenteB));

  const frequency = new Map<number, { frente: ParliamentaryFrontRef; vezes: number }>();
  for (const p of filteredItems) {
    for (const f of [p.frenteA, p.frenteB]) {
      const current = frequency.get(f.id) ?? { frente: f, vezes: 0 };
      current.vezes += 1;
      frequency.set(f.id, current);
    }
  }
  const fronts = [...frequency.values()]
    .sort((a, b) => b.vezes - a.vezes)
    .slice(0, size)
    .map((x) => x.frente);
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
      <PageMeta titulo="Sobreposição de frentes" />
      <Section
        titulo="Sobreposição de frentes"
        descricao={
          <span className="inline-flex flex-wrap items-center gap-1">
            Quais frentes parlamentares reúnem praticamente os mesmos deputados.
            <HowWeCalculate metrica="sobreposicaoFrentes" periodo={period} />
          </span>
        }
        acoes={termPicker}
      >
        <div className="grid gap-4 text-sm leading-relaxed md:grid-cols-2">
          <div>
            <h3 className="font-semibold">O que a análise mostra</h3>
            <p className="suave mt-1">
              Uma frente parlamentar é uma associação registrada na Câmara em torno de um tema ou setor, e cada deputado pode aderir a
              várias. Quando duas frentes têm quase os mesmos membros, elas têm a mesma base de apoio. Isso costuma acontecer com
              frentes do mesmo setor, ou quando uma trata de um recorte do tema da outra. A análise ajuda a identificar esses blocos e
              as frentes que repetem a composição de outras.
            </p>
          </div>
          <div>
            <h3 className="font-semibold">Como ler os números</h3>
            <ul className="suave mt-1 list-disc space-y-1 pl-5">
              <li>
                <span className="font-medium text-slate-800 dark:text-slate-200">Índice de Jaccard</span> (0 a 1): membros em comum ÷
                membros das duas frentes juntas. Fica alto só quando as duas frentes são parecidas no total.
              </li>
              <li>
                <span className="font-medium text-slate-800 dark:text-slate-200">Da menor na maior</span>: parte dos membros da frente
                menor que também está na maior. Perto de 100%, a menor está quase contida na maior, mesmo que o Jaccard seja baixo
                por causa da diferença de tamanho.
              </li>
              <li>Ser membro significa ter aderido à frente. A adesão não mede atuação nem votos.</li>
            </ul>
          </div>
        </div>
        <dl className="mt-4 grid gap-x-6 gap-y-3 border-t border-slate-200 pt-4 text-sm sm:grid-cols-3 dark:border-slate-700">
          <SummaryNumber rotulo="Pares analisados" valor={number(pairs.length)} detalhe="os mais sobrepostos, entre frentes com 20 membros ou mais" />
          <SummaryNumber rotulo="Maior índice de Jaccard" valor={index(max)} detalhe={pairTitle(pairs[0])} />
          <SummaryNumber
            rotulo="Pares com a menor quase contida na maior"
            valor={number(contained)}
            detalhe="90% ou mais dos membros da menor também estão na maior"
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
            className="campo w-64 py-1.5"
          />
        </label>
        <div className="flex flex-col gap-1 text-sm">
          <span className="font-medium text-slate-700 dark:text-slate-300">Frentes no mapa de calor</span>
          <Alternation
            rotulo="Frentes no mapa de calor"
            opcoes={MATRIX_SIZES.map((t) => ({
              chave: String(t),
              texto: String(t),
              mudancas: { matriz: t === MATRIX_SIZES[0] ? null : t },
              ativa: t === size,
            }))}
          />
        </div>
        <div className="flex flex-col gap-1 text-sm">
          <span className="font-medium text-slate-700 dark:text-slate-300">Ordenar pares por</span>
          <Alternation
            rotulo="Ordenar pares por"
            opcoes={[
              { chave: "jaccard", texto: "Índice de Jaccard", mudancas: { ordem: null }, ativa: !byContainment },
              { chave: "contencao", texto: "Da menor na maior", mudancas: { ordem: "contencao" }, ativa: byContainment },
            ]}
          />
        </div>
        {filter.length >= 2 && (
          <p className="suave pb-1.5 text-sm">
            {number(filteredItems.length)} de {number(pairs.length)} pares envolvem frentes com “{searchTerm.trim()}” no nome.
          </p>
        )}
      </div>

      {filteredItems.length === 0 ? (
        <Empty titulo="Nenhum par com essa frente entre os mais sobrepostos" sugestao="Tente outro termo." />
      ) : (
        <>
          <Section
            titulo="Mapa de calor"
            descricao={`As ${number(fronts.length)} frentes que mais aparecem entre os pares${filter.length >= 2 ? " filtrados" : ""}. Cada célula é o índice de Jaccard do par, do verde (menor índice mostrado) ao vermelho (maior): quanto mais quente, mais membros em comum.`}
          >
            <div className="mb-3">
              <SequentialScale rotulo="Índice de Jaccard" min={min} max={max} cor={(v) => heatColor(heat(v))} formatar={index} />
            </div>
            <div className="overflow-x-auto">
              <table className="border-separate border-spacing-0.5 text-xs">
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
                            style={pair ? { backgroundColor: heatColor(heat(pair.jaccard)), color: heatText(heat(pair.jaccard)) } : undefined}
                            title={
                              pair
                                ? `${line.titulo} × ${column.titulo}: Jaccard ${index(pair.jaccard)}, ${number(pair.membrosEmComum)} em comum, ${fraction(containment(pair), 0)} da menor na maior`
                                : `Abaixo de ${index(min)}`
                            }
                          >
                            {pair ? index(pair.jaccard) : <span className="suave">·</span>}
                          </td>
                        );
                      })}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <p className="suave mt-3 text-xs">
              Células com “·”: índice abaixo de {index(min)}, fora dos {number(pairs.length)} pares mais sobrepostos. Passe o mouse
              sobre uma célula para ver os membros em comum.
            </p>
          </Section>

          <Section
            titulo={byContainment ? "Pares em que a menor frente está mais contida na maior" : "Pares com mais membros em comum"}
            descricao={`Os ${number(Math.min(BARS, sorted.length))} primeiros. Entre parênteses, o número de membros de cada frente.`}
          >
            <HorizontalBars
              rotuloLargo
              barras={sorted.slice(0, BARS).map((p) => ({
                chave: key(p.frenteA.id, p.frenteB.id),
                rotulo: (
                  <span className="whitespace-normal">
                    <Link to={`/frentes/${p.frenteA.id}`} className="hover:underline">
                      {frontTitle(p.frenteA.titulo)}
                    </Link>{" "}
                    <span className="suave text-xs tabular-nums">({number(p.membrosA)})</span> <span className="suave">×</span>{" "}
                    <Link to={`/frentes/${p.frenteB.id}`} className="hover:underline">
                      {frontTitle(p.frenteB.titulo)}
                    </Link>{" "}
                    <span className="suave text-xs tabular-nums">({number(p.membrosB)})</span>
                  </span>
                ),
                detalhe: byContainment
                  ? `${number(p.membrosEmComum)} em comum · Jaccard ${index(p.jaccard)}`
                  : `${number(p.membrosEmComum)} em comum · ${fraction(containment(p), 0)} da menor na maior`,
                valor: byContainment ? containment(p) : p.jaccard,
                texto: byContainment ? fraction(containment(p), 0) : `Jaccard ${index(p.jaccard)}`,
              }))}
            />
          </Section>
        </>
      )}
      <HowToCite titulo={`Sobreposição de frentes na ${term}ª legislatura`} recursos={SOURCES.frentes} efetivos={{ legislatura: term }} />
    </div>
  );
}

const key = (a: number, b: number) => (a < b ? `${a}-${b}` : `${b}-${a}`);

const pairTitle = (p: Overlap) => `${frontTitle(p.frenteA.titulo)} × ${frontTitle(p.frenteB.titulo)}`;

export { ErrorBoundary, shouldRevalidate } from "~/lib/rota";
