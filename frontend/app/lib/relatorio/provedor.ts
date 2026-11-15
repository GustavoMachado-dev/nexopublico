import type { Esforco, Uso } from "./modelos";
import { doProvedor, noProvedor, oProvedor, provedor, type IdProvedor, type Provedor } from "./provedores";
import { SISTEMA_RELATORIO } from "./sistema";

/*
 * Chamada ao modelo, no navegador, com a chave do próprio usuário (docs/spec-contas-ia-infra.md, 6.2, 6.6 e 6.9). A
 * chave não sai daqui para o NexoPúblico. Claude: SDK da Anthropic, carregado só quando usado (import dinâmico), para
 * não entrar no pacote das outras páginas. Demais provedores: API compatível com a da OpenAI, por fetch e SSE.
 */

export type Pedido = {
  provedor: IdProvedor;
  chave: string;
  modelo: string;
  esforco: Esforco;
  maxTokens: number;
  dados: string;
  pedido: string;
};

export type Resultado = { texto: string; modelo: string; uso: Uso; parada: "fim" | "limite" | "recusa"; motivoRecusa?: string | null };

/** Erro com mensagem para a página; nunca contém a chave. */
export class ErroProvedor extends Error {}

async function cliente(chave: string) {
  const { default: Anthropic } = await import("@anthropic-ai/sdk");
  // A chave é do próprio usuário, no navegador dele: o caso para o qual a opção existe.
  return { Anthropic, cliente: new Anthropic({ apiKey: chave, dangerouslyAllowBrowser: true, maxRetries: 1 }) };
}

/** Sistema e dados com cache_control: perguntas seguintes sobre os mesmos dados leem do cache. */
function corpo(p: Pedido) {
  return {
    model: p.modelo,
    system: [{ type: "text" as const, text: SISTEMA_RELATORIO, cache_control: { type: "ephemeral" as const } }],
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
export async function contarTokens(p: Pedido): Promise<number | null> {
  if (p.provedor !== "anthropic") return null;
  const { Anthropic, cliente: c } = await cliente(p.chave);
  try {
    const r = await c.messages.countTokens({ ...corpo(p), thinking: { type: "adaptive" } });
    return r.input_tokens;
  } catch (e) {
    throw traduzir(Anthropic, e);
  }
}

/** Gera em streaming; aoTexto recebe o texto acumulado. sinal cancela a geração. */
export async function gerar(p: Pedido, aoTexto: (acumulado: string) => void, sinal: AbortSignal): Promise<Resultado> {
  return p.provedor === "anthropic" ? gerarClaude(p, aoTexto, sinal) : gerarCompativel(p, aoTexto, sinal);
}

async function gerarClaude(p: Pedido, aoTexto: (acumulado: string) => void, sinal: AbortSignal): Promise<Resultado> {
  const { Anthropic, cliente: c } = await cliente(p.chave);
  const fluxo = c.messages.stream({
    ...corpo(p),
    max_tokens: p.maxTokens,
    thinking: { type: "adaptive" },
    output_config: { effort: p.esforco },
  });
  const cancelar = () => fluxo.abort();
  sinal.addEventListener("abort", cancelar);
  fluxo.on("text", (_trecho, acumulado) => aoTexto(acumulado));
  try {
    const m = await fluxo.finalMessage();
    const texto = m.content.map((b) => (b.type === "text" ? b.text : "")).join("");
    const parada = m.stop_reason === "refusal" ? "recusa" : m.stop_reason === "max_tokens" ? "limite" : "fim";
    return {
      texto,
      modelo: m.model,
      uso: {
        input_tokens: m.usage.input_tokens,
        output_tokens: m.usage.output_tokens,
        cache_read_input_tokens: m.usage.cache_read_input_tokens,
        cache_creation_input_tokens: m.usage.cache_creation_input_tokens,
      },
      parada,
      motivoRecusa: m.stop_reason === "refusal" ? (m.stop_details?.explanation ?? null) : null,
    };
  } catch (e) {
    throw traduzir(Anthropic, e);
  } finally {
    sinal.removeEventListener("abort", cancelar);
  }
}

type Sdk = typeof import("@anthropic-ai/sdk").default;

/** Erros pelos tipos do SDK, nunca pelo texto da mensagem. */
function traduzir(Anthropic: Sdk, e: unknown): Error {
  if (e instanceof Anthropic.APIUserAbortError) return new ErroProvedor("Geração cancelada.");
  if (e instanceof Anthropic.AuthenticationError) return new ErroProvedor("Chave de API inválida. Confira a chave e tente de novo.");
  if (e instanceof Anthropic.PermissionDeniedError) return new ErroProvedor("A chave não tem permissão para usar este modelo.");
  if (e instanceof Anthropic.RateLimitError) return new ErroProvedor("Limite de uso da sua conta na Anthropic atingido. Tente de novo mais tarde.");
  if (e instanceof Anthropic.BadRequestError) return new ErroProvedor(`Pedido recusado pela Anthropic: ${e.message}`);
  if (e instanceof Anthropic.APIConnectionError) return new ErroProvedor("Sem conexão com a Anthropic. Confira a internet e tente de novo.");
  if (e instanceof Anthropic.APIError) return new ErroProvedor(`Erro da Anthropic (${e.status ?? "sem código"}). Tente de novo.`);
  return e instanceof Error ? e : new ErroProvedor("Erro inesperado.");
}

// ---------------------------------------------------------------- API compatível com a da OpenAI

/** Trecho do fluxo de Chat Completions (só os campos usados). */
type Trecho = {
  model?: string;
  choices?: { delta?: { content?: string | null }; finish_reason?: string | null }[];
  usage?: Usage | null;
  /** Groq informa o uso aqui. */
  x_groq?: { usage?: Usage | null };
  error?: { message?: string };
};
type Usage = { prompt_tokens?: number; completion_tokens?: number; prompt_tokens_details?: { cached_tokens?: number } | null };

function cabecalhos(chave: string): HeadersInit {
  return { Authorization: `Bearer ${chave}`, "Content-Type": "application/json" };
}

/** Modelos que a chave pode usar (GET /models). Lista vazia quando o provedor não informa. */
export async function listarModelos(id: IdProvedor, chave: string): Promise<string[]> {
  const pv = provedor(id);
  if (id === "anthropic") return [];
  let r: Response;
  try {
    r = await fetch(`${pv.base}/models`, { headers: cabecalhos(chave) });
  } catch {
    throw new ErroProvedor(`Sem conexão com ${oProvedor(pv)}. Confira a internet e tente de novo.`);
  }
  if (!r.ok) throw await erroHttp(r, pv);
  const corpo = (await r.json()) as { data?: { id?: string }[] };
  return [...new Set((corpo.data ?? []).map((m) => (m.id ?? "").replace(/^models\//, "")).filter(Boolean))].sort();
}

async function gerarCompativel(p: Pedido, aoTexto: (acumulado: string) => void, sinal: AbortSignal): Promise<Resultado> {
  const pv = provedor(p.provedor);
  const corpo = {
    model: p.modelo,
    stream: true,
    ...(pv.usoNoFluxo ? { stream_options: { include_usage: true } } : {}),
    [pv.campoMaximo ?? "max_tokens"]: p.maxTokens,
    messages: [
      { role: "system", content: SISTEMA_RELATORIO },
      { role: "user", content: `${p.dados}\n\nPedido:\n${p.pedido}` },
    ],
  };
  let r: Response;
  try {
    r = await fetch(`${pv.base}/chat/completions`, { method: "POST", headers: cabecalhos(p.chave), body: JSON.stringify(corpo), signal: sinal });
  } catch {
    throw sinal.aborted ? new ErroProvedor("Geração cancelada.") : new ErroProvedor(`Sem conexão com ${oProvedor(pv)}. Confira a internet e tente de novo.`);
  }
  if (!r.ok || !r.body) throw await erroHttp(r, pv);

  let texto = "";
  let modelo = p.modelo;
  let fim: string | null = null;
  let uso: Usage | null = null;
  const leitor = r.body.pipeThrough(new TextDecoderStream()).getReader();
  let resto = "";
  try {
    for (;;) {
      const { value, done } = await leitor.read();
      if (done) break;
      resto += value;
      const linhas = resto.split("\n");
      resto = linhas.pop() ?? "";
      for (const linha of linhas) {
        const dado = linha.startsWith("data:") ? linha.slice(5).trim() : "";
        if (!dado || dado === "[DONE]") continue;
        let t: Trecho;
        try {
          t = JSON.parse(dado) as Trecho;
        } catch {
          continue;
        }
        if (t.error) throw new ErroProvedor(`Erro ${doProvedor(pv)}: ${t.error.message ?? "sem detalhe"}.`);
        if (t.model) modelo = t.model;
        const escolha = t.choices?.[0];
        if (escolha?.delta?.content) {
          texto += escolha.delta.content;
          aoTexto(texto);
        }
        if (escolha?.finish_reason) fim = escolha.finish_reason;
        uso = t.usage ?? t.x_groq?.usage ?? uso;
      }
    }
  } catch (e) {
    if (sinal.aborted) throw new ErroProvedor("Geração cancelada.");
    throw e instanceof ErroProvedor ? e : new ErroProvedor(`A conexão com ${oProvedor(pv)} caiu durante a geração. Tente de novo.`);
  }

  return {
    texto,
    modelo,
    uso: uso
      ? {
          input_tokens: (uso.prompt_tokens ?? 0) - (uso.prompt_tokens_details?.cached_tokens ?? 0),
          output_tokens: uso.completion_tokens ?? 0,
          cache_read_input_tokens: uso.prompt_tokens_details?.cached_tokens ?? 0,
          cache_creation_input_tokens: 0,
        }
      : { input_tokens: 0, output_tokens: 0 },
    parada: fim === "length" ? "limite" : fim === "content_filter" ? "recusa" : "fim",
    motivoRecusa: null,
  };
}

/** Erro HTTP do provedor pela situação; o texto do provedor só complementa os pedidos recusados (400). */
async function erroHttp(r: Response, pv: Provedor): Promise<ErroProvedor> {
  let detalhe = "";
  try {
    const corpo = (await r.json()) as { error?: { message?: string } | string; message?: string };
    detalhe = (typeof corpo.error === "string" ? corpo.error : corpo.error?.message) ?? corpo.message ?? "";
  } catch {
    // Corpo sem JSON.
  }
  switch (r.status) {
    case 401:
      return new ErroProvedor("Chave de API inválida. Confira a chave e tente de novo.");
    case 402:
      return new ErroProvedor(`Sem saldo na sua conta ${noProvedor(pv)}.`);
    case 403:
      return new ErroProvedor("A chave não tem permissão para usar este modelo.");
    case 404:
      return new ErroProvedor("Modelo não encontrado. Confira o nome do modelo.");
    case 429:
      return new ErroProvedor(`Limite de uso da sua conta ${noProvedor(pv)} atingido. Tente de novo mais tarde.`);
    case 400:
    case 422:
      return new ErroProvedor(`Pedido recusado pel${pv.artigo} ${pv.empresa}${detalhe ? `: ${detalhe}` : "."}`);
    default:
      return new ErroProvedor(`Erro ${doProvedor(pv)} (${r.status}). Tente de novo.`);
  }
}
