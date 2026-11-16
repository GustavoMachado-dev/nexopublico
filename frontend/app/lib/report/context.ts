import { cost, dollars, MODELS, type Effort, type TokenUsage } from "./models";
import { fromProvider, provider, type ProviderId } from "./providers";

/*
 * Assembly of what goes to the model and of the generated text's identification (docs/spec-contas-ia-infra.md, 6.4
 * and 6.7). Pure functions: the page just puts the pieces together.
 */

/** Chamber file a data slice comes from (as in "Como citar"). */
export type SourceFile = { recurso: string; ano: number | null; sha256: string | null };

/**
 * A dataset chosen for the report, as /relatorios/dados returns it.
 *
 * @param fonte Address on the public API (with the query), cited by the model and in the appendix.
 * @param carga Date of the most recent data load of the files used (YYYY-MM-DD).
 */
export type DataSlice = { chave: string; rotulo: string; fonte: string; carga: string | null; arquivos: SourceFile[]; dados: unknown };

const attribute = (v: string) => v.replace(/&/g, "&amp;").replace(/"/g, "&quot;").replace(/</g, "&lt;");

/** One <dados> block per data slice, with compact JSON and the source attributes. */
export function buildData(slices: readonly DataSlice[]): string {
  return slices
    .map((r) => {
      const hashes = r.arquivos.map((a) => a.sha256).filter(Boolean).join(",");
      const attrs = [`fonte="${attribute(r.fonte)}"`, r.carga && `carga="${attribute(r.carga)}"`, hashes && `sha256="${attribute(hashes)}"`]
        .filter(Boolean)
        .join(" ");
      return `<dados ${attrs}>\n${JSON.stringify(r.dados)}\n</dados>`;
    })
    .join("\n\n");
}

/** Rough estimate (before having the key to count): about 3 characters per token in JSON. */
export const approximateTokens = (text: string) => Math.ceil(text.length / 3);

/**
 * Bundle ready to paste into an AI chat (ChatGPT, Claude, Gemini or another): NexoPúblico's instructions to the
 * model, the chosen data and the request, in a single text. It is the same content as the generation done here
 * (system + data + request), put together for people who prefer the AI's own interface, without an API key.
 * `system` is REPORT_SYSTEM.
 */
export function aiPackage(system: string, slices: readonly DataSlice[], input: string): string {
  const p = input.trim();
  return [
    system.trim(),
    "",
    "---",
    "",
    buildData(slices),
    "",
    "---",
    "",
    `Pedido:\n${p || "(descreva aqui o relatório que você quer a partir dos dados acima)"}`,
  ].join("\n");
}

/** `provedor` missing: Claude (reports predating the other providers). `esforco` exists only for Claude. */
export type Identification = { model: string; effort: Effort | null; data: string; provider?: ProviderId };

/** Mandatory header of every report that is displayed, copied, downloaded or saved. */
export function header(i: Identification): string {
  return (
    `> Texto gerado por modelo de linguagem (\`${i.model}\`${i.provider && i.provider !== "anthropic" ? `, via ${provider(i.provider).company}` : ""}` +
    `${i.effort ? `, esforço \`${i.effort}\`` : ""}) em ${brDate(i.data)}, a pedido do usuário, ` +
    "a partir dos dados listados no fim. Não foi revisado pelo NexoPúblico e pode conter erros; confira os números nas fontes."
  );
}

export type Appendix = {
  request: string;
  systemVersion: string;
  slices: readonly Pick<DataSlice, "fonte" | "carga" | "arquivos">[];
  usage?: TokenUsage | null;
  modelId: string;
  site: string;
  provider?: ProviderId;
};

/** Appendix: the request, the system prompt version, the data sent and the token usage. */
export function appendix(a: Appendix): string {
  const rows = [
    "---",
    "",
    "## Sobre este relatório",
    "",
    `**Pedido:** ${a.request.replace(/\s+/g, " ").trim()}`,
    "",
    `**Instruções do NexoPúblico ao modelo:** versão ${a.systemVersion}.`,
    "",
    "**Dados enviados:**",
    "",
    ...a.slices.map((r) => {
      const hashes = r.arquivos.filter((x) => x.sha256).map((x) => `${x.recurso}${x.ano ? ` ${x.ano}` : ""}: \`${x.sha256}\``);
      return `- ${a.site}${r.fonte}${r.carga ? ` (carga de ${brDate(r.carga)})` : ""}${hashes.length ? `; SHA-256 ${hashes.join("; ")}` : ""}`;
    }),
  ];
  if (a.usage && (a.usage.input_tokens || a.usage.output_tokens)) {
    const u = a.usage;
    rows.push(
      "",
      `**Uso:** ${u.input_tokens.toLocaleString("pt-BR")} tokens de entrada, ${(u.cache_read_input_tokens ?? 0).toLocaleString("pt-BR")} lidos do cache, ` +
        `${(u.cache_creation_input_tokens ?? 0).toLocaleString("pt-BR")} gravados no cache e ${u.output_tokens.toLocaleString("pt-BR")} de saída; ` +
        costText(a),
    );
  }
  return rows.join("\n");
}

/** Cost from the price table, when the model is a Claude model with a known price; otherwise, who charges. */
function costText(a: Appendix): string {
  const pv = provider(a.provider ?? "anthropic");
  const m = pv.id === "anthropic" ? MODELS.find((x) => x.id === a.modelId) : undefined;
  return m && a.usage
    ? `custo aproximado de ${dollars(cost(m, a.usage))}, cobrado pel${pv.article} ${pv.company} na conta do usuário.`
    : `custo conforme a tabela de preços ${fromProvider(pv)}, cobrado na conta do usuário.`;
}

/** Full Markdown document: header, the model's text and appendix. */
export function doc(i: Identification, text: string, a: Appendix): string {
  return `${header(i)}\n\n${text.trim()}\n\n${appendix(a)}\n`;
}

function brDate(iso: string): string {
  const [year, month, day] = iso.slice(0, 10).split("-");
  return `${day}/${month}/${year}`;
}
