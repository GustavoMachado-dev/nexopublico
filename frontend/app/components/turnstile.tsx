/**
 * Cloudflare Turnstile widget for the forms that send e-mails (sign-up, password recovery); lib/turnstile.server
 * checks its answer. Renders nothing without a site key. The script loads only on these pages, when the widget first
 * appears, and the widget puts its answer in the form as the hidden field cf-turnstile-response.
 *
 * @module ~/components/turnstile
 * @layer presentation
 */
import { useEffect, useRef } from "react";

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

  useEffect(() => {
    const element = box.current;
    if (!siteKey || !element) return;
    let widget: string | undefined;
    let cancelled = false;
    loadTurnstile()
      .then((api) => {
        if (!cancelled) widget = api.render(element, { sitekey: siteKey, language: "pt-br" });
      })
      .catch(() => undefined);
    return () => {
      cancelled = true;
      if (widget) (window as WithTurnstile).turnstile?.remove(widget);
    };
  }, [siteKey]);

  if (!siteKey) return null;
  return <div ref={box} className="min-h-[65px]" />;
}
