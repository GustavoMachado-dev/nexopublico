/**
 * Estatística descritiva para os gráficos de distribuição. Métodos robustos (quantis, não média e desvio-padrão):
 * as métricas dos deputados são assimétricas e limitadas (o gasto tem teto e uma cauda de mandatos parciais), e uma
 * curva normal ajustada a elas desenharia uma forma que os dados não têm.
 */

/** Quantil p (0 a 1) de valores já ordenados, com interpolação linear entre os vizinhos (tipo 7, o do R e do Excel). */
export function quantil(ordenados: readonly number[], p: number): number {
  if (ordenados.length === 0) return NaN;
  const h = (ordenados.length - 1) * p;
  const i = Math.floor(h);
  return i + 1 < ordenados.length ? ordenados[i] + (h - i) * (ordenados[i + 1] - ordenados[i]) : ordenados[i];
}

/** Fração (0 a 1) dos valores estritamente menores que v. */
export function fracaoAbaixo(valores: readonly number[], v: number): number {
  return valores.length === 0 ? NaN : valores.filter((x) => x < v).length / valores.length;
}

/**
 * Largura de banda de Silverman (versão robusta): 0,9 × min(desvio-padrão, intervalo interquartil / 1,34) × n^(-1/5).
 * Ordenados em ordem crescente.
 */
export function larguraSilverman(ordenados: readonly number[]): number {
  const n = ordenados.length;
  if (n < 2) return 1;
  const media = ordenados.reduce((s, v) => s + v, 0) / n;
  const dp = Math.sqrt(ordenados.reduce((s, v) => s + (v - media) ** 2, 0) / (n - 1));
  const iqr = quantil(ordenados, 0.75) - quantil(ordenados, 0.25);
  const escala = Math.min(dp, iqr / 1.34) || dp || 1;
  return 0.9 * escala * n ** -0.2;
}

/**
 * Densidade estimada por núcleo gaussiano (KDE) em `pontos` posições igualmente espaçadas entre lo e hi. A massa que
 * o núcleo poria fora de [lo, hi] é refletida de volta nas bordas, para a curva não cair artificialmente junto a um
 * limite real (zero, ou o teto da cota).
 */
export function densidade(ordenados: readonly number[], lo: number, hi: number, pontos = 120): { x: number; y: number }[] {
  const h = larguraSilverman(ordenados);
  const n = ordenados.length;
  const k = (u: number) => Math.exp(-0.5 * u * u);
  return Array.from({ length: pontos }, (_, i) => {
    const x = lo + ((hi - lo) * i) / (pontos - 1);
    let soma = 0;
    for (const v of ordenados) soma += k((x - v) / h) + k((x - (2 * lo - v)) / h) + k((x - (2 * hi - v)) / h);
    return { x, y: soma / (n * h * Math.sqrt(2 * Math.PI)) };
  });
}
