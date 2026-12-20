/**
 * Allowance (CEAP) outlier lab. The accepted parameters mirror the backend's (fixed lists per method);
 * a parameter in the URL that is not on the list falls back to the method's default instead of becoming an error.
 *
 * @module ~/components/outliers
 * @layer presentation
 */
import { Link } from "react-router";
import { Legend } from "./charts";
import { decimal, currency, compactCurrency, number, percentage } from "~/lib/format";
import { useLinkWithParameters } from "~/lib/use-parameters";
import type { CategoryOutliers, OutlierScale, OutlierLab, OutlierMethod } from "~/types/analyses";

/** Outlier methods the backend accepts, with their parameter values and the default of each. */
export const METHODS: Record<OutlierMethod, { name: string; short: string; parameters: number[]; defaultValue: number; parameterLabel: string }> = {
  MAD: {
    name: "Desvio absoluto mediano (z robusto)",
    short: "MAD",
    parameters: [2.5, 3, 3.5, 5],
    defaultValue: 3.5,
    parameterLabel: "z acima de",
  },

  IQR: {
    name: "Intervalo interquartil (cerca de Tukey)",
    short: "IQR",
    parameters: [1.5, 3],
    defaultValue: 1.5,
    parameterLabel: "k",
  },

  PERCENTIL: {
    name: "Percentil",
    short: "Percentil",
    parameters: [95, 99, 99.5, 99.9],
    defaultValue: 99,
    parameterLabel: "acima do percentil",
  },
};

/** Outlier criterion: method, parameter and scale (the URL and API parameters keep their Portuguese names). */
export type Criterion = {
  metodo: OutlierMethod;
  parametro: number;
  escala: OutlierScale;
};

/** Criterion from the URL, corrected to a combination the API accepts. Nothing in the URL: the site's rule. */
export function criterionFromUrl(search: URLSearchParams): Criterion {
  const m = (search.get("metodo") ?? "").toUpperCase();
  const method: OutlierMethod = m in METHODS ? (m as OutlierMethod) : "MAD";
  const p = Number(search.get("parametro"));
  const parameter = METHODS[method].parameters.includes(p) ? p : METHODS[method].defaultValue;
  const scale: OutlierScale = search.get("escala")?.toUpperCase() === "LOG" ? "LOG" : "VALOR";
  return { metodo: method, parametro: parameter, escala: scale };
}

/**
 * Whether the criterion is the site's rule (MAD 3.5 on values), the one behind the "acima do padrão" badge.
 *
 * @param c - Criterion to check.
 */
export const isSiteRule = (c: Criterion) => c.metodo === "MAD" && c.parametro === 3.5 && c.escala === "VALOR";

/**
 * Parameter as shown to the visitor: an ordinal for percentiles, a decimal otherwise.
 *
 * @param method - Outlier method.
 * @param p - Parameter value.
 */
export const parameterText = (method: OutlierMethod, p: number) => (method === "PERCENTIL" ? `${decimal(p, p % 1 ? 1 : 0)}º` : decimal(p, 1));

interface CriterionExplanationProps {
  criterion: Criterion;
}

/** What the chosen criterion means, in one sentence with the formula. */
export function CriterionExplanation({ criterion }: CriterionExplanationProps) {
  const k = parameterText(criterion.metodo, criterion.parametro);
  const log = criterion.escala === "LOG";
  const x = log ? "log(valor)" : "valor";

  return (
    <div className="text-sm leading-relaxed">
      {criterion.metodo === "MAD" && (
        <p>
          Incomum quando{" "}
          <code className="text-xs">
            0,6745 × ({x} − mediana) ÷ MAD &gt; {k}
          </code>
          . O MAD é a mediana das distâncias até a mediana: como a mediana, não é puxado pelos próprios valores extremos. Com MAD zero (mais da metade
          dos lançamentos com o mesmo valor), vale o percentil 90.
        </p>
      )}
      {criterion.metodo === "IQR" && (
        <p>
          Incomum quando{" "}
          <code className="text-xs">
            {x} &gt; Q3 + {k} × (Q3 − Q1)
          </code>
          , em que Q1 e Q3 são os valores que deixam 25% e 75% dos lançamentos abaixo.{" "}
          {criterion.parametro === 3 ? "Com k = 3, só os extremos." : "Com k = 1,5, a cerca clássica de Tukey."}
        </p>
      )}
      {criterion.metodo === "PERCENTIL" && (
        <p>
          Incomum quando o valor passa do percentil {k} da categoria. Marca sempre cerca de {percentage(100 - criterion.parametro, 1)} dos lançamentos
          de cada categoria, haja ou não valores fora do comum: serve de referência, não de detector.
        </p>
      )}
      {criterion.metodo !== "PERCENTIL" && (
        <p className="muted mt-1">
          {log
            ? "Escala logarítmica: o método é aplicado ao logaritmo dos valores. Como valores em reais são assimétricos (muitos pequenos, poucos grandes), no log a cauda natural da distribuição deixa de parecer incomum."
            : "Escala de valor: o método é aplicado aos valores em reais. Em categorias muito assimétricas, a cauda natural da distribuição tende a ser marcada como incomum; compare com a escala logarítmica."}
        </p>
      )}
    </div>
  );
}

// ---------------------------------------------------------------- distribution by category

/** Logarithmic axis in reais shared by all rows, with ticks at powers of 10. */
function logAxis(min: number, max: number) {
  const a = Math.log10(Math.max(min, 0.01));
  const b = Math.log10(Math.max(max, min * 10));
  // Clamped to the edges: a threshold above the largest expense entry sits against the right edge.
  const position = (v: number) => pct(Math.min(100, Math.max(0, ((Math.log10(Math.max(v, 0.01)) - a) / (b - a)) * 100)));
  const marks: number[] = [];
  for (let e = Math.ceil(a); e <= Math.floor(b); e++) marks.push(10 ** e);
  return { position, marks };
}

const BOX_COLOR = "bg-accent-200 border-accent-500 dark:bg-accent-900 dark:border-accent-400";

interface CategoryDistributionProps {
  lab: OutlierLab;
}

/**
 * One row per category, all on the same logarithmic axis: the thin line runs from the smallest to the largest
 * expense entry, the box from Q1 to Q3, the mark inside the box is the median and the vertical bar is the unusual
 * amount threshold.
 */
export function CategoryDistribution({ lab }: CategoryDistributionProps) {
  const linkWith = useLinkWithParameters();
  const min = Math.min(...lab.categorias.map((c) => c.minimo).filter((v) => v > 0));
  const max = Math.max(...lab.categorias.map((c) => c.maximo));
  const { position, marks } = logAxis(min, max);

  return (
    <figure>
      <Legend
        className="mb-3"
        items={[
          { color: "bg-slate-500", label: "Linha: do menor ao maior lançamento" },
          { color: `border ${BOX_COLOR}`, label: "Caixa: metade central (Q1 a Q3)" },
          { color: "bg-slate-900 dark:bg-slate-100", label: "Traço fino: mediana" },
          { color: "bg-accent-700 dark:bg-accent-300", label: "Barra grossa: limite (acima dele, incomum)" },
        ]}
      />
      <ol className="space-y-1.5">
        {lab.categorias.map((c) => {
          const active = lab.categoria === c.id;
          return (
            <li key={c.id}>
              <Link
                to={linkWith({ categoria: active ? null : c.id, pagina: null })}
                preventScrollReset
                className={`grid items-center gap-x-3 rounded-md px-1 py-1 text-sm hover:bg-slate-100 sm:grid-cols-[minmax(0,17rem)_1fr_8.5rem] dark:hover:bg-slate-800/60 ${active ? "bg-accent-50 dark:bg-accent-950/50" : ""}`}
                title={categoryDescription(c)}
                aria-current={active ? "true" : undefined}
              >
                <span className="min-w-0 leading-snug">{categoryName(c.nome)}</span>
                <span className="relative h-5" aria-hidden="true">
                  <span
                    className="absolute top-1/2 h-px bg-slate-500"
                    style={{ left: `${position(c.minimo)}%`, width: `${pct(position(c.maximo) - position(c.minimo))}%` }}
                  />
                  <span
                    className={`absolute top-1 bottom-1 rounded-sm border ${BOX_COLOR}`}
                    style={{ left: `${position(c.q1)}%`, width: `${pct(Math.max(0.4, position(c.q3) - position(c.q1)))}%` }}
                  />
                  <span className="absolute top-0.5 bottom-0.5 w-0.5 bg-slate-900 dark:bg-slate-100" style={{ left: `${position(c.mediana)}%` }} />
                  {c.limite != null && (
                    <span
                      className="absolute top-0 bottom-0 w-1 rounded-sm bg-accent-700 dark:bg-accent-300"
                      style={{ left: `${position(c.limite)}%` }}
                    />
                  )}
                </span>
                <span className="text-right text-xs tabular-nums">
                  {c.limite == null ? (
                    <span className="muted">não avaliada (n &lt; 30)</span>
                  ) : (
                    <>
                      <span className="font-medium">{number(c.acima)}</span> <span className="muted">de {number(c.lancamentos)}</span>
                    </>
                  )}
                </span>
              </Link>
            </li>
          );
        })}
      </ol>
      <div className="mt-1 grid gap-x-3 sm:grid-cols-[minmax(0,17rem)_1fr_8.5rem]" aria-hidden="true">
        <span className="hidden sm:block" />
        <span className="relative h-5 text-[0.6875rem]">
          {marks.map((m) => (
            <span key={m} className="muted absolute -translate-x-1/2 whitespace-nowrap tabular-nums" style={{ left: `${position(m)}%` }}>
              {axisValue(m)}
            </span>
          ))}
        </span>
      </div>
      <figcaption className="muted mt-2 text-xs">
        Eixo em escala logarítmica (cada marca vale 10 vezes a anterior), comum a todas as categorias. À direita, lançamentos incomuns de cada
        categoria. Clique numa categoria para ver o histograma dela e filtrar a lista.
      </figcaption>
    </figure>
  );
}

/** Percentage with 2 decimals: with more, server and browser serialize the style differently (hydration error). */
const pct = (v: number) => Math.round(v * 100) / 100;

/** Below R$ 1 the compact format would round to "R$ 0". */
const axisValue = (v: number) => (v < 1 ? currency(v) : compactCurrency(v));

function categoryDescription(c: CategoryOutliers) {
  return [
    `${c.nome}: ${number(c.lancamentos)} lançamentos`,
    `menor ${currency(c.minimo)} · Q1 ${currency(c.q1)} · mediana ${currency(c.mediana)} · Q3 ${currency(c.q3)} · maior ${currency(c.maximo)}`,
    c.limite == null ? "não avaliada: menos de 30 lançamentos" : `limite ${currency(c.limite)} · ${number(c.acima)} acima`,
  ].join("\n");
}

/** The Chamber's names come in uppercase and sometimes with a trailing period. */
export function categoryName(name: string) {
  const t = name.replace(/\.$/, "").toLocaleLowerCase("pt-BR");
  return t.charAt(0).toLocaleUpperCase("pt-BR") + t.slice(1);
}

// ---------------------------------------------------------------- histogram

interface CategoryHistogramProps {
  category: CategoryOutliers;
  bins: OutlierLab["histograma"];
}

/**
 * Category histogram in logarithmic bins. The height uses a square root (stated on the axis), so the few tail bins,
 * where the unusual amounts are, do not vanish next to the full bins.
 */
export function CategoryHistogram({ category, bins }: CategoryHistogramProps) {
  const largest = Math.max(...bins.map((f) => f.total), 1);
  const height = (n: number) => (n === 0 ? 0 : pct(Math.max(1.5, (Math.sqrt(n) / Math.sqrt(largest)) * 100)));
  const a = Math.log10(bins[0].inicio);
  const b = Math.log10(bins[bins.length - 1].fim);
  const position = (v: number) => pct(((Math.log10(v) - a) / (b - a)) * 100);
  const marks = [bins[0].inicio, category.mediana, bins[bins.length - 1].fim];

  return (
    <figure>
      <Legend
        className="mb-3"
        items={[
          { color: "bg-slate-500", label: "Lançamentos dentro do limite" },
          { color: "bg-accent-600 dark:bg-accent-400", label: "Acima do limite (incomuns)" },
          {
            color: "bg-accent-700 dark:bg-accent-300",
            label: category.limite != null ? `Linha vertical: limite de ${currency(category.limite)}` : "Sem limite",
          },
        ]}
      />
      <div className="flex gap-2">
        <div className="muted flex h-48 flex-col justify-between text-right text-[0.6875rem] tabular-nums" aria-hidden="true">
          <span>{number(largest)}</span>
          <span>{number(Math.round(largest / 4))}</span>
          <span>0</span>
        </div>
        <div className="relative flex-1">
          <ol className="flex h-48 items-end gap-px border-b border-slate-300 dark:border-slate-600">
            {bins.map((f) => (
              <li
                key={f.inicio}
                className="flex h-full flex-1 flex-col justify-end"
                title={`${currency(f.inicio)} a ${currency(f.fim)}: ${number(f.total)} lançamentos${f.acima ? `, ${number(f.acima)} acima do limite` : ""}`}
              >
                <span className="sr-only">
                  {currency(f.inicio)} a {currency(f.fim)}: {number(f.total)} lançamentos, {number(f.acima)} acima do limite
                </span>
                {/* The bottom border, in the card color, separates the two stacked segments (WCAG 1.4.11). */}
                {f.acima > 0 && (
                  <span
                    className={`w-full rounded-t-sm bg-accent-600 dark:bg-accent-400 ${f.total > f.acima ? "border-b border-white dark:border-slate-900" : ""}`}
                    style={{ height: `${pct(height(f.total) * (f.acima / f.total))}%` }}
                  />
                )}
                {f.total - f.acima > 0 && (
                  <span
                    className={`w-full bg-slate-500 ${f.acima > 0 ? "" : "rounded-t-sm"}`}
                    style={{ height: `${pct(height(f.total) * ((f.total - f.acima) / f.total))}%` }}
                  />
                )}
              </li>
            ))}
          </ol>
          {category.limite != null && category.limite >= bins[0].inicio && category.limite <= bins[bins.length - 1].fim && (
            <span
              aria-hidden="true"
              className="absolute top-0 bottom-0 w-0.5 bg-accent-700 dark:bg-accent-300"
              style={{ left: `${position(category.limite)}%` }}
            />
          )}
          <div className="relative mt-1 h-4 text-[0.6875rem]" aria-hidden="true">
            {marks.map((m, i) => (
              <span
                key={m}
                className={`muted absolute whitespace-nowrap tabular-nums ${i === 0 ? "" : i === marks.length - 1 ? "-translate-x-full" : "-translate-x-1/2"}`}
                style={{ left: `${position(m)}%` }}
              >
                {axisValue(m)}
                {i === 1 && " (mediana)"}
              </span>
            ))}
          </div>
        </div>
      </div>
      <figcaption className="muted mt-3 text-xs">
        Valor do lançamento em escala logarítmica (faixas de largura igual no log); altura em escala de raiz quadrada, para as faixas com poucos
        lançamentos continuarem visíveis. Passe o mouse sobre uma barra para ver a faixa e as contagens.
      </figcaption>
    </figure>
  );
}
