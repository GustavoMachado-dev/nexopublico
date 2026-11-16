/*
 * Language model providers for the AI reports. The person picks the provider and uses their own key; the call goes
 * from the browser straight to it. Claude uses the Anthropic SDK (known prices, exact token counts); the others use
 * the OpenAI-compatible API (Chat Completions), which all of them expose with CORS enabled.
 *
 * Every address here must be in the connect-src of the /relatorios CSP (implantacao/Caddyfile, in the backend).
 */

export type ProviderId = "anthropic" | "openai" | "gemini" | "qwen" | "deepseek" | "mistral" | "xai" | "moonshot" | "groq" | "openrouter";

export type Provider = {
  id: ProviderId;
  /** Name in the selector. */
  nome: string;
  /** Who charges for usage, as shown in the texts ("enviada apenas à OpenAI"). */
  empresa: string;
  /** Grammatical gender of the company name, for Portuguese contractions (à/ao, na/no, da/do). */
  artigo: "a" | "o";
  /** API root. For compatible providers, without the trailing slash: /chat/completions and /models are appended. */
  base: string;
  /** Where the person creates the key. */
  chaves: string;
  /** Start of a key, for the placeholder. */
  exemploChave: string;
  /** Name of the maximum response length field (OpenAI requires max_completion_tokens for reasoning models). */
  campoMaximo?: "max_tokens" | "max_completion_tokens";
  /** Accepts stream_options.include_usage (token usage in the last chunk of the stream). */
  usoNoFluxo?: boolean;
};

export const PROVIDERS: readonly Provider[] = [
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

export const DEFAULT_PROVIDER: ProviderId = "anthropic";

export const provider = (id: string): Provider => PROVIDERS.find((p) => p.id === id) ?? PROVIDERS[0];

/** API origins; the same as the /relatorios connect-src in the Caddyfile (backend), which must follow this list. */
export const PROVIDER_HOSTS = [...new Set(PROVIDERS.map((p) => new URL(p.base).origin))];

/**
 * Model as recorded in the saved report: the bare id for Claude (as before), "provider:model" for the others, so
 * that the same name at different providers is not confused.
 */
export function registeredModel(id: ProviderId, model: string): string {
  return id === "anthropic" ? model : `${id}:${model}`;
}

/** "à OpenAI", "ao Google". */
export const toProvider = (p: Provider) => `${p.artigo === "a" ? "à" : "ao"} ${p.empresa}`;
/** "na OpenAI", "no Google". */
export const atProvider = (p: Provider) => `${p.artigo === "a" ? "na" : "no"} ${p.empresa}`;
/** "da OpenAI", "do Google". */
export const fromProvider = (p: Provider) => `${p.artigo === "a" ? "da" : "do"} ${p.empresa}`;
/** "a OpenAI", "o Google". */
export const theProvider = (p: Provider) => `${p.artigo} ${p.empresa}`;
