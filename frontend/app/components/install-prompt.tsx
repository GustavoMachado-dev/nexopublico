/**
 * Offer to add the site to the phone's home screen (PWA), at the bottom of the page and without blocking it. Rules in
 * lib/install: Android browsers get their own install dialog, iPhone and iPad the share-menu steps; never inside the
 * installed app, never on the first page, and 30 days of silence after "Agora não".
 *
 * @module ~/components/install-prompt
 * @layer presentation
 */
import { useCallback, useEffect, useRef, useState } from "react";
import { useLocation } from "react-router";
import { DISMISSED_KEY, PAGES_KEY, installKind, shouldOffer, type InstallKind } from "~/lib/install";

/** The event Chromium fires when the site can be installed; not in the DOM typings yet. */
interface BeforeInstallPromptEvent extends Event {
  prompt(): Promise<void>;
  userChoice: Promise<{ outcome: "accepted" | "dismissed" }>;
}

/** Where INSTALL_SCRIPT keeps an event fired before hydration. */
type EarlyCapture = Window & { __nexoInstalar?: BeforeInstallPromptEvent };

/** Storage that may be unavailable (private mode, blocked site data): reads fall back, writes are skipped. */
function read(storage: () => Storage, key: string): string | null {
  try {
    return storage().getItem(key);
  } catch {
    return null;
  }
}

function write(storage: () => Storage, key: string, value: string) {
  try {
    storage().setItem(key, value);
  } catch {
    // Without storage the offer simply shows again on a later visit.
  }
}

/** Banner offering the install; renders nothing on the server and until the rules allow it. */
export function InstallPrompt() {
  const { pathname } = useLocation();
  const promptEvent = useRef<BeforeInstallPromptEvent | null>(null);
  const [kind, setKind] = useState<InstallKind>(null);
  const [visible, setVisible] = useState(false);
  const banner = useRef<HTMLElement>(null);
  // Where focus came from when it entered the banner, to give it back when the banner goes away.
  const cameFrom = useRef<HTMLElement | null>(null);
  const [height, setHeight] = useState(0);

  // The spacer below reserves the banner's height (plus its bottom gap), so it never covers the end of the page.
  useEffect(() => {
    const element = banner.current;
    if (!visible || !element) return;
    const observer = new ResizeObserver(() => setHeight(element.offsetHeight));
    observer.observe(element);
    return () => observer.disconnect();
  }, [visible, kind]);

  // Recomputed on every page and when the browser reports it can install.
  const evaluate = useCallback(() => {
    const standalone = matchMedia("(display-mode: standalone)").matches || (navigator as { standalone?: boolean }).standalone === true;
    const current = installKind({
      userAgent: navigator.userAgent,
      standalone,
      canPrompt: promptEvent.current != null,
      touch: matchMedia("(pointer: coarse)").matches,
    });
    const dismissed = read(() => localStorage, DISMISSED_KEY);
    setKind(current);
    setVisible(
      shouldOffer({
        kind: current,
        pages: Number(read(() => sessionStorage, PAGES_KEY) ?? 0),
        dismissedAt: dismissed ? Number(dismissed) : null,
        now: Date.now(),
      }),
    );
  }, []);

  // The browser's install event and the "installed" signal, captured once.
  useEffect(() => {
    const early = window as EarlyCapture;
    if (early.__nexoInstalar) {
      promptEvent.current = early.__nexoInstalar;
      early.__nexoInstalar = undefined;
      evaluate();
    }
    const onPrompt = (event: Event) => {
      event.preventDefault();
      promptEvent.current = event as BeforeInstallPromptEvent;
      evaluate();
    };
    const onInstalled = () => {
      write(() => localStorage, DISMISSED_KEY, String(Date.now()));
      setVisible(false);
    };
    window.addEventListener("beforeinstallprompt", onPrompt);
    window.addEventListener("appinstalled", onInstalled);
    return () => {
      window.removeEventListener("beforeinstallprompt", onPrompt);
      window.removeEventListener("appinstalled", onInstalled);
    };
  }, [evaluate]);

  // Each page seen in the visit counts towards the offer.
  useEffect(() => {
    const pages = Number(read(() => sessionStorage, PAGES_KEY) ?? 0) + 1;
    write(() => sessionStorage, PAGES_KEY, String(pages));
    evaluate();
  }, [pathname, evaluate]);

  /** Hides the banner; focus inside it goes back where it came from, or to the content. */
  function hide() {
    if (banner.current?.contains(document.activeElement)) {
      const back = cameFrom.current?.isConnected ? cameFrom.current : document.getElementById("conteudo");
      back?.focus({ preventScroll: true });
    }
    setVisible(false);
  }

  function dismiss() {
    write(() => localStorage, DISMISSED_KEY, String(Date.now()));
    hide();
  }

  async function install() {
    const event = promptEvent.current;
    if (!event) return;
    await event.prompt();
    const { outcome } = await event.userChoice;
    promptEvent.current = null;
    // Accepted: "appinstalled" follows. Refused in the browser's dialog: same 30 days as "Agora não".
    if (outcome === "dismissed") dismiss();
    else hide();
  }

  if (!visible || kind == null) return null;

  return (
    <>
      <div
        aria-hidden="true"
        className="lg:hidden"
        style={{ height: height ? `calc(${height}px + 0.75rem + env(safe-area-inset-bottom))` : undefined }}
      />
      <aside
        ref={banner}
        onFocus={(e) => {
          const from = e.relatedTarget as HTMLElement | null;
          if (!e.currentTarget.contains(from)) cameFrom.current = from;
        }}
        aria-label="Instalar o NexoPúblico"
        className="card fixed inset-x-3 bottom-[calc(0.75rem+env(safe-area-inset-bottom))] z-40 flex items-start gap-3 p-4 shadow-lg backdrop-blur lg:hidden"
      >
        <img src="/marca/emblema.webp" alt="" width={40} height={40} className="size-10 shrink-0 rounded-lg" />
        <div className="min-w-0 flex-1">
          <p className="text-sm font-semibold">Adicione o NexoPúblico à tela de início</p>
          <p className="muted mt-0.5 text-sm">
            {kind === "ios" ? (
              <>
                Abre em tela cheia, como um app. Toque em <strong className="font-medium">Compartilhar</strong> e depois em{" "}
                <strong className="font-medium">Adicionar à Tela de Início</strong>.
              </>
            ) : (
              "Abre mais rápido e em tela cheia, como um app."
            )}
          </p>
          <div className="mt-3 flex gap-2">
            {kind === "prompt" && (
              <button type="button" className="btn-primary" onClick={install}>
                Instalar
              </button>
            )}
            <button type="button" className="btn" onClick={dismiss}>
              Agora não
            </button>
          </div>
        </div>
      </aside>
    </>
  );
}
