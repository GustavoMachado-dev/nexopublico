import type { ReactNode } from "react";
import { Link, useLocation, useSearchParams } from "react-router";
import { baixarCsv, gerarCsv } from "~/lib/csv";
import { numero } from "~/lib/formato";
import type { Pagina } from "~/types/comum";
import { comParametros } from "~/lib/url";
import { Vazio } from "./estados";
import { Menu } from "./controles";
import { IconeBaixar, IconeChevron, IconeCopiar, IconeOrdem } from "./icones";
import { copiarEndereco, Secao } from "./ui";

export type Coluna<T> = {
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

type Ordenacao = { campo: string | null; ordem: "asc" | "desc" };

type PropsTabela<T> = {
  itens: readonly T[];
  colunas: readonly Coluna<T>[];
  chave: (item: T, indice: number) => string | number;
  ordenacao?: Ordenacao;
  legenda?: string;
  /** Linhas com fundo de destaque neutro (ex.: lançamento acima do padrão). */
  destacar?: (item: T) => boolean;
};

/**
 * Tabela de dados: cabeçalhos ordenáveis (o estado fica na URL) e, em telas pequenas, uma lista de
 * cartões com as mesmas informações.
 */
export function Tabela<T>({ itens, colunas, chave, ordenacao, legenda, destacar }: PropsTabela<T>) {
  const visiveis = colunas.filter((c) => !c.somenteCsv);
  const principal = visiveis.find((c) => c.principal) ?? visiveis[0];
  const demais = visiveis.filter((c) => c !== principal);

  return (
    <>
      <div className="hidden overflow-x-auto md:block">
        <table className="w-full text-sm font-stretch-semi-condensed">
          {legenda && <caption className="sr-only">{legenda}</caption>}
          <thead>
            <tr className="border-b border-slate-200 text-left dark:border-slate-700">
              {visiveis.map((c) => (
                <th
                  key={c.titulo}
                  scope="col"
                  aria-sort={ariaSort(c, ordenacao)}
                  className={`px-3 py-2 font-medium text-slate-600 dark:text-slate-400 ${
                    c.alinhar === "direita" ? "text-right" : ""
                  } ${c.classe ?? ""}`}
                >
                  {c.ordenar && ordenacao ? <LinkOrdenacao coluna={c} ordenacao={ordenacao} /> : c.titulo}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {itens.map((item, i) => (
              <tr
                key={chave(item, i)}
                className={`border-b border-slate-200 last:border-0 dark:border-slate-700 ${
                  destacar?.(item) ? "bg-amber-50/70 dark:bg-amber-950/25" : ""
                }`}
              >
                {visiveis.map((c) => (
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

      <ul className="space-y-2 md:hidden" aria-label={legenda}>
        {itens.map((item, i) => (
          <li
            key={chave(item, i)}
            className={`rounded-lg border border-slate-200 p-3 text-sm dark:border-slate-700 ${
              destacar?.(item) ? "bg-amber-50/70 dark:bg-amber-950/25" : ""
            }`}
          >
            <div className="mb-1.5 font-medium">{principal.celula(item)}</div>
            <dl className="grid grid-cols-[auto_1fr] gap-x-3 gap-y-0.5">
              {demais.map((c) => (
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

function ariaSort<T>(c: Coluna<T>, o?: Ordenacao): "ascending" | "descending" | undefined {
  if (!o || !c.ordenar || o.campo !== c.ordenar) return undefined;
  return o.ordem === "asc" ? "ascending" : "descending";
}

function LinkOrdenacao<T>({ coluna, ordenacao }: { coluna: Coluna<T>; ordenacao: Ordenacao }) {
  const [busca] = useSearchParams();
  const { pathname } = useLocation();
  const ativa = ordenacao.campo === coluna.ordenar;
  // Primeiro clique: métricas do maior para o menor; texto em ordem alfabética.
  const primeira = coluna.alinhar === "direita" ? "desc" : "asc";
  const proxima = ativa ? (ordenacao.ordem === "asc" ? "desc" : "asc") : primeira;
  return (
    <Link
      to={pathname + comParametros(busca, { ordenarPor: coluna.ordenar, ordem: proxima })}
      preventScrollReset
      className={`inline-flex items-center gap-1 hover:text-slate-900 dark:hover:text-slate-100 ${
        ativa ? "text-slate-900 dark:text-slate-100" : ""
      }`}
    >
      {coluna.titulo}
      <IconeOrdem direcao={ativa ? ordenacao.ordem : null} className={`size-3.5 ${ativa ? "" : "opacity-40"}`} />
      <span className="sr-only">(ordenar)</span>
    </Link>
  );
}

/** "1–20 de 575" e links de página. Máximo de 50 itens por página (limite da API). */
export function Paginacao({ pagina }: { pagina: Pick<Pagina<unknown>, "pagina" | "itensPorPagina" | "total" | "totalPaginas"> }) {
  const [busca] = useSearchParams();
  const { pathname } = useLocation();
  if (pagina.total === 0) return null;

  const atual = pagina.pagina;
  const inicio = (atual - 1) * pagina.itensPorPagina + 1;
  const fim = Math.min(atual * pagina.itensPorPagina, pagina.total);
  const href = (p: number) => pathname + comParametros(busca, { pagina: p === 1 ? null : p });

  const paginas = new Set([1, atual - 1, atual, atual + 1, pagina.totalPaginas]);
  const lista = [...paginas].filter((p) => p >= 1 && p <= pagina.totalPaginas).sort((a, b) => a - b);

  return (
    <nav aria-label="Paginação" className="mt-4 flex flex-wrap items-center justify-between gap-3 text-sm">
      <p className="suave tabular-nums">
        {numero(inicio)}–{numero(fim)} de {numero(pagina.total)}
      </p>
      {pagina.totalPaginas > 1 && (
        <ul className="flex items-center gap-1">
          <li>
            {atual > 1 ? (
              <Link to={href(atual - 1)} className="botao" rel="prev">
                <IconeChevron lado="esquerda" /> Anterior
              </Link>
            ) : (
              <span className="botao opacity-40" aria-disabled="true">
                <IconeChevron lado="esquerda" /> Anterior
              </span>
            )}
          </li>
          {lista.map((p, i) => (
            <li key={p} className="hidden items-center gap-1 sm:flex">
              {i > 0 && p - lista[i - 1] > 1 && <span className="suave px-1">…</span>}
              <Link
                to={href(p)}
                aria-current={p === atual ? "page" : undefined}
                className={`min-w-9 rounded-lg px-2 py-1.5 text-center tabular-nums ${
                  p === atual
                    ? "bg-destaque-700 font-semibold text-white dark:bg-destaque-500 dark:text-slate-950"
                    : "hover:bg-slate-100 dark:hover:bg-slate-800"
                }`}
              >
                {numero(p)}
              </Link>
            </li>
          ))}
          <li>
            {atual < pagina.totalPaginas ? (
              <Link to={href(atual + 1)} className="botao" rel="next">
                Próxima <IconeChevron lado="direita" />
              </Link>
            ) : (
              <span className="botao opacity-40" aria-disabled="true">
                Próxima <IconeChevron lado="direita" />
              </span>
            )}
          </li>
        </ul>
      )}
    </nav>
  );
}

/** Exporta as linhas carregadas (a página atual) para CSV. */
export function ExportarCsv<T>({
  itens,
  colunas,
  arquivo,
  texto = "Exportar CSV",
}: {
  itens: readonly T[];
  colunas: readonly Coluna<T>[];
  arquivo: string;
  texto?: string;
}) {
  const exportaveis = colunas.filter((c) => c.csv);
  return (
    <button
      type="button"
      className="botao"
      disabled={itens.length === 0}
      title="Exporta as linhas desta página"
      onClick={() =>
        baixarCsv(
          arquivo,
          gerarCsv(
            itens,
            exportaveis.map((c) => ({ titulo: c.titulo, valor: c.csv! })),
          ),
        )
      }
    >
      <IconeBaixar /> {texto}
    </button>
  );
}

/** Ações de uma listagem: exportar a página em CSV e copiar o link da pesquisa. */
export function AcoesListagem<T>({ itens, colunas, arquivo }: { itens: readonly T[]; colunas: readonly Coluna<T>[]; arquivo: string }) {
  const exportaveis = colunas.filter((c) => c.csv);
  return (
    <Menu
      itens={[
        {
          texto: "Exportar esta página (CSV)",
          icone: IconeBaixar,
          desativado: itens.length === 0,
          aoEscolher: () => {
            baixarCsv(arquivo, gerarCsv(itens, exportaveis.map((c) => ({ titulo: c.titulo, valor: c.csv! }))));
            return "CSV baixado";
          },
        },
        {
          texto: "Copiar link desta pesquisa",
          icone: IconeCopiar,
          aoEscolher: async () => ((await copiarEndereco()) ? "Link copiado" : undefined),
        },
      ]}
    />
  );
}

/** Contagem de resultados acima da tabela. */
export function Contagem({ total, singular, plural }: { total: number; singular: string; plural: string }) {
  return (
    <span className="block text-sm font-medium tabular-nums" role="status">
      {numero(total)} {total === 1 ? singular : plural}
    </span>
  );
}

type PropsTabelaPaginada<T> = Omit<PropsTabela<T>, "itens"> & {
  pagina: Pagina<T>;
  /** Texto do estado vazio; o padrão sugere remover filtros. */
  vazio?: { titulo?: string; sugestao?: ReactNode };
};

/** Uma página da API: a tabela (ou o estado vazio) seguida da paginação. */
export function TabelaPaginada<T>({ pagina, vazio, ...tabela }: PropsTabelaPaginada<T>) {
  return (
    <>
      {pagina.itens.length === 0 ? <Vazio {...vazio} /> : <Tabela itens={pagina.itens} {...tabela} />}
      <Paginacao pagina={pagina} />
    </>
  );
}

/**
 * Seção de listagem: contagem, exportação CSV, tabela paginada, conteúdo opcional acima dela (filtros, dicas)
 * e um rodapé (children).
 * Sem `titulo`, a contagem é o título da seção; com ele, a contagem vem logo acima da tabela.
 */
export function SecaoListagem<T>({
  titulo,
  descricao,
  contagem: [singular, plural],
  csv,
  acoes,
  acima,
  children,
  ...tabela
}: PropsTabelaPaginada<T> & {
  titulo?: ReactNode;
  descricao?: ReactNode;
  contagem: [singular: string, plural: string];
  /** Nome do arquivo CSV; com ele, a seção ganha o menu "Mais" (exportar e copiar link). */
  csv?: string;
  acoes?: ReactNode;
  acima?: ReactNode;
  children?: ReactNode;
}) {
  const contagem = <Contagem total={tabela.pagina.total} singular={singular} plural={plural} />;
  return (
    <Secao
      titulo={titulo ?? contagem}
      descricao={descricao}
      acoes={
        (csv || acoes) && (
          <>
            {acoes}
            {csv && <AcoesListagem itens={tabela.pagina.itens} colunas={tabela.colunas} arquivo={csv} />}
          </>
        )
      }
    >
      {acima}
      {titulo && <div className="mb-2">{contagem}</div>}
      <TabelaPaginada {...tabela} />
      {children}
    </Secao>
  );
}
