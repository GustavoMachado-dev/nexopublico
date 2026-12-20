import { describe, expect, it } from "vitest";
import { HEAT_BINS, HEAT_TEXT, heatColor } from "~/lib/colors";

const hex = (c: string) => [1, 3, 5].map((i) => parseInt(c.slice(i, i + 2), 16) / 255);
const linear = (v: number) => (v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4);
const encode = (v: number) => (v <= 0.0031308 ? 12.92 * v : 1.055 * v ** (1 / 2.4) - 0.055);

function toOklab(c: string) {
  const [r, g, b] = hex(c).map(linear);
  const l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
  const m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
  const s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
  return [
    0.2104542553 * l + 0.793617785 * m - 0.0040720468 * s,
    1.9779984951 * l - 2.428592205 * m + 0.4505937099 * s,
    0.0259040371 * l + 0.7827717662 * m - 0.808675766 * s,
  ];
}

function fromOklab([L, a, b]: number[]) {
  const l = (L + 0.3963377774 * a + 0.2158037573 * b) ** 3;
  const m = (L - 0.1055613458 * a - 0.0638541728 * b) ** 3;
  const s = (L - 0.0894841775 * a - 1.291485548 * b) ** 3;
  return [
    4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
    -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
    -0.0041960863 * l - 0.7034186147 * m + 1.707614701 * s,
  ].map((v) => encode(Math.min(1, Math.max(0, v))));
}

/** Resolves the `color-mix(in oklab, A p%, B)` that heatColor returns, as the browser does. */
function resolve(mix: string) {
  const [, first, p, second] = mix.match(/color-mix\(in oklab, (#\w{6}) (\d+)%, (#\w{6})\)/)!;
  const a = toOklab(first);
  const b = toOklab(second);
  const w = Number(p) / 100;
  return fromOklab(a.map((v, i) => v * w + b[i] * (1 - w)));
}

const luminance = (rgb: number[]) => {
  const [r, g, b] = rgb.map(linear);
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
};

const contrast = (x: number[], y: number[]) => {
  const [hi, lo] = [luminance(x), luminance(y)].sort((p, q) => q - p);
  return (hi + 0.05) / (lo + 0.05);
};

describe("heatColor", () => {
  it("runs from the green bin through the yellow bin to a lighter red", () => {
    expect(heatColor(0)).toBe(`color-mix(in oklab, ${HEAT_BINS[2].background} 0%, ${HEAT_BINS[0].background})`);
    expect(heatColor(0.5)).toBe(`color-mix(in oklab, ${HEAT_BINS[2].background} 100%, ${HEAT_BINS[0].background})`);
    expect(heatColor(1)).toBe(`color-mix(in oklab, #e85a3a 100%, ${HEAT_BINS[2].background})`);
  });

  it("clamps t to 0..1", () => {
    expect(heatColor(-1)).toBe(heatColor(0));
    expect(heatColor(2)).toBe(heatColor(1));
  });

  it("keeps HEAT_TEXT at 4.5:1 or more over the whole scale", () => {
    for (let i = 0; i <= 100; i++) {
      expect(contrast(hex(HEAT_TEXT), resolve(heatColor(i / 100)))).toBeGreaterThanOrEqual(4.5);
    }
  });
});
