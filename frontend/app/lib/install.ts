/**
 * When and how to offer installing the site as an app (PWA) on a phone. Browsers that fire `beforeinstallprompt`
 * (Chrome, Edge and Samsung Internet on Android) get an install button; iPhone and iPad, where only the share menu
 * installs, get the steps; everything else gets nothing. The offer waits for a second page, never shows inside the
 * installed app and comes back {@link DISMISS_DAYS} days after "Agora não".
 *
 * @module ~/lib/install
 * @layer shared
 */

/** How the offer installs: the browser's own prompt, the iOS share-menu steps, or no offer. */
export type InstallKind = "prompt" | "ios" | null;

/** Days the offer stays hidden after the visitor dismisses it. */
export const DISMISS_DAYS = 30;

/** Pages seen in the session before the offer: not on the first impression. */
export const MIN_PAGES = 2;

/** localStorage key with the time (ms) of the last "Agora não". */
export const DISMISSED_KEY = "nexo-instalar-dispensado";

/** sessionStorage key with the pages seen in this visit. */
export const PAGES_KEY = "nexo-instalar-paginas";

/**
 * Inline head script that keeps `beforeinstallprompt` in `window.__nexoInstalar`. On a repeat visit Chrome can fire it
 * before hydration, when no React listener exists yet, and the install button would never appear.
 */
export const INSTALL_SCRIPT = `addEventListener("beforeinstallprompt",function(e){e.preventDefault();window.__nexoInstalar=e;});`;

interface Environment {
  userAgent: string;
  /** Already running as the installed app (display-mode standalone, or navigator.standalone on iOS). */
  standalone: boolean;
  /** The browser fired beforeinstallprompt, so its own install dialog can be opened. */
  canPrompt: boolean;
  /** Touch screen as the main pointer (pointer: coarse): a phone or tablet. */
  touch: boolean;
}

/** Which offer fits this browser. iPadOS presents itself as a Mac, so a touch "Macintosh" counts as iOS. */
export function installKind({ userAgent, standalone, canPrompt, touch }: Environment): InstallKind {
  if (standalone || !touch) return null;
  if (canPrompt) return "prompt";
  return /iPhone|iPad|iPod/.test(userAgent) || /Macintosh/.test(userAgent) ? "ios" : null;
}

interface Moment {
  kind: InstallKind;
  pages: number;
  /** Time (ms) of the last dismissal, or null. */
  dismissedAt: number | null;
  now: number;
}

/** Whether to show the offer now. */
export function shouldOffer({ kind, pages, dismissedAt, now }: Moment): boolean {
  if (kind == null || pages < MIN_PAGES) return false;
  return dismissedAt == null || now - dismissedAt >= DISMISS_DAYS * 86_400_000;
}
