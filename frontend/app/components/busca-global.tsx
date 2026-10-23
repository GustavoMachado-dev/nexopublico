import { useEffect, useId, useRef, useState } from "react";
import { Form, Link, useFetcher, useNavigate } from "react-router";
import { resultadosDaBusca } from "~/lib/busca";
import type { loader as buscaLoader } from "~/routes/busca";
import { IconeBusca } from "./icones";

/**
 * Busca global (combobox): sugere deputados, proposições, partidos, órgãos, frentes e fornecedores
 * enquanto se digita; Enter sem sugestão escolhida abre a página de resultados.
 */
export function BuscaGlobal({ grande = false, autoFocus = false }: { grande?: boolean; autoFocus?: boolean }) {
  const fetcher = useFetcher<typeof buscaLoader>();
  const navigate = useNavigate();
  const id = useId();
  const caixa = useRef<HTMLDivElement>(null);
  const [texto, setTexto] = useState("");
  const [aberto, setAberto] = useState(false);
  const [ativo, setAtivo] = useState(-1);

  const consulta = texto.trim();
  useEffect(() => {
    if (consulta.length < 2) return;
    const espera = setTimeout(() => fetcher.load(`/busca?q=${encodeURIComponent(consulta)}&limite=4`), 250);
    return () => clearTimeout(espera);
    // Só a consulta dispara a busca (fetcher.load muda de identidade a cada render).
  }, [consulta]);

  const busca = fetcher.data?.busca;
  const resultados = consulta.length >= 2 && busca?.texto === consulta ? resultadosDaBusca(busca) : [];
  const mostrar = aberto && consulta.length >= 2;

  function fechar() {
    setAberto(false);
    setAtivo(-1);
  }

  function ir(href: string) {
    fechar();
    setTexto("");
    navigate(href);
  }

  function teclado(e: React.KeyboardEvent<HTMLInputElement>) {
    if (e.key === "ArrowDown" || e.key === "ArrowUp") {
      e.preventDefault();
      setAberto(true);
      if (resultados.length === 0) return;
      // Circula entre -1 (o campo) e as sugestões.
      const passo = e.key === "ArrowDown" ? 1 : -1;
      setAtivo((a) => {
        const proximo = a + passo;
        if (proximo < -1) return resultados.length - 1;
        return proximo >= resultados.length ? -1 : proximo;
      });
    } else if (e.key === "Enter" && ativo >= 0 && ativo < resultados.length) {
      e.preventDefault();
      ir(resultados[ativo].href);
    } else if (e.key === "Escape") {
      fechar();
    }
  }

  const idLista = `${id}-lista`;
  const idOpcao = (i: number) => `${id}-opcao-${i}`;
  let grupoAnterior = "";

  return (
    <div
      ref={caixa}
      className="relative w-full"
      onBlur={(e) => {
        if (!caixa.current?.contains(e.relatedTarget as Node)) fechar();
      }}
    >
      <Form action="/busca" method="get" role="search" onSubmit={fechar}>
        <label htmlFor={`${id}-campo`} className="sr-only">
          Buscar deputado, proposição ou partido
        </label>
        <div className="relative">
          <IconeBusca
            className={`pointer-events-none absolute top-1/2 left-3 -translate-y-1/2 text-slate-400 ${grande ? "size-5" : "size-4"}`}
          />
          <input
            id={`${id}-campo`}
            name="q"
            type="search"
            autoComplete="off"
            autoFocus={autoFocus}
            role="combobox"
            aria-expanded={mostrar}
            aria-controls={idLista}
            aria-autocomplete="list"
            aria-activedescendant={ativo >= 0 && ativo < resultados.length ? idOpcao(ativo) : undefined}
            placeholder={grande ? "Busque um deputado, projeto ou partido" : "Buscar…"}
            value={texto}
            maxLength={100}
            onChange={(e) => {
              setTexto(e.target.value);
              setAberto(true);
              setAtivo(-1);
            }}
            onFocus={() => setAberto(true)}
            onKeyDown={teclado}
            className={`campo w-full ${grande ? "py-3.5 pl-11 text-base" : "py-1.5 pl-9"}`}
          />
        </div>
      </Form>

      {mostrar && (
        <div className="absolute inset-x-0 top-full z-40 mt-1 max-h-[70vh] overflow-y-auto rounded-xl border border-slate-200 bg-white py-1 shadow-lg dark:border-slate-700 dark:bg-slate-900">
          <ul id={idLista} role="listbox" aria-label="Sugestões">
            {resultados.map((r, i) => {
              const cabecalho = r.grupo !== grupoAnterior;
              grupoAnterior = r.grupo;
              return (
                <li key={r.href} role="presentation">
                  {cabecalho && <div className="rotulo px-3 pt-2 pb-1">{r.grupo}</div>}
                  <Link
                    id={idOpcao(i)}
                    role="option"
                    aria-selected={i === ativo}
                    to={r.href}
                    tabIndex={-1}
                    onClick={(e) => {
                      e.preventDefault();
                      ir(r.href);
                    }}
                    onMouseEnter={() => setAtivo(i)}
                    className={`block px-3 py-1.5 text-sm ${i === ativo ? "bg-destaque-50 dark:bg-destaque-950" : ""}`}
                  >
                    <span className="font-medium">{r.titulo}</span>
                    {r.detalhe && <span className="suave line-clamp-1 text-xs">{r.detalhe}</span>}
                  </Link>
                </li>
              );
            })}
          </ul>
          {resultados.length === 0 && (
            <p className="suave px-3 py-2 text-sm" role="status">
              {fetcher.state !== "idle" || busca?.texto !== consulta ? "Buscando…" : "Nada encontrado."}
            </p>
          )}
          <Link
            to={`/busca?q=${encodeURIComponent(consulta)}`}
            onClick={fechar}
            className="link block border-t border-slate-200 px-3 py-2 text-sm dark:border-slate-700"
          >
            Ver todos os resultados para “{consulta}”
          </Link>
        </div>
      )}
    </div>
  );
}
