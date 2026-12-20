/**
 * Server-side check of the Cloudflare Turnstile answer on the forms that send e-mails to any address: sign-up and
 * password recovery. Without it, a bot can use up the daily e-mail cap and mail strangers.
 * Off without NEXO_TURNSTILE_CHAVE and NEXO_TURNSTILE_SEGREDO: then every form passes, as before. The visitor's IP is
 * not sent; Cloudflare already sees the browser when the widget loads.
 *
 * @module ~/lib/turnstile.server
 * @layer infra
 */
import { logger } from "~/infra/container.server";
import { config } from "./config.server";

const VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";
const TIMEOUT_MS = 5000;
/** Longest answer Cloudflare issues; anything longer is refused without asking it. */
const MAX_ANSWER_LENGTH = 2048;

/** Form field the widget fills with its answer. */
export const TURNSTILE_FIELD = "cf-turnstile-response";

/** Message of a form that did not pass the check. */
export const TURNSTILE_ERROR =
  "Não foi possível confirmar que você não é um robô. Espere a verificação abaixo do formulário terminar e envie de novo. Se ela não aparecer, " +
  "permita o endereço challenges.cloudflare.com no bloqueador de conteúdo e recarregue a página.";

const log = logger.child("turnstile");

/** Site key for the widget, or null when Turnstile is off. */
export function turnstileSiteKey(): string | null {
  return config.turnstile?.siteKey ?? null;
}

/**
 * Whether the form passed the challenge; always true when Turnstile is off. Each answer is valid once. When
 * Cloudflare cannot be reached in 5 s the form is refused, and the page asks to try again.
 *
 * @param form - Form posted by the page, with the widget's answer.
 */
export async function passedTurnstile(form: FormData): Promise<boolean> {
  const turnstile = config.turnstile;
  if (!turnstile) return true;
  const answer = form.get(TURNSTILE_FIELD);
  if (typeof answer !== "string" || !answer || answer.length > MAX_ANSWER_LENGTH) return false;
  try {
    const reply = await fetch(VERIFY_URL, {
      method: "POST",
      body: new URLSearchParams({ secret: turnstile.secret, response: answer }),
      signal: AbortSignal.timeout(TIMEOUT_MS),
    });
    const result = (await reply.json()) as { success?: boolean; "error-codes"?: string[] };
    if (result.success !== true) log.info("turnstile.rejected", { codes: result["error-codes"] ?? [] });
    return result.success === true;
  } catch (e) {
    log.warn("turnstile.unreachable", { cause: e });
    return false;
  }
}
