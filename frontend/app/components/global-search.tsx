/**
 * Global search box (combobox) that suggests deputies, proposals, parties, legislative bodies, fronts and suppliers
 * while typing.
 *
 * @module ~/components/global-search
 * @layer presentation
 */
import { useEffect, useId, useRef, useState } from "react";
import { Form, Link, useFetcher, useNavigate } from "react-router";
import { searchResults, type SearchResult } from "~/lib/search";
import type { loader as searchLoader } from "~/routes/search";
import { IconSearch } from "./icons";

interface GlobalSearchProps {
  large?: boolean;
  autoFocus?: boolean;
  /** Name of the search landmark, to tell it apart from another search on the same page (e.g. "Busca no site"). */
  searchLabel?: string;
}

/**
 * Consecutive suggestions of the same group, each with the index of its first suggestion in the flat list.
 *
 * @param results - The flat list, already in group order.
 */
export function groupSuggestions(results: readonly SearchResult[]): { title: string; first: number; items: SearchResult[] }[] {
  const groups: { title: string; first: number; items: SearchResult[] }[] = [];
  results.forEach((r, i) => {
    const last = groups.at(-1);
    if (last?.title === r.group) last.items.push(r);
    else groups.push({ title: r.group, first: i, items: [r] });
  });

  return groups;
}

/** "1 sugestão", "4 sugestões". */
export const suggestionCount = (n: number) => (n === 1 ? "1 sugestão" : `${n} sugestões`);

/**
 * Global search (combobox): suggests deputies, legislative proposals, parties, legislative bodies, parliamentary
 * fronts and suppliers while typing; Enter with no suggestion selected opens the results page.
 */
export function GlobalSearch({ large = false, autoFocus = false, searchLabel }: GlobalSearchProps) {
  const fetcher = useFetcher<typeof searchLoader>();
  const navigate = useNavigate();
  const id = useId();
  const box = useRef<HTMLDivElement>(null);
  const [text, setText] = useState("");
  const [isOpen, setIsOpen] = useState(false);
  const [active, setActive] = useState(-1);

  const query = text.trim();
  useEffect(() => {
    if (query.length < 2) return;
    const waitTime = setTimeout(() => fetcher.load(`/busca?q=${encodeURIComponent(query)}&limite=4`), 250);
    return () => clearTimeout(waitTime);
    // Only the query triggers the search (fetcher.load changes identity on every render).
  }, [query]);

  const search = fetcher.data?.search;
  const results = query.length >= 2 && search?.texto === query ? searchResults(search) : [];
  const show = isOpen && query.length >= 2;
  const searching = fetcher.state !== "idle" || search?.texto !== query;
  // Read out by the status region below, which exists from the start so the change is announced.
  const status = !show || (results.length === 0 && searching) ? "" : results.length ? suggestionCount(results.length) : "Nada encontrado.";

  function close() {
    setIsOpen(false);
    setActive(-1);
  }

  function go(href: string) {
    close();
    setText("");
    navigate(href);
  }

  function keyboard(e: React.KeyboardEvent<HTMLInputElement>) {
    if (e.key === "ArrowDown" || e.key === "ArrowUp") {
      e.preventDefault();
      setIsOpen(true);
      if (results.length === 0) return;
      // Cycles between -1 (the input) and the suggestions.
      const stride = e.key === "ArrowDown" ? 1 : -1;
      setActive((a) => {
        const nextItem = a + stride;
        if (nextItem < -1) return results.length - 1;
        return nextItem >= results.length ? -1 : nextItem;
      });
    } else if (e.key === "Enter" && active >= 0 && active < results.length) {
      e.preventDefault();
      go(results[active].href);
    } else if (e.key === "Escape" && show) {
      // Closes only the suggestions, not a menu around the search (mobile header).
      e.stopPropagation();
      close();
    }
  }

  const listId = `${id}-lista`;
  const optionId = (i: number) => `${id}-opcao-${i}`;

  return (
    <div
      ref={box}
      className="relative w-full"
      onBlur={(e) => {
        if (!box.current?.contains(e.relatedTarget as Node)) close();
      }}
    >
      <Form action="/busca" method="get" role="search" aria-label={searchLabel} onSubmit={close}>
        <label htmlFor={`${id}-campo`} className="sr-only">
          Buscar deputado, proposição ou partido
        </label>
        <div className="relative">
          <IconSearch className={`pointer-events-none absolute top-1/2 left-3 -translate-y-1/2 text-slate-400 ${large ? "size-5" : "size-4"}`} />
          <input
            id={`${id}-campo`}
            name="q"
            type="search"
            autoComplete="off"
            autoFocus={autoFocus}
            role="combobox"
            aria-expanded={show}
            aria-controls={show ? listId : undefined}
            aria-autocomplete="list"
            aria-activedescendant={active >= 0 && active < results.length ? optionId(active) : undefined}
            placeholder={large ? "Busque um deputado, projeto ou partido" : "Buscar…"}
            value={text}
            maxLength={100}
            onChange={(e) => {
              setText(e.target.value);
              setIsOpen(true);
              setActive(-1);
            }}
            onFocus={() => setIsOpen(true)}
            onKeyDown={keyboard}
            className={`field w-full ${large ? "py-3.5 pl-11 text-base" : "py-1.5 pl-9"}`}
          />
        </div>
      </Form>

      {show && (
        <div className="absolute inset-x-0 top-full z-40 mt-1 max-h-[70vh] overflow-y-auto rounded-xl border border-slate-200 bg-white py-1 shadow-lg dark:border-slate-700 dark:bg-slate-900">
          {/* Grouped options as in the WAI-ARIA listbox example: each group names itself with its header. */}
          <ul id={listId} role="listbox" aria-label="Sugestões">
            {groupSuggestions(results).map((g) => (
              <li key={g.title} role="presentation">
                <ul role="group" aria-labelledby={`${id}-grupo-${g.first}`}>
                  <li id={`${id}-grupo-${g.first}`} role="presentation" className="label px-3 pt-2 pb-1">
                    {g.title}
                  </li>
                  {g.items.map((r, j) => {
                    const i = g.first + j;
                    return (
                      <li key={r.href} role="presentation">
                        <Link
                          id={optionId(i)}
                          role="option"
                          aria-selected={i === active}
                          to={r.href}
                          tabIndex={-1}
                          onClick={(e) => {
                            e.preventDefault();
                            go(r.href);
                          }}
                          onMouseEnter={() => setActive(i)}
                          className={`block px-3 py-1.5 text-sm ${i === active ? "bg-accent-50 ring-2 ring-accent-500 ring-inset dark:bg-accent-950 dark:ring-accent-400" : ""}`}
                        >
                          <span className="font-medium">{r.title}</span>
                          {r.detail && <span className="muted line-clamp-1 text-xs">{r.detail}</span>}
                        </Link>
                      </li>
                    );
                  })}
                </ul>
              </li>
            ))}
          </ul>
          {results.length === 0 && <p className="muted px-3 py-2 text-sm">{searching ? "Buscando…" : "Nada encontrado."}</p>}
          <Link
            to={`/busca?q=${encodeURIComponent(query)}`}
            onClick={close}
            className="link block border-t border-slate-200 px-3 py-2 text-sm dark:border-slate-700"
          >
            Ver todos os resultados para “{query}”
          </Link>
        </div>
      )}
      <p role="status" className="sr-only">
        {status}
      </p>
    </div>
  );
}
