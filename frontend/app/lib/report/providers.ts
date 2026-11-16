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
  name: string;
  /** Who charges for usage, as shown in the texts ("enviada apenas à OpenAI"). */
  company: string;
  /** Grammatical gender of the company name, for Portuguese contractions (à/ao, na/no, da/do). */
  article: "a" | "o";
  /** API root. For compatible providers, without the trailing slash: /chat/completions and /models are appended. */
  base: string;
  /** Where the person creates the key. */
  keys: string;
  /** Start of a key, for the placeholder. */
  keyExample: string;
  /** Name of the maximum response length field (OpenAI requires max_completion_tokens for reasoning models). */
  maxField?: "max_tokens" | "max_completion_tokens";
  /** Accepts stream_options.include_usage (token usage in the last chunk of the stream). */
  usageInStream?: boolean;
};

export const PROVIDERS: readonly Provider[] = [
  { id: "anthropic", name: "Claude", company: "Anthropic", article: "a", base: "https://api.anthropic.com", keys: "https://console.anthropic.com/settings/keys", keyExample: "sk-ant-…" },
  { id: "openai", name: "OpenAI", company: "OpenAI", article: "a", base: "https://api.openai.com/v1", keys: "https://platform.openai.com/api-keys", keyExample: "sk-…", maxField: "max_completion_tokens", usageInStream: true },
  { id: "gemini", name: "Gemini", company: "Google", article: "o", base: "https://generativelanguage.googleapis.com/v1beta/openai", keys: "https://aistudio.google.com/apikey", keyExample: "AIza…", usageInStream: true },
  { id: "qwen", name: "Qwen", company: "Alibaba Cloud", article: "a", base: "https://dashscope-intl.aliyuncs.com/compatible-mode/v1", keys: "https://modelstudio.console.alibabacloud.com/", keyExample: "sk-…", usageInStream: true },
  { id: "deepseek", name: "DeepSeek", company: "DeepSeek", article: "a", base: "https://api.deepseek.com/v1", keys: "https://platform.deepseek.com/api_keys", keyExample: "sk-…", usageInStream: true },
  { id: "mistral", name: "Mistral", company: "Mistral AI", article: "a", base: "https://api.mistral.ai/v1", keys: "https://console.mistral.ai/api-keys", keyExample: "" },
  { id: "xai", name: "Grok", company: "xAI", article: "a", base: "https://api.x.ai/v1", keys: "https://console.x.ai/", keyExample: "xai-…", usageInStream: true },
  { id: "moonshot", name: "Kimi", company: "Moonshot AI", article: "a", base: "https://api.moonshot.ai/v1", keys: "https://platform.moonshot.ai/console/api-keys", keyExample: "sk-…" },
  { id: "groq", name: "Groq", company: "Groq", article: "a", base: "https://api.groq.com/openai/v1", keys: "https://console.groq.com/keys", keyExample: "gsk_…" },
  { id: "openrouter", name: "OpenRouter", company: "OpenRouter", article: "a", base: "https://openrouter.ai/api/v1", keys: "https://openrouter.ai/keys", keyExample: "sk-or-…" },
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
export const toProvider = (p: Provider) => `${p.article === "a" ? "à" : "ao"} ${p.company}`;
/** "na OpenAI", "no Google". */
export const atProvider = (p: Provider) => `${p.article === "a" ? "na" : "no"} ${p.company}`;
/** "da OpenAI", "do Google". */
export const fromProvider = (p: Provider) => `${p.article === "a" ? "da" : "do"} ${p.company}`;
/** "a OpenAI", "o Google". */
export const theProvider = (p: Provider) => `${p.article} ${p.company}`;
