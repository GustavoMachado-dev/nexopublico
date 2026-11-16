/*
 * Modelos oferecidos nos relatórios com IA e os preços por milhão de tokens, em dólares (docs/spec-contas-ia-infra.md,
 * 6.5). Conferir a tabela da Anthropic a cada versão e mudar REVISAO_PRECOS. O custo final vem do uso informado na
 * resposta (usage), não da estimativa.
 */

export const PRICE_REVIEW = "2026-10-22";

export type Effort = "low" | "medium" | "high";

export type Model = {
  id: string;
  nome: string;
  uso: string;
  /** US$ por milhão de tokens. faixa: acima deste total de entrada, vale o preço "acima". */
  entrada: number;
  saida: number;
  leituraCache: number;
  escritaCache: number;
  acima?: { faixa: number; entrada: number; saida: number };
};

export const MODELS: readonly Model[] = [
  { id: "claude-opus-5-5", nome: "Claude Opus 5.5", uso: "Padrão", entrada: 4, saida: 20, leituraCache: 0.2, escritaCache: 5 },
  { id: "claude-sonnet-5-5", nome: "Claude Sonnet 5.5", uso: "Mais econômico", entrada: 2, saida: 10, leituraCache: 0.2, escritaCache: 2.5 },
  {
    id: "claude-haiku-5-5",
    nome: "Claude Haiku 5.5",
    uso: "Resumos curtos",
    entrada: 0.1,
    saida: 0.5,
    leituraCache: 0.01,
    escritaCache: 0.125,
    acima: { faixa: 100_000, entrada: 0.5, saida: 2.5 },
  },
];

export const DEFAULT_MODEL = MODELS[0].id;

export const EFFORTS: readonly { valor: Effort; titulo: string }[] = [
  { valor: "low", titulo: "Baixo" },
  { valor: "medium", titulo: "Médio" },
  { valor: "high", titulo: "Alto" },
];

export const OUTPUTS = [8000, 16000, 32000] as const;
export const DEFAULT_OUTPUT = 16000;

/** Teto de tokens de entrada por relatório: limita o custo e o tempo de resposta. */
export const INPUT_CAP = 150_000;

export const model = (id: string) => MODELS.find((m) => m.id === id) ?? MODELS[0];

/** Uso informado pela API, nos nomes dela. */
export type TokenUsage = {
  input_tokens: number;
  output_tokens: number;
  cache_read_input_tokens?: number | null;
  cache_creation_input_tokens?: number | null;
};

/** Custo em dólares de um uso. Entrada total = sem cache + leitura + escrita de cache (para a faixa de preço). */
export function cost(m: Model, u: TokenUsage): number {
  const reading = u.cache_read_input_tokens ?? 0;
  const writing = u.cache_creation_input_tokens ?? 0;
  const total = u.input_tokens + reading + writing;
  const p = m.acima && total > m.acima.faixa ? { ...m, entrada: m.acima.entrada, saida: m.acima.saida } : m;
  return (u.input_tokens * p.entrada + u.output_tokens * p.saida + reading * m.leituraCache + writing * m.escritaCache) / 1_000_000;
}

/** Estimativa antes de enviar: entrada exata (contada pela API), saída no máximo pedido. */
export function maxCost(m: Model, entry: number, maxOutput: number): number {
  return cost(m, { input_tokens: entry, output_tokens: maxOutput });
}

export function dollars(v: number): string {
  if (v > 0 && v < 0.01) return "menos de US$ 0,01";
  return `US$ ${v.toLocaleString("pt-BR", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}
