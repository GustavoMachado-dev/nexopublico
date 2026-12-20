/**
 * Legal documents (Termos de uso, Política de privacidade): numbered clauses with sub-items (1.1, 1.2...), a table
 * of contents with anchors and the version in force. A `{ block }` item is rendered unnumbered (tables, lettered
 * item lists).
 *
 * @module ~/components/legal-document
 * @layer presentation
 */
import type { ReactNode } from "react";
import { data } from "~/lib/format";

type BlockItem = { block: ReactNode };
/** Item of a clause: numbered text, or a `{ block }` rendered unnumbered (tables, lettered lists). */
export type ClauseItem = ReactNode | BlockItem;
/** Numbered clause of a legal document, with its anchor id, title and items. */
export type Clause = { id: string; title: string; items: ClauseItem[] };

// The key is checked against the type itself (keyof), so renaming `block` breaks the build instead of the page.
const BLOCK_KEY: keyof BlockItem = "block";

const isBlock = (i: ClauseItem): i is BlockItem => typeof i === "object" && i !== null && BLOCK_KEY in i;

interface LegalDocumentProps {
  title: string;
  version: string;
  preamble: ReactNode;
  clauses: Clause[];
}

/** Legal document (Terms of use, Privacy policy): version in force, table of contents and numbered clauses. */
export function LegalDocument({ title, version, preamble, clauses }: LegalDocumentProps) {
  return (
    <article className="max-w-4xl">
      <header className="mb-6">
        <h1 className="text-2xl font-semibold tracking-tight sm:text-3xl">{title}</h1>
        <p className="muted mt-1.5 text-sm">Versão vigente a partir de {data(version)}.</p>
      </header>

      <div className="card p-3 sm:p-9">
        <div className="space-y-3 font-serif text-sm leading-relaxed text-pretty">{preamble}</div>

        <nav aria-label="Sumário" className="mt-6 border-y border-slate-200 py-4 dark:border-slate-700">
          <h2 className="label mb-2">Sumário</h2>
          <ol className="grid gap-x-6 gap-y-1 text-sm sm:grid-cols-2">
            {clauses.map((c, i) => (
              <li key={c.id}>
                <a href={`#${c.id}`} className="link">
                  {i + 1}. {c.title}
                </a>
              </li>
            ))}
          </ol>
        </nav>

        {clauses.map((c, i) => {
          let n = 0;
          return (
            <section key={c.id} id={c.id} className="mt-8 scroll-mt-24">
              <h2 className="text-base font-semibold uppercase tracking-wide">
                {i + 1}. {c.title}
              </h2>
              <div className="mt-3 space-y-3 font-serif text-sm leading-relaxed text-pretty">
                {c.items.map((item, j) =>
                  isBlock(item) ? (
                    <div key={j}>{item.block}</div>
                  ) : (
                    <p key={j} className="flex gap-3">
                      <span className="w-9 shrink-0 font-medium tabular-nums">
                        {i + 1}.{++n}.
                      </span>
                      <span className="min-w-0">{item}</span>
                    </p>
                  ),
                )}
              </div>
            </section>
          );
        })}
      </div>
    </article>
  );
}

interface SubparagraphsProps {
  items: ReactNode[];
}

/** Lettered items (a), b), c)...) within a clause. */
export function Subparagraphs({ items }: SubparagraphsProps) {
  return (
    <ol className="ml-12 space-y-1.5">
      {items.map((item, i) => (
        <li key={i} className="flex gap-2">
          <span className="w-5 shrink-0">{String.fromCharCode(97 + i)})</span>
          <span className="min-w-0">{item}</span>
        </li>
      ))}
    </ol>
  );
}

interface LegalTableProps {
  columns: string[];
  rows: ReactNode[][];
}

/** Table in a legal document (data, purposes, retention periods, processors). */
export function LegalTable({ columns, rows }: LegalTableProps) {
  return (
    // Focusable region: on a narrow screen the table scrolls sideways, also with the keyboard.
    <div className="-mx-1 overflow-x-auto px-1 sm:ml-12" role="region" tabIndex={0} aria-label={`Tabela com rolagem lateral: ${columns.join(", ")}`}>
      <table className="w-full min-w-[560px] border-collapse text-left text-sm">
        <thead>
          <tr className="border-b border-slate-300 dark:border-slate-700">
            {columns.map((c) => (
              <th key={c} scope="col" className="py-2 pr-4 align-bottom font-semibold">
                {c}
              </th>
            ))}
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-200 dark:divide-slate-700">
          {rows.map((l, i) => (
            <tr key={i} className="align-top">
              {l.map((cell, j) => (
                <td key={j} className={`py-2 pr-4 ${j > 0 ? "muted" : ""}`}>
                  {cell}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

interface LegalNoticeProps {
  children: ReactNode;
}

/** Highlighted passage required by law (e.g. LGPD, art. 9º, § 3º). */
export function LegalNotice({ children }: LegalNoticeProps) {
  return (
    <div className="rounded-lg border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-950 sm:ml-12 dark:border-amber-800 dark:bg-amber-950/40 dark:text-amber-100">
      {children}
    </div>
  );
}
