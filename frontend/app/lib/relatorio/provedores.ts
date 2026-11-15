/*
 * Provedores de modelo de linguagem dos relatórios com IA. A pessoa escolhe o provedor e usa a própria chave; a chamada
 * sai do navegador direto para ele. Claude usa o SDK da Anthropic (preços conhecidos, contagem exata de tokens); os
 * demais usam a API compatível com a da OpenAI (Chat Completions), que todos expõem com CORS liberado.
 *
 * Cada endereço aqui precisa estar no connect-src da CSP de /relatorios (implantacao/Caddyfile, no backend).
 */

export type IdProvedor = "anthropic" | "openai" | "gemini" | "qwen" | "deepseek" | "mistral" | "xai" | "moonshot" | "groq" | "openrouter";

export type Provedor = {
  id: IdProvedor;
  /** Nome no seletor. */
  nome: string;
  /** Quem cobra pelo uso, como aparece nos textos ("enviada apenas à OpenAI"). */
  empresa: string;
  /** Gênero do nome da empresa, para as contrações (à/ao, na/no, da/do). */
  artigo: "a" | "o";
  /** Raiz da API. Nos compatíveis, sem a barra final: /chat/completions e /models são acrescentados. */
  base: string;
  /** Onde a pessoa cria a chave. */
  chaves: string;
  /** Começo de uma chave, para o placeholder. */
  exemploChave: string;
  /** Nome do campo de tamanho máximo da resposta (a OpenAI pede max_completion_tokens nos modelos de raciocínio). */
  campoMaximo?: "max_tokens" | "max_completion_tokens";
  /** Aceita stream_options.include_usage (uso de tokens no último trecho do fluxo). */
  usoNoFluxo?: boolean;
};

export const PROVEDORES: readonly Provedor[] = [
  { id: "anthropic", nome: "Claude", empresa: "Anthropic", artigo: "a", base: "https://api.anthropic.com", chaves: "https://console.anthropic.com/settings/keys", exemploChave: "sk-ant-…" },
  { id: "openai", nome: "OpenAI", empresa: "OpenAI", artigo: "a", base: "https://api.openai.com/v1", chaves: "https://platform.openai.com/api-keys", exemploChave: "sk-…", campoMaximo: "max_completion_tokens", usoNoFluxo: true },
  { id: "gemini", nome: "Gemini", empresa: "Google", artigo: "o", base: "https://generativelanguage.googleapis.com/v1beta/openai", chaves: "https://aistudio.google.com/apikey", exemploChave: "AIza…", usoNoFluxo: true },
  { id: "qwen", nome: "Qwen", empresa: "Alibaba Cloud", artigo: "a", base: "https://dashscope-intl.aliyuncs.com/compatible-mode/v1", chaves: "https://modelstudio.console.alibabacloud.com/", exemploChave: "sk-…", usoNoFluxo: true },
  { id: "deepseek", nome: "DeepSeek", empresa: "DeepSeek", artigo: "a", base: "https://api.deepseek.com/v1", chaves: "https://platform.deepseek.com/api_keys", exemploChave: "sk-…", usoNoFluxo: true },
  { id: "mistral", nome: "Mistral", empresa: "Mistral AI", artigo: "a", base: "https://api.mistral.ai/v1", chaves: "https://console.mistral.ai/api-keys", exemploChave: "" },
  { id: "xai", nome: "Grok", empresa: "xAI", artigo: "a", base: "https://api.x.ai/v1", chaves: "https://console.x.ai/", exemploChave: "xai-…", usoNoFluxo: true },
  { id: "moonshot", nome: "Kimi", empresa: "Moonshot AI", artigo: "a", base: "https://api.moonshot.ai/v1", chaves: "https://platform.moonshot.ai/console/api-keys", exemploChave: "sk-…" },
  { id: "groq", nome: "Groq", empresa: "Groq", artigo: "a", base: "https://api.groq.com/openai/v1", chaves: "https://console.groq.com/keys", exemploChave: "gsk_…" },
  { id: "openrouter", nome: "OpenRouter", empresa: "OpenRouter", artigo: "a", base: "https://openrouter.ai/api/v1", chaves: "https://openrouter.ai/keys", exemploChave: "sk-or-…" },
];

export const PROVEDOR_PADRAO: IdProvedor = "anthropic";

export const provedor = (id: string): Provedor => PROVEDORES.find((p) => p.id === id) ?? PROVEDORES[0];

/** Origens das APIs; as mesmas do connect-src de /relatorios no Caddyfile (backend), que precisa acompanhar esta lista. */
export const HOSTS_PROVEDORES = [...new Set(PROVEDORES.map((p) => new URL(p.base).origin))];

/**
 * Modelo como fica registrado no relatório salvo: o id puro para Claude (como antes), "provedor:modelo" para os
 * demais, para que o mesmo nome em provedores diferentes não se confunda.
 */
export function modeloRegistrado(id: IdProvedor, modelo: string): string {
  return id === "anthropic" ? modelo : `${id}:${modelo}`;
}

/** "à OpenAI", "ao Google". */
export const aoProvedor = (p: Provedor) => `${p.artigo === "a" ? "à" : "ao"} ${p.empresa}`;
/** "na OpenAI", "no Google". */
export const noProvedor = (p: Provedor) => `${p.artigo === "a" ? "na" : "no"} ${p.empresa}`;
/** "da OpenAI", "do Google". */
export const doProvedor = (p: Provedor) => `${p.artigo === "a" ? "da" : "do"} ${p.empresa}`;
/** "a OpenAI", "o Google". */
export const oProvedor = (p: Provedor) => `${p.artigo} ${p.empresa}`;
