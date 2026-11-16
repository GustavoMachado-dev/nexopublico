/**
 * Escala de calor dos mapas de calor e do mapa por UF: verde (menor) → amarelo → vermelho (maior). Cinco faixas para
 * mapas com legenda em faixas; interpolação contínua em OKLab para as tabelas de calor. Vermelho e verde se confundem
 * para quem tem daltonismo vermelho-verde: por isso o valor sempre aparece escrito na célula ou na dica.
 */
export const HEAT_BINS = [
  { fundo: "#1a9850", texto: "#0f172a" },
  { fundo: "#91cf60", texto: "#0f172a" },
  { fundo: "#fee08b", texto: "#0f172a" },
  { fundo: "#fc8d59", texto: "#0f172a" },
  { fundo: "#d73027", texto: "#ffffff" },
] as const;

const GREEN = HEAT_BINS[0].fundo;
const YELLOW = HEAT_BINS[2].fundo;
const RED = HEAT_BINS[4].fundo;

/** Cor de t (0 a 1) na escala verde → amarelo → vermelho. */
export function heatColor(t: number): string {
  const v = Math.max(0, Math.min(1, t));
  return v <= 0.5
    ? `color-mix(in oklab, ${YELLOW} ${Math.round(v * 200)}%, ${GREEN})`
    : `color-mix(in oklab, ${RED} ${Math.round((v - 0.5) * 200)}%, ${YELLOW})`;
}

/** Cor do texto sobre corCalor(t): escuro, a não ser no trecho vermelho mais intenso. */
export function heatText(t: number): string {
  return t > 0.85 ? "#ffffff" : "#0f172a";
}
