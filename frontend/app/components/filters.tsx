/**
 * Filter bar and fields. Filters are GET forms (they work without JavaScript); with JavaScript they submit on
 * change and omit empty fields. Native selects and dates (phone, narrow or zoomed window) do not submit on change: the
 * arrow keys change their value one option at a time, so they wait for the Filtrar button. Active filters become
 * removable chips.
 *
 * @module ~/components/filters
 * @layer presentation
 */
import { useEffect, useRef, useState, type ReactNode } from "react";
import { Form, Link, useLocation, useNavigate, useSearchParams } from "react-router";
import type { Item } from "~/types/common";
import { todayInBrasilia } from "~/lib/dates";
import { withParameters, type Changes } from "~/lib/url";
import { useLinkWithParameters } from "~/lib/use-parameters";
import { useHydrated } from "~/lib/use-hydrated";
import { PeriodPicker, SingleSelect, useNative, type SelectOption } from "./controls";
import { IconDirection, IconClose, IconFilter } from "./icons";

/** Filter present in the URL, shown as a removable chip. */
export type ActiveFilter = { param: string; value: string; label: string };
/** Filter that becomes a chip when it is in the URL; `text` translates the value (e.g. id → name). */
export type FilterDefinition = { param: string; label: string; text?: (value: string) => string };

interface FilterBarProps {
  children: ReactNode;
  filters: FilterDefinition[];
  keep?: string[];
  /** Fields stacked one below the other, for the filter column (3 grid columns) next to the results. */
  vertical?: boolean;
}

/**
 * Standard filter bar: a GET form (works without JavaScript) that, with JavaScript, submits on every
 * change and omits empty fields from the URL. Parameters outside the form (sorting, view) are kept.
 * Filters present in the URL appear as removable chips, with "Limpar tudo" (clear all). The Filtrar button shows
 * without JavaScript and with the native controls, which do not submit on change.
 */
export function FilterBar({ children, filters, keep = ["ordenarPor", "ordem", "visao"], vertical = false }: FilterBarProps) {
  const [search] = useSearchParams();
  const activeOnes = activeFilters(search, filters);
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const [isOpen, setIsOpen] = useState(false);
  const hydrated = useHydrated();
  const isNative = useNative();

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
      <button type="button" className="btn mb-3 md:hidden" aria-expanded={isOpen} aria-controls="barra-filtros" onClick={() => setIsOpen((a) => !a)}>
        <IconFilter /> Filtros{activeOnes.length > 0 && ` (${activeOnes.length})`}
      </button>
      <Form
        id="barra-filtros"
        method="get"
        onSubmit={send}
        className={`${isOpen ? "grid" : "hidden"} card grid-cols-1 gap-3 p-3 sm:p-6 md:grid ${
          vertical ? "sm:grid-cols-2 xl:grid-cols-1" : "sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-4 xl:grid-cols-6"
        }`}
      >
        {keep.flatMap((p) => search.getAll(p).map((v) => <input key={p + v} type="hidden" name={p} value={v} />))}
        {children}
        {hydrated && isNative ? (
          <button type="submit" className="btn-primary">
            Filtrar
          </button>
        ) : (
          <noscript>
            <button type="submit" className="btn-primary">
              Filtrar
            </button>
          </noscript>
        )}
      </Form>

      {activeOnes.length > 0 && (
        <div className="mt-3 flex flex-wrap items-center gap-2">
          <span className="muted text-xs">Filtros ativos:</span>
          {activeOnes.map((a) => {
            const remainingItems = search.getAll(a.param).filter((v) => v !== a.value);
            return (
              <Link
                key={a.param + a.value}
                to={pathname + withParameters(search, { [a.param]: remainingItems })}
                preventScrollReset
                className="chip hover:border-slate-400"
              >
                {a.label}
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

interface LabelProps {
  text: string;
  children: ReactNode;
  className?: string;
}

function Label({ text, children, className = "" }: LabelProps) {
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

interface SelectFieldProps {
  name: string;
  label: string;
  options: readonly SelectOption[];
  /** Default: the URL parameter named by `nome`. */
  value?: string | null;
  all?: string | null;
  columns?: number;
  className?: string;
}

/**
 * URL-bound select that submits the form on choice (the native one waits for the Filtrar button). `columns` lays the
 * options out in a grid (years).
 */
export function SelectField({ name, label, options, value, all = "Todos", columns, className }: SelectFieldProps) {
  const current = useUrlValue(name, value) ?? "";
  const isNative = useNative();

  return (
    <SingleSelect
      name={name}
      label={label}
      options={options}
      value={current}
      all={all}
      columns={columns}
      onValueChange={isNative ? undefined : submitForm}
      className={className}
    />
  );
}

interface PeriodFieldProps {
  names: [inicio: string, fim: string];
  label: string;
  nativeLabels?: [string, string];
  /** Text when no range is chosen (the page's default, e.g. "Últimos 90 dias"). */
  empty?: string;
}

/**
 * Date range backed by two URL parameters (e.g. `dataInicio` and `dataFim`). With JavaScript, on desktop, a
 * calendar; without JavaScript and on mobile, two native date inputs.
 */
export function PeriodField({ names, label, nativeLabels = ["De", "Até"], empty }: PeriodFieldProps) {
  const [search] = useSearchParams();
  const isNative = useNative();
  if (isNative) {
    return (
      <>
        <TextField name={names[0]} label={nativeLabels[0]} kind="date" />
        <TextField name={names[1]} label={nativeLabels[1]} kind="date" />
      </>
    );
  }

  return (
    <PeriodPicker
      label={label}
      names={names}
      value={[search.get(names[0]) ?? "", search.get(names[1]) ?? ""]}
      empty={empty}
      onValueChange={(_, __, form) => form?.requestSubmit()}
    />
  );
}

interface QuickFilterProps {
  name: string;
  label: string;
  options: readonly SelectOption[];
  value: string;
  action?: string;
  visibleLabel?: boolean;
  columns?: number;
}

/**
 * A single standalone filter at the top of the page: a GET form that navigates to the new URL on choice. The native
 * select waits for the Ver button instead.
 */
export function QuickFilter({ name, label, options, value, action, visibleLabel = true, columns }: QuickFilterProps) {
  const hydrated = useHydrated();
  const isNative = useNative();

  return (
    <Form method="get" action={action} className="flex items-center gap-2">
      <SingleSelect
        name={name}
        label={label}
        options={options}
        value={value}
        all={null}
        columns={columns}
        arrangement="row"
        visibleLabel={visibleLabel}
        onValueChange={isNative ? undefined : submitForm}
      />
      {hydrated && isNative ? (
        <button className="btn">Ver</button>
      ) : (
        <noscript>
          <button className="btn">Ver</button>
        </noscript>
      )}
    </Form>
  );
}

interface TextFieldProps {
  name: string;
  label: string;
  /** Default: the URL parameter named by `nome`. */
  value?: string | null;
  placeholder?: string;
  kind?: "search" | "number" | "date";
  className?: string;
  maxLength?: number;
}

/** URL-bound text field (search) of a filter bar. */
export function TextField({ name, label, value, placeholder, kind = "search", className, maxLength = 80 }: TextFieldProps) {
  const current = useUrlValue(name, value) ?? "";
  const ref = useSync<HTMLInputElement>(current);

  return (
    <Label text={label} className={className}>
      <input
        ref={ref}
        type={kind}
        name={name}
        defaultValue={current}
        placeholder={placeholder}
        maxLength={kind === "search" ? maxLength : undefined}
        min={kind === "number" ? 1 : undefined}
        // Submits on Enter or on blur. Not on change: typing a date fires a change per part (day, month, year).
        onBlur={(e) => {
          if (e.currentTarget.value !== current) e.currentTarget.form?.requestSubmit();
        }}
        className="field"
      />
    </Label>
  );
}

interface CheckboxFieldProps {
  name: string;
  label: string;
  value?: string;
}

/** Toggle switch. When on, submits `nome=valor`; when off, the parameter is removed from the URL. */
export function CheckboxField({ name, label, value = "true" }: CheckboxFieldProps) {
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
        className="switch"
      />
      {label}
    </label>
  );
}

interface AlternationProps {
  label: string;
  options: readonly { paramKey: string; text: ReactNode; changes: Changes; active: boolean; title?: string }[];
}

/**
 * View switch outside the filter form (e.g. Cartões/Tabela, number of groups): links that change URL
 * parameters, so they work without JavaScript and are kept in the shared link.
 */
export function Alternation({ label, options }: AlternationProps) {
  const linkWith = useLinkWithParameters();

  return (
    <div className="segment-track" role="group" aria-label={label}>
      {options.map((o) => (
        <Link
          key={o.paramKey}
          to={linkWith(o.changes)}
          preventScrollReset
          aria-current={o.active ? "true" : undefined}
          title={o.title}
          className="segment"
        >
          {o.text}
        </Link>
      ))}
    </div>
  );
}

interface SegmentedFieldProps {
  name: string;
  label: string;
  options: readonly { value: string; text: string }[];
  /** Default: the URL parameter named by `nome` (e.g. the default value when it is not in the URL). */
  value?: string | null;
  all?: string | null;
  className?: string;
}

/** A few options (2 to 4) visible side by side; native radios. `all` is the no-filter option. */
export function SegmentedField({ name, label, options, value, all = "Todos", className = "" }: SegmentedFieldProps) {
  const current = useUrlValue(name, value) ?? "";
  const ref = useRef<HTMLFieldSetElement>(null);
  // As in useSync: follows the URL without remounting the form.
  useEffect(() => {
    const checked = ref.current?.querySelector<HTMLInputElement>(`input[value="${CSS.escape(current)}"]`);
    if (checked) checked.checked = true;
  }, [current]);
  const allItems = all != null ? [{ value: "", text: all }, ...options] : options;

  // With three or more options, the field spans two columns of the bar and the track fills them (equal-width options),
  // at the height of the other fields (38 px); it never shrinks below the options' text.
  return (
    <fieldset ref={ref} className={`flex min-w-0 flex-col gap-1 text-sm ${allItems.length >= 3 ? "md:col-span-2" : ""} ${className}`}>
      <legend className="mb-1 font-medium text-slate-700 dark:text-slate-300">{label}</legend>
      <div className="segment-track min-h-[38px] w-full min-w-max">
        {allItems.map((o) => (
          <label key={o.value} className="segment">
            <input type="radio" name={name} value={o.value} defaultChecked={o.value === current} onChange={submitOnChange} className="sr-only" />
            {o.text}
          </label>
        ))}
      </div>
    </fieldset>
  );
}

interface SortFieldProps {
  name?: string;
  current: "asc" | "desc";
  /** Text sort: shows A–Z / Z–A instead of Menor / Maior primeiro (smallest / largest first). */
  alphabetical: boolean;
}

/**
 * Reverses the list order. It is a submit button with `name`/`value`, so it also works without
 * JavaScript; `current` is the order in effect (the URL's or the sort's default).
 *
 * With JavaScript, a hidden field keeps the URL's order so it survives a change to another filter.
 * Without JavaScript it does not exist: the native submission would send `ordem` twice.
 */
export function SortField({ name = "ordem", current, alphabetical }: SortFieldProps) {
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
        className="btn min-h-[38px] justify-start"
        title="Inverter a ordem"
      >
        <IconDirection sortDirection={current} />
        {text}
        <span className="sr-only">(inverter a ordem)</span>
      </button>
      {hydrated && fromUrl && <input type="hidden" name={name} value={fromUrl} />}
    </div>
  );
}

// ---------------------------------------------------------------- common options

/** The value is the acronym (e.g. party "PT"); the list shows the name beside it. */
export const acronymOptions = (items: readonly Item[]): SelectOption[] =>
  items.map((i) => ({ value: i.sigla ?? i.id, text: i.sigla ?? i.nome, detail: i.sigla ? i.nome : undefined }));

/** Years with data; the current one is marked as partial (the Chamber is still publishing expense entries). */
export const yearOptions = (years: readonly number[]): SelectOption[] => {
  const current = Number(todayInBrasilia().slice(0, 4));
  return years.map((a) => ({ value: String(a), text: String(a), detail: a === current ? "parcial" : undefined }));
};

/** Chip label from the options (e.g. category id → name). */
export function labelOf(options: readonly SelectOption[], value: string) {
  return options.find((o) => o.value === value)?.text ?? value;
}

/** Builds the chip list from the parameters present in the URL. */
function activeFilters(search: URLSearchParams, definitions: FilterDefinition[]): ActiveFilter[] {
  return definitions.flatMap((d) =>
    search
      .getAll(d.param)
      .filter((v) => v.trim() !== "")
      .map((v) => ({ param: d.param, value: v, label: `${d.label}: ${d.text ? d.text(v) : v}` })),
  );
}
