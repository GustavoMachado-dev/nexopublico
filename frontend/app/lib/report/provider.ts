import type { Effort, TokenUsage } from "./models";
import { fromProvider, atProvider, theProvider, provider, type ProviderId, type Provider } from "./providers";
import { REPORT_SYSTEM } from "./system";

/*
 * Model call, in the browser, with the user's own key (docs/spec-contas-ia-infra.md, 6.2, 6.6 and 6.9). The key
 * never leaves here for NexoPúblico. Claude: Anthropic SDK, loaded only when used (dynamic import), so it stays out
 * of the other pages' bundle. Other providers: OpenAI-compatible API, via fetch and SSE.
 */

export type ProviderRequest = {
  provider: ProviderId;
  apiKey: string;
  model: string;
  effort: Effort;
  maxTokens: number;
  data: string;
  request: string;
};

export type Result = { text: string; model: string; usage: TokenUsage; stalled: "end" | "limit" | "refusal"; rejectionReason?: string | null };

/** Error with a message for the page; never contains the key. */
export class ProviderError extends Error {}

async function client(key: string) {
  const { default: Anthropic } = await import("@anthropic-ai/sdk");
  // The key is the user's own, in their own browser: the case this option exists for.
  return { Anthropic, client: new Anthropic({ apiKey: key, dangerouslyAllowBrowser: true, maxRetries: 1 }) };
}

/** System and data with cache_control: follow-up questions about the same data read from the cache. */
function body(p: ProviderRequest) {
  return {
    model: p.model,
    system: [{ type: "text" as const, text: REPORT_SYSTEM, cache_control: { type: "ephemeral" as const } }],
    messages: [
      {
        role: "user" as const,
        content: [
          { type: "text" as const, text: p.data, cache_control: { type: "ephemeral" as const } },
          { type: "text" as const, text: `Pedido:\n${p.request}` },
        ],
      },
    ],
  };
}

/** Exact input tokens of the request (counting is free). null: the provider does not offer counting. */
export async function countTokens(p: ProviderRequest): Promise<number | null> {
  if (p.provider !== "anthropic") return null;
  const { Anthropic, client: c } = await client(p.apiKey);
  try {
    const r = await c.messages.countTokens({ ...body(p), thinking: { type: "adaptive" } });
    return r.input_tokens;
  } catch (e) {
    throw translate(Anthropic, e);
  }
}

/** Generates with streaming; `toText` receives the accumulated text. `sign` cancels the generation. */
export async function generate(p: ProviderRequest, toText: (accumulated: string) => void, sign: AbortSignal): Promise<Result> {
  return p.provider === "anthropic" ? generateClaude(p, toText, sign) : generateCompatible(p, toText, sign);
}

async function generateClaude(p: ProviderRequest, toText: (accumulated: string) => void, sign: AbortSignal): Promise<Result> {
  const { Anthropic, client: c } = await client(p.apiKey);
  const flow = c.messages.stream({
    ...body(p),
    max_tokens: p.maxTokens,
    thinking: { type: "adaptive" },
    output_config: { effort: p.effort },
  });
  const cancel = () => flow.abort();
  sign.addEventListener("abort", cancel);
  flow.on("text", (_excerpt, accumulated) => toText(accumulated));
  try {
    const m = await flow.finalMessage();
    const text = m.content.map((b) => (b.type === "text" ? b.text : "")).join("");
    const stalled = m.stop_reason === "refusal" ? "refusal" : m.stop_reason === "max_tokens" ? "limit" : "end";
    return {
      text: text,
      model: m.model,
      usage: {
        input_tokens: m.usage.input_tokens,
        output_tokens: m.usage.output_tokens,
        cache_read_input_tokens: m.usage.cache_read_input_tokens,
        cache_creation_input_tokens: m.usage.cache_creation_input_tokens,
      },
      stalled: stalled,
      rejectionReason: m.stop_reason === "refusal" ? (m.stop_details?.explanation ?? null) : null,
    };
  } catch (e) {
    throw translate(Anthropic, e);
  } finally {
    sign.removeEventListener("abort", cancel);
  }
}

type Sdk = typeof import("@anthropic-ai/sdk").default;

/** Errors by SDK type, never by message text. */
function translate(Anthropic: Sdk, e: unknown): Error {
  if (e instanceof Anthropic.APIUserAbortError) return new ProviderError("Geração cancelada.");
  if (e instanceof Anthropic.AuthenticationError) return new ProviderError("Chave de API inválida. Confira a chave e tente de novo.");
  if (e instanceof Anthropic.PermissionDeniedError) return new ProviderError("A chave não tem permissão para usar este modelo.");
  if (e instanceof Anthropic.RateLimitError) return new ProviderError("Limite de uso da sua conta na Anthropic atingido. Tente de novo mais tarde.");
  if (e instanceof Anthropic.BadRequestError) return new ProviderError(`Pedido recusado pela Anthropic: ${e.message}`);
  if (e instanceof Anthropic.APIConnectionError) return new ProviderError("Sem conexão com a Anthropic. Confira a internet e tente de novo.");
  if (e instanceof Anthropic.APIError) return new ProviderError(`Erro da Anthropic (${e.status ?? "sem código"}). Tente de novo.`);
  return e instanceof Error ? e : new ProviderError("Erro inesperado.");
}

// ---------------------------------------------------------------- OpenAI-compatible API

/** Chunk of the Chat Completions stream (only the fields used). */
type Excerpt = {
  model?: string;
  choices?: { delta?: { content?: string | null }; finish_reason?: string | null }[];
  usage?: Usage | null;
  /** Groq reports usage here. */
  x_groq?: { usage?: Usage | null };
  error?: { message?: string };
};
type Usage = { prompt_tokens?: number; completion_tokens?: number; prompt_tokens_details?: { cached_tokens?: number } | null };

function headings(key: string): HeadersInit {
  return { Authorization: `Bearer ${key}`, "Content-Type": "application/json" };
}

/** Models the key can use (GET /models). Empty list when the provider does not say. */
export async function listModels(id: ProviderId, key: string): Promise<string[]> {
  const pv = provider(id);
  if (id === "anthropic") return [];
  let r: Response;
  try {
    r = await fetch(`${pv.base}/models`, { headers: headings(key) });
  } catch {
    throw new ProviderError(`Sem conexão com ${theProvider(pv)}. Confira a internet e tente de novo.`);
  }
  if (!r.ok) throw await httpError(r, pv);
  const body = (await r.json()) as { data?: { id?: string }[] };
  return [...new Set((body.data ?? []).map((m) => (m.id ?? "").replace(/^models\//, "")).filter(Boolean))].sort();
}

async function generateCompatible(p: ProviderRequest, toText: (accumulated: string) => void, sign: AbortSignal): Promise<Result> {
  const pv = provider(p.provider);
  const body = {
    model: p.model,
    stream: true,
    ...(pv.usageInStream ? { stream_options: { include_usage: true } } : {}),
    [pv.maxField ?? "max_tokens"]: p.maxTokens,
    messages: [
      { role: "system", content: REPORT_SYSTEM },
      { role: "user", content: `${p.data}\n\nPedido:\n${p.request}` },
    ],
  };
  let r: Response;
  try {
    r = await fetch(`${pv.base}/chat/completions`, { method: "POST", headers: headings(p.apiKey), body: JSON.stringify(body), signal: sign });
  } catch {
    throw sign.aborted ? new ProviderError("Geração cancelada.") : new ProviderError(`Sem conexão com ${theProvider(pv)}. Confira a internet e tente de novo.`);
  }
  if (!r.ok || !r.body) throw await httpError(r, pv);

  let text = "";
  let model = p.model;
  let end: string | null = null;
  let usage: Usage | null = null;
  const reader = r.body.pipeThrough(new TextDecoderStream()).getReader();
  let rest = "";
  try {
    for (;;) {
      const { value, done } = await reader.read();
      if (done) break;
      rest += value;
      const rows = rest.split("\n");
      rest = rows.pop() ?? "";
      for (const line of rows) {
        const datum = line.startsWith("data:") ? line.slice(5).trim() : "";
        if (!datum || datum === "[DONE]") continue;
        let t: Excerpt;
        try {
          t = JSON.parse(datum) as Excerpt;
        } catch {
          continue;
        }
        if (t.error) throw new ProviderError(`Erro ${fromProvider(pv)}: ${t.error.message ?? "sem detalhe"}.`);
        if (t.model) model = t.model;
        const choice = t.choices?.[0];
        if (choice?.delta?.content) {
          text += choice.delta.content;
          toText(text);
        }
        if (choice?.finish_reason) end = choice.finish_reason;
        usage = t.usage ?? t.x_groq?.usage ?? usage;
      }
    }
  } catch (e) {
    if (sign.aborted) throw new ProviderError("Geração cancelada.");
    throw e instanceof ProviderError ? e : new ProviderError(`A conexão com ${theProvider(pv)} caiu durante a geração. Tente de novo.`);
  }

  return {
    text: text,
    model: model,
    usage: usage
      ? {
          input_tokens: (usage.prompt_tokens ?? 0) - (usage.prompt_tokens_details?.cached_tokens ?? 0),
          output_tokens: usage.completion_tokens ?? 0,
          cache_read_input_tokens: usage.prompt_tokens_details?.cached_tokens ?? 0,
          cache_creation_input_tokens: 0,
        }
      : { input_tokens: 0, output_tokens: 0 },
    stalled: end === "length" ? "limit" : end === "content_filter" ? "refusal" : "end",
    rejectionReason: null,
  };
}

/** Provider HTTP error by status; the provider's text only supplements rejected requests (400). */
async function httpError(r: Response, pv: Provider): Promise<ProviderError> {
  let detail = "";
  try {
    const body = (await r.json()) as { error?: { message?: string } | string; message?: string };
    detail = (typeof body.error === "string" ? body.error : body.error?.message) ?? body.message ?? "";
  } catch {
    // Body without JSON.
  }
  switch (r.status) {
    case 401:
      return new ProviderError("Chave de API inválida. Confira a chave e tente de novo.");
    case 402:
      return new ProviderError(`Sem saldo na sua conta ${atProvider(pv)}.`);
    case 403:
      return new ProviderError("A chave não tem permissão para usar este modelo.");
    case 404:
      return new ProviderError("Modelo não encontrado. Confira o nome do modelo.");
    case 429:
      return new ProviderError(`Limite de uso da sua conta ${atProvider(pv)} atingido. Tente de novo mais tarde.`);
    case 400:
    case 422:
      return new ProviderError(`Pedido recusado pel${pv.article} ${pv.company}${detail ? `: ${detail}` : "."}`);
    default:
      return new ProviderError(`Erro ${fromProvider(pv)} (${r.status}). Tente de novo.`);
  }
}
