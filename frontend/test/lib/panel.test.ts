import { afterEach, describe, expect, it, vi } from "vitest";
import { resetSingletons } from "~/core/singleton";
import { panelPassword } from "~/lib/config.server";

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
