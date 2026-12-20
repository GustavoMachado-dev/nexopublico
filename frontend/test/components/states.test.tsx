import { describe, expect, it } from "vitest";
import { errorTitle, parameterLabel } from "~/components/states";

describe("parameterLabel", () => {
  it("names a rejected parameter as the filter form labels it", () => {
    expect(parameterLabel("dataInicio")).toBe("Data inicial");
    expect(parameterLabel("uf")).toBe("UF");
  });

  it("keeps an unknown parameter as it came", () => {
    expect(parameterLabel("outro")).toBe("outro");
  });
});

describe("errorTitle", () => {
  it("adds the status to the error's title", () => {
    expect(errorTitle({ title: "Não encontrado", status: 404 })).toBe("Não encontrado (erro 404)");
  });
});
