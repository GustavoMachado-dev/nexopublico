import { useState, type ReactNode } from "react";
import { Form, Link, useLocation, useNavigate, useSearchParams } from "react-router";
import type { Item } from "~/types/comum";
import { comParametros } from "~/lib/url";
import { IconeFechar, IconeFiltro } from "./icones";

export type FiltroAtivo = { param: string; valor: string; rotulo: string };

/**
 * Barra de filtros padrão: um formulário GET (funciona sem JavaScript) que, com JavaScript, envia a cada
 * mudança e omite os campos vazios da URL. Parâmetros fora do formulário (ordenação, visão) são mantidos.
 * Os filtros ativos aparecem como chips removíveis, com "Limpar tudo".
 */
export function BarraFiltros({
  children,
  ativos,
  manter = ["ordenarPor", "ordem", "visao"],
}: {
  children: ReactNode;
  ativos: FiltroAtivo[];
  manter?: string[];
}) {
  const [busca] = useSearchParams();
  const { pathname, search } = useLocation();
  const navigate = useNavigate();
  const [aberto, setAberto] = useState(false);

  function enviar(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const dados = new FormData(e.currentTarget);
    const novo = new URLSearchParams();
    for (const [chave, valor] of dados) {
      if (typeof valor === "string" && valor.trim() !== "") novo.append(chave, valor.trim());
    }
    const texto = novo.toString();
    navigate(`${pathname}${texto ? `?${texto}` : ""}`, { preventScrollReset: true });
  }

  const limpar = Object.fromEntries(ativos.map((a) => [a.param, null]));

  return (
    <div className="mb-5">
      <button
        type="button"
        className="botao mb-3 md:hidden"
        aria-expanded={aberto}
        aria-controls="barra-filtros"
        onClick={() => setAberto((a) => !a)}
      >
        <IconeFiltro /> Filtros{ativos.length > 0 && ` (${ativos.length})`}
      </button>
      {/* A chave remonta o formulário quando a URL muda (ex.: chip removido), para os campos refletirem a URL. */}
      <Form
        key={search}
        id="barra-filtros"
        method="get"
        onSubmit={enviar}
        className={`${aberto ? "grid" : "hidden"} cartao grid-cols-1 gap-3 p-4 sm:grid-cols-2 md:grid md:grid-cols-3 lg:grid-cols-4 xl:grid-cols-6`}
      >
        {manter.flatMap((p) => busca.getAll(p).map((v) => <input key={p + v} type="hidden" name={p} value={v} />))}
        {children}
        <noscript>
          <button type="submit" className="botao-primario">
            Filtrar
          </button>
        </noscript>
      </Form>

      {ativos.length > 0 && (
        <div className="mt-3 flex flex-wrap items-center gap-2">
          <span className="suave text-xs">Filtros ativos:</span>
          {ativos.map((a) => {
            const restantes = busca.getAll(a.param).filter((v) => v !== a.valor);
            return (
              <Link
                key={a.param + a.valor}
                to={pathname + comParametros(busca, { [a.param]: restantes })}
                preventScrollReset
                className="chip hover:border-slate-400"
              >
                {a.rotulo}
                <IconeFechar className="size-3" />
                <span className="sr-only">(remover filtro)</span>
              </Link>
            );
          })}
          <Link to={pathname + comParametros(busca, limpar)} preventScrollReset className="link text-xs">
            Limpar tudo
          </Link>
        </div>
      )}
    </div>
  );
}

function Rotulo({ texto, children, className = "" }: { texto: string; children: ReactNode; className?: string }) {
  return (
    <label className={`flex flex-col gap-1 text-sm ${className}`}>
      <span className="font-medium text-slate-700 dark:text-slate-300">{texto}</span>
      {children}
    </label>
  );
}

const enviarAoMudar = (e: React.ChangeEvent<HTMLSelectElement | HTMLInputElement>) => e.currentTarget.form?.requestSubmit();

export function CampoSelecao({
  nome,
  rotulo,
  opcoes,
  valor,
  todos = "Todos",
  className,
}: {
  nome: string;
  rotulo: string;
  opcoes: readonly { valor: string; texto: string }[];
  valor: string | null;
  todos?: string | null;
  className?: string;
}) {
  return (
    <Rotulo texto={rotulo} className={className}>
      <select name={nome} defaultValue={valor ?? ""} onChange={enviarAoMudar} className="campo">
        {todos != null && <option value="">{todos}</option>}
        {opcoes.map((o) => (
          <option key={o.valor} value={o.valor}>
            {o.texto}
          </option>
        ))}
      </select>
    </Rotulo>
  );
}

export function CampoTexto({
  nome,
  rotulo,
  valor,
  placeholder,
  tipo = "search",
  className,
  maxLength = 80,
}: {
  nome: string;
  rotulo: string;
  valor: string | null;
  placeholder?: string;
  tipo?: "search" | "number" | "date";
  className?: string;
  maxLength?: number;
}) {
  return (
    <Rotulo texto={rotulo} className={className}>
      <input
        type={tipo}
        name={nome}
        defaultValue={valor ?? ""}
        placeholder={placeholder}
        maxLength={tipo === "search" ? maxLength : undefined}
        min={tipo === "number" ? 1 : undefined}
        // Texto envia no Enter ou ao sair do campo; datas e números, ao mudar.
        onChange={tipo === "date" ? enviarAoMudar : undefined}
        onBlur={(e) => {
          if (tipo !== "date" && e.currentTarget.value !== (valor ?? "")) e.currentTarget.form?.requestSubmit();
        }}
        className="campo"
      />
    </Rotulo>
  );
}

export function CampoMarcar({ nome, rotulo, marcado }: { nome: string; rotulo: string; marcado: boolean }) {
  return (
    <label className="flex items-center gap-2 self-end py-2 text-sm font-medium text-slate-700 dark:text-slate-300">
      <input
        type="checkbox"
        name={nome}
        value="true"
        defaultChecked={marcado}
        onChange={enviarAoMudar}
        className="size-4 rounded border-slate-300 accent-destaque-700"
      />
      {rotulo}
    </label>
  );
}

// ---------------------------------------------------------------- opções comuns

export const opcoesItens = (itens: readonly Item[], usarSigla = false) =>
  itens.map((i) => ({ valor: usarSigla && i.sigla ? i.sigla : i.id, texto: i.sigla && !usarSigla ? `${i.sigla} — ${i.nome}` : i.nome }));

export const opcoesSiglas = (itens: readonly Item[]) =>
  itens.map((i) => ({ valor: i.sigla ?? i.id, texto: i.sigla ?? i.nome }));

/** Rótulo do chip a partir das opções (ex.: id da categoria → nome). */
export function rotuloDe(opcoes: readonly { valor: string; texto: string }[], valor: string) {
  return opcoes.find((o) => o.valor === valor)?.texto ?? valor;
}

/** Monta a lista de chips a partir dos parâmetros presentes na URL. */
export function filtrosAtivos(
  busca: URLSearchParams,
  definicoes: { param: string; rotulo: string; texto?: (valor: string) => string }[],
): FiltroAtivo[] {
  return definicoes.flatMap((d) =>
    busca
      .getAll(d.param)
      .filter((v) => v.trim() !== "")
      .map((v) => ({ param: d.param, valor: v, rotulo: `${d.rotulo}: ${d.texto ? d.texto(v) : v}` })),
  );
}
