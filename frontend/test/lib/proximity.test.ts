import { describe, expect, it } from "vitest";
import { MARGIN, narrowFrame, nearestPoint, packPoints, unpackPoints } from "~/lib/proximity";

describe("packPoints / unpackPoints", () => {
  const points = [
    { deputado: { id: 1, nome: "Ana", partido: "PT", uf: "SP" }, x: 0.12, y: -0.03, votacoes: 820, grupos: [0, 2] },
    { deputado: { id: 2, nome: null, partido: null, uf: null }, x: -0.4, y: 0.1, votacoes: 35, grupos: [1, 1] },
  ];

  it("one array per field, in the points' order", () => {
    expect(packPoints(points)).toEqual({
      id: [1, 2],
      nome: ["Ana", null],
      partido: ["PT", null],
      uf: ["SP", null],
      x: [0.12, -0.4],
      y: [-0.03, 0.1],
      votacoes: [820, 35],
      grupos: [
        [0, 1],
        [2, 1],
      ],
    });
  });

  it("unpacking gives back the same points", () => {
    expect(unpackPoints(packPoints(points))).toEqual(points);
    expect(unpackPoints(packPoints([]))).toEqual([]);
  });
});

describe("narrowFrame", () => {
  it("wider data (axis 1 longer): axis 1 runs vertically and the height keeps the same scale", () => {
    const frame = narrowFrame(1.2, 0.8);
    expect(frame.transposed).toBe(true);
    expect(frame.width).toBe(400);
    const usable = 400 - MARGIN.left - MARGIN.right;
    expect(frame.height).toBe(Math.round(MARGIN.top + MARGIN.bottom + (1.2 / 0.8) * usable));
  });

  it("taller data: keeps axis 1 horizontal", () => {
    expect(narrowFrame(0.6, 0.8).transposed).toBe(false);
  });

  it("very elongated data: the height stops at one and a half times the width", () => {
    expect(narrowFrame(2, 0.2).height).toBe(600);
  });

  it("nearly square data: never squatter than 3:4", () => {
    expect(narrowFrame(0.2, 0.2).height).toBeGreaterThanOrEqual(300);
  });
});

describe("nearestPoint", () => {
  const points = [
    { px: 10, py: 10 },
    { px: 20, py: 10 },
    { px: 100, py: 100 },
  ];

  it("the closest point within reach", () => {
    expect(nearestPoint(points, 17, 12, 30)).toBe(1);
    expect(nearestPoint(points, 90, 95, 30)).toBe(2);
  });

  it("-1 when nothing is within reach", () => {
    expect(nearestPoint(points, 60, 60, 30)).toBe(-1);
    expect(nearestPoint([], 0, 0, 30)).toBe(-1);
  });

  it("skips the points that are not accepted (hidden groups)", () => {
    expect(nearestPoint(points, 17, 12, 30, (i) => i !== 1)).toBe(0);
  });
});
