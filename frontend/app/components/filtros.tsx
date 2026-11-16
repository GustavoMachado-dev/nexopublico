import { useEffect, useRef, useState, type ReactNode } from "react";
import { Form, Link, useLocation, useNavigate, useSearchParams } from "react-router";
import type { Item } from "~/types/comum";
import { withParameters, type Changes } from "~/lib/url";
import { useLinkWithParameters } from "~/lib/use-parametros";
import { useHydrated } from "~/lib/use-hidratado";
import { PeriodPicker, Selection, useNative, type Option } from "./controles";
import { IconDirection, IconClose, IconFilter } from "./icones";

export type ActiveFilter = { param: string; valor: string; rotulo: string };
/** Filtro que vira chip quando está na URL; `texto` traduz o valor (ex.: id → nome). */
export type FilterDefinition = { param: string; rotulo: string; texto?: (value: string) => string };

/**
 * Barra de filtros padrão: um formulário GET (funciona sem JavaScript) que, com JavaScript, envia a cada
 * mudança e omite os campos vazios da URL. Parâmetros fora do formulário (ordenação, visão) são mantidos.
 * Os filtros presentes na URL aparecem como chips removíveis, com "Limpar tudo".
 */
export function FilterBar({
  children,
  filtros: filters,
  manter: keep = ["ordenarPor", "ordem", "visao"],
  vertical = false,
}: {
  children: ReactNode;
  filtros: FilterDefinition[];
  manter?: string[];
  /** Campos um abaixo do outro, para a coluna de filtros (3 colunas da grade) ao lado dos resultados. */
  vertical?: boolean;
}) {
  const [search] = useSearchParams();
  const activeOnes = activeFilters(search, filters);
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const [isOpen, setIsOpen] = useState(false);

  function send(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    // Com o botão que enviou (ex.: CampoOrdem), que também é um campo do formulário.
    const data = new FormData(e.currentTarget, (e.nativeEvent as SubmitEvent).submitter);
    const newValue = new URLSearchParams();
    // O botão vem antes do campo com o valor anterior (ver CampoOrdem): vale o primeiro.
    const fromButton = (e.nativeEvent as SubmitEvent).submitter?.getAttribute("name");
    for (const [key, value] of data) {
      if (key === fromButton && newValue.has(key)) continue;
      if (typeof value === "string" && value.trim() !== "") newValue.append(key, value.trim());
    }
    const text = newValue.toString();
    navigate(`${pathname}${text ? `?${text}` : ""}`, { preventScrollReset: true });
  }

  const clear = Object.fromEntries(activeOnes.map((a) => [a.param, null]));

  return (
    <div className={vertical ? "" : "mb-6"}>
      <button
        type="button"
        className="botao mb-3 md:hidden"
        aria-expanded={isOpen}
        aria-controls="barra-filtros"
        onClick={() => setIsOpen((a) => !a)}
      >
        <IconFilter /> Filtros{activeOnes.length > 0 && ` (${activeOnes.length})`}
      </button>
      <Form
        id="barra-filtros"
        method="get"
        onSubmit={send}
        className={`${isOpen ? "grid" : "hidden"} cartao grid-cols-1 gap-3 p-3 sm:p-6 md:grid ${
          vertical ? "sm:grid-cols-2 xl:grid-cols-1" : "sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-4 xl:grid-cols-6"
        }`}
      >
        {keep.flatMap((p) => search.getAll(p).map((v) => <input key={p + v} type="hidden" name={p} value={v} />))}
        {children}
        <noscript>
          <button type="submit" className="botao-primario">
            Filtrar
          </button>
        </noscript>
      </Form>

      {activeOnes.length > 0 && (
        <div className="mt-3 flex flex-wrap items-center gap-2">
          <span className="suave text-xs">Filtros ativos:</span>
          {activeOnes.map((a) => {
            const remainingItems = search.getAll(a.param).filter((v) => v !== a.valor);
            return (
              <Link
                key={a.param + a.valor}
                to={pathname + withParameters(search, { [a.param]: remainingItems })}
                preventScrollReset
                className="chip hover:border-slate-400"
              >
                {a.rotulo}
                <IconClose className="size-3" />
                <span className="sr-only">(remover filtro)</span>
              </Link>
            );
          })}
          <Link to={pathname + withParameters(search, clear)} preventScrollReset className="link text-xs">
            Limpar tudo
          </Link>
        </div>
      )}
    </div>
  );
}

function Label({ texto: text, children, className = "" }: { texto: string; children: ReactNode; className?: string }) {
  return (
    <label className={`flex flex-col gap-1 text-sm ${className}`}>
      <span className="font-medium text-slate-700 dark:text-slate-300">{text}</span>
      {children}
    </label>
  );
}

/** Valor do campo: o informado (ex.: ano padrão vindo do loader) ou, sem ele, o da URL. */
function useUrlValue(name: string, value?: string | null) {
  const [search] = useSearchParams();
  return value !== undefined ? value : search.get(name);
}

/**
 * Os campos não são controlados (o formulário funciona sem JavaScript). Quando o valor muda por fora
 * (chip removido, voltar no navegador), atualiza só este campo: remontar o formulário inteiro apagaria
 * o que a pessoa estivesse digitando em outro campo.
 */
function useSync<E extends HTMLInputElement>(value: string, property: "value" | "checked" = "value") {
  const ref = useRef<E>(null);
  useEffect(() => {
    const field = ref.current;
    if (!field) return;
    if (property === "checked") field.checked = value === "true";
    else if (field.value !== value) field.value = value;
  }, [value, property]);
  return ref;
}

const submitOnChange = (e: React.ChangeEvent<HTMLInputElement>) => e.currentTarget.form?.requestSubmit();

const submitForm = (_: string, form: HTMLFormElement | null) => form?.requestSubmit();

/** Seleção ligada à URL, que envia o formulário ao escolher. `colunas` mostra as opções em grade (anos). */
export function SelectField({
  nome: name,
  rotulo: label,
  opcoes: options,
  valor: value,
  todos: all = "Todos",
  colunas: columns,
  className,
}: {
  nome: string;
  rotulo: string;
  opcoes: readonly Option[];
  /** Padrão: o parâmetro `nome` da URL. */
  valor?: string | null;
  todos?: string | null;
  colunas?: number;
  className?: string;
}) {
  const current = useUrlValue(name, value) ?? "";
  return (
    <Selection
      nome={name}
      rotulo={label}
      opcoes={options}
      valor={current}
      todos={all}
      colunas={columns}
      aoMudar={submitForm}
      className={className}
    />
  );
}

/**
 * Período com dois parâmetros da URL (ex.: dataInicio e dataFim). Com JavaScript, no computador, um
 * calendário; sem JavaScript e no celular, dois campos de data nativos.
 */
export function PeriodField({
  nomes: names,
  rotulo: label,
  rotulosNativos: nativeLabels = ["De", "Até"],
  vazio: empty,
}: {
  nomes: [inicio: string, fim: string];
  rotulo: string;
  rotulosNativos?: [string, string];
  /** Texto sem período escolhido (o padrão da página, ex.: "Últimos 90 dias"). */
  vazio?: string;
}) {
  const [search] = useSearchParams();
  const isNative = useNative();
  if (isNative) {
    return (
      <>
        <TextField nome={names[0]} rotulo={nativeLabels[0]} tipo="date" />
        <TextField nome={names[1]} rotulo={nativeLabels[1]} tipo="date" />
      </>
    );
  }
  return (
    <PeriodPicker
      rotulo={label}
      nomes={names}
      valor={[search.get(names[0]) ?? "", search.get(names[1]) ?? ""]}
      vazio={empty}
      aoMudar={(_, __, form) => form?.requestSubmit()}
    />
  );
}

/** Um filtro só, solto no topo da página: formulário GET que vai para a nova URL ao escolher. */
export function QuickFilter({
  nome: name,
  rotulo: label,
  opcoes: options,
  valor: value,
  action,
  rotuloVisivel: visibleLabel = true,
  colunas: columns,
}: {
  nome: string;
  rotulo: string;
  opcoes: readonly Option[];
  valor: string;
  action?: string;
  rotuloVisivel?: boolean;
  colunas?: number;
}) {
  return (
    <Form method="get" action={action} className="flex items-center gap-2">
      <Selection
        nome={name}
        rotulo={label}
        opcoes={options}
        valor={value}
        todos={null}
        colunas={columns}
        disposicao="linha"
        rotuloVisivel={visibleLabel}
        aoMudar={submitForm}
      />
      <noscript>
        <button className="botao">Ver</button>
      </noscript>
    </Form>
  );
}

export function TextField({
  nome: name,
  rotulo: label,
  valor: value,
  placeholder,
  tipo: kind = "search",
  className,
  maxLength = 80,
}: {
  nome: string;
  rotulo: string;
  /** Padrão: o parâmetro `nome` da URL. */
  valor?: string | null;
  placeholder?: string;
  tipo?: "search" | "number" | "date";
  className?: string;
  maxLength?: number;
}) {
  const current = useUrlValue(name, value) ?? "";
  const ref = useSync<HTMLInputElement>(current);
  return (
    <Label texto={label} className={className}>
      <input
        ref={ref}
        type={kind}
        name={name}
        defaultValue={current}
        placeholder={placeholder}
        maxLength={kind === "search" ? maxLength : undefined}
        min={kind === "number" ? 1 : undefined}
        // Texto envia no Enter ou ao sair do campo; datas e números, ao mudar.
        onChange={kind === "date" ? submitOnChange : undefined}
        onBlur={(e) => {
          if (kind !== "date" && e.currentTarget.value !== current) e.currentTarget.form?.requestSubmit();
        }}
        className="campo"
      />
    </Label>
  );
}

/** Interruptor. Ligado, envia `nome=valor`; desligado, o parâmetro sai da URL. */
export function CheckboxField({ nome: name, rotulo: label, valor: value = "true" }: { nome: string; rotulo: string; valor?: string }) {
  const current = useUrlValue(name) ?? "";
  const ref = useSync<HTMLInputElement>(String(current === value), "checked");
  return (
    <label className="flex min-h-[38px] cursor-pointer items-center gap-2.5 self-end text-sm font-medium text-slate-700 dark:text-slate-300">
      <input
        ref={ref}
        type="checkbox"
        role="switch"
        name={name}
        value={value}
        defaultChecked={current === value}
        onChange={submitOnChange}
        className="chave"
      />
      {label}
    </label>
  );
}

/**
 * Alternância de visão fora do formulário de filtros (ex.: Cartões/Tabela, número de grupos): links que mudam
 * parâmetros da URL, então funcionam sem JavaScript e ficam no link compartilhado.
 */
export function Alternation({
  rotulo: label,
  opcoes: options,
}: {
  rotulo: string;
  opcoes: readonly { chave: string; texto: ReactNode; mudancas: Changes; ativa: boolean; titulo?: string }[];
}) {
  const linkWith = useLinkWithParameters();
  return (
    <div className="trilho-segmentos" role="group" aria-label={label}>
      {options.map((o) => (
        <Link
          key={o.chave}
          to={linkWith(o.mudancas)}
          preventScrollReset
          aria-current={o.ativa ? "true" : undefined}
          title={o.titulo}
          className="segmento"
        >
          {o.texto}
        </Link>
      ))}
    </div>
  );
}

/** Poucas opções (2 a 4) visíveis lado a lado; radios nativos. `todos` é a opção sem filtro. */
export function SegmentedField({
  nome: name,
  rotulo: label,
  opcoes: options,
  valor: value,
  todos: all = "Todos",
  className = "",
}: {
  nome: string;
  rotulo: string;
  opcoes: readonly { valor: string; texto: string }[];
  /** Padrão: o parâmetro `nome` da URL (ex.: o valor padrão quando ele não está na URL). */
  valor?: string | null;
  todos?: string | null;
  className?: string;
}) {
  const current = useUrlValue(name, value) ?? "";
  const ref = useRef<HTMLFieldSetElement>(null);
  // Como em useSincronizar: acompanha a URL sem remontar o formulário.
  useEffect(() => {
    const checked = ref.current?.querySelector<HTMLInputElement>(`input[value="${CSS.escape(current)}"]`);
    if (checked) checked.checked = true;
  }, [current]);
  const allItems = all != null ? [{ valor: "", texto: all }, ...options] : options;
  // Com três ou mais opções, o campo ocupa duas colunas da barra e o trilho as preenche (opções de largura igual), na
  // altura dos outros campos (38 px); nunca encolhe abaixo do texto das opções.
  return (
    <fieldset ref={ref} className={`flex min-w-0 flex-col gap-1 text-sm ${allItems.length >= 3 ? "md:col-span-2" : ""} ${className}`}>
      <legend className="mb-1 font-medium text-slate-700 dark:text-slate-300">{label}</legend>
      <div className="trilho-segmentos min-h-[38px] w-full min-w-max">
        {allItems.map((o) => (
          <label key={o.valor} className="segmento">
            <input
              type="radio"
              name={name}
              value={o.valor}
              defaultChecked={o.valor === current}
              onChange={submitOnChange}
              className="sr-only"
            />
            {o.texto}
          </label>
        ))}
      </div>
    </fieldset>
  );
}

/**
 * Inverte a ordem da lista. É um botão de envio com `name`/`value`, então também funciona sem
 * JavaScript; `atual` é a ordem em vigor (a da URL ou o padrão da ordenação).
 *
 * Com JavaScript, um campo oculto guarda a ordem da URL para ela sobreviver à troca de outro filtro.
 * Sem JavaScript ele não existe: o envio nativo mandaria `ordem` duas vezes.
 */
export function SortField({
  nome: name = "ordem",
  atual: current,
  alfabetica: alphabetical,
}: {
  nome?: string;
  atual: "asc" | "desc";
  /** Ordenação por texto: mostra A–Z / Z–A em vez de Menor / Maior primeiro. */
  alfabetica: boolean;
}) {
  const fromUrl = useUrlValue(name);
  const hydrated = useHydrated();
  const text = alphabetical ? (current === "asc" ? "A–Z" : "Z–A") : current === "asc" ? "Menor primeiro" : "Maior primeiro";
  return (
    <div className="flex flex-col gap-1 self-end text-sm">
      <span className="font-medium text-slate-700 dark:text-slate-300">Ordem</span>
      <button
        type="submit"
        name={name}
        value={current === "asc" ? "desc" : "asc"}
        className="botao min-h-[38px] justify-start"
        title="Inverter a ordem"
      >
        <IconDirection direcao={current} />
        {text}
        <span className="sr-only">(inverter a ordem)</span>
      </button>
      {hydrated && fromUrl && <input type="hidden" name={name} value={fromUrl} />}
    </div>
  );
}

// ---------------------------------------------------------------- opções comuns

/** Itens com sigla mostram a sigla e, na lista, o nome ao lado (ex.: órgão "CCJC" — Constituição e Justiça). */
export const itemOptions = (items: readonly Item[], withAcronym = false): Option[] =>
  items.map((i) =>
    withAcronym || !i.sigla
      ? { valor: withAcronym && i.sigla ? i.sigla : i.id, texto: i.nome }
      : { valor: i.id, texto: i.sigla, detalhe: i.nome },
  );

/** O valor é a sigla (ex.: partido "PT"); a lista mostra o nome ao lado. */
export const acronymOptions = (items: readonly Item[]): Option[] =>
  items.map((i) => ({ valor: i.sigla ?? i.id, texto: i.sigla ?? i.nome, detalhe: i.sigla ? i.nome : undefined }));

/** Anos com dados; o corrente vem marcado como parcial (a Câmara ainda publica lançamentos). */
export const yearOptions = (years: readonly number[]): Option[] => {
  const current = new Date().getFullYear();
  return years.map((a) => ({ valor: String(a), texto: String(a), detalhe: a === current ? "parcial" : undefined }));
};

/** Rótulo do chip a partir das opções (ex.: id da categoria → nome). */
export function labelOf(options: readonly Option[], value: string) {
  return options.find((o) => o.valor === value)?.texto ?? value;
}

/** Monta a lista de chips a partir dos parâmetros presentes na URL. */
function activeFilters(search: URLSearchParams, definitions: FilterDefinition[]): ActiveFilter[] {
  return definitions.flatMap((d) =>
    search
      .getAll(d.param)
      .filter((v) => v.trim() !== "")
      .map((v) => ({ param: d.param, valor: v, rotulo: `${d.rotulo}: ${d.texto ? d.texto(v) : v}` })),
  );
}
