/**
 * NexoDoc: the project's standard for code comments, as ESLint rules (local plugin, no dependency).
 *
 * Two comment forms exist. A doc comment documents the declaration on the line right below it, and every module
 * opens with one. A line comment explains the statement on the line right below it. Nothing else: no comment at the
 * end of a code line and no block comment. In JSX, which has no line comments, a block comment standing alone on
 * its line plays the line comment's role.
 *
 * Doc comments follow TSDoc, plus semantic tags that the rules check against the code instead of trusting them:
 * the module path, the architectural layer, the URL a route serves and the backend endpoint a function calls.
 * Complete reference: docs/padrao-documentacao.md.
 *
 * @module tools/eslint-plugin-nexodoc
 */
import { readFileSync } from "node:fs";
import { createRequire } from "node:module";
import path from "node:path";

const require = createRequire(import.meta.url);

/** Allowed tags, in the order they must appear in a doc comment. */
export const TAG_ORDER = [
  "remarks",
  "typeParam",
  "param",
  "returns",
  "throws",
  "endpoint",
  "env",
  "concurrency",
  "sideEffects",
  "privacy",
  "defaultValue",
  "example",
  "see",
  "deprecated",
  "privateRemarks",
  "module",
  "layer",
  "route",
];

/** Tags that only the module doc (the first comment of the file) may carry. */
const MODULE_TAGS = new Set(["module", "layer", "route"]);

/** Layers each folder may declare in `@layer`; the first match wins. */
const LAYERS_BY_PATH = [
  [/^app\/core\//, ["core"]],
  [/^app\/infra\//, ["infra"]],
  [/^app\/server\//, ["application"]],
  [/^app\/types\//, ["contract"]],
  [/^app\/(routes|resources|redirects|components)\//, ["presentation"]],
  [/^app\/(root|routes)\.tsx?$/, ["presentation"]],
  [/^app\/lib\//, ["shared", "application", "infra", "presentation"]],
];

/** Modules React Router loads by URL: their exports follow the framework's conventions. */
const ROUTE_MODULE = /^app\/(routes|resources|redirects)\//;

/** Route-module exports documented by the module doc (`@route`) instead of one doc comment each. */
const ROUTE_CONVENTIONS = new Set([
  "loader",
  "action",
  "clientLoader",
  "clientAction",
  "meta",
  "links",
  "headers",
  "handle",
  "middleware",
  "shouldRevalidate",
  "ErrorBoundary",
  "HydrateFallback",
  "Layout",
]);

/** Nodes a doc comment may document. */
const DOCUMENTABLE = new Set([
  "ExportNamedDeclaration",
  "ExportDefaultDeclaration",
  "FunctionDeclaration",
  "VariableDeclaration",
  "ClassDeclaration",
  "TSInterfaceDeclaration",
  "TSTypeAliasDeclaration",
  "TSEnumDeclaration",
  "TSModuleDeclaration",
  "TSDeclareFunction",
  "PropertyDefinition",
  "MethodDefinition",
  "TSPropertySignature",
  "TSMethodSignature",
  "TSIndexSignature",
  "TSEnumMember",
  "Property",
  "TSAbstractMethodDefinition",
  "TSAbstractPropertyDefinition",
]);

/** Members whose end-of-line comment becomes a doc comment (it describes the member, not a step). */
const MEMBERS = new Set(["PropertyDefinition", "TSPropertySignature", "TSEnumMember", "TSIndexSignature", "Property"]);

/** Backend gateway calls: a function making one must document its `@endpoint`. */
const BACKEND_CALL = /\bbackend\.(get|getOrAwait|getShared|internal\.(get|post|notify)|admin\.(get|send))\s*[<(]/;

// ---------------------------------------------------------------- doc comment parsing

/**
 * Splits a doc comment into its description and tags.
 *
 * @param value - The comment's value, as ESLint gives it (text between the delimiters, starting with "*").
 * @returns The description (text before the first tag) and the tags with their text.
 */
export function parseDoc(value) {
  const lines = value
    .slice(1)
    .split("\n")
    .map((line, i) => (i === 0 ? line.trim() : line.replace(/^\s*\* ?/, "").replace(/\s+$/, "")));
  const description = [];
  const tags = [];
  let current = null;
  for (const line of lines) {
    const tag = /^@(\w+)\b ?(.*)$/.exec(line.trim());
    if (tag && !line.startsWith("  ")) {
      current = { name: tag[1], text: tag[2] };
      tags.push(current);
    } else if (current) current.text += `\n${line}`;
    else description.push(line);
  }
  return { description: description.join("\n").trim(), tags: tags.map((t) => ({ ...t, text: t.text.trim() })) };
}

const isDoc = (comment) => comment.type === "Block" && comment.value.startsWith("*") && !comment.value.startsWith("**");

/** eslint and TypeScript directives keep their own syntax. */
const isDirective = (comment) => /^\s*(eslint[\s-]|global\s|@ts-|prettier-ignore)/.test(comment.value);

/** Path of the linted file relative to the project root, with forward slashes. */
function relativePath(context) {
  return path.relative(context.cwd, context.filename).split(path.sep).join("/");
}

/** The outermost node that starts at the given token. */
function nodeStartingAt(sourceCode, token) {
  let node = sourceCode.getNodeByRangeIndex(token.range[0]);
  while (node?.parent && node.parent.range[0] === token.range[0] && node.parent.type !== "Program") node = node.parent;
  return node;
}

/** The first token after the comment, skipping directives (a doc may sit above an eslint directive). */
function nextCodeToken(sourceCode, comment) {
  let next = sourceCode.getTokenAfter(comment, { includeComments: true });
  while (next && (next.type === "Line" || next.type === "Block") && isDirective(next)) {
    next = sourceCode.getTokenAfter(next, { includeComments: true });
  }
  return next;
}

/** The doc comment documenting a node: the last comment before it, on the line right above (never the module doc). */
export function docCommentOf(sourceCode, node) {
  const comments = sourceCode.getCommentsBefore(node).filter((c) => !isDirective(c));
  const last = comments.at(-1);
  if (!last || !isDoc(last) || last === moduleDocOf(sourceCode)) return null;
  return last.loc.end.line >= node.loc.start.line - 1 - countDirectivesBetween(sourceCode, last, node) ? last : null;
}

function countDirectivesBetween(sourceCode, comment, node) {
  return sourceCode.getCommentsBefore(node).filter((c) => c.range[0] > comment.range[0] && isDirective(c)).length;
}

/** The module doc: the first comment, before any code, as a doc comment with `@module`. */
function moduleDocOf(sourceCode) {
  const first = sourceCode.getAllComments().find((c) => c.type !== "Shebang");
  const firstToken = sourceCode.ast.tokens[0];
  if (!first || !isDoc(first) || (firstToken && first.range[0] > firstToken.range[0])) return null;
  return /@module\b/.test(first.value) ? first : null;
}

/** Whitespace between JSX tags is a token of its own; layout checks look past it. */
const notJsxWhitespace = (token) => !(token.type === "JSXText" && !token.value.trim());

/** Import specifier of a module under app/: app/server/parties.server.ts → ~/server/parties.server. */
export function expectedModuleName(relative) {
  return relative.startsWith("app/") ? `~/${relative.slice(4).replace(/\.(tsx?|mjs|js)$/, "")}` : relative.replace(/\.(tsx?|mjs|js)$/, "");
}

// ---------------------------------------------------------------- routes.ts

const routeCache = new Map();

/**
 * URLs served by each route module, read from app/routes.ts with the TypeScript parser (never executed).
 *
 * @param root - Project root.
 * @returns Map from module path (app/routes/x.tsx) to the URL patterns it serves.
 */
export function routesByModule(root) {
  if (routeCache.has(root)) return routeCache.get(root);
  const ts = require(require.resolve("typescript", { paths: [root] }));
  const file = path.join(root, "app/routes.ts");
  const map = new Map();
  let source;
  try {
    source = ts.createSourceFile(file, readFileSync(file, "utf8"), ts.ScriptTarget.Latest, true);
  } catch {
    routeCache.set(root, map);
    return map;
  }
  const join = (base, part) => [base, part].filter(Boolean).join("/");
  const add = (module, url) => map.set(`app/${module}`, [...(map.get(`app/${module}`) ?? []), `/${url}`]);
  const visit = (node, base) => {
    if (ts.isArrayLiteralExpression(node)) return node.elements.forEach((e) => visit(e, base));
    if (ts.isSatisfiesExpression(node) || ts.isAsExpression(node) || ts.isParenthesizedExpression(node)) return visit(node.expression, base);
    if (!ts.isCallExpression(node) || !ts.isIdentifier(node.expression)) return;
    const [first, second, third] = node.arguments;
    const text = (n) => (n && ts.isStringLiteralLike(n) ? n.text : undefined);
    switch (node.expression.text) {
      case "index":
        return add(text(first), base);
      case "route": {
        const url = join(base, text(first));
        add(text(second), url);
        return third && visit(third, url);
      }
      case "layout":
        add(text(first), base);
        return second && visit(second, base);
      case "prefix":
        return second && visit(second, join(base, text(first)));
    }
  };
  ts.forEachChild(source, (node) => ts.isExportAssignment(node) && visit(node.expression, ""));
  routeCache.set(root, map);
  return map;
}

// ---------------------------------------------------------------- rules

/** Line comments above the code and doc comments above a declaration; nothing at the end of a line, no block comments. */
const commentStyle = {
  meta: {
    type: "layout",
    fixable: "code",
    schema: [],
    docs: { description: "Comments stand on their own line above what they explain; block comments only as doc comments." },
    messages: {
      trailing: "Comment on a code line: move it to its own line, right above the code it explains.",
      block: "Block comment: use `//` lines above the code, or a `/** */` doc comment right above a declaration.",
      jsx: "JSX comment must stand alone on its line, right above the element it explains.",
    },
  },
  create(context) {
    const sourceCode = context.sourceCode;
    return {
      Program() {
        for (const comment of sourceCode.getAllComments()) {
          if (comment.type === "Shebang" || isDirective(comment)) continue;
          const before = sourceCode.getTokenBefore(comment, { includeComments: true });
          const after = sourceCode.getTokenAfter(comment, { includeComments: true });
          if (isJsxComment(sourceCode, comment, before, after)) {
            const outside = sourceCode.getTokenBefore(before, { includeComments: true, filter: notJsxWhitespace });
            const following = sourceCode.getTokenAfter(after, { includeComments: true, filter: notJsxWhitespace });
            const crowded = outside?.loc.end.line === before.loc.start.line || following?.loc.start.line === after.loc.end.line;
            if (crowded) context.report({ loc: comment.loc, messageId: "jsx" });
            continue;
          }
          const codeBefore = before && before.loc.end.line === comment.loc.start.line;
          const codeAfter = after && after.loc.start.line === comment.loc.end.line && after.type !== "Line" && after.type !== "Block";
          if (comment.type === "Block" && !isDoc(comment)) {
            const alone = !codeBefore && !codeAfter;
            context.report({ loc: comment.loc, messageId: "block", fix: alone ? (fixer) => fixBlock(fixer, sourceCode, comment, after) : null });
          } else if (codeBefore || (codeAfter && comment.type === "Block")) {
            context.report({
              loc: comment.loc,
              messageId: "trailing",
              fix: (fixer) => fixInline(fixer, sourceCode, comment, codeBefore ? before : null, codeBefore ? null : after),
            });
          }
        }
      },
    };
  },
};

function isJsxComment(sourceCode, comment, before, after) {
  if (comment.type !== "Block" || before?.value !== "{" || after?.value !== "}") return false;
  const node = sourceCode.getNodeByRangeIndex(comment.range[0]);
  return node?.type === "JSXEmptyExpression" || node?.type === "JSXExpressionContainer";
}

/** A block comment alone on its lines: doc comment if a declaration follows on the next line, else `//` lines. */
function fixBlock(fixer, sourceCode, comment, after) {
  const node = after && after.loc.start.line === comment.loc.end.line + 1 ? nodeStartingAt(sourceCode, after) : null;
  if (node && DOCUMENTABLE.has(node.type)) return fixer.replaceTextRange([comment.range[0], comment.range[0] + 2], "/**");
  const indent = " ".repeat(comment.loc.start.column);
  const lines = comment.value.split("\n").map((line) => line.replace(/^\s*\*? ?/, "").replace(/\s+$/, ""));
  while (lines.length && !lines[0]) lines.shift();
  while (lines.length && !lines.at(-1)) lines.pop();
  return fixer.replaceText(comment, lines.map((line) => (line ? `// ${line}` : "//")).join(`\n${indent}`));
}

/**
 * Moves a comment that shares a line with code to its own line above that code. It becomes a doc comment when the
 * line declares something (a member, or a top-level variable): the comment describes it. Otherwise, a line comment.
 */
function fixInline(fixer, sourceCode, comment, before, after) {
  const line = comment.loc.start.line;
  const lineStart = sourceCode.getIndexFromLoc({ line, column: 0 });
  const indent = /^\s*/.exec(sourceCode.lines[line - 1])[0];
  const text = isDoc(comment) ? parseDoc(comment.value).description.replace(/\s+/g, " ") : comment.value.trim().replace(/\s+/g, " ");
  const first = sourceCode.getTokenByRangeStart(lineStart + indent.length, { includeComments: true });
  const node = first ? nodeStartingAt(sourceCode, first === comment ? after : first) : null;
  const topLevel = ["VariableDeclaration", "ExportNamedDeclaration"].includes(node?.type) && node.parent?.type === "Program";
  const asDoc = isDoc(comment) || MEMBERS.has(node?.type) || topLevel;
  const replacement = asDoc ? `${indent}/** ${text} */\n` : `${indent}// ${text}\n`;
  const removal = before ? [before.range[1], comment.range[1]] : [comment.range[0], after.range[0]];
  return [fixer.removeRange(removal), fixer.insertTextBeforeRange([lineStart, lineStart], replacement)];
}

/** A doc comment sits right above a declaration it documents; anything else is a misplaced doc. */
const docPlacement = {
  meta: {
    type: "problem",
    fixable: "code",
    schema: [],
    docs: { description: "Doc comments sit directly above the declaration they document." },
    messages: {
      detached: "Doc comment separated from its declaration by a blank line.",
      stacked: "Two doc comments in a row: merge them into one, right above the declaration.",
      notDeclaration: "Doc comment above something that is not a declaration: use a `//` comment.",
      dangling: "Doc comment documents nothing.",
    },
  },
  create(context) {
    const sourceCode = context.sourceCode;
    return {
      Program() {
        const moduleDoc = moduleDocOf(sourceCode);
        for (const comment of sourceCode.getAllComments()) {
          if (!isDoc(comment) || comment === moduleDoc) continue;
          if (sourceCode.getTokenBefore(comment, { includeComments: true })?.loc.end.line === comment.loc.start.line) continue;
          const next = nextCodeToken(sourceCode, comment);
          if (!next) {
            context.report({ loc: comment.loc, messageId: "dangling" });
          } else if (next.type === "Block" && isDoc(next)) {
            context.report({ loc: comment.loc, messageId: "stacked" });
          } else if (next.type !== "Line" && next.type !== "Block") {
            const node = nodeStartingAt(sourceCode, next);
            if (!node || !DOCUMENTABLE.has(node.type)) {
              context.report({
                loc: comment.loc,
                messageId: "notDeclaration",
                fix: (fixer) => {
                  const indent = " ".repeat(comment.loc.start.column);
                  const text = parseDoc(comment.value).description.split("\n");
                  return fixer.replaceText(comment, text.map((l) => (l ? `// ${l}` : "//")).join(`\n${indent}`));
                },
              });
            } else if (
              next.loc.start.line > comment.loc.end.line + 1 &&
              !sourceCode.getCommentsBefore(next).some((c) => c.range[0] > comment.range[0])
            ) {
              context.report({
                loc: comment.loc,
                messageId: "detached",
                fix: (fixer) => fixer.replaceTextRange([comment.range[1], next.range[0]], `\n${" ".repeat(next.loc.start.column)}`),
              });
            }
          }
        }
      },
    };
  },
};

/** Every module under app/ opens with a doc comment carrying `@module`, `@layer` and, for routes, `@route`. */
const moduleDoc = {
  meta: {
    type: "suggestion",
    fixable: "code",
    schema: [],
    docs: { description: "Modules open with a doc comment whose identity tags match the file." },
    messages: {
      missing: "Module without a module doc: open the file with /** summary … @module {{expected}} @layer … */.",
      summary: "Module doc without a summary.",
      module: "@module must be {{expected}} (the module's import path).",
      layer: "@layer must be one of: {{allowed}}.",
      route: "Route module without @route (it serves {{routes}}).",
      wrongRoute: "@route {{value}} is not served by this module (routes.ts: {{routes}}).",
    },
  },
  create(context) {
    const sourceCode = context.sourceCode;
    const relative = relativePath(context);
    return {
      Program(program) {
        if (!relative.startsWith("app/") || /\.test\.tsx?$/.test(relative)) return;
        const expected = expectedModuleName(relative);
        const comment = moduleDocOf(sourceCode);
        if (!comment) return context.report({ loc: { line: 1, column: 0 }, node: program, messageId: "missing", data: { expected } });
        const { description, tags } = parseDoc(comment.value);
        const value = (name) => tags.find((t) => t.name === name)?.text;
        if (!description) context.report({ loc: comment.loc, messageId: "summary" });
        const moduleTag = value("module");
        if (moduleTag !== expected) {
          context.report({
            loc: comment.loc,
            messageId: "module",
            data: { expected },
            fix: moduleTag
              ? (fixer) => fixer.replaceText(comment, sourceCode.getText(comment).replace(`@module ${moduleTag}`, `@module ${expected}`))
              : null,
          });
        }
        const allowed = LAYERS_BY_PATH.find(([pattern]) => pattern.test(relative))?.[1] ?? ["shared"];
        if (!allowed.includes(value("layer"))) context.report({ loc: comment.loc, messageId: "layer", data: { allowed: allowed.join(", ") } });
        const served = routesByModule(context.cwd).get(relative);
        if (ROUTE_MODULE.test(relative) && served) {
          const documented = tags.filter((t) => t.name === "route").map((t) => t.text);
          if (documented.length === 0) context.report({ loc: comment.loc, messageId: "route", data: { routes: served.join(", ") } });
          for (const route of documented.filter((r) => !served.includes(r))) {
            context.report({ loc: comment.loc, messageId: "wrongRoute", data: { value: route, routes: served.join(", ") } });
          }
        }
      },
    };
  },
};

/** Exported declarations have a doc comment with a summary (route conventions are covered by the module doc). */
const requireDoc = {
  meta: {
    type: "suggestion",
    schema: [],
    docs: { description: "Exported declarations are documented." },
    messages: { missing: "Exported `{{name}}` without a doc comment (summary on the line right above it)." },
  },
  create(context) {
    const sourceCode = context.sourceCode;
    const relative = relativePath(context);
    const routeModule = ROUTE_MODULE.test(relative) || relative === "app/root.tsx";
    const check = (node, names) => {
      const exempt = routeModule ? names.every((n) => ROUTE_CONVENTIONS.has(n) || n === "default") : relative === "app/routes.ts";
      if (exempt) return;
      const doc = docCommentOf(sourceCode, node);
      if (!doc || !parseDoc(doc.value).description) context.report({ node, messageId: "missing", data: { name: names.join(", ") } });
    };
    return {
      ExportNamedDeclaration(node) {
        const declaration = node.declaration;
        if (!declaration) return;
        const names =
          declaration.type === "VariableDeclaration" ? declaration.declarations.map((d) => d.id.name ?? "?") : [declaration.id?.name ?? "?"];
        check(node, names);
      },
      ExportDefaultDeclaration(node) {
        check(node, ["default"]);
      },
    };
  },
};

/** Tags are known, in canonical order, well formed and consistent with the documented function. */
const validTags = {
  meta: {
    type: "problem",
    fixable: "code",
    schema: [],
    docs: { description: "Doc comment tags follow the NexoDoc profile of TSDoc." },
    messages: {
      unknown: "Unknown tag @{{name}} (allowed: {{allowed}}).",
      order: "@{{name}} out of order: tags follow {{order}}.",
      moduleOnly: "@{{name}} belongs only in the module doc.",
      hyphen: "@{{name}} needs the TSDoc form `@{{name}} name - description`.",
      unknownParam: "@param {{name}} does not match any parameter.",
      endpoint: "@endpoint must be `METHOD /path` (path parameters as {name}).",
    },
  },
  create(context) {
    const sourceCode = context.sourceCode;
    return {
      Program() {
        const moduleDocComment = moduleDocOf(sourceCode);
        for (const comment of sourceCode.getAllComments()) {
          if (!isDoc(comment)) continue;
          const { tags } = parseDoc(comment.value);
          let lastIndex = -1;
          for (const tag of tags) {
            const index = TAG_ORDER.indexOf(tag.name);
            if (index < 0) {
              context.report({ loc: comment.loc, messageId: "unknown", data: { name: tag.name, allowed: TAG_ORDER.join(", ") } });
              continue;
            }
            if (index < lastIndex) context.report({ loc: comment.loc, messageId: "order", data: { name: tag.name, order: TAG_ORDER.join(" → ") } });
            lastIndex = Math.max(lastIndex, index);
            if (MODULE_TAGS.has(tag.name) && comment !== moduleDocComment)
              context.report({ loc: comment.loc, messageId: "moduleOnly", data: { name: tag.name } });
            if ((tag.name === "param" || tag.name === "typeParam") && !/^[\w$.[\]]+ - \S/.test(tag.text)) {
              context.report({
                loc: comment.loc,
                messageId: "hyphen",
                data: { name: tag.name },
                fix: /^[\w$.[\]]+\s+\S/.test(tag.text)
                  ? (fixer) =>
                      fixer.replaceText(
                        comment,
                        sourceCode.getText(comment).replace(new RegExp(`(@${tag.name}\\s+)([\\w$.[\\]]+)\\s+(?!- )`), "$1$2 - "),
                      )
                  : null,
              });
            }
            if (tag.name === "endpoint" && !/^(GET|POST|PUT|PATCH|DELETE) \/\S*$/.test(tag.text))
              context.report({ loc: comment.loc, messageId: "endpoint" });
          }
          const params = parameterNames(sourceCode, comment);
          if (!params) continue;
          for (const tag of tags.filter((t) => t.name === "param")) {
            const name = /^[\w$]+/.exec(tag.text)?.[0];
            if (name && !params.has(name)) context.report({ loc: comment.loc, messageId: "unknownParam", data: { name } });
          }
        }
      },
    };
  },
};

/** Parameter names (and destructured property names) of the function a doc comment documents; null if none. */
function parameterNames(sourceCode, comment) {
  const next = nextCodeToken(sourceCode, comment);
  if (!next || next.type === "Line" || next.type === "Block") return null;
  let node = nodeStartingAt(sourceCode, next);
  if (node?.type === "ExportNamedDeclaration" || node?.type === "ExportDefaultDeclaration") node = node.declaration;
  if (node?.type === "VariableDeclaration") node = node.declarations[0]?.init;
  if (node?.type === "MethodDefinition" || node?.type === "PropertyDefinition" || node?.type === "Property") node = node.value;
  const fn = ["FunctionDeclaration", "FunctionExpression", "ArrowFunctionExpression", "TSDeclareFunction", "TSMethodSignature"].includes(node?.type)
    ? node
    : null;
  if (!fn) return null;
  const names = new Set();
  const collect = (p) => {
    if (!p) return;
    if (p.type === "Identifier") names.add(p.name);
    else if (p.type === "AssignmentPattern") collect(p.left);
    else if (p.type === "RestElement") collect(p.argument);
    else if (p.type === "TSParameterProperty") collect(p.parameter);
    else if (p.type === "ObjectPattern") p.properties.forEach((q) => collect(q.type === "RestElement" ? q.argument : q.value));
    else if (p.type === "ArrayPattern") p.elements.forEach(collect);
  };
  (fn.params ?? []).forEach(collect);
  return names;
}

/** Functions that call the backend document each `@endpoint`, and each documented path appears in their body. */
const endpointTag = {
  meta: {
    type: "problem",
    schema: [],
    docs: { description: "Backend calls are documented with @endpoint, checked against the code." },
    messages: {
      missing: "`{{name}}` calls the backend: document it with @endpoint METHOD /path.",
      stale: "@endpoint {{endpoint}} does not appear in `{{name}}` (outdated documentation?).",
    },
  },
  create(context) {
    const sourceCode = context.sourceCode;
    const relative = relativePath(context);
    if (!/^app\/(server|lib)\//.test(relative) || /\.test\.tsx?$/.test(relative)) return {};
    const check = (statement, fn, name) => {
      const body = sourceCode.getText(fn.body);
      const doc = docCommentOf(sourceCode, statement);
      const endpoints = doc ? parseDoc(doc.value).tags.filter((t) => t.name === "endpoint") : [];
      if (BACKEND_CALL.test(body) && endpoints.length === 0) context.report({ node: statement, messageId: "missing", data: { name } });
      for (const { text } of endpoints) {
        const urlPath = text.split(" ")[1] ?? "";
        // The documented path must end where the code's path ends: /api/x must not match /api/xs nor /api/x/y.
        const pattern = urlPath.replace(/[.*+?^$()|[\]\\]/g, "\\$&").replace(/\{[^}]+\}/g, "\\$\\{[^}]+\\}");
        if (!new RegExp(`${pattern}(?![\\w/-])`).test(body)) context.report({ node: statement, messageId: "stale", data: { name, endpoint: text } });
      }
    };
    return {
      "Program > FunctionDeclaration, Program > ExportNamedDeclaration > FunctionDeclaration"(fn) {
        check(fn.parent.type === "ExportNamedDeclaration" ? fn.parent : fn, fn, fn.id?.name ?? "?");
      },
      "Program > VariableDeclaration > VariableDeclarator, Program > ExportNamedDeclaration > VariableDeclaration > VariableDeclarator"(declarator) {
        const init = declarator.init;
        if (init?.type !== "ArrowFunctionExpression" && init?.type !== "FunctionExpression") return;
        const declaration = declarator.parent;
        check(declaration.parent.type === "ExportNamedDeclaration" ? declaration.parent : declaration, init, declarator.id.name);
      },
    };
  },
};

export default {
  meta: { name: "nexodoc" },
  rules: {
    "comment-style": commentStyle,
    "doc-placement": docPlacement,
    "module-doc": moduleDoc,
    "require-doc": requireDoc,
    "valid-tags": validTags,
    "endpoint-tag": endpointTag,
  },
};
