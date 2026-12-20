/**
 * Comparison charts: they show a value among all the others instead of just the number. Marks positioned in
 * percentages (HTML) and strokes in a stretched SVG: text stays sharp at any width and everything is rendered on
 * the server. Each mark has a tooltip with its value; the text beside or below gives the numbers for those who
 * cannot see the chart.
 *
 * @module ~/components/comparison
 * @layer presentation
 */
import { Link } from "react-router";
import { HEAT_BINS } from "~/lib/colors";
import { kernelDensityEstimate, fractionBelow, quantile } from "~/lib/statistics";
import { FULL_MONTHS, number, percentage, deputyTitle } from "~/lib/format";

/** Position of v between lo and hi, as a percentage (0 to 100). */
function pos(v: number, lo: number, hi: number) {
  return hi === lo ? 50 : Math.min(100, Math.max(0, ((v - lo) / (hi - lo)) * 100));
}

// ---------------------------------------------------------------- single-metric comparison

interface MetricComparisonProps {
  value: number;
  chamberMedian: number | null;
  partyMedian: number | null;
  partyAcronym: string;
  scale: "percentage" | "count";
  format: (v: number) => string;
  distribution?: readonly number[];
  /** The deputy's sex as the Chamber publishes it, for the title of the highlighted bar; unknown: "Parlamentar". */
  sex?: string | null;
}

/**
 * The deputy and the Chamber and party medians as bars with the value written out (percentages on their true scale,
 * 0 to 100%; counts from zero to the largest of the three), followed by the answer in text: the position among
 * deputies and the difference from the Chamber median.
 *
 * @param distribution - The metric's values across the legislative term's deputies (the basis of the medians), used
 *                     for the position.
 */
export function MetricComparison({ value, chamberMedian, partyMedian, partyAcronym, scale, format, distribution, sex }: MetricComparisonProps) {
  const items = [
    { label: deputyTitle(sex), value, highlight: true },
    ...(chamberMedian != null ? [{ label: "Mediana da Câmara", value: chamberMedian, highlight: false }] : []),
    ...(partyMedian != null ? [{ label: `Mediana do ${partyAcronym}`, value: partyMedian, highlight: false }] : []),
  ];
  const max = scale === "percentage" ? 100 : Math.max(...items.map((i) => i.value), 0) || 1;

  const sentences: string[] = [];
  if (distribution && distribution.length > 0) {
    const smaller = distribution.filter((v) => v < value).length;
    sentences.push(`Maior que ${percentage((smaller / distribution.length) * 100, 0)} dos ${number(distribution.length)} deputados`);
  }
  if (chamberMedian != null) {
    if (scale === "percentage") {
      const d = value - chamberMedian;
      sentences.push(
        Math.abs(d) < 0.05
          ? "igual à mediana da Câmara"
          : `${d.toLocaleString("pt-BR", { minimumFractionDigits: 1, maximumFractionDigits: 1 }).replace("-", "")} pontos percentuais ${d > 0 ? "acima" : "abaixo"} da mediana da Câmara`,
      );
    } else if (chamberMedian > 0) {
      const d = (value / chamberMedian - 1) * 100;
      sentences.push(
        Math.abs(d) < 0.5 ? "igual à mediana da Câmara" : `${percentage(Math.abs(d), 0)} ${d > 0 ? "acima" : "abaixo"} da mediana da Câmara`,
      );
    }
  }

  return (
    <div className="mt-3 flex flex-col gap-3">
      <dl className="grid grid-cols-[auto_1fr_auto] items-center gap-x-3 gap-y-1.5 text-xs">
        {items.map((i) => (
          <div key={i.label} className="contents">
            <dt className={i.highlight ? "font-medium" : "muted"}>{i.label}</dt>
            <dd className="h-2 rounded-sm bg-slate-200 dark:bg-slate-700" aria-hidden="true">
              <span
                className={`block h-full rounded-sm ${i.highlight ? "bg-series-1" : "bg-slate-500 dark:bg-slate-400"}`}
                style={{ width: `${Math.max(0.5, Math.min(100, (i.value / max) * 100))}%` }}
              />
            </dd>
            <dd className={`text-right tabular-nums ${i.highlight ? "font-semibold" : "font-medium"}`}>{format(i.value)}</dd>
          </div>
        ))}
      </dl>
      {sentences.length > 0 && <p className="text-xs leading-relaxed">{sentences.join("; ")}.</p>}
    </div>
  );
}

// ---------------------------------------------------------------- distribution curve

interface DistributionCurveProps {
  sorted: readonly number[];
  value: number;
  format: (v: number) => string;
  formatAxis: (v: number) => string;
  /** What each value is, in the plural ("deputados"). */
  unit: string;
  /** Extra sentence at the end of the text (e.g. the party median). */
  extraComparison?: string;
}

/**
 * Where a value falls among all of them: the kernel density estimate of the values (KDE, lib/statistics.ts; not a
 * normal curve, because the metrics are skewed and bounded), the shaded middle half (1st to 3rd quartile), the
 * median and the deputy's value, labeled. Below, the answer in text: position, middle range and whether the value
 * falls within it.
 *
 * @param sorted - Everyone's values, in ascending order (the basis of the medians).
 */
export function DistributionCurve({ sorted, value, format, formatAxis, unit, extraComparison }: DistributionCurveProps) {
  if (sorted.length < 10) return null;
  const lo = Math.min(0, sorted[0]);
  const hi = sorted[sorted.length - 1];
  const points = kernelDensityEstimate(sorted, lo, hi, 120);
  const ymax = Math.max(...points.map((p) => p.y));
  const X = (v: number) => ((v - lo) / (hi - lo)) * 100;
  const Y = (y: number) => 40 - (y / ymax) * 38;
  const path = (from: number, until: number) => {
    const segment = points.filter((p) => p.x >= from && p.x <= until);
    if (segment.length === 0) return "";
    return `M${X(segment[0].x)},40 ${segment.map((p) => `L${X(p.x).toFixed(2)},${Y(p.y).toFixed(2)}`).join(" ")} L${X(segment[segment.length - 1].x)},40Z`;
  };
  const line = points.map((p, i) => `${i ? "L" : "M"}${X(p.x).toFixed(2)},${Y(p.y).toFixed(2)}`).join(" ");
  const q1 = quantile(sorted, 0.25);
  const med = quantile(sorted, 0.5);
  const q3 = quantile(sorted, 0.75);
  const below = fractionBelow(sorted, value);
  const valuePos = Math.min(100, Math.max(0, X(value)));
  const stride = roundWidth((hi - lo) / 4);
  const ticks = Array.from({ length: Math.floor((hi - lo) / stride) + 1 }, (_, i) => lo + i * stride);
  const situation = value < q1 ? "abaixo dela" : value > q3 ? "acima dela" : "dentro dela";

  return (
    <figure className="mt-3 flex flex-col gap-1">
      {/* Deputy label above the chart, aligned so it does not overflow the card at either end. */}
      <div className="relative h-5 text-xs font-semibold text-series-1">
        <span
          className={`absolute whitespace-nowrap tabular-nums ${valuePos > 70 ? "-translate-x-full" : valuePos < 30 ? "" : "-translate-x-1/2"}`}
          style={{ left: `${valuePos}%` }}
        >
          Este deputado: {format(value)}
        </span>
      </div>
      <div
        className="relative h-24"
        role="img"
        aria-label={`Distribuição dos ${number(sorted.length)} ${unit}; este mandato em ${format(value)}, maior que ${percentage(below * 100, 0)} deles.`}
      >
        <svg viewBox="0 0 100 40" preserveAspectRatio="none" className="absolute inset-0 h-full w-full" aria-hidden="true">
          <path d={path(lo, hi)} className="fill-slate-300/60 dark:fill-slate-600/50" />
          <path d={path(q1, q3)} className="fill-series-1/30" />
          <path d={line} fill="none" className="stroke-slate-500 dark:stroke-slate-400" strokeWidth={1.5} vectorEffect="non-scaling-stroke" />
        </svg>
        <span
          className="absolute inset-y-0 border-l-2 border-dashed border-slate-700 dark:border-slate-200"
          style={{ left: `${X(med)}%` }}
          aria-hidden="true"
        />
        <span className="absolute inset-y-0 w-0.5 -translate-x-1/2 bg-series-1" style={{ left: `${valuePos}%` }} aria-hidden="true" />
      </div>
      <div className="relative h-4 border-t border-slate-300 dark:border-slate-600" aria-hidden="true">
        {ticks.map((t, i) => (
          <span
            key={t}
            className={`muted absolute pt-0.5 text-[0.625rem] whitespace-nowrap tabular-nums ${i === 0 ? "" : X(t) > 95 ? "-translate-x-full" : "-translate-x-1/2"}`}
            style={{ left: `${X(t)}%` }}
          >
            {formatAxis(t)}
          </span>
        ))}
      </div>
      <ul className="muted mt-1 flex flex-wrap gap-x-4 gap-y-1 text-[0.6875rem]">
        <li className="flex items-center gap-1.5">
          <span className="inline-block h-2.5 w-3 rounded-sm bg-series-1/30" aria-hidden="true" /> metade central: {format(q1)} a {format(q3)}
        </li>
        <li className="flex items-center gap-1.5">
          <span className="inline-block h-3 border-l-2 border-dashed border-slate-700 dark:border-slate-200" aria-hidden="true" /> mediana:{" "}
          {format(med)}
        </li>
      </ul>
      <figcaption className="mt-2 flex flex-col gap-1">
        <p className="text-xs leading-relaxed">
          Maior que {percentage(below * 100, 0)} dos {number(sorted.length)} {unit}. A metade central vai de {format(q1)} a {format(q3)}; este
          deputado está {situation}.{extraComparison ? ` ${extraComparison}` : ""}
        </p>
        <p className="muted text-[0.6875rem] leading-relaxed">
          A curva é a densidade estimada a partir dos valores de todos os {unit} (não uma curva normal: os valores são assimétricos e têm teto).
        </p>
      </figcaption>
    </figure>
  );
}

// ---------------------------------------------------------------- dots per group

/** One mark of a dot chart: value, label, optional weight (dot size) and link. */
export type Point = { key: string; label: string; detail?: string; value: number; weight?: number; href?: string };

interface DotChartProps {
  points: readonly Point[];
  reference?: { value: number; label: string };
  format: (v: number) => string;
  formatAxis?: (v: number) => string;
}

/**
 * One dot per group on a scale fitted to the data (it does not start at zero: the caller's subtitle must say so),
 * with a reference line. For comparing close averages, which as bars would look almost the same size.
 */
export function DotChart({ points, reference, format, formatAxis = format }: DotChartProps) {
  if (points.length === 0) return null;
  const values = points.map((p) => p.value).concat(reference ? [reference.value] : []);
  const [lo, hi] = roundedScale(Math.min(...values), Math.max(...values));
  const ticks = Array.from({ length: 3 }, (_, i) => lo + ((hi - lo) * i) / 2);
  const weights = points.map((p) => p.weight ?? 1);
  const maxWeight = Math.max(...weights);

  return (
    <figure className="flex flex-col gap-1">
      <div className="relative">
        {reference && (
          <div className="pointer-events-none absolute inset-y-0 right-24 left-28 sm:left-36" aria-hidden="true">
            <span
              className="absolute inset-y-0 border-l border-dashed border-slate-500 dark:border-slate-400"
              style={{ left: `${pos(reference.value, lo, hi)}%` }}
            />
          </div>
        )}
        <ul className="flex flex-col">
          {points.map((p) => {
            const size = 6 + Math.round(((p.weight ?? 1) / maxWeight) * 8);
            const label = (
              <>
                {p.label} {p.detail && <span className="muted text-xs">{p.detail}</span>}
              </>
            );
            return (
              <li key={p.key} className="grid grid-cols-[7rem_1fr_6rem] items-center gap-0 text-sm sm:grid-cols-[9rem_1fr_6rem]">
                <span className="truncate pr-3" title={p.detail ? `${p.label} ${p.detail}` : p.label}>
                  {p.href ? (
                    <Link to={p.href} className="hover:underline">
                      {label}
                    </Link>
                  ) : (
                    label
                  )}
                </span>
                <span className="relative h-6 border-b border-slate-200 dark:border-slate-700">
                  <span
                    className="absolute top-1/2 -translate-x-1/2 -translate-y-1/2 rounded-full bg-series-1 ring-2 ring-white dark:ring-slate-900"
                    style={{ left: `${pos(p.value, lo, hi)}%`, width: size, height: size }}
                    title={`${p.label}: ${format(p.value)}${p.detail ? ` (${p.detail})` : ""}`}
                  />
                </span>
                <span className="pl-3 text-right text-xs font-medium tabular-nums">{format(p.value)}</span>
              </li>
            );
          })}
        </ul>
      </div>
      <div className="relative mr-24 ml-28 h-4 sm:ml-36" aria-hidden="true">
        {ticks.map((t, i) => (
          <span
            key={t}
            className={`muted absolute text-[0.6875rem] whitespace-nowrap tabular-nums ${i === 0 ? "" : i === ticks.length - 1 ? "-translate-x-full" : "hidden -translate-x-1/2 sm:inline"}`}
            style={{ left: `${pos(t, lo, hi)}%` }}
          >
            {formatAxis(t)}
          </span>
        ))}
      </div>
      {reference && (
        <figcaption className="muted mt-1 text-xs">
          ┆ {reference.label}: <span className="font-medium tabular-nums">{format(reference.value)}</span>
        </figcaption>
      )}
    </figure>
  );
}

/** Extremes rounded down and up to a "round" unit (1, 2 or 5 × 10^n), with some margin. */
export function roundedScale(min: number, max: number): [number, number] {
  const amplitude = Math.max(max - min, Math.abs(max) * 0.05, 1);
  const raw = amplitude / 4;
  const power = 10 ** Math.floor(Math.log10(raw));
  const stride = [1, 2, 5, 10].map((m) => m * power).find((p) => p >= raw) ?? 10 * power;
  return [Math.floor(min / stride) * stride, Math.ceil(max / stride) * stride];
}

// ---------------------------------------------------------------- histogram

/** Largest "round" width (1, 2, 2.5 or 5 × 10^n) that does not exceed the target. */
function roundWidth(target: number): number {
  const power = 10 ** Math.floor(Math.log10(target));
  return [5, 2.5, 2, 1].map((m) => m * power).find((l) => l <= target) ?? power;
}

interface HistogramProps {
  values: readonly number[];
  /** Short text for a bin boundary on the axis (e.g. "400 mil"). */
  formatRange: (v: number) => string;
  /** What each item is, in the plural (e.g. "deputados"). */
  unit: string;
  bins?: number;
}

/**
 * How many items fall into each value range (equal-width bins, starting at zero), with the count written on each
 * column and the start of each bin on the axis. Answers "how are the values distributed".
 */
export function Histogram({ values, formatRange, unit, bins = 12 }: HistogramProps) {
  if (values.length === 0) return null;
  const max = Math.max(...values);
  const width = roundWidth(Math.max(max, 1) / bins);
  const n = Math.max(1, Math.ceil((max + 1e-9) / width));
  const counts = Array.from({ length: n }, () => 0);
  for (const v of values) counts[Math.min(n - 1, Math.floor(v / width))]++;
  const largest = Math.max(...counts);

  return (
    <figure className="flex flex-col gap-1">
      <div className="flex h-36 items-end gap-0.5 border-b border-slate-300 dark:border-slate-600">
        {counts.map((c, i) => (
          <div
            key={i}
            className="flex h-full flex-1 flex-col items-center justify-end gap-0.5"
            title={`${formatRange(i * width)} a ${formatRange((i + 1) * width)}: ${number(c)} ${unit}`}
          >
            <span className="sr-only">
              {formatRange(i * width)} a {formatRange((i + 1) * width)}: {number(c)} {unit}
            </span>
            {c > 0 && (
              <span className="text-[0.625rem] font-medium tabular-nums" aria-hidden="true">
                {number(c)}
              </span>
            )}
            <span className="w-full rounded-t-sm bg-series-1" style={{ height: `${(c / largest) * 100}%` }} />
          </div>
        ))}
      </div>
      <div className="flex gap-0.5" aria-hidden="true">
        {counts.map((_, i) => (
          <span key={i} className="muted flex-1 text-center text-[0.625rem] whitespace-nowrap tabular-nums">
            {i % 2 === 0 ? formatRange(i * width) : ""}
          </span>
        ))}
      </div>
      <figcaption className="muted text-[0.6875rem]">
        Cada coluna é uma faixa de {formatRange(width)}; o número em cima é a quantidade de {unit} na faixa. O eixo mostra o início das faixas.
      </figcaption>
    </figure>
  );
}

// ---------------------------------------------------------------- tile map

/** Approximate position of each state (UF) on the map (column, row), on a 6 × 8 grid. */
const STATE_POSITION: Record<string, [number, number]> = {
  RR: [2, 1],
  AP: [4, 1],
  AM: [2, 2],
  PA: [3, 2],
  MA: [4, 2],
  CE: [5, 2],
  RN: [6, 2],
  AC: [1, 3],
  RO: [2, 3],
  MT: [3, 3],
  TO: [4, 3],
  PI: [5, 3],
  PB: [6, 3],
  MS: [3, 4],
  GO: [4, 4],
  BA: [5, 4],
  PE: [6, 4],
  SP: [3, 5],
  DF: [4, 5],
  MG: [5, 5],
  AL: [6, 5],
  PR: [3, 6],
  RJ: [4, 6],
  ES: [5, 6],
  SE: [6, 6],
  SC: [3, 7],
  RS: [3, 8],
};

interface StateMapProps {
  states: readonly { uf: string; valor: number; deputados: number }[];
  href: (stateCode: string) => string;
  format: (v: number) => string;
  formatShort?: (v: number) => string;
}

/**
 * One tile per state (UF), at its approximate map position, with the heat scale (green = lowest, red = highest) in
 * five equal bins between the lowest and the highest value. Each tile is a link (works without JavaScript).
 */
export function StateMap({ states, href, format, formatShort = format }: StateMapProps) {
  const present = states.filter((u) => STATE_POSITION[u.uf]);
  if (present.length === 0) return null;
  const vs = present.map((u) => u.valor);
  const lo = Math.min(...vs);
  const hi = Math.max(...vs);
  const range = (v: number) => (hi === lo ? 3 : Math.min(5, 1 + Math.floor(((v - lo) / (hi - lo)) * 5)));
  const order = [...present].sort((a, b) => b.valor - a.valor);

  return (
    <div className="flex flex-col gap-6 sm:flex-row sm:items-start">
      <div className="grid w-full max-w-[22rem] grid-cols-6 gap-1" role="list">
        {present.map((u) => {
          const [c, l] = STATE_POSITION[u.uf];
          const f = range(u.valor);
          return (
            <div key={u.uf} role="listitem" className="aspect-square" style={{ gridColumn: c, gridRow: l }}>
              <Link
                to={href(u.uf)}
                preventScrollReset
                className="flex size-full flex-col justify-between rounded-md p-1 text-xs leading-none transition hover:ring-2 hover:ring-slate-900 sm:p-1.5 dark:hover:ring-white"
                style={{ backgroundColor: HEAT_BINS[f - 1].background, color: HEAT_BINS[f - 1].text }}
                title={`${u.uf}: ${format(u.valor)} por deputado (${number(u.deputados)} deputados)`}
              >
                <span className="font-semibold">{u.uf}</span>
                <span className="text-[0.625rem] tracking-tight tabular-nums sm:tracking-normal">{formatShort(u.valor)}</span>
              </Link>
            </div>
          );
        })}
      </div>
      <div className="flex min-w-0 flex-col gap-3 text-sm">
        <ul className="flex flex-col gap-1" aria-label="Faixas da escala">
          {[1, 2, 3, 4, 5].map((f) => (
            <li key={f} className="flex items-center gap-2 text-xs tabular-nums">
              <span className="size-3.5 rounded-sm" style={{ backgroundColor: HEAT_BINS[f - 1].background }} aria-hidden="true" />
              {formatShort(lo + ((hi - lo) * (f - 1)) / 5)} a {formatShort(lo + ((hi - lo) * f) / 5)}
            </li>
          ))}
        </ul>
        <dl className="flex flex-col gap-1 border-t border-slate-200 pt-3 text-xs dark:border-slate-700">
          <dt className="label text-[0.6875rem]">Maiores médias</dt>
          {order.slice(0, 3).map((u) => (
            <dd key={u.uf} className="flex justify-between gap-3">
              <span>{u.uf}</span>
              <span className="font-medium tabular-nums">{format(u.valor)}</span>
            </dd>
          ))}
          <dt className="label mt-2 text-[0.6875rem]">Menores médias</dt>
          {order
            .slice(-3)
            .reverse()
            .map((u) => (
              <dd key={u.uf} className="flex justify-between gap-3">
                <span>{u.uf}</span>
                <span className="font-medium tabular-nums">{format(u.valor)}</span>
              </dd>
            ))}
        </dl>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------- spending per month

const MONTH_INITIALS = ["J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D"];

interface SpendingByMonthProps {
  values: readonly number[];
  year: number;
  format: (v: number) => string;
}

/**
 * Spending for each month as columns (from zero to the highest month), with the month's initial below and the value
 * in the tooltip; above, the average of the months with spending and the highest month, written out.
 */
export function SpendingByMonth({ values, year, format }: SpendingByMonthProps) {
  const max = Math.max(...values);
  if (!(max > 0)) return null;
  const withSpending = values.filter((v) => v > 0);
  const mean = withSpending.reduce((s, v) => s + v, 0) / withSpending.length;
  const largest = values.indexOf(max);

  return (
    <figure className="flex flex-col gap-1.5">
      <figcaption className="flex flex-wrap justify-between gap-x-3 text-[0.6875rem]">
        <span className="font-medium">Gasto por mês em {year}</span>
        <span className="muted tabular-nums">
          média {format(mean)} · maior {FULL_MONTHS[largest].slice(0, 3).toLowerCase()}, {format(max)}
        </span>
      </figcaption>
      <div
        className="flex h-12 items-end gap-0.5 border-b border-slate-300 dark:border-slate-600"
        role="img"
        aria-label={values.map((v, i) => `${FULL_MONTHS[i]}: ${format(v)}`).join("; ")}
      >
        {values.map((v, i) => (
          <span
            key={i}
            className={`flex-1 rounded-t-sm ${i === largest ? "bg-series-1" : "bg-slate-500 dark:bg-slate-400"}`}
            style={{ height: `${(v / max) * 100}%` }}
            title={`${FULL_MONTHS[i]} de ${year}: ${format(v)}`}
          />
        ))}
      </div>
      <div className="flex gap-0.5" aria-hidden="true">
        {MONTH_INITIALS.map((l, i) => (
          <span key={i} className="muted flex-1 text-center text-[0.625rem]">
            {l}
          </span>
        ))}
      </div>
    </figure>
  );
}
