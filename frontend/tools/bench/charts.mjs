/**
 * Static SVG charts of the benchmark results, to compare versions: grouped horizontal bars per metric (before, after with
 * the first limits, after calibration), with a legend and the value written next to each bar — a PDF has no hover,
 * so every number is visible. Colors are the site's validated categorical slots 1–3 (app.css); slot 3 is below 3:1
 * contrast, which the value labels and the report's tables compensate. Text uses ink colors, never series colors.
 *
 * Usage: node charts.mjs <output dir> <results.jsonl>...
 *
 * @module tools/bench/charts
 */
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import path from "node:path";
import process from "node:process";

const [outputDir, ...resultFiles] = process.argv.slice(2);
const results = resultFiles.flatMap((file) =>
  readFileSync(file, "utf8")
    .trim()
    .split("\n")
    .map((line) => JSON.parse(line)),
);
mkdirSync(outputDir, { recursive: true });

const SERIES = {
  before: { label: "Antes", color: "#2a78d6" },
  after: { label: "Depois (limite 32)", color: "#eb6834" },
  calibrated: { label: "Calibrado (limite 16)", color: "#1baf7a" },
};
const ORDER = ["before", "after", "calibrated"];
const INK = { primary: "#0b0b0b", secondary: "#52514e", grid: "#e4e3df" };
const FONT = "Segoe UI, Arial, sans-serif";

/** Mean of a metric over every run of one scenario and version. */
function mean(scenario, version, pick) {
  const runs = results.filter((r) => r.scenario === scenario && r.version === version);
  return runs.reduce((sum, r) => sum + pick(r), 0) / (runs.length || 1);
}

const format = (v, unit) => `${v >= 100 ? Math.round(v).toLocaleString("pt-BR") : v.toLocaleString("pt-BR", { maximumFractionDigits: 1 })}${unit}`;

/**
 * Grouped horizontal bars: one group per metric, one bar per series, values labeled at the bar's end.
 *
 * @param file - Output file name.
 * @param title - Chart title.
 * @param unit - Unit appended to the values (" ms", " %", "").
 * @param rows - Metric label and one value per series.
 */
function groupedBars(file, title, unit, rows) {
  const width = 720;
  const left = 170;
  const right = 96;
  const barHeight = 13;
  const gap = 2;
  const groupGap = 18;
  const top = 58;
  const plotWidth = width - left - right;
  const max = Math.max(...rows.flatMap((r) => ORDER.map((k) => r[k]))) || 1;
  const groupHeight = ORDER.length * barHeight + (ORDER.length - 1) * gap;
  const height = top + rows.length * (groupHeight + groupGap) + 6;
  const parts = [
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${width} ${height}" width="${width}" height="${height}" font-family="${FONT}">`,
    `<rect width="${width}" height="${height}" fill="#fcfcfb"/>`,
    `<text x="0" y="18" font-size="15" font-weight="600" fill="${INK.primary}">${title}</text>`,
  ];
  let legendX = 0;
  for (const key of ORDER) {
    parts.push(`<rect x="${legendX}" y="32" width="12" height="12" rx="3" fill="${SERIES[key].color}"/>`);
    parts.push(`<text x="${legendX + 18}" y="42" font-size="12" fill="${INK.secondary}">${SERIES[key].label}</text>`);
    legendX += 34 + SERIES[key].label.length * 6.6;
  }
  parts.push(`<line x1="${left}" y1="${top - 6}" x2="${left}" y2="${height - 6}" stroke="${INK.grid}"/>`);
  rows.forEach((row, i) => {
    const y = top + i * (groupHeight + groupGap);
    parts.push(`<text x="${left - 10}" y="${y + groupHeight / 2 + 4}" font-size="12" text-anchor="end" fill="${INK.primary}">${row.label}</text>`);
    ORDER.forEach((key, j) => {
      const value = row[key];
      const w = Math.max(4, (value / max) * plotWidth);
      const by = y + j * (barHeight + gap);
      // Square at the baseline, 4px rounded at the data end.
      parts.push(`<path d="M${left} ${by} h${w - 4} a4 4 0 0 1 4 4 v${barHeight - 8} a4 4 0 0 1 -4 4 h${-(w - 4)} z" fill="${SERIES[key].color}"/>`);
      parts.push(`<text x="${left + w + 6}" y="${by + barHeight - 2.5}" font-size="11.5" fill="${INK.secondary}">${format(value, unit)}</text>`);
    });
  });
  parts.push("</svg>");
  writeFileSync(path.join(outputDir, file), parts.join("\n"));
}

/** One row of a chart: the metric for each series. */
const row = (label, scenario, pick) => Object.fromEntries([["label", label], ...ORDER.map((k) => [k, mean(scenario, k, pick)])]);

groupedBars("09-pico-consumidor-api.svg", "Pico (200 usuários): latência de um consumidor externo da API", " s", [
  row("Mediana (p50)", "spike", (r) => r.load.probe.ms.p50 / 1000),
  row("p95", "spike", (r) => r.load.probe.ms.p95 / 1000),
  row("p99", "spike", (r) => r.load.probe.ms.p99 / 1000),
]);

groupedBars("09-pico-concorrencia-backend.svg", "Pico (200 usuários): chamadas simultâneas do site ao backend", "", [
  row("Pico", "spike", (r) => r.proxy.peakInFlight),
  row("p95 do tempo", "spike", (r) => r.proxy.p95InFlight),
  row("Média", "spike", (r) => r.proxy.meanInFlight),
]);

groupedBars("09-pico-paginas.svg", "Pico (200 usuários): páginas servidas com sucesso em 40 s", "", [
  row("Páginas 200", "spike", (r) => r.load.site.statuses["200"] ?? 0),
]);

// The normal-load scenario stays a table per round in the report: its rounds ran under different machine states, and
// averaging them into one chart would hide that each version must be compared with the "before" of its own round.
console.log(`charts written to ${outputDir}`);
