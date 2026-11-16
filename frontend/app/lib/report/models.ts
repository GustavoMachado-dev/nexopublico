/*
 * Models offered in the AI reports and their prices per million tokens, in dollars (docs/spec-contas-ia-infra.md,
 * 6.5). Check Anthropic's price table on each release and update PRICE_REVIEW. The final cost comes from the usage
 * reported in the response (usage), not from the estimate.
 */

export const PRICE_REVIEW = "2026-10-22";

export type Effort = "low" | "medium" | "high";

export type Model = {
  id: string;
  name: string;
  usage: string;
  /** US$ per million tokens. `faixa`: above this total input, the `acima` price applies. */
  entry: number;
  output: number;
  cacheRead: number;
  cacheWrite: number;
  above?: { range: number; entry: number; output: number };
};

export const MODELS: readonly Model[] = [
  { id: "claude-opus-5-5", name: "Claude Opus 5.5", usage: "Padrão", entry: 4, output: 20, cacheRead: 0.2, cacheWrite: 5 },
  { id: "claude-sonnet-5-5", name: "Claude Sonnet 5.5", usage: "Mais econômico", entry: 2, output: 10, cacheRead: 0.2, cacheWrite: 2.5 },
  {
    id: "claude-haiku-5-5",
    name: "Claude Haiku 5.5",
    usage: "Resumos curtos",
    entry: 0.1,
    output: 0.5,
    cacheRead: 0.01,
    cacheWrite: 0.125,
    above: { range: 100_000, entry: 0.5, output: 2.5 },
  },
];

export const DEFAULT_MODEL = MODELS[0].id;

export const EFFORTS: readonly { value: Effort; title: string }[] = [
  { value: "low", title: "Baixo" },
  { value: "medium", title: "Médio" },
  { value: "high", title: "Alto" },
];

export const OUTPUTS = [8000, 16000, 32000] as const;
export const DEFAULT_OUTPUT = 16000;

/** Cap on input tokens per report: limits cost and response time. */
export const INPUT_CAP = 150_000;

export const model = (id: string) => MODELS.find((m) => m.id === id) ?? MODELS[0];

/** Usage reported by the API, with its own field names. */
export type TokenUsage = {
  input_tokens: number;
  output_tokens: number;
  cache_read_input_tokens?: number | null;
  cache_creation_input_tokens?: number | null;
};

/** Cost in dollars of a usage. Total input = uncached + cache reads + cache writes (for the price tier). */
export function cost(m: Model, u: TokenUsage): number {
  const reading = u.cache_read_input_tokens ?? 0;
  const writing = u.cache_creation_input_tokens ?? 0;
  const total = u.input_tokens + reading + writing;
  const p = m.above && total > m.above.range ? { ...m, entry: m.above.entry, output: m.above.output } : m;
  return (u.input_tokens * p.entry + u.output_tokens * p.output + reading * m.cacheRead + writing * m.cacheWrite) / 1_000_000;
}

/** Estimate before sending: exact input (counted by the API), output at the requested maximum. */
export function maxCost(m: Model, entry: number, maxOutput: number): number {
  return cost(m, { input_tokens: entry, output_tokens: maxOutput });
}

export function dollars(v: number): string {
  if (v > 0 && v < 0.01) return "menos de US$ 0,01";
  return `US$ ${v.toLocaleString("pt-BR", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}
