import type { ReactNode } from "react";
import { Link } from "react-router";
import { MONTHS, FULL_MONTHS } from "~/lib/formato";

/*
 * Simple HTML/SVG charts, rendered on the server without a library. Every chart includes its values
 * as text (a visible label or screen-reader text), so it never relies on color or size alone.
 */

export type Bar = { chave: string | number; rotulo: ReactNode; valor: number; texto: string; href?: string; detalhe?: ReactNode };

/** Ranking as horizontal bars. */
export function HorizontalBars({
  barras: bars,
  cor: color = "bg-destaque-500/80 dark:bg-destaque-400/70",
  rotuloLargo: wideLabel = false,
}: {
  barras: readonly Bar[];
  cor?: string;
  rotuloLargo?: boolean;
}) {
  const maxValue = Math.max(...bars.map((b) => b.valor), 0) || 1;
  return (
    <ol className="space-y-2">
      {bars.map((b) => {
        const width = Math.max(0.5, (Math.max(b.valor, 0) / maxValue) * 100);
        const label = b.href ? (
          <Link to={b.href} className="hover:underline">
            {b.rotulo}
          </Link>
        ) : (
          b.rotulo
        );
        return (
          <li key={b.chave} className={`grid items-center gap-x-3 gap-y-1 text-sm ${wideLabel ? "sm:grid-cols-[minmax(0,22rem)_1fr]" : "sm:grid-cols-[minmax(0,11rem)_1fr]"}`}>
            {/* Labels wrap onto at most two lines, not cut off (allowance categories have long, similar names). */}
            <div className="line-clamp-2 min-w-0 leading-snug" title={typeof b.rotulo === "string" ? b.rotulo : undefined}>
              {label}
              {b.detalhe && <span className="suave ml-1 text-xs">{b.detalhe}</span>}
            </div>
            <div className="flex items-center gap-2">
              <div className="h-4 flex-1 rounded-sm bg-slate-100 dark:bg-slate-800">
                <div className={`h-full rounded-sm ${color}`} style={{ width: `${width}%` }} />
              </div>
              <span className="w-28 shrink-0 text-right text-xs font-medium tabular-nums">{b.texto}</span>
            </div>
          </li>
        );
      })}
    </ol>
  );
}

/**
 * Columns per month (Jan–Dec), with the value written above each column (formatarCurto). Months without a value
 * stay empty. With hrefMes, each month is a link (e.g. to filter the page by month); mesDestacado dims the others.
 */
export function MonthlyColumns({
  serie: series,
  formatar: format,
  formatarEixo: formatAxis = format,
  formatarCurto: formatShort,
  mesDestacado: highlightedMonth,
  hrefMes: monthHref,
}: {
  serie: readonly { mes: number; total: number }[];
  formatar: (v: number) => string;
  formatarEixo?: (v: number) => string;
  /** Short value written above each column; without it, only in the tooltip. */
  formatarCurto?: (v: number) => string;
  mesDestacado?: number | null;
  hrefMes?: (month: number) => string;
}) {
  const byMonth = new Map(series.map((s) => [s.mes, s.total]));
  // With values written out, the top of the axis is raised by 12% to fit the tallest column's label and rounded up
  // (to half a power of 10), so the axis shows round values.
  const raw = (Math.max(...series.map((s) => s.total), 0) || 1) / (formatShort ? 0.88 : 1);
  const stride = 10 ** Math.floor(Math.log10(raw)) / 2;
  const maxValue = formatShort ? Math.ceil(raw / stride) * stride : raw;
  return (
    <figure className="flex gap-2">
      <div className="suave flex flex-col pb-5 text-right text-[11px] tabular-nums" aria-hidden="true">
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
                  <span className={`pb-0.5 text-center text-[10px] font-medium whitespace-nowrap tabular-nums ${emphasis ? "" : "suave"}`} aria-hidden="true">
                    {formatShort(value)}
                  </span>
                )}
                <div
                  className={`w-full rounded-t-sm ${emphasis ? "bg-destaque-500/85 group-hover:bg-destaque-600 dark:bg-destaque-400/80" : "bg-slate-300 dark:bg-slate-700"}`}
                  style={{ height: `${height}%` }}
                />
              </div>
              <span className={`h-5 pt-1 text-center text-[11px] ${highlightedMonth === i + 1 ? "font-semibold" : "suave"}`} aria-hidden="true">
                {name}
              </span>
            </>
          );
          return (
            <li key={name} className="group flex min-w-0 flex-1 flex-col" title={value != null ? `${FULL_MONTHS[i]}: ${format(value)}` : undefined}>
              {monthHref ? (
                <Link to={monthHref(i + 1)} preventScrollReset className="flex flex-col" aria-current={highlightedMonth === i + 1 ? "true" : undefined}>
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

/** Simple line over time (e.g. caucus size month by month). */
export function SeriesLine({
  pontos: points,
  formatar: format,
  rotuloX: xLabel,
}: {
  pontos: readonly { x: string; y: number }[];
  formatar: (v: number) => string;
  rotuloX: (x: string) => string;
}) {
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
        <div className="suave flex h-40 flex-col justify-between text-right text-[11px] tabular-nums" aria-hidden="true">
          <span>{format(high)}</span>
          <span>{format(low)}</span>
        </div>
        <svg viewBox={`0 0 ${L} ${A}`} preserveAspectRatio="none" className="h-40 w-full overflow-visible" role="img" aria-label={`De ${format(points[0].y)} em ${xLabel(points[0].x)} a ${format(points[points.length - 1].y)} em ${xLabel(points[points.length - 1].x)}; mínimo ${format(min)}, máximo ${format(max)}.`}>
          <line x1="0" x2={L} y1={A} y2={A} className="stroke-slate-200 dark:stroke-slate-700" vectorEffect="non-scaling-stroke" />
          <path d={path} fill="none" className="stroke-destaque-600 dark:stroke-destaque-400" strokeWidth="2" vectorEffect="non-scaling-stroke" strokeLinejoin="round" />
        </svg>
      </div>
      <div className="suave mt-1 flex justify-between pl-8 text-[11px]" aria-hidden="true">
        <span>{xLabel(points[0].x)}</span>
        <span>{xLabel(points[points.length - 1].x)}</span>
      </div>
    </figure>
  );
}

export type Slice = { chave: string; rotulo: string; valor: number; cor: string };

/** Stacked bar with a legend and values as text (e.g. a Sim/Não/Abstenção/Obstrução vote tally). */
export function StackedBar({ fatias: slices, formatar: format = String, altura: height = "h-3" }: { fatias: readonly Slice[]; formatar?: (v: number) => string; altura?: string }) {
  const total = slices.reduce((s, f) => s + f.valor, 0);
  return (
    <div>
      {/* Segments separated by a 2px gap, so neighboring colors do not blend together. */}
      <div className={`flex w-full gap-0.5 overflow-hidden rounded-full ${total === 0 ? "bg-slate-100 dark:bg-slate-800" : ""} ${height}`} aria-hidden="true">
        {slices.map((f) =>
          f.valor > 0 ? <div key={f.chave} className={`basis-0 ${f.cor}`} style={{ flexGrow: f.valor }} title={`${f.rotulo}: ${format(f.valor)}`} /> : null,
        )}
      </div>
      <Legend itens={slices.map((f) => ({ cor: f.cor, rotulo: `${f.rotulo}: ${format(f.valor)}` }))} className="mt-2" />
    </div>
  );
}

export function Legend({ itens: items, className = "" }: { itens: readonly { cor: string; rotulo: ReactNode }[]; className?: string }) {
  return (
    <ul className={`flex flex-wrap gap-x-4 gap-y-1 text-xs ${className}`}>
      {items.map((i, n) => (
        <li key={n} className="flex items-center gap-1.5">
          <span className={`inline-block size-2.5 rounded-sm ${i.cor}`} aria-hidden="true" />
          {i.rotulo}
        </li>
      ))}
    </ul>
  );
}

/** Legend for a sequential scale (e.g. a heat map): color strip with the values at both ends and the middle. */
export function SequentialScale({
  rotulo: label,
  min,
  max,
  cor: color,
  formatar: format,
}: {
  rotulo: ReactNode;
  min: number;
  max: number;
  /** Color for a value on the scale. */
  cor: (v: number) => string;
  formatar: (v: number) => string;
}) {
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
        <div className="suave mt-0.5 flex justify-between tabular-nums">
          <span>{format(min)}</span>
          <span>{format((min + max) / 2)}</span>
          <span>{format(max)}</span>
        </div>
      </div>
    </figure>
  );
}

/** Index from 0 to 1 (e.g. voting cohesion) as a short bar with the value beside it. */
export function IndexBar({ valor: value, texto: text }: { valor: number | null; texto: string }) {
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
  Sim: "bg-voto-sim",
  Não: "bg-voto-nao",
  Abstenção: "bg-voto-abstencao",
  Obstrução: "bg-voto-obstrucao",
};

export function voteColor(vote: string | null | undefined) {
  return (vote && VOTE_COLOR[vote]) || "bg-voto-outro";
}

export function VoteMark({ voto: vote }: { voto: string | null }) {
  if (!vote) return <span className="suave">—</span>;
  return (
    <span className="inline-flex items-center gap-1.5 whitespace-nowrap">
      <span className={`inline-block size-2.5 rounded-full ${voteColor(vote)}`} aria-hidden="true" />
      {vote}
    </span>
  );
}
