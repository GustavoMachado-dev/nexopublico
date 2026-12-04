/**
 * Web Vitals of the site's pages, measured in headless Chrome through the DevTools protocol (no dependency: Node's
 * WebSocket talks to Chrome directly). Each page is loaded cold (cache disabled) several times and the median is
 * kept: TTFB, FCP, LCP, CLS, total blocking time and bytes transferred.
 *
 * Two profiles: "desktop" (no throttling) and "slowCpu" (CPU 4× slower, like a mid-range phone). Network emulation is
 * left out: in Chrome 157 headless it was not applied reliably (TTFB below the emulated RTT, scripts reported as 0 KB),
 * and a number that cannot be trusted is worse than no number.
 *
 * Usage: node vitals.mjs --base http://localhost:3102 [--runs 3] [--chrome <chrome.exe>] [--paths /,/partidos]
 *
 * @module tools/bench/vitals
 */
import { spawn } from "node:child_process";
import { mkdtempSync } from "node:fs";
import { tmpdir } from "node:os";
import path from "node:path";
import process from "node:process";

const option = (name, fallback) => {
  const i = process.argv.indexOf(`--${name}`);
  return i >= 0 ? process.argv[i + 1] : fallback;
};
const base = option("base", "http://localhost:3102");
const runs = Number(option("runs", "3"));
const chromePath = option("chrome", "C:/Program Files/Google/Chrome/Application/chrome.exe");
const paths = option("paths", "/,/deputados,/deputados/227660,/partidos,/votacoes/2400132-29,/gastos").split(",");
const PORT = 9333;

const PROFILES = {
  desktop: { cpu: 1, network: null },
  slowCpu: { cpu: 4, network: null },
};

/** Runs in the page before any script: buffers LCP, layout shifts and long tasks for the measurement. */
const OBSERVERS = `
  window.__vitals = { lcp: 0, cls: 0, longTasks: [] };
  new PerformanceObserver((l) => { for (const e of l.getEntries()) window.__vitals.lcp = e.startTime; }).observe({ type: "largest-contentful-paint", buffered: true });
  new PerformanceObserver((l) => { for (const e of l.getEntries()) if (!e.hadRecentInput) window.__vitals.cls += e.value; }).observe({ type: "layout-shift", buffered: true });
  new PerformanceObserver((l) => { for (const e of l.getEntries()) window.__vitals.longTasks.push([e.startTime, e.duration]); }).observe({ type: "longtask", buffered: true });
`;

const READ = `(() => {
  const nav = performance.getEntriesByType("navigation")[0];
  const fcp = performance.getEntriesByName("first-contentful-paint")[0]?.startTime ?? 0;
  const resources = performance.getEntriesByType("resource");
  const bytes = (filter) => resources.filter(filter).reduce((sum, r) => sum + (r.transferSize || 0), 0);
  // Total blocking time: the part of each long task beyond 50 ms, after the first contentful paint.
  const tbt = window.__vitals.longTasks.filter(([start]) => start >= fcp).reduce((sum, [, d]) => sum + Math.max(0, d - 50), 0);
  return {
    ttfb: nav.responseStart - nav.startTime,
    fcp,
    lcp: window.__vitals.lcp,
    cls: window.__vitals.cls,
    tbt,
    load: nav.loadEventEnd - nav.startTime,
    htmlKb: (nav.transferSize || 0) / 1024,
    jsKb: bytes((r) => r.initiatorType === "script" || r.name.endsWith(".js")) / 1024,
    totalKb: ((nav.transferSize || 0) + bytes(() => true)) / 1024,
  };
})()`;

/** Minimal DevTools protocol client over one WebSocket. */
function connect(url) {
  const socket = new WebSocket(url);
  let id = 0;
  const pending = new Map();
  const listeners = [];
  socket.addEventListener("message", (event) => {
    const message = JSON.parse(event.data);
    if (message.id && pending.has(message.id)) {
      pending.get(message.id)(message);
      pending.delete(message.id);
    } else for (const listener of listeners) listener(message);
  });
  return new Promise((resolve) =>
    socket.addEventListener("open", () =>
      resolve({
        send: (method, params = {}) =>
          new Promise((done) => {
            pending.set(++id, done);
            socket.send(JSON.stringify({ id, method, params }));
          }),
        on: (listener) => listeners.push(listener),
        close: () => socket.close(),
      }),
    ),
  );
}

const median = (values) => [...values].sort((a, b) => a - b)[Math.floor(values.length / 2)];
const round = (v, digits = 0) => Math.round(v * 10 ** digits) / 10 ** digits;

async function measure(url, profile) {
  const target = await (await fetch(`http://127.0.0.1:${PORT}/json/new?about:blank`, { method: "PUT" })).json();
  const page = await connect(target.webSocketDebuggerUrl);
  await page.send("Page.enable");
  await page.send("Network.enable");
  await page.send("Network.setCacheDisabled", { cacheDisabled: true });
  // A first visit: the site's service worker (PWA) would otherwise serve scripts and pages from its own cache.
  await page.send("Network.setBypassServiceWorker", { bypass: true });
  await page.send("Emulation.setCPUThrottlingRate", { rate: profile.cpu });
  if (profile.network) await page.send("Network.emulateNetworkConditions", profile.network);
  await page.send("Page.addScriptToEvaluateOnNewDocument", { source: OBSERVERS });
  const loaded = new Promise((resolve) => page.on((m) => m.method === "Page.loadEventFired" && resolve()));
  await page.send("Page.navigate", { url });
  await loaded;
  // Lets the late LCP candidates, layout shifts and hydration tasks settle.
  await new Promise((resolve) => setTimeout(resolve, 2500));
  const response = await page.send("Runtime.evaluate", { expression: READ, returnByValue: true });
  page.close();
  await fetch(`http://127.0.0.1:${PORT}/json/close/${target.id}`);
  const value = response.result?.result?.value;
  if (!value) throw new Error(`Measurement failed at ${url}: ${JSON.stringify(response.result?.exceptionDetails ?? response)}`);
  return value;
}

const chrome = spawn(chromePath, [
  "--headless=new",
  `--remote-debugging-port=${PORT}`,
  `--user-data-dir=${mkdtempSync(path.join(tmpdir(), "nexo-vitals-"))}`,
  "--no-first-run",
  "--disable-extensions",
]);
for (let i = 0; i < 50; i++) {
  try {
    await fetch(`http://127.0.0.1:${PORT}/json/version`);
    break;
  } catch {
    await new Promise((resolve) => setTimeout(resolve, 200));
  }
}

const report = {};
for (const [name, profile] of Object.entries(PROFILES)) {
  report[name] = {};
  for (const pagePath of paths) {
    const samples = [];
    for (let i = 0; i < runs; i++) samples.push(await measure(base + pagePath, profile));
    const pick = (key, digits) => round(median(samples.map((s) => s[key])), digits);
    report[name][pagePath] = {
      ttfbMs: pick("ttfb"),
      fcpMs: pick("fcp"),
      lcpMs: pick("lcp"),
      cls: pick("cls", 3),
      tbtMs: pick("tbt"),
      loadMs: pick("load"),
      htmlKb: pick("htmlKb", 1),
      jsKb: pick("jsKb", 1),
      totalKb: pick("totalKb", 1),
    };
  }
}
chrome.kill();
console.log(JSON.stringify(report));
