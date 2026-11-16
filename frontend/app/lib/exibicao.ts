/**
 * Tamanho do texto, preferência de acessibilidade. Muda o tamanho da fonte da raiz (<html>): textos, espaçamentos e
 * larguras do site são medidos em rem e acompanham a escala. A escala é relativa ao tamanho padrão do navegador, que
 * continua valendo. Fica só no navegador (localStorage), como o tema, e é aplicada antes da pintura (SCRIPT_TAMANHO_TEXTO).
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

/** Tamanho da fonte da raiz para um valor salvo; vazio (o do navegador) para o padrão ou um valor desconhecido. */
export function rootSource(value: string | null): string {
  const scale = value ? SCALES[value] : undefined;
  return scale && scale !== 1 ? `${scale * 100}%` : "";
}

export const TEXT_SIZE_SCRIPT = `(function(){try{var e=${JSON.stringify(SCALES)}[localStorage.getItem("${TEXT_SIZE_KEY}")];if(e&&e!==1)document.documentElement.style.fontSize=e*100+"%";}catch(_){}})();`;
