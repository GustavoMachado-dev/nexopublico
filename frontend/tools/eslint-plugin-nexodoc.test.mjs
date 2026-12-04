/**
 * Tests of the NexoDoc rules, with ESLint's RuleTester running inside Vitest.
 *
 * @module tools/eslint-plugin-nexodoc.test
 */
import path from "node:path";
import process from "node:process";
import { RuleTester } from "eslint";
import tseslint from "typescript-eslint";
import { describe, expect, it } from "vitest";
import plugin, { parseDoc, routesByModule } from "./eslint-plugin-nexodoc.mjs";

RuleTester.describe = describe;
RuleTester.it = it;
RuleTester.itOnly = it.only;

const tester = new RuleTester({
  languageOptions: { parser: tseslint.parser, parserOptions: { ecmaFeatures: { jsx: true } } },
});

const file = (relative) => path.join(process.cwd(), relative);

const MODULE = "/**\n * Parties.\n *\n * @module ~/server/parties.server\n * @layer application\n */\n";

describe("parseDoc", () => {
  it("separates the description from the tags, keeping multi-line tag text", () => {
    const doc = parseDoc("*\n * Lists parties.\n *\n * @param term - Legislative term,\n *   or the current one.\n * @returns The parties.\n ");
    expect(doc.description).toBe("Lists parties.");
    expect(doc.tags).toEqual([
      { name: "param", text: "term - Legislative term,\n  or the current one." },
      { name: "returns", text: "The parties." },
    ]);
  });
});

describe("routesByModule", () => {
  it("reads nested routes from app/routes.ts without running it", () => {
    const routes = routesByModule(process.cwd());
    expect(routes.get("app/routes/parties.tsx")).toEqual(["/partidos"]);
    expect(routes.get("app/routes/deputy/voting.tsx")).toEqual(["/deputados/:id/votacoes"]);
    expect(routes.get("app/routes/home.tsx")).toEqual(["/"]);
  });
});

tester.run("comment-style", plugin.rules["comment-style"], {
  valid: [
    "// Explains the next line.\nconst a = 1;",
    "/** Documents the constant. */\nexport const a = 1;",
    "// eslint-disable-next-line no-console\nconsole.log(1);",
    "const x = (\n  <div>\n    {/* Explains the span. */}\n    <span />\n  </div>\n);",
  ],
  invalid: [
    {
      code: "function f() {\n  run(); // after the call\n}",
      output: "function f() {\n  // after the call\n  run();\n}",
      errors: [{ messageId: "trailing" }],
    },
    {
      code: "interface P {\n  size: number; // in pixels\n}",
      output: "interface P {\n  /** in pixels */\n  size: number;\n}",
      errors: [{ messageId: "trailing" }],
    },
    {
      code: "const MAX = 3; // retries",
      output: "/** retries */\nconst MAX = 3;",
      errors: [{ messageId: "trailing" }],
    },
    {
      code: "/*\n * Why the loop is bounded.\n */\nfor (;;) {}",
      output: "// Why the loop is bounded.\nfor (;;) {}",
      errors: [{ messageId: "block" }],
    },
    {
      code: "/*\n * Documents the function.\n */\nfunction g() {}",
      output: "/**\n * Documents the function.\n */\nfunction g() {}",
      errors: [{ messageId: "block" }],
    },
    {
      code: "call(/* no */ 1);",
      output: null,
      errors: [{ messageId: "block" }],
    },
    {
      code: "const x = <div>{/* crowded */}<span /></div>;",
      output: null,
      errors: [{ messageId: "jsx" }],
    },
  ],
});

tester.run("doc-placement", plugin.rules["doc-placement"], {
  valid: ["/** Documents f. */\nfunction f() {}", "class A {\n  /** Size. */\n  size = 1;\n}"],
  invalid: [
    { code: "/** Detached. */\n\nfunction f() {}", output: "/** Detached. */\nfunction f() {}", errors: [{ messageId: "detached" }] },
    { code: "/** One. */\n/** Two. */\nfunction f() {}", output: null, errors: [{ messageId: "stacked" }] },
    {
      code: "function f() {\n  /** A step. */\n  run();\n}",
      output: "function f() {\n  // A step.\n  run();\n}",
      errors: [{ messageId: "notDeclaration" }],
    },
  ],
});

tester.run("module-doc", plugin.rules["module-doc"], {
  valid: [
    { filename: file("app/server/parties.server.ts"), code: `${MODULE}export {};` },
    {
      filename: file("app/routes/parties.tsx"),
      code: "/**\n * Parties page.\n *\n * @module ~/routes/parties\n * @layer presentation\n * @route /partidos\n */\nexport {};",
    },
    { filename: file("app/server/x.test.ts"), code: "export {};" },
  ],
  invalid: [
    { filename: file("app/server/parties.server.ts"), code: "export {};", errors: [{ messageId: "missing" }] },
    {
      filename: file("app/server/parties.server.ts"),
      code: "/**\n * Parties.\n *\n * @module ~/server/old\n * @layer application\n */\nexport {};",
      output: `${MODULE}export {};`,
      errors: [{ messageId: "module" }],
    },
    {
      filename: file("app/server/parties.server.ts"),
      code: "/**\n * Parties.\n *\n * @module ~/server/parties.server\n * @layer ui\n */\nexport {};",
      errors: [{ messageId: "layer" }],
    },
    {
      filename: file("app/routes/parties.tsx"),
      code: "/**\n * Parties page.\n *\n * @module ~/routes/parties\n * @layer presentation\n * @route /partido\n */\nexport {};",
      errors: [{ messageId: "wrongRoute" }],
    },
  ],
});

tester.run("require-doc", plugin.rules["require-doc"], {
  valid: [
    { filename: file("app/lib/x.ts"), code: `${MODULE}\n/** Adds. */\nexport function add() {}` },
    { filename: file("app/routes/parties.tsx"), code: "export async function loader() {}\nexport default function Page() {}" },
  ],
  invalid: [
    { filename: file("app/lib/x.ts"), code: `${MODULE}\nexport function add() {}`, errors: [{ messageId: "missing" }] },
    { filename: file("app/routes/parties.tsx"), code: "export const columns = [];", errors: [{ messageId: "missing" }] },
  ],
});

tester.run("valid-tags", plugin.rules["valid-tags"], {
  valid: [
    "/**\n * Lists.\n *\n * @param term - The term.\n * @returns The list.\n * @endpoint GET /api/partidos\n */\nfunction list(term) {}",
    "/**\n * Component.\n *\n * @param size - From the props.\n */\nfunction C({ size }) {}",
  ],
  invalid: [
    { code: "/**\n * X.\n *\n * @return y\n */\nfunction f() {}", errors: [{ messageId: "unknown" }] },
    { code: "/**\n * X.\n *\n * @returns y\n * @param a - b\n */\nfunction f(a) {}", errors: [{ messageId: "order" }] },
    {
      code: "/**\n * X.\n *\n * @param a  The a.\n */\nfunction f(a) {}",
      output: "/**\n * X.\n *\n * @param a - The a.\n */\nfunction f(a) {}",
      errors: [{ messageId: "hyphen" }],
    },
    { code: "/**\n * X.\n *\n * @param gone - Stale.\n */\nfunction f(a) {}", errors: [{ messageId: "unknownParam" }] },
    { code: "/**\n * X.\n *\n * @layer core\n */\nfunction f() {}", errors: [{ messageId: "moduleOnly" }] },
    { code: "/**\n * X.\n *\n * @endpoint /api/x\n */\nfunction f() {}", errors: [{ messageId: "endpoint" }] },
  ],
});

tester.run("endpoint-tag", plugin.rules["endpoint-tag"], {
  valid: [
    {
      filename: file("app/server/x.server.ts"),
      code: "/**\n * Deputy.\n *\n * @endpoint GET /api/deputados/{id}\n */\nexport function fetchDeputy(caller, id) {\n  return backend.get(caller, `/api/deputados/${id}`);\n}",
    },
    { filename: file("app/routes/x.tsx"), code: "export function loader() {\n  return backend.get(null, '/api/x');\n}" },
  ],
  invalid: [
    {
      filename: file("app/server/x.server.ts"),
      code: "/** Parties. */\nexport function listParties(caller) {\n  return backend.get(caller, '/api/partidos');\n}",
      errors: [{ messageId: "missing" }],
    },
    {
      filename: file("app/server/x.server.ts"),
      code: "/**\n * Parties.\n *\n * @endpoint GET /api/partido\n */\nexport const listParties = (caller) => backend.get(caller, '/api/partidos');",
      errors: [{ messageId: "stale" }],
    },
  ],
});
