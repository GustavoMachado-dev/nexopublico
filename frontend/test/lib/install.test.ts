import { describe, expect, it } from "vitest";
import { DISMISS_DAYS, MIN_PAGES, installKind, shouldOffer } from "~/lib/install";

const IPHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_5 like Mac OS X) AppleWebKit/605.1.15 Version/18.5 Mobile/15E148 Safari/604.1";
const IPAD = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 Version/18.5 Safari/605.1.15";
const ANDROID = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 Chrome/140.0 Mobile Safari/537.36";
const DAY = 86_400_000;

describe("installKind", () => {
  it("uses the browser's prompt when it fired beforeinstallprompt", () => {
    expect(installKind({ userAgent: ANDROID, standalone: false, canPrompt: true, touch: true })).toBe("prompt");
  });

  it("shows the share-menu steps on iPhone and on iPad (which presents itself as a Mac)", () => {
    expect(installKind({ userAgent: IPHONE, standalone: false, canPrompt: false, touch: true })).toBe("ios");
    expect(installKind({ userAgent: IPAD, standalone: false, canPrompt: false, touch: true })).toBe("ios");
  });

  it("offers nothing inside the installed app, on a desktop or where the browser cannot install", () => {
    expect(installKind({ userAgent: IPHONE, standalone: true, canPrompt: false, touch: true })).toBeNull();
    expect(installKind({ userAgent: IPAD, standalone: false, canPrompt: false, touch: false })).toBeNull();
    expect(installKind({ userAgent: ANDROID, standalone: false, canPrompt: false, touch: true })).toBeNull();
  });
});

describe("shouldOffer", () => {
  const now = Date.UTC(2026, 11, 17);

  it("waits for the second page", () => {
    expect(shouldOffer({ kind: "ios", pages: MIN_PAGES - 1, dismissedAt: null, now })).toBe(false);
    expect(shouldOffer({ kind: "ios", pages: MIN_PAGES, dismissedAt: null, now })).toBe(true);
  });

  it(`stays hidden for ${DISMISS_DAYS} days after "Agora não"`, () => {
    expect(shouldOffer({ kind: "prompt", pages: 5, dismissedAt: now - (DISMISS_DAYS - 1) * DAY, now })).toBe(false);
    expect(shouldOffer({ kind: "prompt", pages: 5, dismissedAt: now - DISMISS_DAYS * DAY, now })).toBe(true);
  });

  it("never offers without a way to install", () => {
    expect(shouldOffer({ kind: null, pages: 10, dismissedAt: null, now })).toBe(false);
  });
});
