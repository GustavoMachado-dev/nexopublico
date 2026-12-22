/**
 * Preview images (Open Graph, 1200×630 PNG): the JSX template becomes SVG via satori, and the SVG becomes PNG via
 * resvg (WASM, no native binary). Fonts: IBM Plex Sans 400 and 700 from @fontsource/ibm-plex-sans (OFL).
 *
 * Bounded cost: in-memory cache of the last MAX_CACHE images (the key includes the data version, so a new data
 * load invalidates the old ones) and at most CONCURRENT renders at the same time; whoever waits longer than
 * WAIT_MS gets ServerBusy (the route responds 503).
 *
 * @module ~/lib/image.server
 * @layer infra
 */
import { readFile } from "node:fs/promises";
import { createRequire } from "node:module";
import { initWasm, Resvg } from "@resvg/resvg-wasm";
import satori from "satori";
import { Semaphore, SemaphoreTimeoutError } from "~/core/concurrency/semaphore";
import { singleton } from "~/core/singleton";
import logo from "./preview-logo.png?inline";
import type { Preview } from "./sharing";

/** Width of the preview images (Open Graph), in pixels. */
export const WIDTH = 1200;
/** Height of the preview images (Open Graph), in pixels. */
export const HEIGHT = 630;
const MAX_CACHE = 300;
const CONCURRENT = 2;
const WAIT_MS = 2000;

const COLOR = { text: "#0f172a", soft: "#475569", faint: "#64748b", line: "#dbeafe" };

/** No render slot became free within WAIT_MS: the route answers 503 with Retry-After. */
export class ServerBusy extends Error {}

const ensure = createRequire(import.meta.url);
let preparation: Promise<{ name: string; data: ArrayBuffer; weight: 400 | 700; style: "normal" }[]> | null = null;

/** Reads the fonts and initializes the resvg WASM once per process. */
function prepare() {
  preparation ??= (async () => {
    const [regular, bold, wasm] = await Promise.all([
      readFile(ensure.resolve("@fontsource/ibm-plex-sans/files/ibm-plex-sans-latin-400-normal.woff")),
      readFile(ensure.resolve("@fontsource/ibm-plex-sans/files/ibm-plex-sans-latin-700-normal.woff")),
      readFile(ensure.resolve("@resvg/resvg-wasm/index_bg.wasm")),
    ]);
    await initWasm(wasm);
    const buffer = (b: Buffer) => b.buffer.slice(b.byteOffset, b.byteOffset + b.byteLength) as ArrayBuffer;
    return [
      { name: "IBM Plex Sans", data: buffer(regular), weight: 400 as const, style: "normal" as const },
      { name: "IBM Plex Sans", data: buffer(bold), weight: 700 as const, style: "normal" as const },
    ];
  })();
  preparation.catch(() => (preparation = null));
  return preparation;
}

// ---------------------------------------------------------------- concurrency

/**
 * Renders running at the same time (resvg is CPU-bound). The shared fair semaphore hands a released slot straight to
 * the oldest waiter, so a new request can never take it in between and push the count above CONCURRENT.
 */
const renders = singleton("image.renders", () => new Semaphore(CONCURRENT));

/** Waits for a render slot; ServerBusy when none frees within WAIT_MS. */
async function slot(): Promise<() => void> {
  try {
    return await renders.acquire({ timeoutMs: WAIT_MS });
  } catch (e) {
    throw e instanceof SemaphoreTimeoutError ? new ServerBusy() : e;
  }
}

// ---------------------------------------------------------------- cache

/** Last rendered images, least recently used first (process singleton, like the render slots). */
const cache = singleton("image.cache", () => new Map<string, Uint8Array<ArrayBuffer>>());

/** Preview PNG; `key` identifies the content (kind, id, parameters and data version). */
export async function pngImage(key: string, preview: Preview, footer: string): Promise<Uint8Array<ArrayBuffer>> {
  const stored = cache.get(key);
  if (stored) {
    cache.delete(key);
    // most recent at the end: the Map's first entry is the one evicted
    cache.set(key, stored);
    return stored;
  }
  const release = await slot();
  try {
    const sources = await prepare();
    const svg = await satori(<Model preview={preview} footer={footer} />, {
      width: WIDTH,
      height: HEIGHT,
      fonts: sources.map((f) => ({ name: f.name, data: f.data, weight: f.weight, style: f.style })),
    });
    const png = new Uint8Array(new Resvg(svg, { fitTo: { mode: "width", value: WIDTH } }).render().asPng());
    cache.set(key, png);
    if (cache.size > MAX_CACHE) cache.delete(cache.keys().next().value!);
    return png;
  } finally {
    release();
  }
}

// ---------------------------------------------------------------- template

interface ModelProps {
  preview: Preview;
  footer: string;
}

/** Common frame: logo and overline, title, optional text, up to three numbers and the footer with the source. */
function Model({ preview, footer }: ModelProps) {
  const lengthy = preview.title.length > 55;

  return (
    <div
      style={{
        width: WIDTH,
        height: HEIGHT,
        display: "flex",
        flexDirection: "column",
        justifyContent: "space-between",
        padding: "52px 64px 44px",
        fontFamily: "IBM Plex Sans",
        color: COLOR.text,
        backgroundColor: "#ffffff",
        backgroundImage: "linear-gradient(135deg, #dbeafe 0%, #eff6ff 35%, #ffffff 75%)",
      }}
    >
      <div style={{ display: "flex", flexDirection: "column" }}>
        <div style={{ display: "flex", alignItems: "center", fontSize: 26 }}>
          <img src={logo} width={260} height={60} />
          {preview.overline && <span style={{ color: COLOR.soft, marginLeft: 28 }}>{preview.overline}</span>}
        </div>
        <div style={{ display: "flex", marginTop: 26, fontSize: lengthy ? 48 : 62, fontWeight: 700, lineHeight: 1.12 }}>{preview.title}</div>
        {preview.text && (
          <div style={{ display: "flex", marginTop: 18, fontSize: preview.rows.length ? 24 : 30, color: COLOR.soft, lineHeight: 1.35 }}>
            {preview.text}
          </div>
        )}
      </div>

      {preview.rows.length > 0 && (
        <div style={{ display: "flex", gap: 56 }}>
          {preview.rows.slice(0, 3).map((l) => (
            <div key={l.label} style={{ display: "flex", flexDirection: "column", maxWidth: 520 }}>
              <span style={{ fontSize: 21, color: COLOR.soft }}>{l.label}</span>
              <span style={{ fontSize: l.value.length > 26 ? 28 : 40, fontWeight: 700, marginTop: 4, lineHeight: 1.2 }}>{l.value}</span>
              {l.reference && <span style={{ fontSize: 20, color: COLOR.faint, marginTop: 4 }}>{l.reference}</span>}
            </div>
          ))}
        </div>
      )}

      <div style={{ display: "flex", fontSize: 19, color: COLOR.faint, borderTop: `2px solid ${COLOR.line}`, paddingTop: 14 }}>{footer}</div>
    </div>
  );
}
