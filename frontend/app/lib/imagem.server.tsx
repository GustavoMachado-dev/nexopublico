import { readFile } from "node:fs/promises";
import { createRequire } from "node:module";
import { initWasm, Resvg } from "@resvg/resvg-wasm";
import satori from "satori";
import type { Previa } from "./compartilhamento";

/*
 * Imagens de prévia (Open Graph, 1200×630 PNG): o modelo em JSX vira SVG pelo satori, e o SVG vira PNG pelo
 * resvg (WASM, sem binário nativo). Fontes: IBM Plex Sans 400 e 700 de @fontsource/ibm-plex-sans (OFL).
 *
 * Custo limitado: cache em memória das últimas MAXIMO_CACHE imagens (a chave inclui a versão dos dados, então
 * uma carga nova invalida as antigas) e no máximo SIMULTANEAS renderizações ao mesmo tempo; quem espera mais
 * de ESPERA_MS recebe ServidorOcupado (a rota responde 503).
 */

export const LARGURA = 1200;
export const ALTURA = 630;
const MAXIMO_CACHE = 300;
const SIMULTANEAS = 2;
const ESPERA_MS = 2000;

const COR = { texto: "#0f172a", suave: "#475569", fraco: "#64748b", destaque: "#1d4ed8", linha: "#dbeafe" };

export class ServidorOcupado extends Error {}

const requerer = createRequire(import.meta.url);
let preparo: Promise<{ nome: string; data: ArrayBuffer; weight: 400 | 700; style: "normal" }[]> | null = null;

/** Lê as fontes e inicia o WASM do resvg uma vez por processo. */
function preparar() {
  preparo ??= (async () => {
    const [regular, negrito, wasm] = await Promise.all([
      readFile(requerer.resolve("@fontsource/ibm-plex-sans/files/ibm-plex-sans-latin-400-normal.woff")),
      readFile(requerer.resolve("@fontsource/ibm-plex-sans/files/ibm-plex-sans-latin-700-normal.woff")),
      readFile(requerer.resolve("@resvg/resvg-wasm/index_bg.wasm")),
    ]);
    await initWasm(wasm);
    const buffer = (b: Buffer) => b.buffer.slice(b.byteOffset, b.byteOffset + b.byteLength) as ArrayBuffer;
    return [
      { nome: "IBM Plex Sans", data: buffer(regular), weight: 400 as const, style: "normal" as const },
      { nome: "IBM Plex Sans", data: buffer(negrito), weight: 700 as const, style: "normal" as const },
    ];
  })();
  preparo.catch(() => (preparo = null));
  return preparo;
}

// ---------------------------------------------------------------- concorrência

let emUso = 0;
const espera: (() => void)[] = [];

async function vaga(): Promise<() => void> {
  if (emUso >= SIMULTANEAS) {
    await new Promise<void>((liberar, recusar) => {
      const vez = () => {
        clearTimeout(prazo);
        liberar();
      };
      const prazo = setTimeout(() => {
        espera.splice(espera.indexOf(vez), 1);
        recusar(new ServidorOcupado());
      }, ESPERA_MS);
      espera.push(vez);
    });
  }
  emUso += 1;
  return () => {
    emUso -= 1;
    espera.shift()?.();
  };
}

// ---------------------------------------------------------------- cache

const cache = new Map<string, Uint8Array<ArrayBuffer>>();

/** PNG da prévia; `chave` identifica o conteúdo (tipo, id, parâmetros e versão dos dados). */
export async function imagemPng(chave: string, previa: Previa, rodape: string): Promise<Uint8Array<ArrayBuffer>> {
  const guardada = cache.get(chave);
  if (guardada) {
    cache.delete(chave);
    cache.set(chave, guardada); // mais recente no fim: a primeira do Map é a que sai
    return guardada;
  }
  const liberar = await vaga();
  try {
    const fontes = await preparar();
    const svg = await satori(<Modelo previa={previa} rodape={rodape} />, {
      width: LARGURA,
      height: ALTURA,
      fonts: fontes.map((f) => ({ name: f.nome, data: f.data, weight: f.weight, style: f.style })),
    });
    const png = new Uint8Array(new Resvg(svg, { fitTo: { mode: "width", value: LARGURA } }).render().asPng());
    cache.set(chave, png);
    if (cache.size > MAXIMO_CACHE) cache.delete(cache.keys().next().value!);
    return png;
  } finally {
    liberar();
  }
}

// ---------------------------------------------------------------- modelo

/** Moldura comum: marca e sobretítulo, título, texto opcional, até três números e o rodapé com a fonte. */
function Modelo({ previa, rodape }: { previa: Previa; rodape: string }) {
  const longo = previa.titulo.length > 55;
  return (
    <div
      style={{
        width: LARGURA,
        height: ALTURA,
        display: "flex",
        flexDirection: "column",
        justifyContent: "space-between",
        padding: "52px 64px 44px",
        fontFamily: "IBM Plex Sans",
        color: COR.texto,
        backgroundColor: "#ffffff",
        backgroundImage: "linear-gradient(135deg, #dbeafe 0%, #eff6ff 35%, #ffffff 75%)",
      }}
    >
      <div style={{ display: "flex", flexDirection: "column" }}>
        <div style={{ display: "flex", alignItems: "baseline", fontSize: 26 }}>
          <span style={{ color: COR.destaque, fontWeight: 700 }}>NexoPúblico</span>
          <span style={{ color: COR.suave, marginLeft: 18 }}>{previa.sobretitulo}</span>
        </div>
        <div style={{ display: "flex", marginTop: 26, fontSize: longo ? 48 : 62, fontWeight: 700, lineHeight: 1.12 }}>
          {previa.titulo}
        </div>
        {previa.texto && (
          <div style={{ display: "flex", marginTop: 18, fontSize: previa.linhas.length ? 24 : 30, color: COR.suave, lineHeight: 1.35 }}>
            {previa.texto}
          </div>
        )}
      </div>

      {previa.linhas.length > 0 && (
        <div style={{ display: "flex", gap: 56 }}>
          {previa.linhas.slice(0, 3).map((l) => (
            <div key={l.rotulo} style={{ display: "flex", flexDirection: "column", maxWidth: 520 }}>
              <span style={{ fontSize: 21, color: COR.suave }}>{l.rotulo}</span>
              <span style={{ fontSize: l.valor.length > 26 ? 28 : 40, fontWeight: 700, marginTop: 4, lineHeight: 1.2 }}>{l.valor}</span>
              {l.referencia && <span style={{ fontSize: 20, color: COR.fraco, marginTop: 4 }}>{l.referencia}</span>}
            </div>
          ))}
        </div>
      )}

      <div style={{ display: "flex", fontSize: 19, color: COR.fraco, borderTop: `2px solid ${COR.linha}`, paddingTop: 14 }}>
        {rodape}
      </div>
    </div>
  );
}
