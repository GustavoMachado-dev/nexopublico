import { useEffect, useState, type ReactNode } from "react";
import { Link, useLocation, useRevalidator, useSearchParams } from "react-router";
import { descreverErro } from "~/lib/problema";
import { IconeAlerta, IconeBusca, IconeLimparFiltros, IconeRelogio } from "./icones";

/** Parâmetros que não filtram (paginação, ordem, visão): ficam ao limpar os filtros. */
const NAO_FILTRAM = ["pagina", "ordenarPor", "ordem", "visao"];

/**
 * Nenhum resultado, com uma sugestão do que fazer. Com a sugestão padrão (resultado de filtros) e algum
 * filtro na URL, oferece "Limpar filtros".
 */
export function Vazio({
  titulo = "Nenhum resultado para estes filtros",
  sugestao,
  children,
}: {
  titulo?: string;
  sugestao?: ReactNode;
  children?: ReactNode;
}) {
  const [busca] = useSearchParams();
  const { pathname } = useLocation();
  const deFiltros = sugestao === undefined;
  const mantidos = new URLSearchParams([...busca].filter(([k]) => NAO_FILTRAM.includes(k) && k !== "pagina"));
  const temFiltros = [...busca.keys()].some((k) => !NAO_FILTRAM.includes(k));

  return (
    <div className="my-2 flex flex-col items-center rounded-xl border border-dashed border-slate-300 px-4 py-10 text-center dark:border-slate-700">
      <span className="mb-3 grid size-11 place-items-center rounded-full bg-destaque-50 text-destaque-700 dark:bg-destaque-950 dark:text-destaque-300">
        {deFiltros ? <IconeLimparFiltros className="size-5" /> : <IconeBusca className="size-5" />}
      </span>
      <p className="font-medium">{titulo}</p>
      {(deFiltros || sugestao) && (
        <p className="suave mt-1 max-w-md text-sm">
          {deFiltros ? "Tente remover algum filtro ou ampliar o período." : sugestao}
        </p>
      )}
      {(children || (deFiltros && temFiltros)) && (
        <div className="mt-4">
          {children ?? (
            <Link to={pathname + (mantidos.size ? `?${mantidos}` : "")} preventScrollReset className="botao">
              Limpar filtros
            </Link>
          )}
        </div>
      )}
    </div>
  );
}

/** Conteúdo dos ErrorBoundary: erro da API, filtro inválido, limite de requisições ou página inexistente. */
export function ErroRota({ error }: { error: unknown }) {
  const e = descreverErro(error);
  const { pathname } = useLocation();
  const revalidador = useRevalidator();
  const segundos = useContagem(e.limite ? (e.tentarEmSegundos ?? 10) : 0);

  return (
    <div className="cartao mx-auto my-8 max-w-xl p-6 text-center" role={e.limite ? "status" : "alert"}>
      {e.limite ? (
        <IconeRelogio className="mx-auto mb-3 size-8 text-destaque-600" />
      ) : (
        <IconeAlerta className="mx-auto mb-3 size-8 text-amber-600" />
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
            disabled={segundos > 0 || revalidador.state !== "idle"}
            onClick={() => revalidador.revalidate()}
          >
            {segundos > 0 ? `Tentar de novo em ${segundos} s` : "Tentar de novo"}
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
      <ErroRota error={error} />
    </>
  );
}

/** 202 da API: o item foi pedido à Câmara. Recarrega sozinho depois do Retry-After. */
export function AguardandoCamara({ segundos, mensagem }: { segundos: number; mensagem: string }) {
  const revalidador = useRevalidator();
  const restante = useContagem(segundos);
  useEffect(() => {
    if (restante === 0 && revalidador.state === "idle") revalidador.revalidate();
    // Só dispara quando a contagem chega a zero.
  }, [restante]);

  return (
    <div className="cartao mx-auto my-8 max-w-xl p-6 text-center" role="status">
      <IconeRelogio className="mx-auto mb-3 size-8 text-destaque-600" />
      <h1 className="text-xl font-semibold">Buscando na Câmara</h1>
      <p className="suave mt-2">{mensagem}</p>
      <p className="mt-4 text-sm tabular-nums">
        {revalidador.state !== "idle" ? "Verificando…" : `Nova tentativa em ${restante} s`}
      </p>
    </div>
  );
}

function useContagem(inicio: number) {
  const [restante, setRestante] = useState(inicio);
  useEffect(() => {
    setRestante(inicio);
    if (inicio <= 0) return;
    const t = setInterval(() => setRestante((s) => (s <= 1 ? (clearInterval(t), 0) : s - 1)), 1000);
    return () => clearInterval(t);
  }, [inicio]);
  return restante;
}
