import type { Esforco, Uso } from "./modelos";
import { SISTEMA_RELATORIO } from "./sistema";

/*
 * Chamada ao modelo, no navegador, com a chave do próprio usuário (docs/spec-contas-ia-infra.md, 6.2 e 6.6). A chave
 * não sai daqui para o NexoPúblico. O SDK é carregado só quando usado (import dinâmico), para não entrar no pacote
 * das outras páginas. Isolado neste módulo para que outro provedor possa entrar depois (6.9).
 */

export type Pedido = { chave: string; modelo: string; esforco: Esforco; maxTokens: number; dados: string; pedido: string };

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

/** Tokens de entrada exatos do pedido (a contagem não é cobrada). */
export async function contarTokens(p: Pedido): Promise<number> {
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
