/**
 * Estatística descritiva para os gráficos de distribuição. Métodos robustos (quantis, não média e desvio-padrão):
 * as métricas dos deputados são assimétricas e limitadas (o gasto tem teto e uma cauda de mandatos parciais), e uma
 * curva normal ajustada a elas desenharia uma forma que os dados não têm.
 */

/** Quantil p (0 a 1) de valores já ordenados, com interpolação linear entre os vizinhos (tipo 7, o do R e do Excel). */
export function quantile(sorted: readonly number[], p: number): number {
  if (sorted.length === 0) return NaN;
  const h = (sorted.length - 1) * p;
  const i = Math.floor(h);
  return i + 1 < sorted.length ? sorted[i] + (h - i) * (sorted[i + 1] - sorted[i]) : sorted[i];
}

/** Fração (0 a 1) dos valores estritamente menores que v. */
export function fractionBelow(values: readonly number[], v: number): number {
  return values.length === 0 ? NaN : values.filter((x) => x < v).length / values.length;
}

/**
 * Largura de banda de Silverman (versão robusta): 0,9 × min(desvio-padrão, intervalo interquartil / 1,34) × n^(-1/5).
 * Ordenados em ordem crescente.
 */
export function silvermanWidth(sorted: readonly number[]): number {
  const n = sorted.length;
  if (n < 2) return 1;
  const mean = sorted.reduce((s, v) => s + v, 0) / n;
  const dp = Math.sqrt(sorted.reduce((s, v) => s + (v - mean) ** 2, 0) / (n - 1));
  const iqr = quantile(sorted, 0.75) - quantile(sorted, 0.25);
  const scale = Math.min(dp, iqr / 1.34) || dp || 1;
  return 0.9 * scale * n ** -0.2;
}

/**
 * Densidade estimada por núcleo gaussiano (KDE) em `pontos` posições igualmente espaçadas entre lo e hi. A massa que
 * o núcleo poria fora de [lo, hi] é refletida de volta nas bordas, para a curva não cair artificialmente junto a um
 * limite real (zero, ou o teto da cota).
 */
export function density(sorted: readonly number[], lo: number, hi: number, points = 120): { x: number; y: number }[] {
  const h = silvermanWidth(sorted);
  const n = sorted.length;
  const k = (u: number) => Math.exp(-0.5 * u * u);
  return Array.from({ length: points }, (_, i) => {
    const x = lo + ((hi - lo) * i) / (points - 1);
    let sum = 0;
    for (const v of sorted) sum += k((x - v) / h) + k((x - (2 * lo - v)) / h) + k((x - (2 * hi - v)) / h);
    return { x, y: sum / (n * h * Math.sqrt(2 * Math.PI)) };
  });
}
