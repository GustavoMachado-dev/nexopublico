/**
 * Field for picking a deputy by name, backed by the global search (deputies group only).
 *
 * @module ~/components/deputy-picker
 * @layer presentation
 */
import { useEffect, useId, useRef, useState } from "react";
import { useFetcher } from "react-router";
import type { loader as searchLoader } from "~/routes/search";
import { IconSearch } from "./icons";

interface DeputyPickerProps {
  onChoose: (id: number) => void;
  remove?: readonly number[];
  label?: string;
}

/** "1 deputado encontrado", "8 deputados encontrados", "Nenhum deputado encontrado.". */
export function deputyCount(n: number) {
  if (n === 0) return "Nenhum deputado encontrado.";

  return n === 1 ? "1 deputado encontrado" : `${n} deputados encontrados`;
}

/**
 * Field for picking a deputy by name (uses the global search, deputies group only). The list closes on Esc and when
 * focus leaves the field and the list; after a choice, focus returns to the field and the addition is announced.
 */
export function DeputyPicker({ onChoose, remove = [], label = "Adicionar deputado" }: DeputyPickerProps) {
  const fetcher = useFetcher<typeof searchLoader>();
  const id = useId();
  const box = useRef<HTMLDivElement>(null);
  const field = useRef<HTMLInputElement>(null);
  const [text, setText] = useState("");
  const [isOpen, setIsOpen] = useState(false);
  const [added, setAdded] = useState("");
  const query = text.trim();

  useEffect(() => {
    if (query.length < 2) return;
    const waitTime = setTimeout(() => fetcher.load(`/busca?q=${encodeURIComponent(query)}&limite=8`), 250);
    return () => clearTimeout(waitTime);
    // Only the query triggers the search (fetcher.load changes identity on every render).
  }, [query]);

  const search = fetcher.data?.search;
  const options = query.length >= 2 && search?.texto === query ? search.deputados.filter((d) => !remove.includes(Number(d.id))) : [];
  const searching = fetcher.state !== "idle" || search?.texto !== query;
  const show = isOpen && query.length >= 2;
  const listId = `${id}-opcoes`;
  const status = added || (show && !searching ? deputyCount(options.length) : "");

  return (
    <div
      ref={box}
      className="relative w-full max-w-sm"
      onBlur={(e) => {
        if (!box.current?.contains(e.relatedTarget as Node)) setIsOpen(false);
      }}
      onKeyDown={(e) => {
        if (e.key !== "Escape" || !show) return;
        e.preventDefault();
        setIsOpen(false);
        field.current?.focus();
      }}
    >
      <label htmlFor={id} className="mb-1 block text-sm font-medium">
        {label}
      </label>
      <div className="relative">
        <IconSearch className="pointer-events-none absolute top-1/2 left-3 -translate-y-1/2 text-slate-400" />
        <input
          ref={field}
          id={id}
          type="search"
          autoComplete="off"
          placeholder="Digite o nome"
          value={text}
          onChange={(e) => {
            setText(e.target.value);
            setIsOpen(true);
            setAdded("");
          }}
          onFocus={() => setIsOpen(true)}
          className="field w-full pl-9"
          aria-controls={show ? listId : undefined}
        />
      </div>
      {show && (
        <ul
          id={listId}
          aria-label="Deputados encontrados"
          className="absolute inset-x-0 top-full z-30 mt-1 max-h-72 overflow-y-auto rounded-xl border border-slate-200 bg-white py-1 shadow-lg dark:border-slate-700 dark:bg-slate-900"
        >
          {options.map((d) => (
            <li key={d.id}>
              <button
                type="button"
                className="block w-full px-3 py-1.5 text-left text-sm outline-offset-[-2px] hover:bg-accent-50 dark:hover:bg-accent-950"
                onClick={() => {
                  setText("");
                  setIsOpen(false);
                  // Worded without gender: the search does not say whether it is a deputado or a deputada.
                  setAdded(`Você adicionou ${d.nome}`);
                  onChoose(Number(d.id));
                  field.current?.focus();
                }}
              >
                {d.nome}
              </button>
            </li>
          ))}
          {options.length === 0 && <li className="muted px-3 py-1.5 text-sm">{searching ? "Buscando…" : "Nenhum deputado encontrado."}</li>}
        </ul>
      )}
      <p role="status" className="sr-only">
        {status}
      </p>
    </div>
  );
}
