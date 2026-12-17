/**
 * Voting proximity map helpers: the points in columns for the page payload, the chart frame for wide and narrow
 * screens and the point nearest to a pointer or a finger.
 *
 * @module ~/lib/proximity
 * @layer shared
 */
import type { ProximityMap } from "~/types/analyses";

type MapPoint = ProximityMap["pontos"][number];

/**
 * The map's points as one array per field, in the same order. The page serializes its data with one entry per
 * object and per value: a column holds only the values, which halves the points' share of the HTML.
 */
export type PackedPoints = {
  id: number[];
  nome: (string | null)[];
  partido: (string | null)[];
  uf: (string | null)[];
  x: number[];
  y: number[];
  votacoes: number[];
  /** `grupos[i][n]`: group of point n in clustering i. */
  grupos: number[][];
};

/** Turns the API's points into columns (done in the loader, on the server). */
export function packPoints(points: readonly MapPoint[]): PackedPoints {
  const clusterings = points.reduce((n, p) => Math.max(n, p.grupos.length), 0);

  return {
    id: points.map((p) => p.deputado.id),
    nome: points.map((p) => p.deputado.nome),
    partido: points.map((p) => p.deputado.partido),
    uf: points.map((p) => p.deputado.uf),
    x: points.map((p) => p.x),
    y: points.map((p) => p.y),
    votacoes: points.map((p) => p.votacoes),
    grupos: Array.from({ length: clusterings }, (_, i) => points.map((p) => p.grupos[i])),
  };
}

/** Rebuilds the API's points from the columns (the inverse of {@link packPoints}). */
export function unpackPoints(packed: PackedPoints): MapPoint[] {
  return packed.id.map((id, n) => ({
    deputado: { id, nome: packed.nome[n], partido: packed.partido[n], uf: packed.uf[n] },
    x: packed.x[n],
    y: packed.y[n],
    votacoes: packed.votacoes[n],
    grupos: packed.grupos.map((column) => column[n]),
  }));
}

/** Size of the chart's coordinate space (SVG units) and whether axis 1 runs vertically. */
export type Frame = { width: number; height: number; transposed: boolean };

/** Space around the plot area, in SVG units: tick values on the left and at the bottom. */
export const MARGIN = { left: 48, right: 16, top: 16, bottom: 32 } as const;

/** Wide screens: landscape frame with axis 1 horizontal. */
export const WIDE_FRAME: Frame = { width: 1000, height: 660, transposed: false };

/** Width of the narrow frame: close to a phone's width in CSS pixels, so marks and text keep their size. */
const NARROW_WIDTH = 400;
/** Bounds for the narrow frame's height relative to its width (never squat, never taller than a phone screen). */
const NARROW_RATIO = { min: 0.75, max: 1.5 } as const;

/**
 * Portrait frame for phones. The longer of the two data ranges runs vertically (on the usual map, axis 1), and the
 * height follows from the data with the same scale on both axes, so distances are not distorted.
 *
 * @param spanX - Range shown on axis 1 (maximum minus minimum).
 * @param spanY - Range shown on axis 2.
 */
export function narrowFrame(spanX: number, spanY: number): Frame {
  const transposed = spanX > spanY;
  const [across, along] = transposed ? [spanY, spanX] : [spanX, spanY];
  const usableWidth = NARROW_WIDTH - MARGIN.left - MARGIN.right;
  const height = MARGIN.top + MARGIN.bottom + (along / (across || 1)) * usableWidth;
  const bounded = Math.min(NARROW_WIDTH * NARROW_RATIO.max, Math.max(NARROW_WIDTH * NARROW_RATIO.min, height));

  return { width: NARROW_WIDTH, height: Math.round(bounded), transposed };
}

/**
 * Index of the point closest to (x; y), or -1 when none is within `reach`. Linear scan: the map has a few hundred
 * points, and it runs once per pointer event.
 *
 * @param reach - Largest distance that still counts, in the same units as the coordinates.
 * @param accept - Skips the points for which it returns false (hidden groups).
 */
export function nearestPoint(
  points: readonly { px: number; py: number }[],
  x: number,
  y: number,
  reach: number,
  accept: (index: number) => boolean = () => true,
): number {
  let best = -1;
  let smallest = reach;
  for (let i = 0; i < points.length; i++) {
    if (!accept(i)) continue;
    const d = Math.hypot(points[i].px - x, points[i].py - y);
    if (d < smallest) {
      smallest = d;
      best = i;
    }
  }
  return best;
}
