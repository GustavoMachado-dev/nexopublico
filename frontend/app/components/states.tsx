/**
 * Page states: no results (with "clear filters"), route errors and the wait while the backend fetches data from
 * the Chamber.
 *
 * @module ~/components/states
 * @layer presentation
 */
import { useEffect, useState, type ReactNode } from "react";
import { Link, useLocation, useRevalidator, useSearchParams } from "react-router";
import { describeError, type DescribedError } from "~/lib/problem";
import { useHydrated } from "~/lib/use-hydrated";
import { IconAlert, IconSearch, IconClearFilters, IconClock } from "./icons";
import { PageMeta } from "./sharing";

/** Parameters that do not filter (pagination, sorting, view): they are kept when the filters are cleared. */
const NON_FILTERING = ["pagina", "ordenarPor", "ordem", "visao"];

interface EmptyProps {
  title?: string;
  suggestion?: ReactNode;
  children?: ReactNode;
}

/**
 * No results, with a suggestion of what to do. With the default suggestion (a filtered result) and some
 * filter in the URL, offers "Limpar filtros" (clear filters).
 */
export function Empty({ title = "Nenhum resultado para estes filtros", suggestion, children }: EmptyProps) {
  const [search] = useSearchParams();
  const { pathname } = useLocation();
  const fromFilters = suggestion === undefined;
  const kept = new URLSearchParams([...search].filter(([k]) => NON_FILTERING.includes(k) && k !== "pagina"));
  const hasFilters = [...search.keys()].some((k) => !NON_FILTERING.includes(k));

  return (
    <div className="my-2 flex flex-col items-center rounded-xl border border-dashed border-slate-300 px-4 py-10 text-center dark:border-slate-700">
      <span className="mb-3 grid size-11 place-items-center rounded-full bg-accent-50 text-accent-700 dark:bg-accent-950 dark:text-accent-300">
        {fromFilters ? <IconClearFilters className="size-5" /> : <IconSearch className="size-5" />}
      </span>
      <p className="font-medium">{title}</p>
      {(fromFilters || suggestion) && (
        <p className="muted mt-1 max-w-md text-sm">{fromFilters ? "Tente remover algum filtro ou ampliar o período." : suggestion}</p>
      )}
      {(children || (fromFilters && hasFilters)) && (
        <div className="mt-4">
          {children ?? (
            <Link to={pathname + (kept.size ? `?${kept}` : "")} preventScrollReset className="btn">
              Limpar filtros
            </Link>
          )}
        </div>
      )}
    </div>
  );
}

/** Filter parameters the API may reject (400), named as the filter forms label them. */
const PARAMETER_LABELS: Record<string, string> = {
  ano: "Ano",
  apresentacaoFim: "Apresentada até",
  apresentacaoInicio: "Apresentada de",
  autor: "Autor",
  busca: "Busca",
  categoria: "Categoria",
  dataFim: "Data final",
  dataInicio: "Data inicial",
  itens: "Itens por página",
  legislatura: "Legislatura",
  mes: "Mês",
  minimoPassagens: "Mínimo de passagens",
  nome: "Nome",
  numero: "Número",
  ordem: "Ordem",
  ordenarPor: "Ordenar por",
  orgao: "Órgão",
  pagina: "Página",
  paradaHaDias: "Parada há (dias)",
  partido: "Partido",
  partidoAutor: "Partido do autor",
  proposicao: "Proposição",
  q: "Busca",
  resultado: "Resultado",
  sexo: "Sexo",
  situacao: "Situação",
  tema: "Tema",
  tipo: "Tipo",
  uf: "UF",
};

/** The filter's label for a parameter the API rejected; an unknown name is shown as it came. */
export function parameterLabel(name: string) {
  return PARAMETER_LABELS[name] ?? name;
}

/** Title of an error page, with the status, so that it differs from the page that failed: "Não encontrado (erro 404)". */
export function errorTitle(e: Pick<DescribedError, "title" | "status">) {
  return `${e.title} (erro ${e.status})`;
}

/**
 * Moves the focus to the page's main heading after the content changed without a navigation (a form step, data that
 * arrived), so that a screen reader starts reading the new content.
 */
export function focusHeading() {
  const heading = document.querySelector<HTMLElement>("main h1");
  if (!heading) return;
  heading.tabIndex = -1;
  heading.focus();
}

interface RouteErrorProps {
  error: unknown;
}

/**
 * Content of the ErrorBoundary components: API error, invalid filter, rate limit or nonexistent page. The countdown
 * on the button is hidden from screen readers: inside the status, it would be read out every second.
 */
export function RouteError({ error }: RouteErrorProps) {
  const e = describeError(error);
  const { pathname } = useLocation();
  const revalidation = useRevalidator();
  const seconds = useCount(e.rateLimited ? (e.retryInSeconds ?? 10) : 0);

  return (
    <div className="card mx-auto my-8 max-w-xl p-6 text-center" role={e.rateLimited ? "status" : "alert"}>
      {e.rateLimited ? <IconClock className="mx-auto mb-3 size-8 text-accent-600" /> : <IconAlert className="mx-auto mb-3 size-8 text-amber-600" />}
      {!e.rateLimited && <p className="label">Erro {e.status}</p>}
      <h1 className="mt-1 text-xl font-semibold">{e.title}</h1>
      <p className="muted mt-2">{e.detail}</p>
      {e.note && <p className="muted mt-2 text-xs">{e.note}</p>}

      {e.errors.length > 0 && (
        <ul className="mt-4 space-y-1 text-left text-sm">
          {e.errors.map((x) => (
            <li key={x.campo} className="rounded-lg bg-slate-100 px-3 py-2 dark:bg-slate-800">
              <span className="font-medium">{parameterLabel(x.campo)}</span>
              {x.valor && <span className="muted"> = “{x.valor}”</span>}: {x.mensagem}
            </li>
          ))}
        </ul>
      )}

      <div className="mt-5 flex flex-wrap justify-center gap-2">
        {e.status === 400 && (
          <Link to={pathname} className="btn-primary">
            Limpar filtros
          </Link>
        )}
        {(e.rateLimited || e.status >= 500) && (
          <button
            type="button"
            className="btn-primary"
            disabled={seconds > 0 || revalidation.state !== "idle"}
            onClick={() => revalidation.revalidate()}
          >
            Tentar de novo
            {seconds > 0 && <span aria-hidden="true">em {seconds} s</span>}
          </button>
        )}
        <Link to="/" className="btn">
          Ir para o início
        </Link>
      </div>
    </div>
  );
}

interface ErrorBoundaryProps {
  error: unknown;
}

/** Default ErrorBoundary for every route (re-exported by `~/lib/route`). */
export function ErrorBoundary({ error }: ErrorBoundaryProps) {
  return (
    <>
      <PageMeta title={errorTitle(describeError(error))} index={false} />
      <RouteError error={error} />
    </>
  );
}

interface AwaitingChamberProps {
  seconds: number;
  message: string;
  /** Changes on every load of the page, restarting the countdown. */
  attempt: number;
}

/**
 * 202 from the API: the item was requested from the Chamber. Reloads by itself after the Retry-After delay, unless the
 * visitor stops it. "Tentar agora" links to the same page, so it also works without JavaScript. Only the message is a
 * live region: the countdown would be read out every second.
 */
export function AwaitingChamber({ seconds, message, attempt }: AwaitingChamberProps) {
  const revalidation = useRevalidator();
  const { pathname, search } = useLocation();
  const hydrated = useHydrated();
  const [automatic, setAutomatic] = useState(true);
  const remaining = useCount(automatic ? seconds : 0, attempt);
  useEffect(() => {
    if (automatic && remaining === 0 && revalidation.state === "idle") revalidation.revalidate();
    // Only fires when the countdown reaches zero.
  }, [remaining]);

  return (
    <div className="card mx-auto my-8 max-w-xl p-6 text-center">
      <IconClock className="mx-auto mb-3 size-8 text-accent-600" />
      <h1 className="text-xl font-semibold">Buscando na Câmara</h1>
      <p className="muted mt-2" role="status">
        {message}
      </p>
      {hydrated && (
        <p className="mt-4 text-sm tabular-nums" aria-hidden="true">
          {revalidation.state !== "idle" ? "Verificando…" : automatic ? `Nova tentativa em ${remaining} s` : "Atualização automática parada."}
        </p>
      )}
      <div className="mt-5 flex flex-wrap justify-center gap-2">
        <Link to={pathname + search} replace preventScrollReset className="btn-primary">
          Tentar agora
        </Link>
        {hydrated && (
          <button type="button" className="btn" onClick={() => setAutomatic((a) => !a)}>
            {automatic ? "Parar a atualização automática" : "Retomar a atualização automática"}
          </button>
        )}
      </div>
    </div>
  );
}

function useCount(start: number, restart?: unknown) {
  const [remaining, setRemaining] = useState(start);
  useEffect(() => {
    setRemaining(start);
    if (start <= 0) return;
    const t = setInterval(() => setRemaining((s) => (s <= 1 ? (clearInterval(t), 0) : s - 1)), 1000);
    return () => clearInterval(t);
  }, [start, restart]);

  return remaining;
}
