import { useEffect, useState, type ReactNode } from "react";
import { Link, useLocation, useRevalidator } from "react-router";
import { descreverErro } from "~/lib/problema";
import { IconeAlerta, IconeBusca, IconeRelogio } from "./icones";

/** Nenhum resultado para os filtros, com uma sugestão do que fazer. */
export function Vazio({
  titulo = "Nenhum resultado para estes filtros",
  sugestao = "Tente remover algum filtro ou ampliar o período.",
  children,
}: {
  titulo?: string;
  sugestao?: ReactNode;
  children?: ReactNode;
}) {
  return (
    <div className="flex flex-col items-center px-4 py-12 text-center">
      <IconeBusca className="mb-3 size-8 text-slate-300 dark:text-slate-600" />
      <p className="font-medium">{titulo}</p>
      {sugestao && <p className="suave mt-1 max-w-md text-sm">{sugestao}</p>}
      {children && <div className="mt-4">{children}</div>}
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
