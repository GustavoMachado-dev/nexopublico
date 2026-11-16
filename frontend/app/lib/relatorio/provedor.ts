import type { Effort, TokenUsage } from "./modelos";
import { fromProvider, atProvider, theProvider, provider, type ProviderId, type Provider } from "./provedores";
import { REPORT_SYSTEM } from "./sistema";

/*
 * Chamada ao modelo, no navegador, com a chave do próprio usuário (docs/spec-contas-ia-infra.md, 6.2, 6.6 e 6.9). A
 * chave não sai daqui para o NexoPúblico. Claude: SDK da Anthropic, carregado só quando usado (import dinâmico), para
 * não entrar no pacote das outras páginas. Demais provedores: API compatível com a da OpenAI, por fetch e SSE.
 */

export type ProviderRequest = {
  provedor: ProviderId;
  chave: string;
  modelo: string;
  esforco: Effort;
  maxTokens: number;
  dados: string;
  pedido: string;
};

export type Result = { texto: string; modelo: string; uso: TokenUsage; parada: "fim" | "limite" | "recusa"; motivoRecusa?: string | null };

/** Erro com mensagem para a página; nunca contém a chave. */
export class ProviderError extends Error {}

async function client(key: string) {
  const { default: Anthropic } = await import("@anthropic-ai/sdk");
  // A chave é do próprio usuário, no navegador dele: o caso para o qual a opção existe.
  return { Anthropic, cliente: new Anthropic({ apiKey: key, dangerouslyAllowBrowser: true, maxRetries: 1 }) };
}

/** Sistema e dados com cache_control: perguntas seguintes sobre os mesmos dados leem do cache. */
function body(p: ProviderRequest) {
  return {
    model: p.modelo,
    system: [{ type: "text" as const, text: REPORT_SYSTEM, cache_control: { type: "ephemeral" as const } }],
    messages: [
      {
        role: "user" as const,
        content: [
          { type: "text" as const, text: p.dados, cache_control: { type: "ephemeral" as const } },
          { type: "text" as const, text: `Pedido:\n${p.pedido}` },
        ],
      },
    ],
  };
}

/** Tokens de entrada exatos do pedido (a contagem não é cobrada). null: o provedor não oferece contagem. */
export async function countTokens(p: ProviderRequest): Promise<number | null> {
  if (p.provedor !== "anthropic") return null;
  const { Anthropic, cliente: c } = await client(p.chave);
  try {
    const r = await c.messages.countTokens({ ...body(p), thinking: { type: "adaptive" } });
    return r.input_tokens;
  } catch (e) {
    throw translate(Anthropic, e);
  }
}

/** Gera em streaming; aoTexto recebe o texto acumulado. sinal cancela a geração. */
export async function generate(p: ProviderRequest, toText: (accumulated: string) => void, sign: AbortSignal): Promise<Result> {
  return p.provedor === "anthropic" ? generateClaude(p, toText, sign) : generateCompatible(p, toText, sign);
}

async function generateClaude(p: ProviderRequest, toText: (accumulated: string) => void, sign: AbortSignal): Promise<Result> {
  const { Anthropic, cliente: c } = await client(p.chave);
  const flow = c.messages.stream({
    ...body(p),
    max_tokens: p.maxTokens,
    thinking: { type: "adaptive" },
    output_config: { effort: p.esforco },
  });
  const cancel = () => flow.abort();
  sign.addEventListener("abort", cancel);
  flow.on("text", (_excerpt, accumulated) => toText(accumulated));
  try {
    const m = await flow.finalMessage();
    const text = m.content.map((b) => (b.type === "text" ? b.text : "")).join("");
    const stalled = m.stop_reason === "refusal" ? "recusa" : m.stop_reason === "max_tokens" ? "limite" : "fim";
    return {
      texto: text,
      modelo: m.model,
      uso: {
        input_tokens: m.usage.input_tokens,
        output_tokens: m.usage.output_tokens,
        cache_read_input_tokens: m.usage.cache_read_input_tokens,
        cache_creation_input_tokens: m.usage.cache_creation_input_tokens,
      },
      parada: stalled,
      motivoRecusa: m.stop_reason === "refusal" ? (m.stop_details?.explanation ?? null) : null,
    };
  } catch (e) {
    throw translate(Anthropic, e);
  } finally {
    sign.removeEventListener("abort", cancel);
  }
}

type Sdk = typeof import("@anthropic-ai/sdk").default;

/** Erros pelos tipos do SDK, nunca pelo texto da mensagem. */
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

// ---------------------------------------------------------------- API compatível com a da OpenAI

/** Trecho do fluxo de Chat Completions (só os campos usados). */
type Excerpt = {
  model?: string;
  choices?: { delta?: { content?: string | null }; finish_reason?: string | null }[];
  usage?: Usage | null;
  /** Groq informa o uso aqui. */
  x_groq?: { usage?: Usage | null };
  error?: { message?: string };
};
type Usage = { prompt_tokens?: number; completion_tokens?: number; prompt_tokens_details?: { cached_tokens?: number } | null };

function headings(key: string): HeadersInit {
  return { Authorization: `Bearer ${key}`, "Content-Type": "application/json" };
}

/** Modelos que a chave pode usar (GET /models). Lista vazia quando o provedor não informa. */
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
  const pv = provider(p.provedor);
  const body = {
    model: p.modelo,
    stream: true,
    ...(pv.usoNoFluxo ? { stream_options: { include_usage: true } } : {}),
    [pv.campoMaximo ?? "max_tokens"]: p.maxTokens,
    messages: [
      { role: "system", content: REPORT_SYSTEM },
      { role: "user", content: `${p.dados}\n\nPedido:\n${p.pedido}` },
    ],
  };
  let r: Response;
  try {
    r = await fetch(`${pv.base}/chat/completions`, { method: "POST", headers: headings(p.chave), body: JSON.stringify(body), signal: sign });
  } catch {
    throw sign.aborted ? new ProviderError("Geração cancelada.") : new ProviderError(`Sem conexão com ${theProvider(pv)}. Confira a internet e tente de novo.`);
  }
  if (!r.ok || !r.body) throw await httpError(r, pv);

  let text = "";
  let model = p.modelo;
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
    texto: text,
    modelo: model,
    uso: usage
      ? {
          input_tokens: (usage.prompt_tokens ?? 0) - (usage.prompt_tokens_details?.cached_tokens ?? 0),
          output_tokens: usage.completion_tokens ?? 0,
          cache_read_input_tokens: usage.prompt_tokens_details?.cached_tokens ?? 0,
          cache_creation_input_tokens: 0,
        }
      : { input_tokens: 0, output_tokens: 0 },
    parada: end === "length" ? "limite" : end === "content_filter" ? "recusa" : "fim",
    motivoRecusa: null,
  };
}

/** Erro HTTP do provedor pela situação; o texto do provedor só complementa os pedidos recusados (400). */
async function httpError(r: Response, pv: Provider): Promise<ProviderError> {
  let detail = "";
  try {
    const body = (await r.json()) as { error?: { message?: string } | string; message?: string };
    detail = (typeof body.error === "string" ? body.error : body.error?.message) ?? body.message ?? "";
  } catch {
    // Corpo sem JSON.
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
      return new ProviderError(`Pedido recusado pel${pv.artigo} ${pv.empresa}${detail ? `: ${detail}` : "."}`);
    default:
      return new ProviderError(`Erro ${fromProvider(pv)} (${r.status}). Tente de novo.`);
  }
}
