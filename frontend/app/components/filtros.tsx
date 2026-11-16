import { useEffect, useRef, useState, type ReactNode } from "react";
import { Form, Link, useLocation, useNavigate, useSearchParams } from "react-router";
import type { Item } from "~/types/comum";
import { withParameters, type Changes } from "~/lib/url";
import { useLinkWithParameters } from "~/lib/use-parametros";
import { useHydrated } from "~/lib/use-hidratado";
import { PeriodPicker, Selection, useNative, type Option } from "./controles";
import { IconDirection, IconClose, IconFilter } from "./icones";

export type ActiveFilter = { param: string; valor: string; rotulo: string };
/** Filter that becomes a chip when it is in the URL; `texto` translates the value (e.g. id → name). */
export type FilterDefinition = { param: string; rotulo: string; texto?: (value: string) => string };

/**
 * Standard filter bar: a GET form (works without JavaScript) that, with JavaScript, submits on every
 * change and omits empty fields from the URL. Parameters outside the form (sorting, view) are kept.
 * Filters present in the URL appear as removable chips, with "Limpar tudo" (clear all).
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
  /** Fields stacked one below the other, for the filter column (3 grid columns) next to the results. */
  vertical?: boolean;
}) {
  const [search] = useSearchParams();
  const activeOnes = activeFilters(search, filters);
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const [isOpen, setIsOpen] = useState(false);

  function send(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    // Including the button that submitted (e.g. SortField), which is also a form field.
    const data = new FormData(e.currentTarget, (e.nativeEvent as SubmitEvent).submitter);
    const newValue = new URLSearchParams();
    // The button comes before the field holding the previous value (see SortField): the first one wins.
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

/** The field's value: the one given (e.g. a default year from the loader) or, without it, the URL's. */
function useUrlValue(name: string, value?: string | null) {
  const [search] = useSearchParams();
  return value !== undefined ? value : search.get(name);
}

/**
 * The fields are uncontrolled (the form works without JavaScript). When the value changes from outside
 * (chip removed, browser back), only this field is updated: remounting the whole form would erase
 * whatever the person was typing in another field.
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

/** URL-bound select that submits the form on choice. `colunas` lays the options out in a grid (years). */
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
  /** Default: the URL parameter named by `nome`. */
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
 * Date range backed by two URL parameters (e.g. `dataInicio` and `dataFim`). With JavaScript, on desktop, a
 * calendar; without JavaScript and on mobile, two native date inputs.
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
  /** Text when no range is chosen (the page's default, e.g. "Últimos 90 dias"). */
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

/** A single standalone filter at the top of the page: a GET form that navigates to the new URL on choice. */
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
  /** Default: the URL parameter named by `nome`. */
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
        // Text submits on Enter or on blur; dates and numbers, on change.
        onChange={kind === "date" ? submitOnChange : undefined}
        onBlur={(e) => {
          if (kind !== "date" && e.currentTarget.value !== current) e.currentTarget.form?.requestSubmit();
        }}
        className="campo"
      />
    </Label>
  );
}

/** Toggle switch. When on, submits `nome=valor`; when off, the parameter is removed from the URL. */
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
 * View switch outside the filter form (e.g. Cartões/Tabela, number of groups): links that change URL
 * parameters, so they work without JavaScript and are kept in the shared link.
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

/** A few options (2 to 4) visible side by side; native radios. `todos` is the no-filter option. */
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
  /** Default: the URL parameter named by `nome` (e.g. the default value when it is not in the URL). */
  valor?: string | null;
  todos?: string | null;
  className?: string;
}) {
  const current = useUrlValue(name, value) ?? "";
  const ref = useRef<HTMLFieldSetElement>(null);
  // As in useSync: follows the URL without remounting the form.
  useEffect(() => {
    const checked = ref.current?.querySelector<HTMLInputElement>(`input[value="${CSS.escape(current)}"]`);
    if (checked) checked.checked = true;
  }, [current]);
  const allItems = all != null ? [{ valor: "", texto: all }, ...options] : options;
  // With three or more options, the field spans two columns of the bar and the track fills them (equal-width options),
  // at the height of the other fields (38 px); it never shrinks below the options' text.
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
 * Reverses the list order. It is a submit button with `name`/`value`, so it also works without
 * JavaScript; `atual` is the order in effect (the URL's or the sort's default).
 *
 * With JavaScript, a hidden field keeps the URL's order so it survives a change to another filter.
 * Without JavaScript it does not exist: the native submission would send `ordem` twice.
 */
export function SortField({
  nome: name = "ordem",
  atual: current,
  alfabetica: alphabetical,
}: {
  nome?: string;
  atual: "asc" | "desc";
  /** Text sort: shows A–Z / Z–A instead of Menor / Maior primeiro (smallest / largest first). */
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

// ---------------------------------------------------------------- common options

/** Items with an acronym show it and, in the list, the name beside it (e.g. body "CCJC" — Constituição e Justiça). */
export const itemOptions = (items: readonly Item[], withAcronym = false): Option[] =>
  items.map((i) =>
    withAcronym || !i.sigla
      ? { valor: withAcronym && i.sigla ? i.sigla : i.id, texto: i.nome }
      : { valor: i.id, texto: i.sigla, detalhe: i.nome },
  );

/** The value is the acronym (e.g. party "PT"); the list shows the name beside it. */
export const acronymOptions = (items: readonly Item[]): Option[] =>
  items.map((i) => ({ valor: i.sigla ?? i.id, texto: i.sigla ?? i.nome, detalhe: i.sigla ? i.nome : undefined }));

/** Years with data; the current one is marked as partial (the Chamber is still publishing expense entries). */
export const yearOptions = (years: readonly number[]): Option[] => {
  const current = new Date().getFullYear();
  return years.map((a) => ({ valor: String(a), texto: String(a), detalhe: a === current ? "parcial" : undefined }));
};

/** Chip label from the options (e.g. category id → name). */
export function labelOf(options: readonly Option[], value: string) {
  return options.find((o) => o.valor === value)?.texto ?? value;
}

/** Builds the chip list from the parameters present in the URL. */
function activeFilters(search: URLSearchParams, definitions: FilterDefinition[]): ActiveFilter[] {
  return definitions.flatMap((d) =>
    search
      .getAll(d.param)
      .filter((v) => v.trim() !== "")
      .map((v) => ({ param: d.param, valor: v, rotulo: `${d.rotulo}: ${d.texto ? d.texto(v) : v}` })),
  );
}
