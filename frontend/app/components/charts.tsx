/**
 * Simple HTML/SVG charts, rendered on the server without a library. Every chart includes its values
 * as text (a visible label or screen-reader text), so it never relies on color or size alone.
 *
 * @module ~/components/charts
 * @layer presentation
 */
import type { ReactNode } from "react";
import { Link } from "react-router";
import { MONTHS, FULL_MONTHS } from "~/lib/format";

/** One bar of a ranking: label, value, formatted text and optional link and detail. */
export type Bar = { key: string | number; label: ReactNode; value: number; text: string; href?: string; detail?: ReactNode };

interface HorizontalBarsProps {
  bars: readonly Bar[];
  color?: string;
  wideLabel?: boolean;
}

/** Ranking as horizontal bars. */
export function HorizontalBars({ bars, color = "bg-accent-500/80 dark:bg-accent-400/70", wideLabel = false }: HorizontalBarsProps) {
  const maxValue = Math.max(...bars.map((b) => b.value), 0) || 1;

  return (
    <ol className="space-y-2">
      {bars.map((b) => {
        const width = Math.max(0.5, (Math.max(b.value, 0) / maxValue) * 100);
        const label = b.href ? (
          <Link to={b.href} className="hover:underline">
            {b.label}
          </Link>
        ) : (
          b.label
        );
        return (
          <li
            key={b.key}
            className={`grid items-center gap-x-3 gap-y-1 text-sm ${wideLabel ? "sm:grid-cols-[minmax(0,22rem)_1fr]" : "sm:grid-cols-[minmax(0,11rem)_1fr]"}`}
          >
            {/* Labels wrap onto at most two lines, not cut off (allowance categories have long, similar names). */}
            <div className="line-clamp-2 min-w-0 leading-snug" title={typeof b.label === "string" ? b.label : undefined}>
              {label}
              {b.detail && <span className="muted ml-1 text-xs">{b.detail}</span>}
            </div>
            <div className="flex items-center gap-2">
              <div className="h-4 flex-1 rounded-sm bg-slate-100 dark:bg-slate-800">
                <div className={`h-full rounded-sm ${color}`} style={{ width: `${width}%` }} />
              </div>
              <span className="w-28 shrink-0 text-right text-xs font-medium tabular-nums">{b.text}</span>
            </div>
          </li>
        );
      })}
    </ol>
  );
}

interface MonthlyColumnsProps {
  series: readonly { mes: number; total: number }[];
  format: (v: number) => string;
  formatAxis?: (v: number) => string;
  /** Short value written above each column; without it, only in the tooltip. */
  formatShort?: (v: number) => string;
  highlightedMonth?: number | null;
  monthHref?: (month: number) => string;
}

/**
 * Columns per month (Jan–Dec), with the value written above each column (formatarCurto) from sm up; on a phone the
 * columns are too narrow for it, and the value stays in the tooltip and the screen-reader text. Months without a value
 * stay empty. With hrefMes, each month is a link (e.g. to filter the page by month); mesDestacado dims the others.
 */
export function MonthlyColumns({ series, format, formatAxis = format, formatShort, highlightedMonth, monthHref }: MonthlyColumnsProps) {
  const byMonth = new Map(series.map((s) => [s.mes, s.total]));
  // With values written out, the top of the axis is raised by 12% to fit the tallest column's label and rounded up
  // (to half a power of 10), so the axis shows round values.
  const raw = (Math.max(...series.map((s) => s.total), 0) || 1) / (formatShort ? 0.88 : 1);
  const stride = 10 ** Math.floor(Math.log10(raw)) / 2;
  const maxValue = formatShort ? Math.ceil(raw / stride) * stride : raw;

  return (
    <figure className="flex gap-2">
      <div className="muted flex flex-col pb-5 text-right text-[11px] tabular-nums" aria-hidden="true">
        <div className="flex h-44 flex-col justify-between">
          <span className="-translate-y-1/2">{formatAxis(maxValue)}</span>
          <span>{formatAxis(maxValue / 2)}</span>
          <span className="translate-y-1/2">0</span>
        </div>
      </div>
      <ol className="flex flex-1 gap-1 sm:gap-2">
        {MONTHS.map((name, i) => {
          const value = byMonth.get(i + 1);
          const height = value ? Math.max(1, (value / maxValue) * 100) : 0;
          const emphasis = highlightedMonth == null || highlightedMonth === i + 1;
          const column = (
            <>
              <span className="sr-only">
                {FULL_MONTHS[i]}: {value != null ? format(value) : "sem lançamentos"}
              </span>
              <div className="flex h-44 flex-col items-stretch justify-end border-b border-slate-300 bg-[linear-gradient(to_bottom,var(--color-slate-200)_1px,transparent_1px)] bg-[length:100%_50%] dark:border-slate-600 dark:bg-[linear-gradient(to_bottom,var(--color-slate-800)_1px,transparent_1px)]">
                {formatShort && value != null && value > 0 && (
                  <span
                    className={`hidden pb-0.5 text-center text-[10px] font-medium whitespace-nowrap tabular-nums sm:block ${emphasis ? "" : "muted"}`}
                    aria-hidden="true"
                  >
                    {formatShort(value)}
                  </span>
                )}
                <div
                  className={`w-full rounded-t-sm ${emphasis ? "bg-accent-500/85 group-hover:bg-accent-600 dark:bg-accent-400/80" : "bg-slate-300 dark:bg-slate-700"}`}
                  style={{ height: `${height}%` }}
                />
              </div>
              <span className={`h-5 pt-1 text-center text-[11px] ${highlightedMonth === i + 1 ? "font-semibold" : "muted"}`} aria-hidden="true">
                {name}
              </span>
            </>
          );
          return (
            <li key={name} className="group flex min-w-0 flex-1 flex-col" title={value != null ? `${FULL_MONTHS[i]}: ${format(value)}` : undefined}>
              {monthHref ? (
                <Link
                  to={monthHref(i + 1)}
                  preventScrollReset
                  className="flex min-w-0 flex-col"
                  aria-current={highlightedMonth === i + 1 ? "true" : undefined}
                >
                  {column}
                </Link>
              ) : (
                column
              )}
            </li>
          );
        })}
      </ol>
    </figure>
  );
}

interface SeriesLineProps {
  points: readonly { x: string; y: number }[];
  format: (v: number) => string;
  xLabel: (x: string) => string;
}

/** Simple line over time (e.g. caucus size month by month). */
export function SeriesLine({ points, format, xLabel }: SeriesLineProps) {
  if (points.length < 2) return null;
  const ys = points.map((p) => p.y);
  const min = Math.min(...ys);
  const max = Math.max(...ys);
  const slack = Math.max(1, Math.round((max - min) * 0.15));
  const low = Math.max(0, min - slack);
  const high = max + slack;
  const L = 600;
  const A = 160;
  const px = (i: number) => (i / (points.length - 1)) * L;
  const py = (v: number) => A - ((v - low) / (high - low || 1)) * A;
  const path = points.map((p, i) => `${i === 0 ? "M" : "L"}${px(i).toFixed(1)},${py(p.y).toFixed(1)}`).join(" ");

  return (
    <figure>
      <div className="flex gap-2">
        <div className="muted flex h-40 flex-col justify-between text-right text-[11px] tabular-nums" aria-hidden="true">
          <span>{format(high)}</span>
          <span>{format(low)}</span>
        </div>
        <svg
          viewBox={`0 0 ${L} ${A}`}
          preserveAspectRatio="none"
          className="h-40 w-full overflow-visible"
          role="img"
          aria-label={`De ${format(points[0].y)} em ${xLabel(points[0].x)} a ${format(points[points.length - 1].y)} em ${xLabel(points[points.length - 1].x)}; mínimo ${format(min)}, máximo ${format(max)}.`}
        >
          <line x1="0" x2={L} y1={A} y2={A} className="stroke-slate-200 dark:stroke-slate-700" vectorEffect="non-scaling-stroke" />
          <path
            d={path}
            fill="none"
            className="stroke-accent-600 dark:stroke-accent-400"
            strokeWidth="2"
            vectorEffect="non-scaling-stroke"
            strokeLinejoin="round"
          />
        </svg>
      </div>
      <div className="muted mt-1 flex justify-between pl-8 text-[11px]" aria-hidden="true">
        <span>{xLabel(points[0].x)}</span>
        <span>{xLabel(points[points.length - 1].x)}</span>
      </div>
    </figure>
  );
}

/** One slice of a stacked bar: label, value and color class. */
export type Slice = { key: string; label: string; value: number; color: string };

interface StackedBarProps {
  slices: readonly Slice[];
  format?: (v: number) => string;
  height?: string;
}

/** Stacked bar with a legend and values as text (e.g. a Sim/Não/Abstenção/Obstrução vote tally). */
export function StackedBar({ slices, format = String, height = "h-3" }: StackedBarProps) {
  const total = slices.reduce((s, f) => s + f.value, 0);

  return (
    <div>
      {/* Segments separated by a 2px gap, so neighboring colors do not blend together. */}
      <div
        className={`flex w-full gap-0.5 overflow-hidden rounded-full ${total === 0 ? "bg-slate-100 dark:bg-slate-800" : ""} ${height}`}
        aria-hidden="true"
      >
        {slices.map((f) =>
          f.value > 0 ? (
            <div key={f.key} className={`basis-0 ${f.color}`} style={{ flexGrow: f.value }} title={`${f.label}: ${format(f.value)}`} />
          ) : null,
        )}
      </div>
      <Legend items={slices.map((f) => ({ color: f.color, label: `${f.label}: ${format(f.value)}` }))} className="mt-2" />
    </div>
  );
}

interface LegendProps {
  items: readonly { color: string; label: ReactNode }[];
  className?: string;
}

/** Legend of a chart's series: color swatch and label of each slice. */
export function Legend({ items, className = "" }: LegendProps) {
  return (
    <ul className={`flex flex-wrap gap-x-4 gap-y-1 text-xs ${className}`}>
      {items.map((i, n) => (
        <li key={n} className="flex items-center gap-1.5">
          <span className={`inline-block size-2.5 rounded-sm ${i.color}`} aria-hidden="true" />
          {i.label}
        </li>
      ))}
    </ul>
  );
}

interface SequentialScaleProps {
  label: ReactNode;
  min: number;
  max: number;
  /** Color for a value on the scale. */
  color: (v: number) => string;
  format: (v: number) => string;
}

/** Legend for a sequential scale (e.g. a heat map): color strip with the values at both ends and the middle. */
export function SequentialScale({ label, min, max, color, format }: SequentialScaleProps) {
  const stepList = Array.from({ length: 9 }, (_, i) => min + ((max - min) * i) / 8);

  return (
    <figure className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs">
      <figcaption className="font-medium">{label}</figcaption>
      <div className="w-48">
        <div className="flex h-3 overflow-hidden rounded-sm" aria-hidden="true">
          {stepList.map((v) => (
            <span key={v} className="flex-1" style={{ backgroundColor: color(v) }} />
          ))}
        </div>
        <div className="muted mt-0.5 flex justify-between tabular-nums">
          <span>{format(min)}</span>
          <span>{format((min + max) / 2)}</span>
          <span>{format(max)}</span>
        </div>
      </div>
    </figure>
  );
}

interface IndexBarProps {
  value: number | null;
  text: string;
}

/** Index from 0 to 1 (e.g. voting cohesion) as a short bar with the value beside it. */
export function IndexBar({ value, text }: IndexBarProps) {
  return (
    <div className="flex items-center justify-end gap-2">
      <div className="h-2 w-20 rounded-full bg-slate-100 dark:bg-slate-800" aria-hidden="true">
        {value != null && <div className="h-full rounded-full bg-slate-500 dark:bg-slate-400" style={{ width: `${Math.max(2, value * 100)}%` }} />}
      </div>
      <span className="w-10 text-right tabular-nums">{text}</span>
    </div>
  );
}

// ---------------------------------------------------------------- votes

/** Neutral vote colors (never party colors), always with a visible label beside them. */
export const VOTE_COLOR: Record<string, string> = {
  Sim: "bg-vote-yes",
  Não: "bg-vote-no",
  Abstenção: "bg-vote-abstention",
  Obstrução: "bg-vote-obstruction",
};

/**
 * Color class of a vote (Sim, Não, Abstenção, Obstrução, other).
 *
 * @param vote - The vote as the Chamber publishes it.
 */
export function voteColor(vote: string | null | undefined) {
  return (vote && VOTE_COLOR[vote]) || "bg-vote-other";
}

interface VoteMarkProps {
  vote: string | null;
}

/** Small colored square with the vote's label, for vote lists. */
export function VoteMark({ vote }: VoteMarkProps) {
  if (!vote) return <span className="muted">—</span>;

  return (
    <span className="inline-flex items-center gap-1.5 whitespace-nowrap">
      <span className={`inline-block size-2.5 rounded-full ${voteColor(vote)}`} aria-hidden="true" />
      {vote}
    </span>
  );
}
