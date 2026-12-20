/**
 * Voting proximity map: scatter plot with scaled axes, groups by shape and color, a legend that
 * toggles groups on and off, and hover by nearest point (the points are small and numerous). On touch screens a
 * tap selects the point nearest to the finger; on phones the map stands upright, with axis 1 vertical.
 *
 * @module ~/components/analyses
 * @layer presentation
 */
import { useEffect, useMemo, useRef, useState, useSyncExternalStore, type CSSProperties, type PointerEvent } from "react";
import { Link, useNavigate } from "react-router";
import { decimal, fraction, deputyName, number, partyState } from "~/lib/format";
import { MARGIN, WIDE_FRAME, narrowFrame, nearestPoint, type Frame } from "~/lib/proximity";
import type { ProximityMap } from "~/types/analyses";

type MapPoint = ProximityMap["pontos"][number];
type ScreenPoint = MapPoint & { px: number; py: number };

/** Up to 3 groups: beyond that, colors stop being distinguishable in a scatter plot (validated for every pair). */
export const GROUPS = [
  { name: "Grupo 1", shape: "circle", fill: "fill-cluster-1", background: "bg-cluster-1" },
  { name: "Grupo 2", shape: "square", fill: "fill-cluster-2", background: "bg-cluster-2" },
  { name: "Grupo 3", shape: "triangle", fill: "fill-cluster-3", background: "bg-cluster-3" },
] as const;

/** Maximum distance (in SVG units) for the mouse hover to find a point. */
const REACH = 24;
/** Maximum distance (in CSS pixels) between a finger and the point a tap selects: about half a fingertip. */
const TOUCH_REACH = 28;
/** Parties with fewer members on the map get no label (the label would sit on top of just a few points). */
const MIN_LABEL = 6;
/** Grid step on both axes. */
const STRIDE = 0.1;
/** Below Tailwind's `sm` breakpoint, where the map switches to the portrait frame. */
const NARROW_SCREEN = "(width < 40rem)";

/** Whether the screen is below `sm`. False in the server HTML and during hydration (the server does not know the screen). */
function useNarrowScreen() {
  return useSyncExternalStore(
    (notify) => {
      const m = matchMedia(NARROW_SCREEN);
      m.addEventListener("change", notify);
      return () => m.removeEventListener("change", notify);
    },
    () => matchMedia(NARROW_SCREEN).matches,
    () => false,
  );
}

/** Predicate that tells which points of the proximity map to highlight (party or name filter). */
export type PointHighlight = (p: MapPoint) => boolean;

interface ScatterMapProps {
  map: ProximityMap;
  /** Index in `map.agrupamentos`, or null for no coloring. */
  grouping: number | null;
  hiddenItems: ReadonlySet<number>;
  /** Highlight filter (party, name); null when there is no filter. */
  highlighted: PointHighlight | null;
  acronyms: boolean;
}

/**
 * Voting proximity map: one point per deputy, colored and shaped by voting group. With a mouse, hovering shows a
 * tooltip and a click opens the profile; with a finger, a tap selects the nearest point and the panel below the map
 * shows it with the link to the profile.
 */
export function ScatterMap({ map, grouping, hiddenItems, highlighted, acronyms }: ScatterMapProps) {
  const navigate = useNavigate();
  const svg = useRef<SVGSVGElement>(null);
  // Kind and position of the last pointer press: the tap is resolved on click, from where the finger touched.
  const press = useRef({ type: "mouse", clientX: 0, clientY: 0 });
  const [focusId, setFocusId] = useState<number | null>(null);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const narrow = useNarrowScreen();
  const limits = useMemo(() => axisLimits(map.pontos), [map.pontos]);
  const portrait = useMemo(() => narrowFrame(2 * limits.maxX, 2 * limits.maxY), [limits]);
  const frame = narrow ? portrait : WIDE_FRAME;
  const { points, xAxis, yAxis, labels } = useMemo(() => project(map.pontos, frame, limits), [map.pontos, frame, limits]);
  const byId = useMemo(() => new Map(points.map((p) => [p.deputado.id, p])), [points]);
  const groupOf = (p: MapPoint) => (grouping == null ? null : p.grupos[grouping]);
  const visible = (p: MapPoint) => {
    const g = groupOf(p);
    return g == null || !hiddenItems.has(g);
  };
  const focus = focusId == null ? null : (byId.get(focusId) ?? null);
  const selected = selectedId == null ? null : (byId.get(selectedId) ?? null);
  // Hiding a group in the legend also hides its selected point.
  const chosen = selected && visible(selected) ? selected : null;
  const tooltipOpen = focus != null;

  // Escape dismisses the hover tooltip without moving the pointer (WCAG 1.4.13).
  useEffect(() => {
    if (!tooltipOpen) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") setFocusId(null);
    };
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [tooltipOpen]);

  function nearest(e: { clientX: number; clientY: number }, touch: boolean) {
    const matrix = svg.current?.getScreenCTM();
    if (!matrix) return null;
    const local = new DOMPoint(e.clientX, e.clientY).matrixTransform(matrix.inverse());
    // A finger's reach is fixed in screen pixels, whatever the map's size; `a` is the scale from SVG units to pixels.
    const reach = touch ? TOUCH_REACH / matrix.a : REACH;
    const i = nearestPoint(points, local.x, local.y, reach, (n) => visible(points[n]));
    return i < 0 ? null : points[i];
  }

  function onMove(e: PointerEvent<SVGSVGElement>) {
    // Touch and pen have no hover: a tap selects (onClick), and the finger stays free to scroll the page.
    if (e.pointerType !== "mouse") return;
    // Only re-renders when the focused point changes: staying still or over empty space leaves the SVG alone.
    setFocusId(nearest(e, false)?.deputado.id ?? null);
  }

  function onClick() {
    if (press.current.type === "mouse") {
      if (focus) navigate(`/deputados/${focus.deputado.id}`);
      return;
    }
    // A tap selects the point nearest to the finger, or clears the selection on empty space. The profile link sits in
    // the panel below, so a tap slightly off target never leaves the page. It uses where the finger touched, not the
    // click's position: the browser may move a tap's click toward a nearby clickable element.
    setSelectedId(nearest(press.current, true)?.deputado.id ?? null);
  }

  // Base layer of the points: it does not depend on the focus, so hovering does not re-render it (it only changes
  // when the filters change). The focused point is drawn on top as a single larger mark — so a mouse move
  // updates 1 node, not all ~500. This is what eliminates the stutter and the per-event memory churn.
  const baseMarks = useMemo(
    () =>
      points.map((p) => {
        const g = grouping == null ? null : p.grupos[grouping];
        const active = (g == null || !hiddenItems.has(g)) && (highlighted ? highlighted(p) : true);
        const color = !active ? "fill-slate-300 dark:fill-slate-700" : g == null ? "fill-slate-500 dark:fill-slate-400" : GROUPS[g].fill;
        return (
          <Mark
            key={p.deputado.id}
            shape={g == null ? "circle" : GROUPS[g].shape}
            x={p.px}
            y={p.py}
            r={highlighted && active ? 6.5 : 5}
            className={active ? color : `${color} opacity-50`}
          />
        );
      }),
    [points, grouping, hiddenItems, highlighted],
  );

  const enlarged = (p: ScreenPoint) => {
    const g = groupOf(p);
    const active = visible(p) && (highlighted ? highlighted(p) : true);
    const color = !active ? "fill-slate-300 dark:fill-slate-700" : g == null ? "fill-slate-500 dark:fill-slate-400" : GROUPS[g].fill;
    return <Mark shape={g == null ? "circle" : GROUPS[g].shape} x={p.px} y={p.py} r={8} className={color} />;
  };

  const description =
    `Dispersão com ${number(map.deputados)} deputados e ${number(map.votacoes)} votações. ` +
    `Eixo 1 mostra ${fraction(map.varianciaX)} da variação; eixo 2, ${fraction(map.varianciaY)}. ` +
    "A seção “Os mesmos dados em lista”, mais abaixo, traz cada deputado em texto.";
  const share = (axis: 1 | 2) => `${fraction(axis === 1 ? map.varianciaX : map.varianciaY)} da variação`;
  const [across, upright] = frame.transposed ? ([2, 1] as const) : ([1, 2] as const);
  // On a phone one line would cross the dense middle of the map: the name and the share go on two short lines.
  const axisName = (axis: 1 | 2) => (narrow ? [`Eixo ${axis}`, share(axis)] : [`Eixo ${axis} · ${share(axis)}`]);
  // The box takes the size of each frame from CSS, before hydration: the switch to the portrait frame on a phone
  // then redraws the map without pushing the rest of the page down. The 36rem floor keeps the map legible when the
  // viewport is short (zoomed in or a landscape phone); the 100% cap keeps it inside the card.
  const box = {
    "--wide-width": `min(100%, max(36rem, calc((100svh - 15rem) * ${WIDE_FRAME.width / WIDE_FRAME.height})))`,
    "--narrow-ratio": `${portrait.width} / ${portrait.height}`,
  } as CSSProperties;
  const chosenGroup = chosen && groupOf(chosen);

  return (
    <div>
      {/* Height follows width (same scale on both axes); wide screens cap the width to fit the filters, phones span the card. */}
      <div className="relative mx-auto w-(--wide-width) max-sm:-mx-3 max-sm:aspect-(--narrow-ratio) max-sm:w-auto" style={box}>
        <svg
          ref={svg}
          viewBox={`0 0 ${frame.width} ${frame.height}`}
          className="h-auto w-full touch-manipulation rounded-lg bg-slate-50 select-none max-sm:rounded-none dark:bg-slate-950/60"
          role="img"
          aria-label={description}
          onPointerDown={(e) => {
            press.current = { type: e.pointerType, clientX: e.clientX, clientY: e.clientY };
          }}
          onPointerMove={onMove}
          onPointerLeave={() => setFocusId(null)}
          onClick={onClick}
          style={{ cursor: focus ? "pointer" : "default" }}
        >
          <Grid xAxis={xAxis} yAxis={yAxis} />

          <g className="stroke-slate-50 dark:stroke-slate-950" strokeWidth={1.5} strokeLinejoin="round">
            {baseMarks}
            {focus && enlarged(focus)}
            {chosen && (
              <>
                {enlarged(chosen)}
                <circle cx={chosen.px} cy={chosen.py} r={13} className="fill-none stroke-slate-900 dark:stroke-slate-100" strokeWidth={2} />
              </>
            )}
          </g>

          <CentralAxes xAxis={xAxis} yAxis={yAxis} horizontal={axisName(across)} vertical={axisName(upright)} />

          {acronyms &&
            labels.map((r) => (
              <text
                key={r.party}
                x={r.x}
                y={r.y}
                textAnchor="middle"
                dominantBaseline="middle"
                className="pointer-events-none fill-slate-900 text-[15px] font-semibold dark:fill-slate-100"
                style={{ paintOrder: "stroke", stroke: "var(--halo)", strokeWidth: 4 }}
              >
                {r.party}
              </text>
            ))}
        </svg>

        {focus && (
          <div
            className="pointer-events-none absolute z-10 w-60 -translate-x-1/2 -translate-y-full rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm shadow-lg dark:border-slate-700 dark:bg-slate-900"
            style={{ left: `${(focus.px / frame.width) * 100}%`, top: `calc(${(focus.py / frame.height) * 100}% - 12px)` }}
          >
            <div className="font-semibold">{deputyName(focus.deputado)}</div>
            <div className="muted text-xs">{partyState(focus.deputado) || "Partido não informado"}</div>
            <dl className="mt-1 grid grid-cols-[auto_1fr] gap-x-2 text-xs tabular-nums">
              {groupOf(focus) != null && (
                <>
                  <dt className="muted">Grupo</dt>
                  <dd>{GROUPS[groupOf(focus)!].name}</dd>
                </>
              )}
              <dt className="muted">Votações</dt>
              <dd>{number(focus.votacoes)}</dd>
              <dt className="muted">Eixo 1</dt>
              <dd>{decimal(focus.x, 2)}</dd>
              <dt className="muted">Eixo 2</dt>
              <dd>{decimal(focus.y, 2)}</dd>
            </dl>
          </div>
        )}
      </div>

      {/* Touch selection: always on phones (hint while empty, fixed minimum height); on wider screens only after a tap. */}
      <div
        data-selection
        aria-live="polite"
        className={`mt-2 flex min-h-16 items-center gap-3 rounded-lg border border-slate-200 px-3 py-2 text-sm dark:border-slate-700 ${chosen ? "" : "sm:hidden"}`}
      >
        {chosen ? (
          <>
            <div className="min-w-0 flex-1">
              <div className="font-semibold">{deputyName(chosen.deputado)}</div>
              <div className="muted text-xs tabular-nums">
                {[
                  partyState(chosen.deputado) || "Partido não informado",
                  chosenGroup != null && GROUPS[chosenGroup].name,
                  `${number(chosen.votacoes)} votações`,
                ]
                  .filter(Boolean)
                  .join(" · ")}
              </div>
            </div>
            <Link to={`/deputados/${chosen.deputado.id}`} className="btn shrink-0">
              Ver perfil
            </Link>
          </>
        ) : (
          <p className="muted text-xs">
            Toque perto de um ponto para ver o deputado.
            {frame.transposed && ` Nesta tela, o mapa fica de pé: o eixo ${upright} está na vertical.`}
          </p>
        )}
      </div>
    </div>
  );
}

interface GroupLegendProps {
  grouping: ProximityMap["agrupamentos"][number];
  hiddenItems: ReadonlySet<number>;
  toggle: (group: number) => void;
}

/** Group legend; each item toggles its group on the map. */
export function GroupLegend({ grouping, hiddenItems, toggle }: GroupLegendProps) {
  return (
    <ul className="flex flex-wrap gap-2 text-sm" aria-label="Grupos (clique para mostrar ou esconder)">
      {grouping.grupos.map((g) => {
        const def = GROUPS[g.indice];
        const enabled = !hiddenItems.has(g.indice);
        return (
          <li key={g.indice}>
            <button
              type="button"
              aria-pressed={enabled}
              onClick={() => toggle(g.indice)}
              className={`chip gap-2 py-1 ${enabled ? "" : "text-slate-500 line-through dark:text-slate-400"}`}
            >
              <svg viewBox="0 0 16 16" className="size-3.5" aria-hidden="true">
                <Mark shape={def.shape} x={8} y={8} r={6} className={def.fill} />
              </svg>
              {def.name}
              <span className="muted tabular-nums">{number(g.deputados)}</span>
            </button>
          </li>
        );
      })}
    </ul>
  );
}

interface GroupMarkProps {
  group: number;
}

/** Mark (shape and color) of a voting group, as drawn on the map. */
export function GroupMark({ group }: GroupMarkProps) {
  const def = GROUPS[group];

  return (
    <span className="inline-flex items-center gap-1.5 whitespace-nowrap">
      <svg viewBox="0 0 16 16" className="size-3" aria-hidden="true">
        <Mark shape={def.shape} x={8} y={8} r={6} className={def.fill} />
      </svg>
      {def.name}
    </span>
  );
}

interface MarkProps {
  shape: (typeof GROUPS)[number]["shape"];
  x: number;
  y: number;
  r: number;
  className: string;
}

/** A point's shape. The stroke comes from the enclosing group (on the map; the legend has none). */
function Mark({ shape, x, y, r, className }: MarkProps) {
  if (shape === "square") {
    const side = r * 1.7;
    return <rect x={tenth(x - side / 2)} y={tenth(y - side / 2)} width={side} height={side} rx={1} className={className} />;
  }
  if (shape === "triangle") {
    const h = r * 2.1;
    const points = `${x},${tenth(y - h * 0.6)} ${tenth(x + h * 0.55)},${tenth(y + h * 0.4)} ${tenth(x - h * 0.55)},${tenth(y + h * 0.4)}`;
    return <polygon points={points} className={className} />;
  }

  return <circle cx={x} cy={y} r={r} className={className} />;
}

/** Rounds to one decimal: a tenth of an SVG unit is below a pixel, and short numbers keep the map's markup small. */
function tenth(v: number) {
  return Math.round(v * 10) / 10;
}

type Axis = { min: number; max: number; marks: number[]; to: (v: number) => number };

interface GridProps {
  xAxis: Axis;
  yAxis: Axis;
}

/** Grid and edge values, beneath the points. */
function Grid({ xAxis, yAxis }: GridProps) {
  const x0 = xAxis.to(xAxis.min);
  const x1 = xAxis.to(xAxis.max);
  const y0 = yAxis.to(yAxis.min);
  const y1 = yAxis.to(yAxis.max);

  return (
    <g aria-hidden="true" className="text-[13px]">
      <rect x={x0} y={y1} width={x1 - x0} height={y0 - y1} className="fill-none stroke-slate-300 dark:stroke-slate-700" />
      {xAxis.marks.map((m) => (
        <g key={`x${m}`}>
          {m !== 0 && <line x1={xAxis.to(m)} x2={xAxis.to(m)} y1={y0} y2={y1} className="stroke-slate-200 dark:stroke-slate-800" />}
          <text x={xAxis.to(m)} y={y0 + 18} textAnchor="middle" className="fill-slate-500 tabular-nums dark:fill-slate-400">
            {decimal(m, 1)}
          </text>
        </g>
      ))}
      {yAxis.marks.map((m) => (
        <g key={`y${m}`}>
          {m !== 0 && <line x1={x0} x2={x1} y1={yAxis.to(m)} y2={yAxis.to(m)} className="stroke-slate-200 dark:stroke-slate-800" />}
          <text x={x0 - 8} y={yAxis.to(m)} textAnchor="end" dominantBaseline="middle" className="fill-slate-500 tabular-nums dark:fill-slate-400">
            {decimal(m, 1)}
          </text>
        </g>
      ))}
    </g>
  );
}

interface CentralAxesProps {
  xAxis: Axis;
  yAxis: Axis;
  /** Name of the horizontal axis, one line per item (two on phones, where one line does not fit). */
  horizontal: readonly string[];
  /** Name of the vertical axis, one line per item. */
  vertical: readonly string[];
}

/**
 * Central axes, above the points: they cross at the origin (0; 0), which sits at the center of the chart, with an
 * arrow and a name at the positive end of each one.
 */
function CentralAxes({ xAxis, yAxis, horizontal, vertical }: CentralAxesProps) {
  const ox = xAxis.to(0);
  const oy = yAxis.to(0);
  const x0 = xAxis.to(xAxis.min);
  const x1 = xAxis.to(xAxis.max);
  const y0 = yAxis.to(yAxis.min);
  const y1 = yAxis.to(yAxis.max);

  return (
    <g aria-hidden="true" className="pointer-events-none">
      <line x1={x0} x2={x1 - 2} y1={oy} y2={oy} className="stroke-slate-600 dark:stroke-slate-300" strokeWidth={2} />
      <line x1={ox} x2={ox} y1={y0} y2={y1 + 2} className="stroke-slate-600 dark:stroke-slate-300" strokeWidth={2} />
      <polygon points={`${x1},${oy} ${x1 - 11},${oy - 6} ${x1 - 11},${oy + 6}`} className="fill-slate-600 dark:fill-slate-300" />
      <polygon points={`${ox},${y1} ${ox - 6},${y1 + 11} ${ox + 6},${y1 + 11}`} className="fill-slate-600 dark:fill-slate-300" />
      <AxisName x={x1 - 14} y={oy + 24} lines={horizontal} end />
      <AxisName x={ox + 12} y={y1 + 16} lines={vertical} />
    </g>
  );
}

interface AxisNameProps {
  x: number;
  y: number;
  lines: readonly string[];
  /** Anchors the text by its end (the name ends at `x`). */
  end?: boolean;
}

/** Name of a central axis, with a halo so it stays legible over the points. */
function AxisName({ x, y, lines, end = false }: AxisNameProps) {
  return (
    <text
      x={x}
      y={y}
      textAnchor={end ? "end" : undefined}
      className="fill-slate-900 text-[15px] font-semibold dark:fill-slate-100"
      style={{ paintOrder: "stroke", stroke: "var(--halo)", strokeWidth: 5 }}
    >
      {lines.map((line, i) => (
        <tspan key={line} x={x} dy={i === 0 ? undefined : 18}>
          {line}
        </tspan>
      ))}
    </text>
  );
}

type Limits = { maxX: number; maxY: number };

/** Symmetric range of each axis, rounded up to the grid step: the origin (0; 0) sits at the center of the chart. */
function axisLimits(raw: readonly MapPoint[]): Limits {
  const limit = (v: number[]) => Math.max(STRIDE, Math.ceil(Math.max(...v.map(Math.abs)) / STRIDE - 1e-9) * STRIDE);
  return { maxX: limit(raw.map((p) => p.x)), maxY: limit(raw.map((p) => p.y)) };
}

/** Maps the coordinates into the frame with the same scale on both axes (does not distort distances). */
function project(raw: readonly MapPoint[], frame: Frame, limits: Limits) {
  const { width, height, transposed } = frame;
  // In the portrait frame axis 1 runs vertically, and the screen's horizontal shows axis 2.
  const [maxH, maxV] = transposed ? [limits.maxY, limits.maxX] : [limits.maxX, limits.maxY];
  const usableWidth = width - MARGIN.left - MARGIN.right;
  const usableHeight = height - MARGIN.top - MARGIN.bottom;
  const scale = Math.min(usableWidth / (2 * maxH), usableHeight / (2 * maxV));
  const spareX = (usableWidth - 2 * maxH * scale) / 2;
  const spareY = (usableHeight - 2 * maxV * scale) / 2;
  const toX = (v: number) => MARGIN.left + spareX + (v + maxH) * scale;
  const toY = (v: number) => height - MARGIN.bottom - spareY - (v + maxV) * scale;
  const marks = (max: number) => {
    const items: number[] = [];
    for (let v = -max; v <= max + 1e-9; v += STRIDE) items.push(Math.round(v * 10) / 10);
    return items;
  };

  const points: ScreenPoint[] = raw.map((p) => ({
    ...p,
    px: tenth(toX(transposed ? p.y : p.x)),
    py: tenth(toY(transposed ? p.x : p.y)),
  }));
  const groups = new Map<string, ScreenPoint[]>();
  for (const p of points) {
    if (!p.deputado.partido) continue;
    groups.set(p.deputado.partido, [...(groups.get(p.deputado.partido) ?? []), p]);
  }
  const labels = spreadLabels(
    [...groups.entries()]
      .filter(([, items]) => items.length >= MIN_LABEL)
      .map(([acronym, items]) => ({
        party: acronym,
        x: items.reduce((s, p) => s + p.px, 0) / items.length,
        y: items.reduce((s, p) => s + p.py, 0) / items.length,
      })),
    frame,
  );
  return {
    points,
    labels,
    xAxis: { min: -maxH, max: maxH, marks: marks(maxH), to: toX },
    yAxis: { min: -maxV, max: maxV, marks: marks(maxV), to: toY },
  };
}

/**
 * When several parties vote alike, their centers end up close together and their acronyms overlap.
 * Pushes the labels apart (along the axis of smallest overlap), keeping them close to the party's
 * actual center.
 */
function spreadLabels<T extends { party: string; x: number; y: number }>(labels: T[], frame: Frame): T[] {
  const LABEL_HEIGHT = 20;
  const adjusted = labels.map((r) => ({ ...r, width: r.party.length * 8.5 + 14 }));

  for (let iteration = 0; iteration < 40; iteration++) {
    let overlaps = false;
    for (let i = 0; i < adjusted.length; i++) {
      for (let j = i + 1; j < adjusted.length; j++) {
        const a = adjusted[i];
        const b = adjusted[j];
        const dx = b.x - a.x;
        const dy = b.y - a.y;
        const overlapX = (a.width + b.width) / 2 - Math.abs(dx);
        const overlapY = LABEL_HEIGHT - Math.abs(dy);
        if (overlapX <= 0 || overlapY <= 0) continue;
        overlaps = true;
        if (overlapX < overlapY) {
          const offset = overlapX / 2 + 0.5;
          const sign = dx < 0 ? -1 : 1;
          a.x -= offset * sign;
          b.x += offset * sign;
        } else {
          const offset = overlapY / 2 + 0.5;
          const sign = dy < 0 ? -1 : 1;
          a.y -= offset * sign;
          b.y += offset * sign;
        }
      }
    }
    if (!overlaps) break;
  }
  for (const r of adjusted) {
    r.x = Math.min(frame.width - MARGIN.right - 20, Math.max(MARGIN.left + 20, r.x));
    r.y = Math.min(frame.height - MARGIN.bottom - 10, Math.max(MARGIN.top + 10, r.y));
  }
  return adjusted;
}

/** Interpretation of the silhouette score according to the Kaufman and Rousseeuw reference. */
export function silhouetteReading(v: number) {
  if (v > 0.7) return "estrutura forte";
  if (v > 0.5) return "estrutura razoável";
  if (v > 0.25) return "estrutura fraca";
  return "sem estrutura relevante";
}

interface GroupsTableProps {
  map: ProximityMap;
  grouping: number;
}

/** Groups of a clustering: size, agreement within the group and with the other groups, central deputy and parties. */
export function GroupsTable({ map, grouping }: GroupsTableProps) {
  const a = map.agrupamentos[grouping];
  const partiesByGroup = a.grupos.map((g) => {
    const count = new Map<string, number>();
    for (const p of map.pontos) {
      if (p.grupos[grouping] !== g.indice) continue;
      const acronym = p.deputado.partido ?? "não informado";
      count.set(acronym, (count.get(acronym) ?? 0) + 1);
    }
    return [...count.entries()].sort((x, y) => y[1] - x[1]);
  });
  const medoidName = (id: number) => map.pontos.find((p) => p.deputado.id === id)?.deputado;

  return (
    <div className="overflow-x-auto" tabIndex={0} role="region" aria-label={`Os ${a.k} grupos`}>
      <table className="w-full text-sm font-stretch-semi-condensed">
        <caption className="sr-only">Os {a.k} grupos</caption>
        <thead>
          <tr className="muted border-b border-slate-200 text-left align-bottom dark:border-slate-700">
            <th className="py-2 pr-3 font-medium">Grupo</th>
            <th className="py-2 pr-3 text-right font-medium">Deputados</th>
            {a.grupos.map((g) => (
              <th key={g.indice} className="py-2 pr-3 text-right font-medium">
                Concordância com o {GROUPS[g.indice].name.toLowerCase()}
              </th>
            ))}
            <th className="py-2 pr-3 font-medium">Deputado central</th>
            <th className="py-2 font-medium">Partidos com mais membros no grupo</th>
          </tr>
        </thead>
        <tbody>
          {a.grupos.map((g, i) => {
            const central = medoidName(g.medoide.id) ?? g.medoide;
            return (
              <tr key={g.indice} className="border-b border-slate-200 align-top last:border-0 dark:border-slate-700">
                <td className="py-2 pr-3">
                  <GroupMark group={g.indice} />
                </td>
                <td className="py-2 pr-3 text-right tabular-nums">{number(g.deputados)}</td>
                {g.concordancia.map((c, j) => (
                  <td key={j} className={`py-2 pr-3 text-right tabular-nums ${i === j ? "font-semibold" : ""}`}>
                    {fraction(c)}
                    {i === j && <span className="muted block text-xs font-normal">interna</span>}
                  </td>
                ))}
                <td className="py-2 pr-3">
                  <Link to={`/deputados/${central.id}`} className="link">
                    {deputyName(central)}
                  </Link>
                  <span className="muted block text-xs">{partyState(central)}</span>
                </td>
                <td className="py-2 text-xs">
                  {partiesByGroup[i]
                    .slice(0, 5)
                    .map(([acronym, n]) => `${acronym} ${number(n)}`)
                    .join(" · ")}
                  {partiesByGroup[i].length > 5 && <span className="muted"> · +{partiesByGroup[i].length - 5} partidos</span>}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

interface PartiesTableProps {
  map: ProximityMap;
  grouping: number | null;
}

/** Parties: internal agreement, mean position on the axes and how their deputies are distributed across groups. */
export function PartiesTable({ map, grouping }: PartiesTableProps) {
  const rows = map.partidos.map((pt) => {
    const members = map.pontos.filter((p) => (p.deputado.partido ?? "Partido não informado") === pt.partido);
    const mean = (f: (p: MapPoint) => number) => (members.length ? members.reduce((s, p) => s + f(p), 0) / members.length : null);
    const byGroup =
      grouping == null ? [] : map.agrupamentos[grouping].grupos.map((g) => members.filter((p) => p.grupos[grouping] === g.indice).length);
    return { ...pt, x: mean((p) => p.x), y: mean((p) => p.y), byGroup };
  });

  return (
    <div className="overflow-x-auto" tabIndex={0} role="region" aria-label="Partidos no mapa">
      <table className="w-full text-sm font-stretch-semi-condensed">
        <caption className="sr-only">Partidos no mapa</caption>
        <thead>
          <tr className="muted border-b border-slate-200 text-left align-bottom dark:border-slate-700">
            <th className="py-2 pr-3 font-medium">Partido</th>
            <th className="py-2 pr-3 text-right font-medium">Deputados no mapa</th>
            <th className="py-2 pr-3 text-right font-medium">Concordância interna</th>
            <th className="py-2 pr-3 text-right font-medium">Média no eixo 1</th>
            <th className="py-2 pr-3 text-right font-medium">Média no eixo 2</th>
            {grouping != null && <th className="py-2 font-medium">Deputados por grupo</th>}
          </tr>
        </thead>
        <tbody>
          {rows.map((l) => (
            <tr key={l.partido} className="border-b border-slate-200 last:border-0 dark:border-slate-700">
              <td className="py-1.5 pr-3 font-medium">{l.partido}</td>
              <td className="py-1.5 pr-3 text-right tabular-nums">{number(l.deputados)}</td>
              <td className="py-1.5 pr-3 text-right tabular-nums">{fraction(l.concordanciaInterna)}</td>
              <td className="py-1.5 pr-3 text-right tabular-nums">{decimal(l.x, 2)}</td>
              <td className="py-1.5 pr-3 text-right tabular-nums">{decimal(l.y, 2)}</td>
              {grouping != null && (
                <td className="py-1.5">
                  <GroupDistribution counts={l.byGroup} />
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

interface GroupDistributionProps {
  counts: readonly number[];
}

/** Short stacked bar with each group's count as text (color is never used on its own). */
function GroupDistribution({ counts }: GroupDistributionProps) {
  const total = counts.reduce((s, n) => s + n, 0) || 1;

  return (
    <div className="flex items-center gap-2">
      <div className="flex h-2.5 w-28 shrink-0 gap-px overflow-hidden rounded-sm bg-slate-100 dark:bg-slate-800" aria-hidden="true">
        {counts.map((n, g) => (n > 0 ? <span key={g} className={GROUPS[g].background} style={{ width: `${(n / total) * 100}%` }} /> : null))}
      </div>
      <span className="muted text-xs whitespace-nowrap tabular-nums">{counts.map((n, g) => `${g + 1}: ${number(n)}`).join(" · ")}</span>
    </div>
  );
}
