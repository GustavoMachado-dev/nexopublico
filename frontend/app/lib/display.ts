/**
 * Text size preference: the scales offered, the storage key and the inline script that applies the saved size
 * before the first paint.
 *
 * @module ~/lib/display
 * @layer shared
 */

/**
 * Text size, an accessibility preference. Changes the root (<html>) font size: the site's text, spacing and widths
 * are measured in rem and follow the scale. The scale is relative to the browser's default size, which still
 * applies. Stored only in the browser (localStorage), like the theme, and applied before paint (TEXT_SIZE_SCRIPT).
 */
export const TEXT_SIZES = [
  { value: "pequeno", label: "Pequena", scale: 0.875 },
  { value: "padrao", label: "Padrão", scale: 1 },
  { value: "grande", label: "Grande", scale: 1.125 },
  { value: "xgrande", label: "Extragrande", scale: 1.25 },
] as const;

/** One of the text sizes offered. */
export type TextSize = (typeof TEXT_SIZES)[number]["value"];

/** localStorage key of the chosen text size. */
export const TEXT_SIZE_KEY = "tamanhoTexto";

const SCALES: Record<string, number> = Object.fromEntries(TEXT_SIZES.map((t) => [t.value, t.scale]));

/** Root font size for a saved value; empty (the browser's) for the default or an unknown value. */
export function rootSource(value: string | null): string {
  const scale = value ? SCALES[value] : undefined;
  return scale && scale !== 1 ? `${scale * 100}%` : "";
}

/** Inline script, run before the first paint, that applies the saved text size (no flash of the default size). */
export const TEXT_SIZE_SCRIPT = `(function(){try{var e=${JSON.stringify(SCALES)}[localStorage.getItem("${TEXT_SIZE_KEY}")];if(e&&e!==1)document.documentElement.style.fontSize=e*100+"%";}catch(_){}})();`;
