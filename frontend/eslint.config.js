/**
 * ESLint (flat config): correctness rules and the conventions Prettier cannot express — shorthand, props interfaces,
 * the dependency rule and the NexoDoc comment standard (tools/eslint-plugin-nexodoc.mjs). Layout is left to Prettier
 * (eslint-config-prettier turns off the rules that would conflict with it).
 *
 * @module eslint.config
 */
import js from "@eslint/js";
import tseslint from "typescript-eslint";
import reactHooks from "eslint-plugin-react-hooks";
import prettier from "eslint-config-prettier";
import nexodoc from "./tools/eslint-plugin-nexodoc.mjs";

export default tseslint.config(
  { ignores: ["build/", ".react-router/", "node_modules/", "public/sw.js"] },
  js.configs.recommended,
  ...tseslint.configs.recommended,
  {
    files: ["**/*.{ts,tsx}"],
    plugins: { "react-hooks": reactHooks },
    rules: {
      ...reactHooks.configs.recommended.rules,
      // By convention, discarded parameters/variables start with "_".
      "@typescript-eslint/no-unused-vars": ["error", { argsIgnorePattern: "^_", varsIgnorePattern: "^_", destructuredArrayIgnorePattern: "^_" }],
      // Names are not repeated: `{ title }`, not `{ title: title }` (destructuring and object literals). Prettier does
      // not handle this, so it is enforced here.
      "no-useless-rename": "error",
      "object-shorthand": ["error", "properties"],
      // Components (Xxx) and hooks (useXxx) declare their props in `interface XxxProps`, above the JSDoc, instead of
      // an inline type in the signature.
      "no-restricted-syntax": [
        "error",
        ...[
          "FunctionDeclaration[id.name=/^([A-Z]|use[A-Z])/]",
          "VariableDeclarator[id.name=/^([A-Z]|use[A-Z])/] > ArrowFunctionExpression",
          "VariableDeclarator[id.name=/^([A-Z]|use[A-Z])/] > FunctionExpression",
        ].flatMap((fn) =>
          [
            `${fn} > ObjectPattern > TSTypeAnnotation > TSTypeLiteral`,
            `${fn} > ObjectPattern > TSTypeAnnotation > TSIntersectionType > TSTypeLiteral`,
          ].map((selector) => ({ selector, message: "Declare the props in an `interface XxxProps` above the component instead of an inline type." })),
        ),
      ],
    },
  },
  {
    // Dependency rule (Clean Architecture): core/ holds contracts and pure primitives and depends on nothing outside it.
    files: ["app/core/**/*.ts"],
    rules: {
      "no-restricted-imports": [
        "error",
        {
          patterns: [
            {
              group: ["~/*", "!~/core", "!~/core/**", "react", "react-*", "react-router", "node:*"],
              message: "core/ is framework-free: it may import only from core/.",
            },
          ],
        },
      ],
    },
  },
  {
    // Logs go through the Logger port (infra/container.server); only its adapter writes to the console.
    files: ["app/**/*.{ts,tsx}"],
    ignores: ["app/infra/log/**", "app/**/*.test.{ts,tsx}"],
    rules: { "no-console": "error" },
  },
  {
    // Benchmark scripts run on Node 22+, with its web-standard globals (fetch, WebSocket, performance) and timers.
    files: ["tools/bench/**/*.mjs"],
    languageOptions: {
      globals: Object.fromEntries(
        ["console", "fetch", "WebSocket", "performance", "URL", "setTimeout", "clearTimeout", "setInterval", "clearInterval"].map((name) => [
          name,
          "readonly",
        ]),
      ),
    },
  },
  {
    // NexoDoc (docs/padrao-documentacao.md): `//` above the code, `/** */` above a declaration, valid tags.
    files: ["**/*.{ts,tsx,js,mjs}"],
    plugins: { nexodoc },
    rules: { "nexodoc/comment-style": "error", "nexodoc/doc-placement": "error", "nexodoc/valid-tags": "error" },
  },
  {
    // In the application, also module docs, documented exports and documented backend endpoints.
    files: ["app/**/*.{ts,tsx}"],
    ignores: ["app/**/*.test.{ts,tsx}"],
    rules: { "nexodoc/module-doc": "error", "nexodoc/require-doc": "error", "nexodoc/endpoint-tag": "error" },
  },
  prettier,
);
