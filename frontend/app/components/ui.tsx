import { useId, useState, type ComponentType, type ReactNode, type SVGProps } from "react";
import { Link } from "react-router";
import { DEFINICOES, type ChaveMetrica, type Definicao } from "~/lib/metricas";
import { numero, percentual } from "~/lib/formato";
import type { Indicador } from "~/types/comum";
import { IconeAlerta, IconeCopiar, IconeInfo, IconeVoltar } from "./icones";

// ---------------------------------------------------------------- estrutura da página

export function TituloPagina({
  titulo,
  descricao,
  sobretitulo,
  acoes,
  voltar,
}: {
  titulo: ReactNode;
  descricao?: ReactNode;
  sobretitulo?: ReactNode;
  acoes?: ReactNode;
  voltar?: { href: string; texto: string };
}) {
  return (
    <div className="mb-6 flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
      <div className="min-w-0">
        {voltar && (
          <Link to={voltar.href} className="suave mb-2 inline-flex items-center gap-1 text-sm hover:underline">
            <IconeVoltar className="size-3.5" /> {voltar.texto}
          </Link>
        )}
        {sobretitulo && <div className="rotulo mb-1">{sobretitulo}</div>}
        <h1 className="text-2xl font-semibold tracking-tight text-balance sm:text-3xl">{titulo}</h1>
        {descricao && <div className="suave mt-1.5 max-w-3xl text-pretty">{descricao}</div>}
      </div>
      {acoes && <div className="flex shrink-0 flex-wrap gap-2">{acoes}</div>}
    </div>
  );
}

export function Secao({
  titulo,
  descricao,
  acoes,
  children,
  className = "",
  id,
}: {
  titulo?: ReactNode;
  descricao?: ReactNode;
  acoes?: ReactNode;
  children: ReactNode;
  className?: string;
  id?: string;
}) {
  return (
    <section id={id} className={`cartao p-4 sm:p-5 ${className}`}>
      {(titulo || acoes) && (
        <div className="mb-4 flex flex-wrap items-start justify-between gap-2">
          <div>
            {titulo && <h2 className="text-base font-semibold">{titulo}</h2>}
            {descricao && <div className="suave mt-0.5 text-sm">{descricao}</div>}
          </div>
          {acoes && <div className="flex flex-wrap items-center gap-2">{acoes}</div>}
        </div>
      )}
      {children}
    </section>
  );
}

// ---------------------------------------------------------------- métricas

/** Número de resumo dentro de um <dl>: rótulo, valor em destaque e detalhe opcional. */
export function NumeroResumo({ rotulo, valor, detalhe }: { rotulo: ReactNode; valor: string; detalhe?: ReactNode }) {
  return (
    <div>
      <dt className="suave">{rotulo}</dt>
      <dd className="text-lg font-semibold tabular-nums">{valor}</dd>
      {detalhe && <dd className="suave text-xs">{detalhe}</dd>}
    </div>
  );
}

/** Botão "como é calculado" que abre um painel com a definição, a fonte e as ressalvas. */
export function ComoCalculamos({ metrica, periodo }: { metrica: ChaveMetrica | Definicao; periodo?: string }) {
  const def: Definicao = typeof metrica === "string" ? DEFINICOES[metrica] : metrica;
  const id = useId().replace(/:/g, "");
  return (
    <>
      <button
        type="button"
        popoverTarget={`como-${id}`}
        className="rounded-full p-0.5 text-slate-400 hover:text-destaque-600 dark:hover:text-destaque-300"
        title="Como é calculado"
      >
        <IconeInfo className="size-4" />
        <span className="sr-only">Como é calculado: {def.titulo}</span>
      </button>
      <div id={`como-${id}`} popover="auto" className="w-[min(32rem,calc(100vw-2rem))]">
        <div className="p-5">
          <div className="rotulo mb-1">Como é calculado</div>
          <h3 className="text-lg font-semibold">{def.titulo}</h3>
          <p className="mt-2 text-sm leading-relaxed">{def.definicao}</p>
          {periodo && (
            <p className="suave mt-2 text-sm">
              <span className="font-medium">Período:</span> {periodo}
            </p>
          )}
          <p className="suave mt-2 text-sm">
            <span className="font-medium">Fonte:</span> {def.fonte}
          </p>
          {def.ressalvas && def.ressalvas.length > 0 && (
            <ul className="mt-3 space-y-1 rounded-lg bg-amber-50 p-3 text-sm text-amber-900 dark:bg-amber-950/40 dark:text-amber-200">
              {def.ressalvas.map((r) => (
                <li key={r} className="flex gap-2">
                  <IconeAlerta className="mt-0.5 size-3.5" /> {r}
                </li>
              ))}
            </ul>
          )}
          <div className="mt-4 flex justify-between gap-2">
            <Link to="/sobre#metodologia" className="link text-sm">
              Metodologia completa
            </Link>
            <button type="button" popoverTarget={`como-${id}`} popoverTargetAction="hide" className="botao">
              Fechar
            </button>
          </div>
        </div>
      </div>
    </>
  );
}

/** Cartão com valor grande, rótulo, comparação e o "como é calculado". */
export function CartaoMetrica({
  rotulo,
  valor,
  detalhe,
  comparacoes = [],
  metrica,
  periodo,
  aviso,
}: {
  rotulo: string;
  valor: ReactNode;
  detalhe?: ReactNode;
  comparacoes?: { rotulo: string; valor: ReactNode }[];
  metrica?: ChaveMetrica;
  periodo?: string;
  aviso?: string;
}) {
  return (
    <div className="cartao flex flex-col p-4">
      <div className="flex items-start justify-between gap-2">
        <span className="text-sm font-medium text-slate-600 dark:text-slate-300">{rotulo}</span>
        {metrica && <ComoCalculamos metrica={metrica} periodo={periodo} />}
      </div>
      <div className="mt-1 text-2xl font-semibold tracking-tight tabular-nums">{valor}</div>
      {detalhe && <div className="suave text-xs tabular-nums">{detalhe}</div>}
      {comparacoes.length > 0 && (
        <dl className="mt-3 space-y-0.5 border-t border-slate-100 pt-2 text-xs dark:border-slate-800">
          {comparacoes.map((c) => (
            <div key={c.rotulo} className="flex justify-between gap-2">
              <dt className="suave">{c.rotulo}</dt>
              <dd className="font-medium tabular-nums">{c.valor}</dd>
            </div>
          ))}
        </dl>
      )}
      {aviso && <Ressalva className="mt-2">{aviso}</Ressalva>}
    </div>
  );
}

/** "87,3%" com a base ("412 de 472") e aviso quando a base é pequena. */
export function ValorIndicador({ indicador, minimo = 20 }: { indicador: Indicador; minimo?: number }) {
  if (indicador.percentual == null) return <span className="suave">sem dados</span>;
  return (
    <span title={`${numero(indicador.parte)} de ${numero(indicador.total)}`}>
      {percentual(indicador.percentual)}
      {indicador.total < minimo && (
        <span className="ml-1 align-middle text-xs font-normal text-amber-700 dark:text-amber-300">(base pequena)</span>
      )}
    </span>
  );
}

export function baseIndicador(indicador: Indicador) {
  return indicador.percentual == null ? undefined : `${numero(indicador.parte)} de ${numero(indicador.total)}`;
}

/** Aviso discreto sobre uma limitação da métrica ou dos dados. */
export function Ressalva({ children, className = "" }: { children: ReactNode; className?: string }) {
  return (
    <p className={`flex items-start gap-1.5 text-xs text-amber-800 dark:text-amber-300 ${className}`}>
      <IconeAlerta className="mt-px size-3.5" />
      <span>{children}</span>
    </p>
  );
}

// ---------------------------------------------------------------- pequenos elementos

export function Selo({ children, tom = "neutro" }: { children: ReactNode; tom?: "neutro" | "destaque" | "aviso" }) {
  const cores = {
    neutro: "bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-300",
    destaque: "bg-destaque-50 text-destaque-800 dark:bg-destaque-950 dark:text-destaque-200",
    aviso: "bg-amber-50 text-amber-900 dark:bg-amber-950/50 dark:text-amber-200",
  };
  return (
    <span className={`inline-flex items-center rounded-md px-1.5 py-0.5 text-xs font-medium whitespace-nowrap ${cores[tom]}`}>
      {children}
    </span>
  );
}

/** Resultado de votação, sem vermelho/verde. */
export function SeloResultado({ aprovada }: { aprovada: boolean | null }) {
  if (aprovada == null) return <Selo>Sem resultado</Selo>;
  return <Selo tom={aprovada ? "destaque" : "neutro"}>{aprovada ? "Aprovada" : "Rejeitada"}</Selo>;
}

/** Copia um texto; sem acesso à área de transferência, mostra o texto para copiar à mão. */
export async function copiarTexto(valor: string): Promise<boolean> {
  try {
    await navigator.clipboard.writeText(valor);
    return true;
  } catch {
    window.prompt("Copie:", valor);
    return false;
  }
}

/** Copia o endereço da página. */
export const copiarEndereco = () => copiarTexto(window.location.href);

/** Botão de copiar. Sem `valor`, copia o endereço da página. */
export function CopiarTexto({
  valor,
  texto = "Copiar link desta pesquisa",
  copiado: textoCopiado = "Link copiado",
  className = "botao",
}: {
  valor?: string;
  texto?: string;
  copiado?: string;
  className?: string;
}) {
  const [copiado, setCopiado] = useState(false);
  return (
    <button
      type="button"
      className={className}
      onClick={async () => {
        if (await (valor == null ? copiarEndereco() : copiarTexto(valor))) {
          setCopiado(true);
          setTimeout(() => setCopiado(false), 2000);
        }
      }}
    >
      <IconeCopiar />
      <span aria-live="polite">{copiado ? textoCopiado : texto}</span>
    </button>
  );
}

export const CopiarLink = ({ texto }: { texto?: string }) => <CopiarTexto texto={texto} />;

/** Abas como links (cada aba é uma URL própria, então funcionam sem JavaScript e podem ser compartilhadas). */
export function Abas({
  abas,
}: {
  abas: { href: string; titulo: string; ativa: boolean; icone?: ComponentType<SVGProps<SVGSVGElement>> }[];
}) {
  return (
    <nav aria-label="Abas" className="-mx-4 overflow-x-auto px-4">
      <ul className="flex gap-1 border-b border-slate-200 dark:border-slate-800">
        {abas.map((a) => (
          <li key={a.href}>
            <Link
              to={a.href}
              preventScrollReset
              aria-current={a.ativa ? "page" : undefined}
              className={`-mb-px inline-flex items-center gap-1.5 border-b-2 px-3 py-2 text-sm font-medium whitespace-nowrap ${
                a.ativa
                  ? "border-destaque-600 text-destaque-800 dark:border-destaque-400 dark:text-destaque-200"
                  : "border-transparent text-slate-600 hover:border-slate-300 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100"
              }`}
            >
              {a.icone && <a.icone className={a.ativa ? "" : "opacity-80"} />}
              {a.titulo}
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}

export function Esqueleto({ className = "" }: { className?: string }) {
  return (
    <div
      aria-hidden="true"
      className={`rounded-lg bg-slate-200 dark:bg-slate-800 ${className}`}
      style={{ animation: "pulso 1.5s ease-in-out infinite" }}
    />
  );
}

/** Texto longo que começa recolhido. */
export function TextoRecolhivel({ texto, linhas = 3 }: { texto: string; linhas?: 2 | 3 | 4 }) {
  const [aberto, setAberto] = useState(false);
  const clamp = { 2: "line-clamp-2", 3: "line-clamp-3", 4: "line-clamp-4" }[linhas];
  const longo = texto.length > 220;
  return (
    <div>
      <p className={`text-sm whitespace-pre-line ${!aberto && longo ? clamp : ""}`}>{texto}</p>
      {longo && (
        <button type="button" className="link mt-1 text-sm" onClick={() => setAberto((a) => !a)}>
          {aberto ? "Mostrar menos" : "Mostrar tudo"}
        </button>
      )}
    </div>
  );
}
