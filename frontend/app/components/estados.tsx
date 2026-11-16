import { useEffect, useState, type ReactNode } from "react";
import { Link, useLocation, useRevalidator, useSearchParams } from "react-router";
import { describeError } from "~/lib/problema";
import { IconAlert, IconSearch, IconClearFilters, IconClock } from "./icones";

/** Parâmetros que não filtram (paginação, ordem, visão): ficam ao limpar os filtros. */
const NON_FILTERING = ["pagina", "ordenarPor", "ordem", "visao"];

/**
 * Nenhum resultado, com uma sugestão do que fazer. Com a sugestão padrão (resultado de filtros) e algum
 * filtro na URL, oferece "Limpar filtros".
 */
export function Empty({
  titulo: title = "Nenhum resultado para estes filtros",
  sugestao: suggestion,
  children,
}: {
  titulo?: string;
  sugestao?: ReactNode;
  children?: ReactNode;
}) {
  const [search] = useSearchParams();
  const { pathname } = useLocation();
  const fromFilters = suggestion === undefined;
  const kept = new URLSearchParams([...search].filter(([k]) => NON_FILTERING.includes(k) && k !== "pagina"));
  const hasFilters = [...search.keys()].some((k) => !NON_FILTERING.includes(k));

  return (
    <div className="my-2 flex flex-col items-center rounded-xl border border-dashed border-slate-300 px-4 py-10 text-center dark:border-slate-700">
      <span className="mb-3 grid size-11 place-items-center rounded-full bg-destaque-50 text-destaque-700 dark:bg-destaque-950 dark:text-destaque-300">
        {fromFilters ? <IconClearFilters className="size-5" /> : <IconSearch className="size-5" />}
      </span>
      <p className="font-medium">{title}</p>
      {(fromFilters || suggestion) && (
        <p className="suave mt-1 max-w-md text-sm">
          {fromFilters ? "Tente remover algum filtro ou ampliar o período." : suggestion}
        </p>
      )}
      {(children || (fromFilters && hasFilters)) && (
        <div className="mt-4">
          {children ?? (
            <Link to={pathname + (kept.size ? `?${kept}` : "")} preventScrollReset className="botao">
              Limpar filtros
            </Link>
          )}
        </div>
      )}
    </div>
  );
}

/** Conteúdo dos ErrorBoundary: erro da API, filtro inválido, limite de requisições ou página inexistente. */
export function RouteError({ error }: { error: unknown }) {
  const e = describeError(error);
  const { pathname } = useLocation();
  const revalidation = useRevalidator();
  const seconds = useCount(e.limite ? (e.tentarEmSegundos ?? 10) : 0);

  return (
    <div className="cartao mx-auto my-8 max-w-xl p-6 text-center" role={e.limite ? "status" : "alert"}>
      {e.limite ? (
        <IconClock className="mx-auto mb-3 size-8 text-destaque-600" />
      ) : (
        <IconAlert className="mx-auto mb-3 size-8 text-amber-600" />
      )}
      {!e.limite && <p className="rotulo">Erro {e.status}</p>}
      <h1 className="mt-1 text-xl font-semibold">{e.titulo}</h1>
      <p className="suave mt-2">{e.detalhe}</p>
      {e.nota && <p className="suave mt-2 text-xs">{e.nota}</p>}

      {e.erros.length > 0 && (
        <ul className="mt-4 space-y-1 text-left text-sm">
          {e.erros.map((x) => (
            <li key={x.campo} className="rounded-lg bg-slate-100 px-3 py-2 dark:bg-slate-800">
              <span className="font-medium">{x.campo}</span>
              {x.valor && <span className="suave"> = “{x.valor}”</span>}: {x.mensagem}
            </li>
          ))}
        </ul>
      )}

      <div className="mt-5 flex flex-wrap justify-center gap-2">
        {e.status === 400 && (
          <Link to={pathname} className="botao-primario">
            Limpar filtros
          </Link>
        )}
        {(e.limite || e.status >= 500) && (
          <button
            type="button"
            className="botao-primario"
            disabled={seconds > 0 || revalidation.state !== "idle"}
            onClick={() => revalidation.revalidate()}
          >
            {seconds > 0 ? `Tentar de novo em ${seconds} s` : "Tentar de novo"}
          </button>
        )}
        <Link to="/" className="botao">
          Ir para o início
        </Link>
      </div>
    </div>
  );
}

/** ErrorBoundary padrão de todas as rotas (reexportado por `~/lib/rota`). */
export function ErrorBoundary({ error }: { error: unknown }) {
  return (
    <>
      <meta name="robots" content="noindex" />
      <RouteError error={error} />
    </>
  );
}

/** 202 da API: o item foi pedido à Câmara. Recarrega sozinho depois do Retry-After. */
export function AwaitingChamber({ segundos: seconds, mensagem: message }: { segundos: number; mensagem: string }) {
  const revalidation = useRevalidator();
  const remaining = useCount(seconds);
  useEffect(() => {
    if (remaining === 0 && revalidation.state === "idle") revalidation.revalidate();
    // Só dispara quando a contagem chega a zero.
  }, [remaining]);

  return (
    <div className="cartao mx-auto my-8 max-w-xl p-6 text-center" role="status">
      <IconClock className="mx-auto mb-3 size-8 text-destaque-600" />
      <h1 className="text-xl font-semibold">Buscando na Câmara</h1>
      <p className="suave mt-2">{message}</p>
      <p className="mt-4 text-sm tabular-nums">
        {revalidation.state !== "idle" ? "Verificando…" : `Nova tentativa em ${remaining} s`}
      </p>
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
