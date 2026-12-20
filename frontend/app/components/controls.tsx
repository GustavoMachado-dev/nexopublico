/**
 * Custom controls (select, menu, calendar). They all open a dropdown panel in the browser's top layer
 * (popover), so they never end up behind a neighboring card.
 *
 * Without JavaScript, and on mobile, each control uses the equivalent native element: the GET form keeps
 * working and the phone shows the system picker, which is the most comfortable option there.
 *
 * @module ~/components/controls
 * @layer presentation
 */
import { useCallback, useEffect, useId, useLayoutEffect, useRef, useState, useSyncExternalStore, type ComponentType, type SVGProps } from "react";
import { data } from "~/lib/format";
import { todayInBrasilia, monthStart, addDays, addMonths } from "~/lib/dates";
import { useHydrated } from "~/lib/use-hydrated";
import { IconAgenda, IconSearch, IconChevron, IconPlus, IconOk } from "./icons";

// ---------------------------------------------------------------- dropdown panel

interface PanelProps {
  align?: "start" | "end";
}

/** Opens and closes a panel anchored to its trigger: below it (or above, when out of room); closes on outside click. */
export function usePanel<G extends HTMLElement = HTMLButtonElement>({ align = "start" }: PanelProps = {}) {
  const [isOpen, setIsOpen] = useState(false);
  const trigger = useRef<G>(null);
  const panel = useRef<HTMLDivElement>(null);

  const place = useCallback(() => {
    const g = trigger.current?.getBoundingClientRect();
    const p = panel.current;
    if (!g || !p) return;
    p.style.minWidth = `${g.width}px`;
    const { offsetWidth: width, offsetHeight: height } = p;
    const below = window.innerHeight - g.bottom;
    const upward = below < height + 12 && g.top > below;
    p.style.top = `${upward ? Math.max(8, g.top - height - 6) : g.bottom + 6}px`;
    // Usable width, excluding the scrollbar. Without room on the right, aligns to the trigger's right edge.
    const util = document.documentElement.clientWidth;
    let left = align === "end" ? g.right - width : g.left;
    if (left + width > util - 8) left = g.right - width;
    p.style.left = `${Math.max(8, Math.min(left, util - width - 8))}px`;
  }, [align]);

  const close = useCallback((returnFocus = true) => {
    setIsOpen(false);
    if (returnFocus) trigger.current?.focus();
  }, []);

  useLayoutEffect(() => {
    const p = panel.current;
    if (!p) return;
    if (!isOpen) {
      if (p.matches(":popover-open")) p.hidePopover();
      return;
    }
    p.showPopover();
    place();
    const outside = (e: PointerEvent) => {
      const target = e.target as Node;
      if (!p.contains(target) && !trigger.current?.contains(target)) close(false);
    };
    document.addEventListener("pointerdown", outside);
    window.addEventListener("resize", place);
    window.addEventListener("scroll", place, true);
    return () => {
      document.removeEventListener("pointerdown", outside);
      window.removeEventListener("resize", place);
      window.removeEventListener("scroll", place, true);
    };
  }, [isOpen, place, close]);

  return { isOpen, open: () => setIsOpen(true), close, toggle: () => setIsOpen((a) => !a), trigger, panel, position: place };
}

/** Attributes of the panel element (manual popover, outside the flow and the visual rule for dialog popovers). */
export const panelAttributes = { popover: "manual", "data-dropdown": "" } as const;

const narrowScreen = "(max-width: 767px)";

/** Mobile: the controls use the native element. */
function useNarrowScreen() {
  return useSyncExternalStore(
    (notify) => {
      const m = matchMedia(narrowScreen);
      m.addEventListener("change", notify);
      return () => m.removeEventListener("change", notify);
    },
    () => matchMedia(narrowScreen).matches,
    () => false,
  );
}

/** Uses the native control: in the server HTML (without JavaScript) and on mobile. */
export function useNative() {
  const hydrated = useHydrated();
  const narrow = useNarrowScreen();

  return !hydrated || narrow;
}

// ---------------------------------------------------------------- select

/** One option of a select: value, visible text and an optional second line. */
export type SelectOption = {
  value: string;
  text: string;
  /** Subtle second line in the list (e.g. the party name next to its acronym, "parcial" for a year). */
  detail?: string;
};

const normalize = (s: string) =>
  s
    .toLocaleLowerCase("pt-BR")
    .normalize("NFD")
    .replace(/\p{Diacritic}/gu, "");

interface SingleSelectProps {
  label: string;
  options: readonly SelectOption[];
  value: string;
  onValueChange?: (value: string, form: HTMLFormElement | null) => void;
  name?: string;
  /** First option, with no filter (empty value). `null`: no such option. */
  all?: string | null;
  search?: boolean;
  columns?: number;
  /** "row": label beside the control, for standalone filters at the top of the page. */
  arrangement?: "column" | "row";
  visibleLabel?: boolean;
  /** Without JavaScript, requires a choice before submitting (the `all` option becomes a prompt). */
  required?: boolean;
  /** Marks the control invalid and points to the error message (id), for form validation. */
  invalid?: boolean;
  describedBy?: string;
  className?: string;
}

/**
 * Single-option select. Long lists get a search box (accent-insensitive); `columns` lays the options out in a
 * grid (years). Keyboard: arrows, Home/End, PageUp/PageDown, Enter, Esc and, without search, typing jumps to
 * the option.
 *
 * The value goes into a form field named `name`. `onValueChange` receives the form, for callers that submit on change.
 */
export function SingleSelect({
  label,
  options,
  value,
  onValueChange,
  name,
  all = "Todos",
  search = options.length > 12,
  columns,
  arrangement = "column",
  visibleLabel = true,
  required = false,
  invalid = false,
  describedBy,
  className = "",
}: SingleSelectProps) {
  const id = useId();
  const isNative = useNative();
  const [current, setCurrent] = useState(value);
  // Follows the outside value (URL, browser back) without remounting the form.
  useEffect(() => setCurrent(value), [value]);

  const allItems: SelectOption[] = all != null ? [{ value: "", text: all }, ...options] : [...options];
  const chosen = allItems.find((o) => o.value === current);
  const labelClass = visibleLabel ? "font-medium text-slate-700 dark:text-slate-300" : "sr-only";
  const rootClass = `flex text-sm ${arrangement === "row" ? "items-center gap-2" : "min-w-0 flex-col gap-1"} ${className}`;
  const fieldClass = arrangement === "row" ? "py-1.5" : "";

  if (isNative) {
    return (
      <div className={rootClass}>
        <label htmlFor={id} className={arrangement === "row" && visibleLabel ? "muted" : labelClass}>
          {label}
        </label>
        <select
          id={id}
          name={name}
          value={current}
          required={required}
          aria-invalid={invalid || undefined}
          aria-describedby={describedBy}
          onChange={(e) => {
            setCurrent(e.target.value);
            onValueChange?.(e.target.value, e.currentTarget.form);
          }}
          className={`field ${fieldClass}`}
        >
          {allItems.map((o) => (
            <option key={o.value} value={o.value} disabled={required && o.value === ""}>
              {o.detail ? `${o.text} — ${o.detail}` : o.text}
            </option>
          ))}
        </select>
      </div>
    );
  }

  return (
    <Dropdown
      id={id}
      label={label}
      everyOne={allItems}
      current={current}
      chosen={chosen}
      name={name}
      search={search && !columns}
      columns={columns}
      empty={current === "" && all != null}
      rootClass={rootClass}
      labelClass={arrangement === "row" && visibleLabel ? "muted" : labelClass}
      fieldClass={fieldClass}
      required={required}
      invalid={invalid}
      describedBy={describedBy}
      choose={(v, form) => {
        setCurrent(v);
        onValueChange?.(v, form);
      }}
    />
  );
}

interface DropdownProps {
  id: string;
  label: string;
  everyOne: SelectOption[];
  current: string;
  chosen: SelectOption | undefined;
  name?: string;
  search: boolean;
  columns?: number;
  empty: boolean;
  rootClass: string;
  labelClass: string;
  fieldClass: string;
  required: boolean;
  invalid: boolean;
  describedBy?: string;
  choose: (value: string, form: HTMLFormElement | null) => void;
}

function Dropdown({
  id,
  label,
  everyOne: allItems,
  current,
  chosen,
  name,
  search,
  columns,
  empty,
  rootClass,
  labelClass,
  fieldClass,
  required,
  invalid,
  describedBy,
  choose,
}: DropdownProps) {
  const { isOpen, open, close, toggle, trigger, panel, position: place } = usePanel();
  const entry = useRef<HTMLInputElement>(null);
  const searchField = useRef<HTMLInputElement>(null);
  const items = useRef<HTMLDivElement>(null);
  const [filter, setFilter] = useState("");
  const [active, setActive] = useState(0);
  const typed = useRef({ text: "", until: 0 });

  const searchTerm = normalize(filter.trim());
  const visibleItems = searchTerm ? allItems.filter((o) => normalize(`${o.text} ${o.detail ?? ""}`).includes(searchTerm)) : allItems;
  const optionId = (i: number) => `${id}-op-${i}`;

  // On open: clears the search, marks the selected option and moves focus into the panel.
  useLayoutEffect(() => {
    if (!isOpen) return;
    setFilter("");
    setActive(
      Math.max(
        0,
        allItems.findIndex((o) => o.value === current),
      ),
    );
    (searchField.current ?? items.current)?.focus();
  }, [isOpen]);

  useEffect(() => {
    if (isOpen) document.getElementById(optionId(active))?.scrollIntoView({ block: "nearest" });
  }, [isOpen, active]);

  // The search changes the list's height: reposition it (it may need to open upwards).
  useLayoutEffect(() => {
    if (isOpen) place();
  }, [isOpen, visibleItems.length, place]);

  function confirmAction(i: number) {
    const o = visibleItems[i];
    if (!o) return;
    // The form field receives the value before whoever submits the form reads it.
    if (entry.current) entry.current.value = o.value;
    close();
    choose(o.value, entry.current?.form ?? trigger.current?.closest("form") ?? null);
  }

  function keys(e: React.KeyboardEvent) {
    const lastItem = visibleItems.length - 1;
    const stride = columns ?? 1;
    const move = (i: number) => setActive(Math.max(0, Math.min(lastItem, i)));
    switch (e.key) {
      case "ArrowDown":
        e.preventDefault();
        return move(active + stride);
      case "ArrowUp":
        e.preventDefault();
        return move(active - stride);
      case "ArrowRight":
        if (columns) {
          e.preventDefault();
          move(active + 1);
        }
        return;
      case "ArrowLeft":
        if (columns) {
          e.preventDefault();
          move(active - 1);
        }
        return;
      case "PageDown":
        e.preventDefault();
        return move(active + 8);
      case "PageUp":
        e.preventDefault();
        return move(active - 8);
      case "Home":
        if (!search) {
          e.preventDefault();
          move(0);
        }
        return;
      case "End":
        if (!search) {
          e.preventDefault();
          move(lastItem);
        }
        return;
      case "Enter":
        e.preventDefault();
        return confirmAction(active);
      case " ":
        if (!search) {
          e.preventDefault();
          confirmAction(active);
        }
        return;
      case "Escape":
        e.preventDefault();
        return close();
      case "Tab":
        return close(false);
    }
    // Without search, typing jumps to the option that starts with the text (as in the native select).
    if (!search && e.key.length === 1 && !e.ctrlKey && !e.metaKey) {
      const now = Date.now();
      const d = typed.current;
      d.text = (now < d.until ? d.text : "") + normalize(e.key);
      d.until = now + 700;
      const i = visibleItems.findIndex((o) => normalize(o.text).startsWith(d.text));
      if (i >= 0) setActive(i);
    }
  }

  const labelId = `${id}-rotulo`;
  const valueId = `${id}-valor`;
  const listId = `${id}-lista`;
  const withFocus = isOpen && visibleItems.length > 0 ? optionId(active) : undefined;

  return (
    <div className={rootClass}>
      <span id={labelId} className={labelClass}>
        {label}
      </span>
      <button
        ref={trigger}
        type="button"
        aria-haspopup="listbox"
        aria-expanded={isOpen}
        aria-controls={isOpen ? listId : undefined}
        aria-labelledby={`${labelId} ${valueId}`}
        aria-required={required || undefined}
        aria-invalid={invalid || undefined}
        aria-describedby={describedBy}
        onClick={toggle}
        onKeyDown={(e) => {
          if (["ArrowDown", "ArrowUp", "Enter", " "].includes(e.key)) {
            e.preventDefault();
            open();
          }
        }}
        className={`field flex items-center gap-2 text-left aria-expanded:border-accent-500 aria-expanded:ring-3 aria-expanded:ring-accent-500/20 ${fieldClass}`}
      >
        <span id={valueId} className={`min-w-0 flex-1 truncate ${empty ? "text-slate-500 dark:text-slate-400" : ""}`}>
          {chosen?.text ?? current}
        </span>
        <IconChevron className={`text-slate-400 transition-transform motion-reduce:transition-none ${isOpen ? "rotate-180" : ""}`} />
      </button>
      {name && <input ref={entry} type="hidden" name={name} value={current} />}

      <div ref={panel} {...panelAttributes} className="dropdown-panel">
        {search && (
          <div className="relative border-b border-slate-200 p-1 pb-1.5 dark:border-slate-700">
            <IconSearch className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-slate-400" />
            <input
              ref={searchField}
              type="text"
              value={filter}
              onChange={(e) => {
                setFilter(e.target.value);
                setActive(0);
              }}
              onKeyDown={keys}
              role="combobox"
              aria-expanded={isOpen}
              aria-controls={isOpen ? listId : undefined}
              aria-activedescendant={withFocus}
              aria-autocomplete="list"
              aria-label={`Filtrar ${label.toLowerCase()}`}
              placeholder={`Filtrar ${label.toLowerCase()}`}
              autoComplete="off"
              className="w-full rounded-md border border-slate-200 bg-slate-50 py-1.5 pr-2 pl-8 text-sm outline-none focus:border-accent-500 dark:border-slate-700 dark:bg-slate-800"
            />
          </div>
        )}
        <div
          ref={items}
          id={listId}
          role="listbox"
          tabIndex={-1}
          aria-labelledby={labelId}
          aria-activedescendant={search ? undefined : withFocus}
          onKeyDown={search ? undefined : keys}
          // Clicking an option does not take focus away from the search box/list.
          onPointerDown={(e) => e.preventDefault()}
          className={`max-h-72 overflow-y-auto outline-none ${columns ? "grid gap-1 p-1" : "min-w-56 py-0.5"}`}
          style={columns ? { gridTemplateColumns: `repeat(${columns}, minmax(4rem, 1fr))` } : undefined}
        >
          {visibleItems.map((o, i) => (
            <div
              key={o.value}
              id={optionId(i)}
              role="option"
              aria-selected={o.value === current}
              onClick={() => confirmAction(i)}
              onPointerMove={() => i !== active && setActive(i)}
              className={optionClass(Boolean(columns), i === active, o.value === current)}
            >
              {columns ? (
                <>
                  <span className="tabular-nums">{o.text}</span>
                  {o.detail && <span className="text-[10px] leading-none font-medium opacity-80">{o.detail}</span>}
                </>
              ) : (
                <>
                  <span className={o.detail ? "min-w-12 font-semibold" : ""}>{o.text}</span>
                  {o.detail && <span className="min-w-0 flex-1 truncate text-xs text-slate-500 dark:text-slate-400">{o.detail}</span>}
                  <IconOk className={`ml-auto ${o.value === current ? "" : "invisible"}`} />
                </>
              )}
            </div>
          ))}
          {visibleItems.length === 0 && (
            <p className="px-3 py-2 text-sm text-slate-500 dark:text-slate-400" role="status">
              Nada encontrado para “{filter}”.
            </p>
          )}
        </div>
      </div>
    </div>
  );
}

function optionClass(grid: boolean, active: boolean, chosen: boolean) {
  const base = grid
    ? "grid h-11 cursor-pointer place-content-center justify-items-center gap-0.5 rounded-md text-sm font-medium"
    : "flex cursor-pointer items-center gap-2 rounded-md px-2.5 py-1.5 text-sm";
  if (grid && chosen) return `${base} bg-accent-700 text-white dark:bg-accent-500 dark:text-slate-950 ${active ? "ring-2 ring-accent-300" : ""}`;
  // The active option (keyboard focus via aria-activedescendant) gets a ring, with the background as reinforcement.
  const background = active ? "bg-slate-100 ring-2 ring-accent-500 ring-inset dark:bg-slate-800 dark:ring-accent-400" : "";
  const color = chosen ? "font-medium text-accent-700 dark:text-accent-300" : "";
  return `${base} ${background} ${color}`;
}

// ---------------------------------------------------------------- action menu

/** Item of an actions menu: a link, a button or a separator. */
export type MenuItem =
  | {
      text: string;
      icon: ComponentType<SVGProps<SVGSVGElement>>;
      /** May return a short confirmation, announced next to the button (e.g. "Link copiado"). */
      onSelect: () => void | string | Promise<void | string>;
      disabled?: boolean;
    }
  | "separator";

interface MenuProps {
  label?: string;
  items: readonly MenuItem[];
}

/** "Mais" (more) button with the page's actions. Keyboard: arrows, Home/End, Enter and Esc. */
export function Menu({ label = "Mais", items }: MenuProps) {
  const id = useId();
  const { isOpen, open, close, toggle, trigger, panel } = usePanel({ align: "end" });
  const [warning, setWarning] = useState("");
  const focus = useRef<"first" | "last">("first");
  const options = () => [...(panel.current?.querySelectorAll<HTMLButtonElement>("[role=menuitem]:not(:disabled)") ?? [])];

  useLayoutEffect(() => {
    if (isOpen) (focus.current === "first" ? options()[0] : options().at(-1))?.focus();
  }, [isOpen]);

  useEffect(() => {
    if (!warning) return;
    const t = setTimeout(() => setWarning(""), 2500);
    return () => clearTimeout(t);
  }, [warning]);

  async function choose(item: Exclude<MenuItem, "separator">) {
    close();
    const reply = await item.onSelect();
    if (reply) setWarning(reply);
  }

  function keys(e: React.KeyboardEvent) {
    const items = options();
    const i = items.indexOf(document.activeElement as HTMLButtonElement);
    const go = (n: number) => items[(n + items.length) % items.length]?.focus();
    if (e.key === "ArrowDown") go(i + 1);
    else if (e.key === "ArrowUp") go(i - 1);
    else if (e.key === "Home") go(0);
    else if (e.key === "End") go(items.length - 1);
    else if (e.key === "Escape") close();
    else if (e.key === "Tab") return close(false);
    else return;
    e.preventDefault();
  }

  return (
    <div className="flex items-center gap-2">
      <span role="status" className="text-xs font-medium text-accent-700 dark:text-accent-300">
        {warning}
      </span>
      <button
        ref={trigger}
        type="button"
        aria-haspopup="menu"
        aria-expanded={isOpen}
        aria-controls={isOpen ? id : undefined}
        onClick={toggle}
        onKeyDown={(e) => {
          if (e.key === "ArrowDown" || e.key === "ArrowUp") {
            e.preventDefault();
            focus.current = e.key === "ArrowDown" ? "first" : "last";
            open();
          }
        }}
        className="btn"
      >
        <IconPlus /> {label}
      </button>
      <div ref={panel} {...panelAttributes} className="dropdown-panel">
        <div id={id} role="menu" aria-label={label} onKeyDown={keys} className="min-w-56">
          {items.map((item, i) =>
            item === "separator" ? (
              <div key={i} role="separator" className="mx-1.5 my-1 h-px bg-slate-100 dark:bg-slate-800" />
            ) : (
              <button
                key={item.text}
                type="button"
                role="menuitem"
                tabIndex={-1}
                disabled={item.disabled}
                onClick={() => choose(item)}
                className="flex w-full items-center gap-2.5 rounded-md px-2.5 py-2 text-left text-sm outline-none hover:bg-slate-100 focus:bg-slate-100 focus-visible:ring-2 focus-visible:ring-accent-500 focus-visible:ring-inset disabled:opacity-40 dark:hover:bg-slate-800 dark:focus:bg-slate-800 dark:focus-visible:ring-accent-400"
              >
                <item.icon className="text-slate-500 dark:text-slate-400" />
                {item.text}
              </button>
            ),
          )}
        </div>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------- date range (calendar)

/** Preset period of the period picker ("Este mês", "Últimos 12 meses"). */
export type Shortcut = { text: string; start: string; end: string };

const MONTHS = ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"];
const INITIALS = ["D", "S", "T", "Q", "Q", "S", "S"];
const DAYS = ["domingo", "segunda", "terça", "quarta", "quinta", "sexta", "sábado"];

/** Common shortcuts, counted from today (Brasília time). */
export function periodShortcuts(today = todayInBrasilia()): Shortcut[] {
  return [
    { text: "Últimos 7 dias", start: addDays(today, -6), end: today },
    { text: "Últimos 30 dias", start: addDays(today, -29), end: today },
    { text: "Últimos 90 dias", start: addDays(today, -89), end: today },
    { text: "Este ano", start: `${today.slice(0, 4)}-01-01`, end: today },
    { text: "Ano passado", start: `${Number(today.slice(0, 4)) - 1}-01-01`, end: `${Number(today.slice(0, 4)) - 1}-12-31` },
  ];
}

const weekday = (day: string) => new Date(`${day}T00:00:00Z`).getUTCDay();

interface PeriodPickerProps {
  label: string;
  names: [inicio: string, fim: string];
  value: [inicio: string, fim: string];
  onValueChange: (start: string, end: string, form: HTMLFormElement | null) => void;
  /** Text when no range is chosen (e.g. the page's default, "Últimos 90 dias"). */
  empty?: string;
  shortcuts?: Shortcut[];
}

/**
 * Date range ("YYYY-MM-DD"): a field that opens two months side by side plus shortcuts. The first click
 * marks the start, the second the end. Keyboard in the grid: arrows (day/week), PageUp/PageDown (month),
 * Home/End (week), Enter, Esc. Days after today are disabled.
 *
 * Custom version only: callers decide on the native one with useNative (see PeriodField).
 */
export function PeriodPicker({ label, names, value, onValueChange, empty = "Qualquer data", shortcuts = periodShortcuts() }: PeriodPickerProps) {
  const id = useId();
  const today = todayInBrasilia();
  const { isOpen, toggle, close, trigger, panel, position: place } = usePanel();
  const fields = useRef<HTMLDivElement>(null);
  const grid = useRef<HTMLDivElement>(null);
  // Draft while the panel is open; only goes into the form once the range is complete.
  const [start, setStart] = useState(value[0]);
  const [end, setEnd] = useState(value[1]);
  const [preview, setPreview] = useState("");
  const [focus, setFocus] = useState(value[1] || value[0] || today);
  const [base, setBase] = useState(monthStart(focus, -1));
  const focusAfter = useRef(false);

  useEffect(() => {
    setStart(value[0]);
    setEnd(value[1]);
  }, [value[0], value[1]]);

  useLayoutEffect(() => {
    if (!isOpen) return;
    const target = value[1] || value[0] || today;
    setStart(value[0]);
    setEnd(value[1]);
    setPreview("");
    setFocus(target);
    setBase(monthStart(target, -1));
    focusAfter.current = true;
  }, [isOpen]);

  useLayoutEffect(() => {
    if (!isOpen) return;
    place();
    if (focusAfter.current) {
      grid.current?.querySelector<HTMLButtonElement>(`[data-dia="${focus}"]`)?.focus();
      focusAfter.current = false;
    }
  });

  function apply(newStart: string, newEnd: string) {
    const [a, b] = fields.current?.querySelectorAll("input") ?? [];
    if (a) a.value = newStart;
    if (b) b.value = newEnd;
    setStart(newStart);
    setEnd(newEnd);
    close();
    onValueChange(newStart, newEnd, trigger.current?.closest("form") ?? null);
  }

  function chooseDay(day: string) {
    if (day > today) return;
    setFocus(day);
    setPreview("");
    if (!start || end) {
      setStart(day);
      setEnd("");
    } else if (day < start) {
      setStart(day);
    } else {
      apply(start, day);
    }
  }

  function moveFocus(day: string) {
    const newValue = day > today ? today : day;
    setFocus(newValue);
    // Keeps the day within one of the two visible months.
    if (newValue < base) setBase(monthStart(newValue));
    else if (newValue >= monthStart(base, 2)) setBase(monthStart(newValue, -1));
    focusAfter.current = true;
  }

  function keys(e: React.KeyboardEvent) {
    if (e.key === "Escape") {
      e.preventDefault();
      return close();
    }
    if (!(e.target as HTMLElement).dataset?.dia) return;
    const stepList: Record<string, number> = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7 };
    if (e.key in stepList) moveFocus(addDays(focus, stepList[e.key]));
    else if (e.key === "PageUp") moveFocus(addMonths(focus, -1));
    else if (e.key === "PageDown") moveFocus(addMonths(focus, 1));
    else if (e.key === "Home") moveFocus(addDays(focus, -weekday(focus)));
    else if (e.key === "End") moveFocus(addDays(focus, 6 - weekday(focus)));
    else if (e.key === "Enter" || e.key === " ") chooseDay(focus);
    else return;
    e.preventDefault();
  }

  // While choosing the end, the range follows the mouse.
  const rangeEnd = end || (start && preview >= start ? preview : "");
  const text =
    value[0] && value[1]
      ? `${data(value[0])} – ${data(value[1])}`
      : value[0]
        ? `Desde ${data(value[0])}`
        : value[1]
          ? `Até ${data(value[1])}`
          : empty;
  const activeShortcut = shortcuts.findIndex((a) => a.start === value[0] && a.end === value[1]);
  const labelId = `${id}-rotulo`;

  return (
    <div className="flex min-w-0 flex-col gap-1 text-sm">
      <span id={labelId} className="font-medium text-slate-700 dark:text-slate-300">
        {label}
      </span>
      <button
        ref={trigger}
        type="button"
        aria-haspopup="dialog"
        aria-expanded={isOpen}
        aria-labelledby={`${labelId} ${id}-valor`}
        onClick={toggle}
        className="field flex items-center gap-2 text-left aria-expanded:border-accent-500 aria-expanded:ring-3 aria-expanded:ring-accent-500/20"
      >
        <IconAgenda className="text-slate-400" />
        <span
          id={`${id}-valor`}
          className={`min-w-0 flex-1 truncate tabular-nums ${value[0] || value[1] ? "" : "text-slate-500 dark:text-slate-400"}`}
        >
          {text}
        </span>
        <IconChevron className={`text-slate-400 transition-transform motion-reduce:transition-none ${isOpen ? "rotate-180" : ""}`} />
      </button>
      <div ref={fields} hidden>
        <input type="hidden" name={names[0]} value={value[0]} readOnly />
        <input type="hidden" name={names[1]} value={value[1]} readOnly />
      </div>

      <div
        ref={panel}
        {...panelAttributes}
        role="dialog"
        aria-label={`Escolher ${label.toLowerCase()}`}
        className="dropdown-panel"
        onKeyDown={keys}
        // Tab out of the panel closes it. A null target (a day re-rendered, a click on text) is not leaving.
        onBlur={(e) => {
          const target = e.relatedTarget as Node | null;
          if (target && !e.currentTarget.contains(target) && !trigger.current?.contains(target)) close(false);
        }}
      >
        <div className="flex gap-4 p-2">
          <div className="flex w-36 flex-col gap-0.5 border-r border-slate-200 pr-3 dark:border-slate-700" role="group" aria-label="Atalhos">
            {shortcuts.map((a, i) => (
              <button
                key={a.text}
                type="button"
                aria-pressed={i === activeShortcut}
                onClick={() => apply(a.start, a.end)}
                className="rounded-md px-2 py-1.5 text-left text-sm hover:bg-slate-100 aria-pressed:bg-accent-50 aria-pressed:font-medium aria-pressed:text-accent-800 dark:hover:bg-slate-800 dark:aria-pressed:bg-accent-950 dark:aria-pressed:text-accent-200"
              >
                {a.text}
              </button>
            ))}
          </div>
          <div ref={grid} className="flex gap-5" onPointerLeave={() => setPreview("")}>
            {[0, 1].map((n) => (
              <Month
                key={n}
                first={monthStart(base, n)}
                today={today}
                start={start}
                rangeEnd={rangeEnd}
                focus={focus}
                previous={n === 0 ? () => setBase(monthStart(base, -1)) : undefined}
                nextItem={n === 1 ? () => setBase(monthStart(base, 1)) : undefined}
                choose={chooseDay}
                pass={(day) => start && !end && setPreview(day)}
              />
            ))}
          </div>
        </div>
        <div className="flex items-center justify-between gap-3 border-t border-slate-200 px-2 pt-2 pb-1 text-xs text-slate-500 dark:border-slate-700 dark:text-slate-400">
          <span aria-live="polite">{start && !end ? `Início em ${data(start)}. Escolha a data final.` : "Escolha o primeiro e o último dia."}</span>
          <button type="button" className="btn py-1 text-xs" onClick={() => apply("", "")} disabled={!value[0] && !value[1]}>
            Limpar
          </button>
        </div>
      </div>
    </div>
  );
}

interface MonthProps {
  first: string;
  today: string;
  start: string;
  rangeEnd: string;
  focus: string;
  previous?: () => void;
  nextItem?: () => void;
  choose: (day: string) => void;
  pass: (day: string) => void;
}

function Month({ first, today, start, rangeEnd, focus, previous, nextItem, choose, pass }: MonthProps) {
  const [year, month] = first.split("-").map(Number);
  const total = new Date(Date.UTC(year, month, 0)).getUTCDate();
  const emptyItems = new Date(Date.UTC(year, month - 1, 1)).getUTCDay();
  const days = Array.from({ length: total }, (_, i) => `${first.slice(0, 8)}${String(i + 1).padStart(2, "0")}`);
  const arrow = "grid size-7 place-items-center rounded-md border border-slate-200 hover:bg-slate-100 dark:border-slate-700 dark:hover:bg-slate-800";

  return (
    <div className="w-[252px]">
      <div className="mb-1.5 flex h-8 items-center justify-between font-semibold">
        {previous ? (
          <button type="button" onClick={previous} className={arrow} aria-label="Mês anterior">
            <IconChevron side="left" />
          </button>
        ) : (
          <span className="size-7" />
        )}
        <span>
          {MONTHS[month - 1]} {year}
        </span>
        {nextItem ? (
          <button type="button" onClick={nextItem} className={arrow} aria-label="Próximo mês">
            <IconChevron side="right" />
          </button>
        ) : (
          <span className="size-7" />
        )}
      </div>
      {/* A group, not a grid: there are no rows and cells, and each day button carries its full date. */}
      <div className="grid grid-cols-7 gap-y-0.5" role="group" aria-label={`${MONTHS[month - 1]} de ${year}`}>
        {INITIALS.map((s, i) => (
          <span
            key={i}
            title={DAYS[i]}
            aria-hidden="true"
            className="grid h-6 place-items-center text-[0.6875rem] font-semibold text-slate-500 dark:text-slate-400"
          >
            {s}
          </span>
        ))}
        {Array.from({ length: emptyItems }, (_, i) => (
          <span key={`v${i}`} />
        ))}
        {days.map((day) => {
          const future = day > today;
          const isStart = day === start;
          const isEnd = day === rangeEnd;
          const inRange = start && rangeEnd && day > start && day < rangeEnd;
          const tip = isStart || isEnd;
          return (
            <button
              key={day}
              type="button"
              data-dia={day}
              tabIndex={day === focus ? 0 : -1}
              aria-label={`${Number(day.slice(8))} de ${MONTHS[month - 1]} de ${year}`}
              aria-pressed={tip}
              aria-disabled={future || undefined}
              aria-current={day === today ? "date" : undefined}
              onClick={() => choose(day)}
              onPointerEnter={() => !future && pass(day)}
              className={[
                "relative h-9 text-[13px] tabular-nums outline-offset-[-2px]",
                future ? "cursor-not-allowed text-slate-300 dark:text-slate-600" : "cursor-pointer",
                tip
                  ? "bg-accent-700 font-semibold text-white focus-visible:outline-white dark:bg-accent-500 dark:text-slate-950 dark:focus-visible:outline-slate-950"
                  : inRange
                    ? "bg-accent-100 dark:bg-accent-900"
                    : future
                      ? ""
                      : "hover:bg-slate-100 dark:hover:bg-slate-800",
                isStart && isEnd
                  ? "rounded-md"
                  : isStart
                    ? rangeEnd
                      ? "rounded-l-md"
                      : "rounded-md"
                    : isEnd
                      ? "rounded-r-md"
                      : inRange
                        ? ""
                        : "rounded-md",
                day === today && !tip ? "font-bold text-accent-700 dark:text-accent-300" : "",
              ].join(" ")}
            >
              {Number(day.slice(8))}
            </button>
          );
        })}
      </div>
    </div>
  );
}
