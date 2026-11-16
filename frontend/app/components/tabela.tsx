import type { ReactNode } from "react";
import { Link, useLocation, useSearchParams } from "react-router";
import { downloadCsv, generateCsv } from "~/lib/csv";
import { number } from "~/lib/formato";
import type { Page } from "~/types/comum";
import { withParameters } from "~/lib/url";
import { Empty } from "./estados";
import { Menu } from "./controles";
import { IconDownload, IconChevron, IconCopy, IconSort } from "./icones";
import { copyAddress, Section } from "./ui";

export type Column<T> = {
  titulo: string;
  celula: (item: T) => ReactNode;
  /** Valor de `ordenarPor` na API; sem ele, a coluna não é ordenável. */
  ordenar?: string;
  alinhar?: "direita";
  /** Classes extras para a célula e o cabeçalho (ex.: esconder em telas médias). */
  classe?: string;
  /** No celular, a coluna principal vira o título do cartão. */
  principal?: boolean;
  /** Valor no CSV; sem ele, a coluna fica fora da exportação. */
  csv?: (item: T) => string | number | boolean | null | undefined;
  /** Coluna que só existe no CSV (ex.: CNPJ separado do nome). */
  somenteCsv?: boolean;
};

type Sorting = { campo: string | null; ordem: "asc" | "desc" };

type TableProps<T> = {
  itens: readonly T[];
  colunas: readonly Column<T>[];
  chave: (item: T, index: number) => string | number;
  ordenacao?: Sorting;
  legenda?: string;
  /** Linhas com fundo de destaque neutro (ex.: lançamento acima do padrão). */
  destacar?: (item: T) => boolean;
};

/**
 * Tabela de dados: cabeçalhos ordenáveis (o estado fica na URL) e, em telas pequenas, uma lista de
 * cartões com as mesmas informações.
 */
export function Table<T>({ itens: items, colunas: columns, chave: key, ordenacao: sorting, legenda: legend, destacar: highlight }: TableProps<T>) {
  const visibleItems = columns.filter((c) => !c.somenteCsv);
  const principal = visibleItems.find((c) => c.principal) ?? visibleItems[0];
  const others = visibleItems.filter((c) => c !== principal);

  return (
    <>
      <div className="hidden overflow-x-auto md:block">
        <table className="w-full text-sm font-stretch-semi-condensed">
          {legend && <caption className="sr-only">{legend}</caption>}
          <thead>
            <tr className="border-b border-slate-200 text-left dark:border-slate-700">
              {visibleItems.map((c) => (
                <th
                  key={c.titulo}
                  scope="col"
                  aria-sort={ariaSort(c, sorting)}
                  className={`px-3 py-2 font-medium text-slate-600 dark:text-slate-400 ${
                    c.alinhar === "direita" ? "text-right" : ""
                  } ${c.classe ?? ""}`}
                >
                  {c.ordenar && sorting ? <SortLink coluna={c} ordenacao={sorting} /> : c.titulo}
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
                  <td
                    key={c.titulo}
                    className={`px-3 py-2.5 align-top ${c.alinhar === "direita" ? "text-right tabular-nums" : ""} ${
                      c.classe ?? ""
                    }`}
                  >
                    {c.celula(item)}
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
            <div className="mb-1.5 font-medium">{principal.celula(item)}</div>
            <dl className="grid grid-cols-[auto_1fr] gap-x-3 gap-y-0.5">
              {others.map((c) => (
                <div key={c.titulo} className="contents">
                  <dt className="suave">{c.titulo}</dt>
                  <dd className="text-right tabular-nums">{c.celula(item)}</dd>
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
  if (!o || !c.ordenar || o.campo !== c.ordenar) return undefined;
  return o.ordem === "asc" ? "ascending" : "descending";
}

function SortLink<T>({ coluna: column, ordenacao: sorting }: { coluna: Column<T>; ordenacao: Sorting }) {
  const [search] = useSearchParams();
  const { pathname } = useLocation();
  const active = sorting.campo === column.ordenar;
  // Primeiro clique: métricas do maior para o menor; texto em ordem alfabética.
  const first = column.alinhar === "direita" ? "desc" : "asc";
  const nextOne = active ? (sorting.ordem === "asc" ? "desc" : "asc") : first;
  return (
    <Link
      to={pathname + withParameters(search, { ordenarPor: column.ordenar, ordem: nextOne })}
      preventScrollReset
      className={`inline-flex items-center gap-1 hover:text-slate-900 dark:hover:text-slate-100 ${
        active ? "text-slate-900 dark:text-slate-100" : ""
      }`}
    >
      {column.titulo}
      <IconSort direcao={active ? sorting.ordem : null} className={`size-3.5 ${active ? "" : "opacity-40"}`} />
      <span className="sr-only">(ordenar)</span>
    </Link>
  );
}

/** "1–20 de 575" e links de página. Máximo de 50 itens por página (limite da API). */
export function Pagination({ pagina: page }: { pagina: Pick<Page<unknown>, "pagina" | "itensPorPagina" | "total" | "totalPaginas"> }) {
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
      <p className="suave tabular-nums">
        {number(start)}–{number(end)} de {number(page.total)}
      </p>
      {page.totalPaginas > 1 && (
        <ul className="flex items-center gap-1">
          <li>
            {current > 1 ? (
              <Link to={href(current - 1)} className="botao" rel="prev">
                <IconChevron lado="esquerda" /> Anterior
              </Link>
            ) : (
              <span className="botao opacity-40" aria-disabled="true">
                <IconChevron lado="esquerda" /> Anterior
              </span>
            )}
          </li>
          {items.map((p, i) => (
            <li key={p} className="hidden items-center gap-1 sm:flex">
              {i > 0 && p - items[i - 1] > 1 && <span className="suave px-1">…</span>}
              <Link
                to={href(p)}
                aria-current={p === current ? "page" : undefined}
                className={`min-w-9 rounded-lg px-2 py-1.5 text-center tabular-nums ${
                  p === current
                    ? "bg-destaque-700 font-semibold text-white dark:bg-destaque-500 dark:text-slate-950"
                    : "hover:bg-slate-100 dark:hover:bg-slate-800"
                }`}
              >
                {number(p)}
              </Link>
            </li>
          ))}
          <li>
            {current < page.totalPaginas ? (
              <Link to={href(current + 1)} className="botao" rel="next">
                Próxima <IconChevron lado="direita" />
              </Link>
            ) : (
              <span className="botao opacity-40" aria-disabled="true">
                Próxima <IconChevron lado="direita" />
              </span>
            )}
          </li>
        </ul>
      )}
    </nav>
  );
}

/** Exporta as linhas carregadas (a página atual) para CSV. */
export function ExportCsv<T>({
  itens: items,
  colunas: columns,
  arquivo: file,
  texto: text = "Exportar CSV",
}: {
  itens: readonly T[];
  colunas: readonly Column<T>[];
  arquivo: string;
  texto?: string;
}) {
  const exportable = columns.filter((c) => c.csv);
  return (
    <button
      type="button"
      className="botao"
      disabled={items.length === 0}
      title="Exporta as linhas desta página"
      onClick={() =>
        downloadCsv(
          file,
          generateCsv(
            items,
            exportable.map((c) => ({ titulo: c.titulo, valor: c.csv! })),
          ),
        )
      }
    >
      <IconDownload /> {text}
    </button>
  );
}

/** Ações de uma listagem: exportar a página em CSV e copiar o link da pesquisa. */
export function ListingActions<T>({ itens: items, colunas: columns, arquivo: file }: { itens: readonly T[]; colunas: readonly Column<T>[]; arquivo: string }) {
  const exportable = columns.filter((c) => c.csv);
  return (
    <Menu
      itens={[
        {
          texto: "Exportar esta página (CSV)",
          icone: IconDownload,
          desativado: items.length === 0,
          aoEscolher: () => {
            downloadCsv(file, generateCsv(items, exportable.map((c) => ({ titulo: c.titulo, valor: c.csv! }))));
            return "CSV baixado";
          },
        },
        {
          texto: "Copiar link desta pesquisa",
          icone: IconCopy,
          aoEscolher: async () => ((await copyAddress()) ? "Link copiado" : undefined),
        },
      ]}
    />
  );
}

/** Contagem de resultados acima da tabela. */
export function Count({ total, singular, plural }: { total: number; singular: string; plural: string }) {
  return (
    <span className="block text-sm font-medium tabular-nums" role="status">
      {number(total)} {total === 1 ? singular : plural}
    </span>
  );
}

type PaginatedTableProps<T> = Omit<TableProps<T>, "itens"> & {
  pagina: Page<T>;
  /** Texto do estado vazio; o padrão sugere remover filtros. */
  vazio?: { titulo?: string; sugestao?: ReactNode };
};

/** Uma página da API: a tabela (ou o estado vazio) seguida da paginação. */
export function PaginatedTable<T>({ pagina: page, vazio: empty, ...table }: PaginatedTableProps<T>) {
  return (
    <>
      {page.itens.length === 0 ? <Empty {...empty} /> : <Table itens={page.itens} {...table} />}
      <Pagination pagina={page} />
    </>
  );
}

/**
 * Seção de listagem: contagem, exportação CSV, tabela paginada, conteúdo opcional acima dela (filtros, dicas)
 * e um rodapé (children).
 * Sem `titulo`, a contagem é o título da seção; com ele, a contagem vem logo acima da tabela.
 */
export function ListingSection<T>({
  titulo: title,
  descricao: description,
  contagem: [singular, plural],
  csv,
  acoes: actions,
  acima: above,
  children,
  ...table
}: PaginatedTableProps<T> & {
  titulo?: ReactNode;
  descricao?: ReactNode;
  contagem: [singular: string, plural: string];
  /** Nome do arquivo CSV; com ele, a seção ganha o menu "Mais" (exportar e copiar link). */
  csv?: string;
  acoes?: ReactNode;
  acima?: ReactNode;
  children?: ReactNode;
}) {
  const count = <Count total={table.pagina.total} singular={singular} plural={plural} />;
  return (
    <Section
      titulo={title ?? count}
      descricao={description}
      acoes={
        (csv || actions) && (
          <>
            {actions}
            {csv && <ListingActions itens={table.pagina.itens} colunas={table.colunas} arquivo={csv} />}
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
