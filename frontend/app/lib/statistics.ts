/**
 * Descriptive statistics for the distribution charts. Robust methods (quantiles, not mean and standard deviation):
 * deputy metrics are skewed and bounded (spending has a cap and a tail of partial mandates), and a normal curve
 * fitted to them would draw a shape the data does not have.
 *
 * @module ~/lib/statistics
 * @layer shared
 */

/** Quantile p (0 to 1) of sorted values, with linear interpolation between neighbors (type 7, as in R and Excel). */
export function quantile(sorted: readonly number[], p: number): number {
  if (sorted.length === 0) return NaN;
  const h = (sorted.length - 1) * p;
  const i = Math.floor(h);
  return i + 1 < sorted.length ? sorted[i] + (h - i) * (sorted[i + 1] - sorted[i]) : sorted[i];
}

/** Fraction (0 to 1) of the values strictly less than v. */
export function fractionBelow(values: readonly number[], v: number): number {
  return values.length === 0 ? NaN : values.filter((x) => x < v).length / values.length;
}

/**
 * Silverman bandwidth (robust version): 0.9 × min(standard deviation, interquartile range / 1.34) × n^(-1/5).
 * Values sorted in ascending order.
 */
export function silvermanBandwidth(sorted: readonly number[]): number {
  const n = sorted.length;
  if (n < 2) return 1;
  const mean = sorted.reduce((s, v) => s + v, 0) / n;
  const dp = Math.sqrt(sorted.reduce((s, v) => s + (v - mean) ** 2, 0) / (n - 1));
  const iqr = quantile(sorted, 0.75) - quantile(sorted, 0.25);
  const scale = Math.min(dp, iqr / 1.34) || dp || 1;
  return 0.9 * scale * n ** -0.2;
}

/**
 * Gaussian kernel density estimate (KDE) at `points` evenly spaced positions between lo and hi. The mass the kernel
 * would put outside [lo, hi] is reflected back at the edges, so the curve does not drop artificially next to a real
 * bound (zero, or the allowance cap).
 */
export function kernelDensityEstimate(sorted: readonly number[], lo: number, hi: number, points = 120): { x: number; y: number }[] {
  const h = silvermanBandwidth(sorted);
  const n = sorted.length;
  const k = (u: number) => Math.exp(-0.5 * u * u);
  return Array.from({ length: points }, (_, i) => {
    const x = lo + ((hi - lo) * i) / (points - 1);
    let sum = 0;
    for (const v of sorted) sum += k((x - v) / h) + k((x - (2 * lo - v)) / h) + k((x - (2 * hi - v)) / h);
    return { x, y: sum / (n * h * Math.sqrt(2 * Math.PI)) };
  });
}
