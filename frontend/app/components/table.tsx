/**
 * Tables and listings: sortable table with responsive columns, pagination, CSV export and the listing section that
 * combines them.
 *
 * @module ~/components/table
 * @layer presentation
 */
import type { ReactNode } from "react";
import { Link, useLocation, useSearchParams } from "react-router";
import { downloadCsv, generateCsv } from "~/lib/csv";
import { number } from "~/lib/format";
import type { Page } from "~/types/common";
import { withParameters } from "~/lib/url";
import { Empty } from "./states";
import { Menu } from "./controls";
import { IconDownload, IconChevron, IconCopy, IconSort } from "./icons";
import { copyAddress, Section } from "./ui";

/**
 * Column of a table: header, cell renderer, sort key, alignment, CSV export and responsive visibility.
 *
 * @typeParam T - Row type.
 */
export type Column<T> = {
  title: string;
  cell: (item: T) => ReactNode;
  /** Value of `ordenarPor` in the API; without it, the column is not sortable. */
  sortKey?: string;
  align?: "right";
  /** Extra classes for the cell and the header (e.g. to hide on medium screens). */
  className?: string;
  /** On mobile, the main column becomes the card's title. */
  principal?: boolean;
  /** Value in the CSV; without it, the column is left out of the export. */
  csv?: (item: T) => string | number | boolean | null | undefined;
  /** Column that only exists in the CSV (e.g. CNPJ separate from the name). */
  csvOnly?: boolean;
};

type Sorting = { field: string | null; order: "asc" | "desc" };

type TableProps<T> = {
  items: readonly T[];
  columns: readonly Column<T>[];
  rowKey: (item: T, index: number) => string | number;
  sorting?: Sorting;
  caption?: string;
  /** Rows with a neutral highlight background (e.g. an expense entry above the category baseline). */
  highlight?: (item: T) => boolean;
};

/**
 * Data table: sortable headers (the state lives in the URL) and, on small screens, a list of
 * cards with the same information.
 */
export function Table<T>({ items, columns, rowKey: key, sorting, caption: legend, highlight }: TableProps<T>) {
  const visibleItems = columns.filter((c) => !c.csvOnly);
  const principal = visibleItems.find((c) => c.principal) ?? visibleItems[0];
  const others = visibleItems.filter((c) => c !== principal);

  return (
    <>
      <div className="hidden overflow-x-auto md:block" tabIndex={0} role="region" aria-label="Tabela com rolagem lateral">
        <table className="w-full text-sm font-stretch-semi-condensed">
          {legend && <caption className="sr-only">{legend}</caption>}
          <thead>
            <tr className="border-b border-slate-200 text-left dark:border-slate-700">
              {visibleItems.map((c) => (
                <th
                  key={c.title}
                  scope="col"
                  aria-sort={ariaSort(c, sorting)}
                  className={`px-3 py-2 font-medium text-slate-600 dark:text-slate-400 ${
                    c.align === "right" ? "text-right" : ""
                  } ${c.className ?? ""}`}
                >
                  {c.sortKey && sorting ? <SortLink column={c} sorting={sorting} /> : c.title}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {items.map((item, i) => (
              <tr
                key={key(item, i)}
                className={`border-b border-slate-200 last:border-0 dark:border-slate-700 ${
                  highlight?.(item) ? "bg-amber-50/70 dark:bg-amber-950/25" : ""
                }`}
              >
                {visibleItems.map((c) => (
                  <td key={c.title} className={`px-3 py-2.5 align-top ${c.align === "right" ? "text-right tabular-nums" : ""} ${c.className ?? ""}`}>
                    {c.cell(item)}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <ul className="space-y-2 md:hidden" aria-label={legend}>
        {items.map((item, i) => (
          <li
            key={key(item, i)}
            className={`rounded-lg border border-slate-200 p-3 text-sm dark:border-slate-700 ${
              highlight?.(item) ? "bg-amber-50/70 dark:bg-amber-950/25" : ""
            }`}
          >
            <div className="mb-1.5 font-medium">{principal.cell(item)}</div>
            <dl className="grid grid-cols-[auto_1fr] gap-x-3 gap-y-0.5">
              {others.map((c) => (
                <div key={c.title} className="contents">
                  <dt className="muted">{c.title}</dt>
                  <dd className="text-right tabular-nums">{c.cell(item)}</dd>
                </div>
              ))}
            </dl>
          </li>
        ))}
      </ul>
    </>
  );
}

function ariaSort<T>(c: Column<T>, o?: Sorting): "ascending" | "descending" | undefined {
  if (!o || !c.sortKey || o.field !== c.sortKey) return undefined;
  return o.order === "asc" ? "ascending" : "descending";
}

interface SortLinkProps<T> {
  column: Column<T>;
  sorting: Sorting;
}

function SortLink<T>({ column, sorting }: SortLinkProps<T>) {
  const [search] = useSearchParams();
  const { pathname } = useLocation();
  const active = sorting.field === column.sortKey;
  // First click: metrics from largest to smallest; text in alphabetical order.
  const first = column.align === "right" ? "desc" : "asc";
  const nextOne = active ? (sorting.order === "asc" ? "desc" : "asc") : first;

  return (
    <Link
      to={pathname + withParameters(search, { ordenarPor: column.sortKey, ordem: nextOne })}
      preventScrollReset
      className={`inline-flex items-center gap-1 hover:text-slate-900 dark:hover:text-slate-100 ${
        active ? "text-slate-900 dark:text-slate-100" : ""
      }`}
    >
      {column.title}
      <IconSort sortDirection={active ? sorting.order : null} className={`size-3.5 ${active ? "" : "opacity-40"}`} />
      <span className="sr-only">(ordenar)</span>
    </Link>
  );
}

interface PaginationProps {
  page: Pick<Page<unknown>, "pagina" | "itensPorPagina" | "total" | "totalPaginas">;
}

/** "1–20 de 575" and page links. At most 50 items per page (API limit). */
export function Pagination({ page }: PaginationProps) {
  const [search] = useSearchParams();
  const { pathname } = useLocation();
  if (page.total === 0) return null;

  const current = page.pagina;
  const start = (current - 1) * page.itensPorPagina + 1;
  const end = Math.min(current * page.itensPorPagina, page.total);
  const href = (p: number) => pathname + withParameters(search, { pagina: p === 1 ? null : p });

  const pages = new Set([1, current - 1, current, current + 1, page.totalPaginas]);
  const items = [...pages].filter((p) => p >= 1 && p <= page.totalPaginas).sort((a, b) => a - b);

  return (
    <nav aria-label="Paginação" className="mt-4 flex flex-wrap items-center justify-between gap-3 text-sm">
      <p className="muted tabular-nums">
        {number(start)}–{number(end)} de {number(page.total)}
      </p>
      {page.totalPaginas > 1 && (
        <ul className="flex items-center gap-1">
          <li>
            {current > 1 ? (
              <Link to={href(current - 1)} className="btn" rel="prev">
                <IconChevron side="left" /> Anterior
              </Link>
            ) : (
              <span className="btn opacity-40" aria-disabled="true">
                <IconChevron side="left" /> Anterior
              </span>
            )}
          </li>
          {items.map((p, i) => (
            <li key={p} className="hidden items-center gap-1 sm:flex">
              {i > 0 && p - items[i - 1] > 1 && <span className="muted px-1">…</span>}
              <Link
                to={href(p)}
                aria-current={p === current ? "page" : undefined}
                className={`min-w-9 rounded-lg px-2 py-1.5 text-center tabular-nums ${
                  p === current
                    ? "bg-accent-700 font-semibold text-white dark:bg-accent-400 dark:text-slate-950"
                    : "hover:bg-slate-100 dark:hover:bg-slate-800"
                }`}
              >
                {number(p)}
              </Link>
            </li>
          ))}
          <li>
            {current < page.totalPaginas ? (
              <Link to={href(current + 1)} className="btn" rel="next">
                Próxima <IconChevron side="right" />
              </Link>
            ) : (
              <span className="btn opacity-40" aria-disabled="true">
                Próxima <IconChevron side="right" />
              </span>
            )}
          </li>
        </ul>
      )}
    </nav>
  );
}

interface ExportCsvProps<T> {
  items: readonly T[];
  columns: readonly Column<T>[];
  file: string;
  text?: string;
}

/** Exports the loaded rows (the current page) to CSV. */
export function ExportCsv<T>({ items, columns, file, text = "Exportar CSV" }: ExportCsvProps<T>) {
  const exportable = columns.filter((c) => c.csv);

  return (
    <button
      type="button"
      className="btn"
      disabled={items.length === 0}
      title="Exporta as linhas desta página"
      onClick={() =>
        downloadCsv(
          file,
          generateCsv(
            items,
            exportable.map((c) => ({ title: c.title, value: c.csv! })),
          ),
        )
      }
    >
      <IconDownload /> {text}
    </button>
  );
}

interface ListingActionsProps<T> {
  items: readonly T[];
  columns: readonly Column<T>[];
  file: string;
}

/** Actions for a listing: export the page as CSV and copy the search link. */
export function ListingActions<T>({ items, columns, file }: ListingActionsProps<T>) {
  const exportable = columns.filter((c) => c.csv);

  return (
    <Menu
      items={[
        {
          text: "Exportar esta página (CSV)",
          icon: IconDownload,
          disabled: items.length === 0,
          onSelect: () => {
            downloadCsv(
              file,
              generateCsv(
                items,
                exportable.map((c) => ({ title: c.title, value: c.csv! })),
              ),
            );
            return "CSV baixado";
          },
        },
        {
          text: "Copiar link desta pesquisa",
          icon: IconCopy,
          onSelect: async () => ((await copyAddress()) ? "Link copiado" : undefined),
        },
      ]}
    />
  );
}

interface CountProps {
  total: number;
  singular: string;
  plural: string;
}

/** Result count above the table. */
export function Count({ total, singular, plural }: CountProps) {
  return (
    <span className="block text-sm font-medium tabular-nums" role="status">
      {number(total)} {total === 1 ? singular : plural}
    </span>
  );
}

type PaginatedTableProps<T> = Omit<TableProps<T>, "items"> & {
  page: Page<T>;
  /** Empty-state text; the default suggests removing filters. */
  empty?: { title?: string; suggestion?: ReactNode };
};

/** One API page: the table (or the empty state) followed by the pagination. */
export function PaginatedTable<T>({ page, empty, ...table }: PaginatedTableProps<T>) {
  return (
    <>
      {page.itens.length === 0 ? <Empty {...empty} /> : <Table items={page.itens} {...table} />}
      <Pagination page={page} />
    </>
  );
}

interface ListingSectionProps<T> extends PaginatedTableProps<T> {
  title?: ReactNode;
  description?: ReactNode;
  count: [singular: string, plural: string];
  /** CSV file name; with it, the section gets the "Mais" menu (export and copy link). */
  csv?: string;
  actions?: ReactNode;
  above?: ReactNode;
  children?: ReactNode;
}

/**
 * Listing section: count, CSV export, paginated table, optional content above it (filters, tips)
 * and a footer (children).
 * Without `title`, the count is the section title; with it, the count comes right above the table.
 */
export function ListingSection<T>({
  title,
  description,
  count: [singular, plural],
  csv,
  actions,
  above,
  children,
  ...table
}: ListingSectionProps<T>) {
  const count = <Count total={table.page.total} singular={singular} plural={plural} />;

  return (
    <Section
      title={title ?? count}
      description={description}
      actions={
        (csv || actions) && (
          <>
            {actions}
            {csv && <ListingActions items={table.page.itens} columns={table.columns} file={csv} />}
          </>
        )
      }
    >
      {above}
      {title && <div className="mb-2">{count}</div>}
      <PaginatedTable {...table} />
      {children}
    </Section>
  );
}
