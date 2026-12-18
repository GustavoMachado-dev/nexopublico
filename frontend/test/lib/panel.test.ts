import { afterEach, describe, expect, it, vi } from "vitest";
import { resetSingletons } from "~/core/singleton";
import { panelPassword } from "~/lib/config.server";
import { clearedPanelCookie, panelCookie, panelReturnTo } from "~/lib/panel.server";

vi.mock("~/infra/container.server", () => {
  const silent = { debug() {}, info() {}, warn() {}, error() {}, child: (): unknown => silent };
  return { logger: silent, backend: {} };
});

const PASSWORD = "p".repeat(32);

/** panel.server with the panel on, read again from the environment; `restart` also drops the process singletons. */
async function loadPanel({ restart = true } = {}) {
  vi.resetModules();
  if (restart) resetSingletons();
  vi.stubEnv("NEXO_PAINEL_SENHA", PASSWORD);
  vi.stubEnv("NEXO_ADMIN_PASSWORD", "admin-secreto");
  vi.stubEnv("NEXO_CABECALHO_IP", "X-Real-IP");
  return import("~/lib/panel.server");
}

const request = (ip: string, cookie?: string) =>
  new Request("http://localhost/painel/entrar", { method: "POST", headers: { "X-Real-IP": ip, ...(cookie ? { Cookie: cookie } : {}) } });

afterEach(() => {
  vi.unstubAllEnvs();
  vi.useRealTimers();
});

describe("panelSignIn", () => {
  it("blocks a client after 5 wrong passwords, without checking the password", async () => {
    const panel = await loadPanel();
    for (let i = 0; i < 5; i++) expect(panel.panelSignIn(request("203.0.113.7"), "errada")).toEqual({ ok: false, error: "Senha incorreta." });
    expect(panel.panelSignIn(request("203.0.113.7"), PASSWORD)).toEqual({ ok: false, error: "Muitas tentativas erradas. Tente de novo em 15 min." });
    expect(panel.panelSignIn(request("203.0.113.8"), PASSWORD)).toMatchObject({ ok: true });
  });

  it("counts an IPv6 /64 as one client", async () => {
    const panel = await loadPanel();
    for (let i = 1; i <= 5; i++) panel.panelSignIn(request(`2001:db8:1:2::${i}`), "errada");
    expect(panel.panelSignIn(request("2001:db8:1:2::ff"), PASSWORD)).toMatchObject({ ok: false });
    expect(panel.panelSignIn(request("2001:db8:1:3::1"), PASSWORD)).toMatchObject({ ok: true });
  });

  it("lets the client try again once the 15 minutes pass", async () => {
    vi.useFakeTimers();
    const panel = await loadPanel();
    for (let i = 0; i < 5; i++) panel.panelSignIn(request("203.0.113.9"), "errada");
    vi.advanceTimersByTime(15 * 60 * 1000 + 1);
    expect(panel.panelSignIn(request("203.0.113.9"), PASSWORD)).toMatchObject({ ok: true });
  });
});

describe("panel session", () => {
  it("stops working on the server after Sair, even if the cookie was copied", async () => {
    const panel = await loadPanel();
    const signIn = panel.panelSignIn(request("203.0.113.10"), PASSWORD);
    if (!signIn.ok) throw new Error(signIn.error);
    const cookie = `__Host-nexo_painel=${signIn.token}`;
    expect(panel.hasPanelSession(request("203.0.113.10", cookie))).toBe(true);
    panel.revokePanelSession(request("203.0.113.10", cookie));
    expect(panel.hasPanelSession(request("203.0.113.10", cookie))).toBe(false);
  });

  it("ends when the server restarts, and survives a module reload of the same process", async () => {
    const panel = await loadPanel();
    const signIn = panel.panelSignIn(request("203.0.113.11"), PASSWORD);
    if (!signIn.ok) throw new Error(signIn.error);
    const cookie = `__Host-nexo_painel=${signIn.token}`;
    expect((await loadPanel({ restart: false })).hasPanelSession(request("203.0.113.11", cookie))).toBe(true);
    expect((await loadPanel()).hasPanelSession(request("203.0.113.11", cookie))).toBe(false);
  });
});

describe("panelPassword", () => {
  it("refuses a panel password shorter than 20 characters", () => {
    expect(() => panelPassword("curta-demais")).toThrow(/mínimo é 20/);
    expect(panelPassword("x".repeat(20))).toBe("x".repeat(20));
    expect(panelPassword(undefined)).toBeUndefined();
  });
});

describe("requirePanel", () => {
  it("redirects to the panel login with the requested page, encoded, as volta", async () => {
    const panel = await loadPanel();
    let thrown: unknown;
    try {
      panel.requirePanel(new Request("http://localhost/painel/cargas?x=1&y=2"));
    } catch (e) {
      thrown = e;
    }
    expect(thrown).toBeInstanceOf(Response);
    expect((thrown as Response).headers.get("Location")).toBe(`/painel/entrar?volta=${encodeURIComponent("/painel/cargas?x=1&y=2")}`);
  });

  it("lets a valid session through", async () => {
    const panel = await loadPanel();
    const cookie = `__Host-nexo_painel=${panel.createPanelToken()}`;
    expect(() => panel.requirePanel(request("203.0.113.12", cookie))).not.toThrow();
  });

  it("answers 404 when the panel is disabled", async () => {
    vi.resetModules();
    vi.stubEnv("NEXO_PAINEL_SENHA", "");
    const panel = await import("~/lib/panel.server");
    expect(() => panel.requirePanel(request("203.0.113.13"))).toThrow(expect.objectContaining({ init: { status: 404 } }));
  });
});

describe("panelReturnTo", () => {
  it("accepts the panel's own pages", () => {
    for (const v of ["/painel", "/painel/cargas", "/painel/cargas?x=1"]) expect(panelReturnTo(v)).toBe(v);
  });

  it("falls back to /painel for another site, the login page or a look-alike path", () => {
    for (const v of [
      "//evil.example",
      "https://evil.example/painel",
      "/painel/entrar",
      "/painel/entrar?volta=/painel",
      "/painelX",
      "/painel\\x",
      "/painel/ x",
      "",
      null,
      undefined,
    ]) {
      expect(panelReturnTo(v)).toBe("/painel");
    }
  });
});

describe("panelCookie", () => {
  it("is HttpOnly, Secure, SameSite=Lax, for the whole site and 8 hours; the cleared one expires now", () => {
    const parts = panelCookie("abc.def").split("; ");
    expect(parts[0]).toBe("__Host-nexo_painel=abc.def");
    expect(parts.slice(1).sort()).toEqual(["HttpOnly", "Max-Age=28800", "Path=/", "SameSite=Lax", "Secure"]);
    expect(clearedPanelCookie()).toMatch(/^__Host-nexo_painel=; .*Max-Age=0/);
  });
});
