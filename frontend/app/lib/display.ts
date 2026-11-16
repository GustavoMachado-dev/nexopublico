/**
 * Text size, an accessibility preference. Changes the root (<html>) font size: the site's text, spacing and widths
 * are measured in rem and follow the scale. The scale is relative to the browser's default size, which still
 * applies. Stored only in the browser (localStorage), like the theme, and applied before paint (TEXT_SIZE_SCRIPT).
 */
export const TEXT_SIZES = [
  { valor: "pequeno", rotulo: "Pequena", escala: 0.875 },
  { valor: "padrao", rotulo: "Padrão", escala: 1 },
  { valor: "grande", rotulo: "Grande", escala: 1.125 },
  { valor: "xgrande", rotulo: "Extragrande", escala: 1.25 },
] as const;

export type TextSize = (typeof TEXT_SIZES)[number]["valor"];

export const TEXT_SIZE_KEY = "tamanhoTexto";

const SCALES: Record<string, number> = Object.fromEntries(TEXT_SIZES.map((t) => [t.valor, t.escala]));

/** Root font size for a saved value; empty (the browser's) for the default or an unknown value. */
export function rootSource(value: string | null): string {
  const scale = value ? SCALES[value] : undefined;
  return scale && scale !== 1 ? `${scale * 100}%` : "";
}

export const TEXT_SIZE_SCRIPT = `(function(){try{var e=${JSON.stringify(SCALES)}[localStorage.getItem("${TEXT_SIZE_KEY}")];if(e&&e!==1)document.documentElement.style.fontSize=e*100+"%";}catch(_){}})();`;
