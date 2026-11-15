/**
 * Tamanho do texto, preferência de acessibilidade. Muda o tamanho da fonte da raiz (<html>): textos, espaçamentos e
 * larguras do site são medidos em rem e acompanham a escala. A escala é relativa ao tamanho padrão do navegador, que
 * continua valendo. Fica só no navegador (localStorage), como o tema, e é aplicada antes da pintura (SCRIPT_TAMANHO_TEXTO).
 */
export const TAMANHOS_TEXTO = [
  { valor: "pequeno", rotulo: "Pequena", escala: 0.875 },
  { valor: "padrao", rotulo: "Padrão", escala: 1 },
  { valor: "grande", rotulo: "Grande", escala: 1.125 },
  { valor: "xgrande", rotulo: "Extragrande", escala: 1.25 },
] as const;

export type TamanhoTexto = (typeof TAMANHOS_TEXTO)[number]["valor"];

export const CHAVE_TAMANHO_TEXTO = "tamanhoTexto";

const ESCALAS: Record<string, number> = Object.fromEntries(TAMANHOS_TEXTO.map((t) => [t.valor, t.escala]));

/** Tamanho da fonte da raiz para um valor salvo; vazio (o do navegador) para o padrão ou um valor desconhecido. */
export function fonteDaRaiz(valor: string | null): string {
  const escala = valor ? ESCALAS[valor] : undefined;
  return escala && escala !== 1 ? `${escala * 100}%` : "";
}

export const SCRIPT_TAMANHO_TEXTO = `(function(){try{var e=${JSON.stringify(ESCALAS)}[localStorage.getItem("${CHAVE_TAMANHO_TEXTO}")];if(e&&e!==1)document.documentElement.style.fontSize=e*100+"%";}catch(_){}})();`;
