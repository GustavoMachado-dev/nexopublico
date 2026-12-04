/**
 * Page states: no results (with "clear filters"), route errors and the wait while the backend fetches data from
 * the Chamber.
 *
 * @module ~/components/states
 * @layer presentation
 */
import { useEffect, useState, type ReactNode } from "react";
import { Link, useLocation, useRevalidator, useSearchParams } from "react-router";
import { describeError } from "~/lib/problem";
import { IconAlert, IconSearch, IconClearFilters, IconClock } from "./icons";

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

interface RouteErrorProps {
  error: unknown;
}

/** Content of the ErrorBoundary components: API error, invalid filter, rate limit or nonexistent page. */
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
              <span className="font-medium">{x.campo}</span>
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
            {seconds > 0 ? `Tentar de novo em ${seconds} s` : "Tentar de novo"}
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
      <meta name="robots" content="noindex" />
      <RouteError error={error} />
    </>
  );
}

interface AwaitingChamberProps {
  seconds: number;
  message: string;
}

/** 202 from the API: the item was requested from the Chamber. Reloads by itself after the Retry-After delay. */
export function AwaitingChamber({ seconds, message }: AwaitingChamberProps) {
  const revalidation = useRevalidator();
  const remaining = useCount(seconds);
  useEffect(() => {
    if (remaining === 0 && revalidation.state === "idle") revalidation.revalidate();
    // Only fires when the countdown reaches zero.
  }, [remaining]);

  return (
    <div className="card mx-auto my-8 max-w-xl p-6 text-center" role="status">
      <IconClock className="mx-auto mb-3 size-8 text-accent-600" />
      <h1 className="text-xl font-semibold">Buscando na Câmara</h1>
      <p className="muted mt-2">{message}</p>
      <p className="mt-4 text-sm tabular-nums">{revalidation.state !== "idle" ? "Verificando…" : `Nova tentativa em ${remaining} s`}</p>
    </div>
  );
}

function useCount(start: number) {
  const [remaining, setRemaining] = useState(start);
  useEffect(() => {
    setRemaining(start);
    if (start <= 0) return;
    const t = setInterval(() => setRemaining((s) => (s <= 1 ? (clearInterval(t), 0) : s - 1)), 1000);
    return () => clearInterval(t);
  }, [start]);

  return remaining;
}
