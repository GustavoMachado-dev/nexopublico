import { readFile } from "node:fs/promises";
import { createRequire } from "node:module";
import { initWasm, Resvg } from "@resvg/resvg-wasm";
import satori from "satori";
import type { Preview } from "./compartilhamento";

/*
 * Preview images (Open Graph, 1200×630 PNG): the JSX template becomes SVG via satori, and the SVG becomes PNG via
 * resvg (WASM, no native binary). Fonts: IBM Plex Sans 400 and 700 from @fontsource/ibm-plex-sans (OFL).
 *
 * Bounded cost: in-memory cache of the last MAX_CACHE images (the key includes the data version, so a new data
 * load invalidates the old ones) and at most CONCURRENT renders at the same time; whoever waits longer than
 * WAIT_MS gets ServerBusy (the route responds 503).
 */

export const WIDTH = 1200;
export const HEIGHT = 630;
const MAX_CACHE = 300;
const CONCURRENT = 2;
const WAIT_MS = 2000;

const COLOR = { texto: "#0f172a", suave: "#475569", fraco: "#64748b", destaque: "#1d4ed8", linha: "#dbeafe" };

export class ServerBusy extends Error {}

const ensure = createRequire(import.meta.url);
let preparation: Promise<{ nome: string; data: ArrayBuffer; weight: 400 | 700; style: "normal" }[]> | null = null;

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
      { nome: "IBM Plex Sans", data: buffer(regular), weight: 400 as const, style: "normal" as const },
      { nome: "IBM Plex Sans", data: buffer(bold), weight: 700 as const, style: "normal" as const },
    ];
  })();
  preparation.catch(() => (preparation = null));
  return preparation;
}

// ---------------------------------------------------------------- concurrency

let inUse = 0;
const waitTime: (() => void)[] = [];

async function slot(): Promise<() => void> {
  if (inUse >= CONCURRENT) {
    await new Promise<void>((release, reject) => {
      const turn = () => {
        clearTimeout(deadline);
        release();
      };
      const deadline = setTimeout(() => {
        waitTime.splice(waitTime.indexOf(turn), 1);
        reject(new ServerBusy());
      }, WAIT_MS);
      waitTime.push(turn);
    });
  }
  inUse += 1;
  return () => {
    inUse -= 1;
    waitTime.shift()?.();
  };
}

// ---------------------------------------------------------------- cache

const cache = new Map<string, Uint8Array<ArrayBuffer>>();

/** Preview PNG; `key` identifies the content (kind, id, parameters and data version). */
export async function pngImage(key: string, preview: Preview, footer: string): Promise<Uint8Array<ArrayBuffer>> {
  const stored = cache.get(key);
  if (stored) {
    cache.delete(key);
    cache.set(key, stored); // most recent at the end: the Map's first entry is the one evicted
    return stored;
  }
  const release = await slot();
  try {
    const sources = await prepare();
    const svg = await satori(<Model previa={preview} rodape={footer} />, {
      width: WIDTH,
      height: HEIGHT,
      fonts: sources.map((f) => ({ name: f.nome, data: f.data, weight: f.weight, style: f.style })),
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

/** Common frame: brand and overline, title, optional text, up to three numbers and the footer with the source. */
function Model({ previa: preview, rodape: footer }: { previa: Preview; rodape: string }) {
  const lengthy = preview.titulo.length > 55;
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
        color: COLOR.texto,
        backgroundColor: "#ffffff",
        backgroundImage: "linear-gradient(135deg, #dbeafe 0%, #eff6ff 35%, #ffffff 75%)",
      }}
    >
      <div style={{ display: "flex", flexDirection: "column" }}>
        <div style={{ display: "flex", alignItems: "baseline", fontSize: 26 }}>
          <span style={{ color: COLOR.destaque, fontWeight: 700 }}>NexoPúblico</span>
          <span style={{ color: COLOR.suave, marginLeft: 18 }}>{preview.sobretitulo}</span>
        </div>
        <div style={{ display: "flex", marginTop: 26, fontSize: lengthy ? 48 : 62, fontWeight: 700, lineHeight: 1.12 }}>
          {preview.titulo}
        </div>
        {preview.texto && (
          <div style={{ display: "flex", marginTop: 18, fontSize: preview.linhas.length ? 24 : 30, color: COLOR.suave, lineHeight: 1.35 }}>
            {preview.texto}
          </div>
        )}
      </div>

      {preview.linhas.length > 0 && (
        <div style={{ display: "flex", gap: 56 }}>
          {preview.linhas.slice(0, 3).map((l) => (
            <div key={l.rotulo} style={{ display: "flex", flexDirection: "column", maxWidth: 520 }}>
              <span style={{ fontSize: 21, color: COLOR.suave }}>{l.rotulo}</span>
              <span style={{ fontSize: l.valor.length > 26 ? 28 : 40, fontWeight: 700, marginTop: 4, lineHeight: 1.2 }}>{l.valor}</span>
              {l.referencia && <span style={{ fontSize: 20, color: COLOR.fraco, marginTop: 4 }}>{l.referencia}</span>}
            </div>
          ))}
        </div>
      )}

      <div style={{ display: "flex", fontSize: 19, color: COLOR.fraco, borderTop: `2px solid ${COLOR.linha}`, paddingTop: 14 }}>
        {footer}
      </div>
    </div>
  );
}
