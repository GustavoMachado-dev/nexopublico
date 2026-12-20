import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { CodeField, PasswordField, verificationCode } from "~/components/account";

describe("verificationCode", () => {
  it("removes the spaces of a pasted code", () => {
    expect(verificationCode(" 123 456 ")).toBe("123456");
    expect(verificationCode("123456")).toBe("123456");
  });
});

describe("account fields", () => {
  it("gives two fields with the same name different ids", () => {
    const html = renderToStaticMarkup(
      <>
        <PasswordField label="Senha atual" />
        <PasswordField label="Senha atual" />
      </>,
    );
    const ids = [...html.matchAll(/<input id="([^"]+)"/g)].map((m) => m[1]);
    expect(ids).toHaveLength(2);
    expect(new Set(ids).size).toBe(2);
  });

  it("states the minimum length below a new password, but not below its confirmation", () => {
    expect(renderToStaticMarkup(<PasswordField newOne />)).toContain("Mínimo de 10 caracteres.");
    expect(renderToStaticMarkup(<PasswordField name="senha2" newOne />)).not.toContain("Mínimo");
  });

  it("accepts the code with a space in the middle and keeps the typed value", () => {
    const html = renderToStaticMarkup(<CodeField value="123 456" />);
    const pattern = new RegExp(`^(?:${/pattern="([^"]+)"/.exec(html)?.[1]})$`, "v");
    expect(pattern.test("123 456")).toBe(true);
    expect(pattern.test("123456")).toBe(true);
    expect(pattern.test("12345")).toBe(false);
    expect(html).toContain('value="123 456"');
    expect(html).not.toContain("maxlength");
    expect(html).toContain("10 minutos");
  });
});
