/**
 * Cloudflare Turnstile widget for the forms that send e-mails (sign-up, password recovery); lib/turnstile.server
 * checks its answer. Renders nothing without a site key. The script loads only on these pages, when the widget first
 * appears, and the widget puts its answer in the form as the hidden field cf-turnstile-response. Without JavaScript, or
 * when the script does not load (blocked by an extension or a network), a message says why the form cannot be sent and
 * what to do, instead of a silent refusal.
 *
 * @module ~/components/turnstile
 * @layer presentation
 */
import { useEffect, useRef, useState } from "react";
import { useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";

const SCRIPT = "https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit";

type TurnstileApi = {
  render(element: HTMLElement, options: { sitekey: string; language?: string }): string | undefined;
  remove(widget: string): void;
};

type WithTurnstile = { turnstile?: TurnstileApi };

let loading: Promise<TurnstileApi> | null = null;

/** The Turnstile API, loading its script once per page. */
function loadTurnstile(): Promise<TurnstileApi> {
  const ready = (window as WithTurnstile).turnstile;
  if (ready) return Promise.resolve(ready);
  loading ??= new Promise<TurnstileApi>((resolve, reject) => {
    const script = document.createElement("script");
    script.src = SCRIPT;
    script.async = true;
    script.onload = () => {
      const api = (window as WithTurnstile).turnstile;
      if (api) resolve(api);
      else reject(new Error("Turnstile ausente após carregar o script"));
    };
    script.onerror = () => {
      loading = null;
      reject(new Error("Falha ao carregar o Turnstile"));
    };
    document.head.append(script);
  });
  return loading;
}

interface HumanCheckProps {
  /** Turnstile site key from the loader; null when Turnstile is off. */
  siteKey: string | null;
}

/** Turnstile widget inside a form; nothing without a site key. */
export function HumanCheck({ siteKey }: HumanCheckProps) {
  const box = useRef<HTMLDivElement>(null);
  const [failed, setFailed] = useState(false);
  const contact = useRouteLoaderData<typeof rootLoader>("root")?.privacyEmail;

  useEffect(() => {
    const element = box.current;
    if (!siteKey || !element) return;
    let widget: string | undefined;
    let cancelled = false;
    loadTurnstile()
      .then((api) => {
        if (!cancelled) widget = api.render(element, { sitekey: siteKey, language: "pt-br" });
      })
      .catch(() => {
        if (!cancelled) setFailed(true);
      });
    return () => {
      cancelled = true;
      if (widget) (window as WithTurnstile).turnstile?.remove(widget);
    };
  }, [siteKey]);

  if (!siteKey) return null;
  const help = (
    <>
      {" "}
      Se a página tiver um bloqueador de conteúdo, permita o endereço challenges.cloudflare.com e recarregue.
      {contact && (
        <>
          {" "}
          Se não der certo, escreva para{" "}
          <a href={`mailto:${contact}`} className="link">
            {contact}
          </a>
          .
        </>
      )}
    </>
  );

  return (
    <>
      <div ref={box} className="min-h-[65px]" />
      <noscript>
        <p className="text-sm text-amber-800 dark:text-amber-200">
          Este formulário confirma que você não é um robô (Cloudflare Turnstile), e a verificação precisa de JavaScript. Ative o JavaScript para
          enviar.{help}
        </p>
      </noscript>
      {failed && (
        <p role="alert" className="text-sm text-amber-800 dark:text-amber-200">
          Não foi possível carregar a verificação contra robôs (Cloudflare Turnstile), e sem ela o formulário não é aceito.{help}
        </p>
      )}
    </>
  );
}
