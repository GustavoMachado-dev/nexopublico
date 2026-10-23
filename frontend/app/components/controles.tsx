import {
  useCallback,
  useEffect,
  useId,
  useLayoutEffect,
  useRef,
  useState,
  useSyncExternalStore,
  type ComponentType,
  type SVGProps,
} from "react";
import { data } from "~/lib/formato";
import { hojeEmBrasilia, inicioDoMes, somarDias, somarMeses } from "~/lib/datas";
import { useHidratado } from "~/lib/use-hidratado";
import { IconeAgenda, IconeBusca, IconeChevron, IconeMais, IconeOk } from "./icones";

/**
 * Controles customizados (seleção, menu, calendário). Todos abrem um painel suspenso na camada superior
 * do navegador (popover), para nunca ficar atrás de um cartão vizinho.
 *
 * Sem JavaScript, e no celular, cada controle usa o elemento nativo equivalente: o formulário GET continua
 * funcionando e o celular mostra o seletor do sistema, que é o mais confortável ali.
 */

// ---------------------------------------------------------------- painel suspenso

/** Abre e fecha um painel ancorado ao gatilho: posiciona abaixo (ou acima, sem espaço) e fecha ao clicar fora. */
export function usePainel<G extends HTMLElement = HTMLButtonElement>({ alinhar = "inicio" }: { alinhar?: "inicio" | "fim" } = {}) {
  const [aberto, setAberto] = useState(false);
  const gatilho = useRef<G>(null);
  const painel = useRef<HTMLDivElement>(null);

  const posicionar = useCallback(() => {
    const g = gatilho.current?.getBoundingClientRect();
    const p = painel.current;
    if (!g || !p) return;
    p.style.minWidth = `${g.width}px`;
    const { offsetWidth: largura, offsetHeight: altura } = p;
    const abaixo = window.innerHeight - g.bottom;
    const paraCima = abaixo < altura + 12 && g.top > abaixo;
    p.style.top = `${paraCima ? Math.max(8, g.top - altura - 6) : g.bottom + 6}px`;
    // Largura útil, sem a barra de rolagem. Sem espaço à direita, alinha pela direita do gatilho.
    const util = document.documentElement.clientWidth;
    let esquerda = alinhar === "fim" ? g.right - largura : g.left;
    if (esquerda + largura > util - 8) esquerda = g.right - largura;
    p.style.left = `${Math.max(8, Math.min(esquerda, util - largura - 8))}px`;
  }, [alinhar]);

  const fechar = useCallback((devolverFoco = true) => {
    setAberto(false);
    if (devolverFoco) gatilho.current?.focus();
  }, []);

  useLayoutEffect(() => {
    const p = painel.current;
    if (!p) return;
    if (!aberto) {
      if (p.matches(":popover-open")) p.hidePopover();
      return;
    }
    p.showPopover();
    posicionar();
    const fora = (e: PointerEvent) => {
      const alvo = e.target as Node;
      if (!p.contains(alvo) && !gatilho.current?.contains(alvo)) fechar(false);
    };
    document.addEventListener("pointerdown", fora);
    window.addEventListener("resize", posicionar);
    window.addEventListener("scroll", posicionar, true);
    return () => {
      document.removeEventListener("pointerdown", fora);
      window.removeEventListener("resize", posicionar);
      window.removeEventListener("scroll", posicionar, true);
    };
  }, [aberto, posicionar, fechar]);

  return { aberto, abrir: () => setAberto(true), fechar, alternar: () => setAberto((a) => !a), gatilho, painel, posicionar };
}

/** Atributos do elemento do painel (popover manual, fora do fluxo e da regra visual dos popovers de diálogo). */
export const atributosPainel = { popover: "manual", "data-suspenso": "" } as const;

const telaEstreita = "(max-width: 767px)";

/** Celular: os controles usam o elemento nativo. */
function useTelaEstreita() {
  return useSyncExternalStore(
    (avisar) => {
      const m = matchMedia(telaEstreita);
      m.addEventListener("change", avisar);
      return () => m.removeEventListener("change", avisar);
    },
    () => matchMedia(telaEstreita).matches,
    () => false,
  );
}

/** Usa o controle nativo: no HTML do servidor (sem JavaScript) e no celular. */
export function useNativo() {
  const hidratado = useHidratado();
  const estreita = useTelaEstreita();
  return !hidratado || estreita;
}

// ---------------------------------------------------------------- seleção

export type Opcao = {
  valor: string;
  texto: string;
  /** Segunda linha discreta na lista (ex.: nome do partido ao lado da sigla, "parcial" num ano). */
  detalhe?: string;
};

const normalizar = (s: string) => s.toLocaleLowerCase("pt-BR").normalize("NFD").replace(/\p{Diacritic}/gu, "");

/**
 * Seleção de uma opção. Listas longas ganham um campo de busca (ignora acentos); `colunas` mostra as opções
 * em grade (anos). Teclado: setas, Home/End, PageUp/PageDown, Enter, Esc e, sem busca, digitar pula para
 * a opção.
 *
 * O valor vai num campo `nome` do formulário. `aoMudar` recebe o formulário, para quem envia ao mudar.
 */
export function Selecao({
  rotulo,
  opcoes,
  valor,
  aoMudar,
  nome,
  todos = "Todos",
  busca = opcoes.length > 12,
  colunas,
  disposicao = "coluna",
  rotuloVisivel = true,
  obrigatorio = false,
  className = "",
}: {
  rotulo: string;
  opcoes: readonly Opcao[];
  valor: string;
  aoMudar?: (valor: string, form: HTMLFormElement | null) => void;
  nome?: string;
  /** Primeira opção, sem filtro (valor vazio). `null`: sem essa opção. */
  todos?: string | null;
  busca?: boolean;
  colunas?: number;
  /** "linha": rótulo ao lado, para filtros soltos no topo da página. */
  disposicao?: "coluna" | "linha";
  rotuloVisivel?: boolean;
  /** Sem JavaScript, exige uma escolha antes de enviar (a opção `todos` vira um aviso). */
  obrigatorio?: boolean;
  className?: string;
}) {
  const id = useId();
  const nativo = useNativo();
  const [atual, setAtual] = useState(valor);
  // Acompanha o valor de fora (URL, voltar do navegador) sem remontar o formulário.
  useEffect(() => setAtual(valor), [valor]);

  const todas: Opcao[] = todos != null ? [{ valor: "", texto: todos }, ...opcoes] : [...opcoes];
  const escolhida = todas.find((o) => o.valor === atual);
  const classeRotulo = rotuloVisivel ? "font-medium text-slate-700 dark:text-slate-300" : "sr-only";
  const classeRaiz = `flex text-sm ${disposicao === "linha" ? "items-center gap-2" : "min-w-0 flex-col gap-1"} ${className}`;
  const classeCampo = disposicao === "linha" ? "py-1.5" : "";

  if (nativo) {
    return (
      <div className={classeRaiz}>
        <label htmlFor={id} className={disposicao === "linha" && rotuloVisivel ? "suave" : classeRotulo}>
          {rotulo}
        </label>
        <select
          id={id}
          name={nome}
          value={atual}
          required={obrigatorio}
          onChange={(e) => {
            setAtual(e.target.value);
            aoMudar?.(e.target.value, e.currentTarget.form);
          }}
          className={`campo ${classeCampo}`}
        >
          {todas.map((o) => (
            <option key={o.valor} value={o.valor} disabled={obrigatorio && o.valor === ""}>
              {o.detalhe ? `${o.texto} — ${o.detalhe}` : o.texto}
            </option>
          ))}
        </select>
      </div>
    );
  }

  return (
    <ListaSuspensa
      id={id}
      rotulo={rotulo}
      todas={todas}
      atual={atual}
      escolhida={escolhida}
      nome={nome}
      busca={busca && !colunas}
      colunas={colunas}
      vazio={atual === "" && todos != null}
      classeRaiz={classeRaiz}
      classeRotulo={disposicao === "linha" && rotuloVisivel ? "suave" : classeRotulo}
      classeCampo={classeCampo}
      escolher={(v, form) => {
        setAtual(v);
        aoMudar?.(v, form);
      }}
    />
  );
}

function ListaSuspensa({
  id,
  rotulo,
  todas,
  atual,
  escolhida,
  nome,
  busca,
  colunas,
  vazio,
  classeRaiz,
  classeRotulo,
  classeCampo,
  escolher,
}: {
  id: string;
  rotulo: string;
  todas: Opcao[];
  atual: string;
  escolhida: Opcao | undefined;
  nome?: string;
  busca: boolean;
  colunas?: number;
  vazio: boolean;
  classeRaiz: string;
  classeRotulo: string;
  classeCampo: string;
  escolher: (valor: string, form: HTMLFormElement | null) => void;
}) {
  const { aberto, abrir, fechar, alternar, gatilho, painel, posicionar } = usePainel();
  const entrada = useRef<HTMLInputElement>(null);
  const campoBusca = useRef<HTMLInputElement>(null);
  const lista = useRef<HTMLDivElement>(null);
  const [filtro, setFiltro] = useState("");
  const [ativo, setAtivo] = useState(0);
  const digitado = useRef({ texto: "", ate: 0 });

  const termo = normalizar(filtro.trim());
  const visiveis = termo ? todas.filter((o) => normalizar(`${o.texto} ${o.detalhe ?? ""}`).includes(termo)) : todas;
  const idOpcao = (i: number) => `${id}-op-${i}`;

  // Ao abrir: limpa a busca, marca a opção escolhida e leva o foco para o painel.
  useLayoutEffect(() => {
    if (!aberto) return;
    setFiltro("");
    setAtivo(Math.max(0, todas.findIndex((o) => o.valor === atual)));
    (campoBusca.current ?? lista.current)?.focus();
  }, [aberto]);

  useEffect(() => {
    if (aberto) document.getElementById(idOpcao(ativo))?.scrollIntoView({ block: "nearest" });
  }, [aberto, ativo]);

  // A busca muda a altura da lista: reposiciona (pode precisar abrir para cima).
  useLayoutEffect(() => {
    if (aberto) posicionar();
  }, [aberto, visiveis.length, posicionar]);

  function confirmar(i: number) {
    const o = visiveis[i];
    if (!o) return;
    // O campo do formulário recebe o valor antes de quem envia o formulário ler.
    if (entrada.current) entrada.current.value = o.valor;
    fechar();
    escolher(o.valor, entrada.current?.form ?? gatilho.current?.closest("form") ?? null);
  }

  function teclas(e: React.KeyboardEvent) {
    const ultimo = visiveis.length - 1;
    const passo = colunas ?? 1;
    const mover = (i: number) => setAtivo(Math.max(0, Math.min(ultimo, i)));
    switch (e.key) {
      case "ArrowDown":
        e.preventDefault();
        return mover(ativo + passo);
      case "ArrowUp":
        e.preventDefault();
        return mover(ativo - passo);
      case "ArrowRight":
        if (colunas) {
          e.preventDefault();
          mover(ativo + 1);
        }
        return;
      case "ArrowLeft":
        if (colunas) {
          e.preventDefault();
          mover(ativo - 1);
        }
        return;
      case "PageDown":
        e.preventDefault();
        return mover(ativo + 8);
      case "PageUp":
        e.preventDefault();
        return mover(ativo - 8);
      case "Home":
        if (!busca) {
          e.preventDefault();
          mover(0);
        }
        return;
      case "End":
        if (!busca) {
          e.preventDefault();
          mover(ultimo);
        }
        return;
      case "Enter":
        e.preventDefault();
        return confirmar(ativo);
      case " ":
        if (!busca) {
          e.preventDefault();
          confirmar(ativo);
        }
        return;
      case "Escape":
        e.preventDefault();
        return fechar();
      case "Tab":
        return fechar(false);
    }
    // Sem busca, digitar pula para a opção que começa com o texto (como no select nativo).
    if (!busca && e.key.length === 1 && !e.ctrlKey && !e.metaKey) {
      const agora = Date.now();
      const d = digitado.current;
      d.texto = (agora < d.ate ? d.texto : "") + normalizar(e.key);
      d.ate = agora + 700;
      const i = visiveis.findIndex((o) => normalizar(o.texto).startsWith(d.texto));
      if (i >= 0) setAtivo(i);
    }
  }

  const idRotulo = `${id}-rotulo`;
  const idValor = `${id}-valor`;
  const idLista = `${id}-lista`;
  const comFoco = aberto && visiveis.length > 0 ? idOpcao(ativo) : undefined;

  return (
    <div className={classeRaiz}>
      <span id={idRotulo} className={classeRotulo}>
        {rotulo}
      </span>
      <button
        ref={gatilho}
        type="button"
        aria-haspopup="listbox"
        aria-expanded={aberto}
        aria-controls={idLista}
        aria-labelledby={`${idRotulo} ${idValor}`}
        onClick={alternar}
        onKeyDown={(e) => {
          if (["ArrowDown", "ArrowUp", "Enter", " "].includes(e.key)) {
            e.preventDefault();
            abrir();
          }
        }}
        className={`campo flex items-center gap-2 text-left aria-expanded:border-destaque-500 aria-expanded:ring-3 aria-expanded:ring-destaque-500/20 ${classeCampo}`}
      >
        <span id={idValor} className={`min-w-0 flex-1 truncate ${vazio ? "text-slate-500 dark:text-slate-400" : ""}`}>
          {escolhida?.texto ?? atual}
        </span>
        <IconeChevron className={`text-slate-400 transition-transform motion-reduce:transition-none ${aberto ? "rotate-180" : ""}`} />
      </button>
      {nome && <input ref={entrada} type="hidden" name={nome} value={atual} />}

      <div ref={painel} {...atributosPainel} className="painel-suspenso">
        {busca && (
          <div className="relative border-b border-slate-200 p-1 pb-1.5 dark:border-slate-700">
            <IconeBusca className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-slate-400" />
            <input
              ref={campoBusca}
              type="text"
              value={filtro}
              onChange={(e) => {
                setFiltro(e.target.value);
                setAtivo(0);
              }}
              onKeyDown={teclas}
              role="combobox"
              aria-expanded={aberto}
              aria-controls={idLista}
              aria-activedescendant={comFoco}
              aria-autocomplete="list"
              aria-label={`Filtrar ${rotulo.toLowerCase()}`}
              placeholder={`Filtrar ${rotulo.toLowerCase()}`}
              autoComplete="off"
              className="w-full rounded-md border border-slate-200 bg-slate-50 py-1.5 pr-2 pl-8 text-sm outline-none focus:border-destaque-500 dark:border-slate-700 dark:bg-slate-800"
            />
          </div>
        )}
        <div
          ref={lista}
          id={idLista}
          role="listbox"
          tabIndex={-1}
          aria-labelledby={idRotulo}
          aria-activedescendant={busca ? undefined : comFoco}
          onKeyDown={busca ? undefined : teclas}
          // Clicar numa opção não tira o foco do campo de busca/lista.
          onPointerDown={(e) => e.preventDefault()}
          className={`max-h-72 overflow-y-auto outline-none ${colunas ? "grid gap-1 p-1" : "min-w-56 py-0.5"}`}
          style={colunas ? { gridTemplateColumns: `repeat(${colunas}, minmax(4rem, 1fr))` } : undefined}
        >
          {visiveis.map((o, i) => (
            <div
              key={o.valor}
              id={idOpcao(i)}
              role="option"
              aria-selected={o.valor === atual}
              onClick={() => confirmar(i)}
              onPointerMove={() => i !== ativo && setAtivo(i)}
              className={opcaoClasse(Boolean(colunas), i === ativo, o.valor === atual)}
            >
              {colunas ? (
                <>
                  <span className="tabular-nums">{o.texto}</span>
                  {o.detalhe && <span className="text-[10px] leading-none font-medium opacity-80">{o.detalhe}</span>}
                </>
              ) : (
                <>
                  <span className={o.detalhe ? "min-w-12 font-semibold" : ""}>{o.texto}</span>
                  {o.detalhe && <span className="min-w-0 flex-1 truncate text-xs text-slate-500 dark:text-slate-400">{o.detalhe}</span>}
                  <IconeOk className={`ml-auto ${o.valor === atual ? "" : "invisible"}`} />
                </>
              )}
            </div>
          ))}
          {visiveis.length === 0 && (
            <p className="px-3 py-2 text-sm text-slate-500 dark:text-slate-400" role="status">
              Nada encontrado para “{filtro}”.
            </p>
          )}
        </div>
      </div>
    </div>
  );
}

function opcaoClasse(grade: boolean, ativa: boolean, escolhida: boolean) {
  const base = grade
    ? "grid h-11 cursor-pointer place-content-center justify-items-center gap-0.5 rounded-md text-sm font-medium"
    : "flex cursor-pointer items-center gap-2 rounded-md px-2.5 py-1.5 text-sm";
  if (grade && escolhida) return `${base} bg-destaque-700 text-white dark:bg-destaque-500 dark:text-slate-950 ${ativa ? "ring-2 ring-destaque-300" : ""}`;
  const fundo = ativa ? "bg-slate-100 dark:bg-slate-800" : "";
  const cor = escolhida ? "font-medium text-destaque-700 dark:text-destaque-300" : "";
  return `${base} ${fundo} ${cor} ${grade && ativa ? "ring-2 ring-destaque-500/60" : ""}`;
}

// ---------------------------------------------------------------- menu de ações

export type ItemMenu =
  | {
      texto: string;
      icone: ComponentType<SVGProps<SVGSVGElement>>;
      /** Pode devolver uma confirmação curta, anunciada ao lado do botão (ex.: "Link copiado"). */
      aoEscolher: () => void | string | Promise<void | string>;
      desativado?: boolean;
    }
  | "separador";

/** Botão "Mais" com ações da página. Teclado: setas, Home/End, Enter e Esc. */
export function Menu({ rotulo = "Mais", itens }: { rotulo?: string; itens: readonly ItemMenu[] }) {
  const id = useId();
  const { aberto, abrir, fechar, alternar, gatilho, painel } = usePainel({ alinhar: "fim" });
  const [aviso, setAviso] = useState("");
  const foco = useRef<"primeiro" | "ultimo">("primeiro");
  const opcoes = () => [...(painel.current?.querySelectorAll<HTMLButtonElement>("[role=menuitem]:not(:disabled)") ?? [])];

  useLayoutEffect(() => {
    if (aberto) (foco.current === "primeiro" ? opcoes()[0] : opcoes().at(-1))?.focus();
  }, [aberto]);

  useEffect(() => {
    if (!aviso) return;
    const t = setTimeout(() => setAviso(""), 2500);
    return () => clearTimeout(t);
  }, [aviso]);

  async function escolher(item: Exclude<ItemMenu, "separador">) {
    fechar();
    const resposta = await item.aoEscolher();
    if (resposta) setAviso(resposta);
  }

  function teclas(e: React.KeyboardEvent) {
    const lista = opcoes();
    const i = lista.indexOf(document.activeElement as HTMLButtonElement);
    const ir = (n: number) => lista[(n + lista.length) % lista.length]?.focus();
    if (e.key === "ArrowDown") ir(i + 1);
    else if (e.key === "ArrowUp") ir(i - 1);
    else if (e.key === "Home") ir(0);
    else if (e.key === "End") ir(lista.length - 1);
    else if (e.key === "Escape") fechar();
    else if (e.key === "Tab") return fechar(false);
    else return;
    e.preventDefault();
  }

  return (
    <div className="flex items-center gap-2">
      <span role="status" className="text-xs font-medium text-destaque-700 dark:text-destaque-300">
        {aviso}
      </span>
      <button
        ref={gatilho}
        type="button"
        aria-haspopup="menu"
        aria-expanded={aberto}
        aria-controls={id}
        onClick={alternar}
        onKeyDown={(e) => {
          if (e.key === "ArrowDown" || e.key === "ArrowUp") {
            e.preventDefault();
            foco.current = e.key === "ArrowDown" ? "primeiro" : "ultimo";
            abrir();
          }
        }}
        className="botao"
      >
        <IconeMais /> {rotulo}
      </button>
      <div ref={painel} {...atributosPainel} className="painel-suspenso">
        <div id={id} role="menu" aria-label={rotulo} onKeyDown={teclas} className="min-w-56">
          {itens.map((item, i) =>
            item === "separador" ? (
              <div key={i} role="separator" className="mx-1.5 my-1 h-px bg-slate-100 dark:bg-slate-800" />
            ) : (
              <button
                key={item.texto}
                type="button"
                role="menuitem"
                tabIndex={-1}
                disabled={item.desativado}
                onClick={() => escolher(item)}
                className="flex w-full items-center gap-2.5 rounded-md px-2.5 py-2 text-left text-sm outline-none hover:bg-slate-100 focus:bg-slate-100 disabled:opacity-40 dark:hover:bg-slate-800 dark:focus:bg-slate-800"
              >
                <item.icone className="text-slate-500 dark:text-slate-400" />
                {item.texto}
              </button>
            ),
          )}
        </div>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------- período (calendário)

export type Atalho = { texto: string; inicio: string; fim: string };

const MESES = ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"];
const INICIAIS = ["D", "S", "T", "Q", "Q", "S", "S"];
const DIAS = ["domingo", "segunda", "terça", "quarta", "quinta", "sexta", "sábado"];

/** Atalhos comuns, contados a partir de hoje (horário de Brasília). */
export function atalhosPeriodo(hoje = hojeEmBrasilia()): Atalho[] {
  return [
    { texto: "Últimos 7 dias", inicio: somarDias(hoje, -6), fim: hoje },
    { texto: "Últimos 30 dias", inicio: somarDias(hoje, -29), fim: hoje },
    { texto: "Últimos 90 dias", inicio: somarDias(hoje, -89), fim: hoje },
    { texto: "Este ano", inicio: `${hoje.slice(0, 4)}-01-01`, fim: hoje },
    { texto: "Ano passado", inicio: `${Number(hoje.slice(0, 4)) - 1}-01-01`, fim: `${Number(hoje.slice(0, 4)) - 1}-12-31` },
  ];
}

const diaSemana = (dia: string) => new Date(`${dia}T00:00:00Z`).getUTCDay();

/**
 * Período de datas ("YYYY-MM-DD"): um campo que abre dois meses lado a lado e atalhos. O primeiro clique
 * marca o início, o segundo o fim. Teclado na grade: setas (dia/semana), PageUp/PageDown (mês),
 * Home/End (semana), Enter, Esc. Dias depois de hoje ficam desativados.
 *
 * Só a versão customizada: quem usa decide o nativo com useNativo (ver CampoPeriodo).
 */
export function SeletorPeriodo({
  rotulo,
  nomes,
  valor,
  aoMudar,
  vazio = "Qualquer data",
  atalhos = atalhosPeriodo(),
}: {
  rotulo: string;
  nomes: [inicio: string, fim: string];
  valor: [inicio: string, fim: string];
  aoMudar: (inicio: string, fim: string, form: HTMLFormElement | null) => void;
  /** Texto sem período escolhido (ex.: o padrão da página, "Últimos 90 dias"). */
  vazio?: string;
  atalhos?: Atalho[];
}) {
  const id = useId();
  const hoje = hojeEmBrasilia();
  const { aberto, alternar, fechar, gatilho, painel, posicionar } = usePainel();
  const campos = useRef<HTMLDivElement>(null);
  const grade = useRef<HTMLDivElement>(null);
  // Rascunho enquanto o painel está aberto; só vai para o formulário com o período completo.
  const [inicio, setInicio] = useState(valor[0]);
  const [fim, setFim] = useState(valor[1]);
  const [previa, setPrevia] = useState("");
  const [foco, setFoco] = useState(valor[1] || valor[0] || hoje);
  const [base, setBase] = useState(inicioDoMes(foco, -1));
  const focarDepois = useRef(false);

  useEffect(() => {
    setInicio(valor[0]);
    setFim(valor[1]);
  }, [valor[0], valor[1]]);

  useLayoutEffect(() => {
    if (!aberto) return;
    const alvo = valor[1] || valor[0] || hoje;
    setInicio(valor[0]);
    setFim(valor[1]);
    setPrevia("");
    setFoco(alvo);
    setBase(inicioDoMes(alvo, -1));
    focarDepois.current = true;
  }, [aberto]);

  useLayoutEffect(() => {
    if (!aberto) return;
    posicionar();
    if (focarDepois.current) {
      grade.current?.querySelector<HTMLButtonElement>(`[data-dia="${foco}"]`)?.focus();
      focarDepois.current = false;
    }
  });

  function aplicar(novoInicio: string, novoFim: string) {
    const [a, b] = campos.current?.querySelectorAll("input") ?? [];
    if (a) a.value = novoInicio;
    if (b) b.value = novoFim;
    setInicio(novoInicio);
    setFim(novoFim);
    fechar();
    aoMudar(novoInicio, novoFim, gatilho.current?.closest("form") ?? null);
  }

  function escolherDia(dia: string) {
    if (dia > hoje) return;
    setFoco(dia);
    setPrevia("");
    if (!inicio || fim) {
      setInicio(dia);
      setFim("");
    } else if (dia < inicio) {
      setInicio(dia);
    } else {
      aplicar(inicio, dia);
    }
  }

  function moverFoco(dia: string) {
    const novo = dia > hoje ? hoje : dia;
    setFoco(novo);
    // Mantém o dia em um dos dois meses visíveis.
    if (novo < base) setBase(inicioDoMes(novo));
    else if (novo >= inicioDoMes(base, 2)) setBase(inicioDoMes(novo, -1));
    focarDepois.current = true;
  }

  function teclas(e: React.KeyboardEvent) {
    if (e.key === "Escape") {
      e.preventDefault();
      return fechar();
    }
    if (!(e.target as HTMLElement).dataset?.dia) return;
    const passos: Record<string, number> = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7 };
    if (e.key in passos) moverFoco(somarDias(foco, passos[e.key]));
    else if (e.key === "PageUp") moverFoco(somarMeses(foco, -1));
    else if (e.key === "PageDown") moverFoco(somarMeses(foco, 1));
    else if (e.key === "Home") moverFoco(somarDias(foco, -diaSemana(foco)));
    else if (e.key === "End") moverFoco(somarDias(foco, 6 - diaSemana(foco)));
    else if (e.key === "Enter" || e.key === " ") escolherDia(foco);
    else return;
    e.preventDefault();
  }

  // Ao escolher o fim, a faixa acompanha o mouse.
  const fimFaixa = fim || (inicio && previa >= inicio ? previa : "");
  const texto = valor[0] && valor[1] ? `${data(valor[0])} – ${data(valor[1])}` : valor[0] ? `Desde ${data(valor[0])}` : valor[1] ? `Até ${data(valor[1])}` : vazio;
  const atalhoAtivo = atalhos.findIndex((a) => a.inicio === valor[0] && a.fim === valor[1]);
  const idRotulo = `${id}-rotulo`;

  return (
    <div className="flex min-w-0 flex-col gap-1 text-sm">
      <span id={idRotulo} className="font-medium text-slate-700 dark:text-slate-300">
        {rotulo}
      </span>
      <button
        ref={gatilho}
        type="button"
        aria-haspopup="dialog"
        aria-expanded={aberto}
        aria-labelledby={`${idRotulo} ${id}-valor`}
        onClick={alternar}
        className="campo flex items-center gap-2 text-left aria-expanded:border-destaque-500 aria-expanded:ring-3 aria-expanded:ring-destaque-500/20"
      >
        <IconeAgenda className="text-slate-400" />
        <span id={`${id}-valor`} className={`min-w-0 flex-1 truncate tabular-nums ${valor[0] || valor[1] ? "" : "text-slate-500 dark:text-slate-400"}`}>
          {texto}
        </span>
        <IconeChevron className={`text-slate-400 transition-transform motion-reduce:transition-none ${aberto ? "rotate-180" : ""}`} />
      </button>
      <div ref={campos} hidden>
        <input type="hidden" name={nomes[0]} value={valor[0]} readOnly />
        <input type="hidden" name={nomes[1]} value={valor[1]} readOnly />
      </div>

      <div ref={painel} {...atributosPainel} role="dialog" aria-label={`Escolher ${rotulo.toLowerCase()}`} className="painel-suspenso" onKeyDown={teclas}>
        <div className="flex gap-4 p-2">
          <div className="flex w-36 flex-col gap-0.5 border-r border-slate-200 pr-3 dark:border-slate-700" role="group" aria-label="Atalhos">
            {atalhos.map((a, i) => (
              <button
                key={a.texto}
                type="button"
                aria-pressed={i === atalhoAtivo}
                onClick={() => aplicar(a.inicio, a.fim)}
                className="rounded-md px-2 py-1.5 text-left text-sm hover:bg-slate-100 aria-pressed:bg-destaque-50 aria-pressed:font-medium aria-pressed:text-destaque-800 dark:hover:bg-slate-800 dark:aria-pressed:bg-destaque-950 dark:aria-pressed:text-destaque-200"
              >
                {a.texto}
              </button>
            ))}
          </div>
          <div ref={grade} className="flex gap-5" onPointerLeave={() => setPrevia("")}>
            {[0, 1].map((n) => (
              <Mes
                key={n}
                primeiro={inicioDoMes(base, n)}
                hoje={hoje}
                inicio={inicio}
                fimFaixa={fimFaixa}
                foco={foco}
                anterior={n === 0 ? () => setBase(inicioDoMes(base, -1)) : undefined}
                proximo={n === 1 ? () => setBase(inicioDoMes(base, 1)) : undefined}
                escolher={escolherDia}
                passar={(dia) => inicio && !fim && setPrevia(dia)}
              />
            ))}
          </div>
        </div>
        <div className="flex items-center justify-between gap-3 border-t border-slate-200 px-2 pt-2 pb-1 text-xs text-slate-500 dark:border-slate-700 dark:text-slate-400">
          <span aria-live="polite">{inicio && !fim ? `Início em ${data(inicio)}. Escolha a data final.` : "Escolha o primeiro e o último dia."}</span>
          <button type="button" className="botao py-1 text-xs" onClick={() => aplicar("", "")} disabled={!valor[0] && !valor[1]}>
            Limpar
          </button>
        </div>
      </div>
    </div>
  );
}

function Mes({
  primeiro,
  hoje,
  inicio,
  fimFaixa,
  foco,
  anterior,
  proximo,
  escolher,
  passar,
}: {
  primeiro: string;
  hoje: string;
  inicio: string;
  fimFaixa: string;
  foco: string;
  anterior?: () => void;
  proximo?: () => void;
  escolher: (dia: string) => void;
  passar: (dia: string) => void;
}) {
  const [ano, mes] = primeiro.split("-").map(Number);
  const total = new Date(Date.UTC(ano, mes, 0)).getUTCDate();
  const vazios = new Date(Date.UTC(ano, mes - 1, 1)).getUTCDay();
  const dias = Array.from({ length: total }, (_, i) => `${primeiro.slice(0, 8)}${String(i + 1).padStart(2, "0")}`);
  const seta = "grid size-7 place-items-center rounded-md border border-slate-200 hover:bg-slate-100 dark:border-slate-700 dark:hover:bg-slate-800";

  return (
    <div className="w-[252px]">
      <div className="mb-1.5 flex h-8 items-center justify-between font-semibold">
        {anterior ? (
          <button type="button" onClick={anterior} className={seta} aria-label="Mês anterior">
            <IconeChevron lado="esquerda" />
          </button>
        ) : (
          <span className="size-7" />
        )}
        <span>
          {MESES[mes - 1]} {ano}
        </span>
        {proximo ? (
          <button type="button" onClick={proximo} className={seta} aria-label="Próximo mês">
            <IconeChevron lado="direita" />
          </button>
        ) : (
          <span className="size-7" />
        )}
      </div>
      <div className="grid grid-cols-7 gap-y-0.5" role="grid" aria-label={`${MESES[mes - 1]} de ${ano}`}>
        {INICIAIS.map((s, i) => (
          <span key={i} title={DIAS[i]} aria-hidden="true" className="grid h-6 place-items-center text-[11px] font-semibold text-slate-400">
            {s}
          </span>
        ))}
        {Array.from({ length: vazios }, (_, i) => (
          <span key={`v${i}`} />
        ))}
        {dias.map((dia) => {
          const futuro = dia > hoje;
          const ehInicio = dia === inicio;
          const ehFim = dia === fimFaixa;
          const naFaixa = inicio && fimFaixa && dia > inicio && dia < fimFaixa;
          const ponta = ehInicio || ehFim;
          return (
            <button
              key={dia}
              type="button"
              data-dia={dia}
              tabIndex={dia === foco ? 0 : -1}
              aria-label={`${Number(dia.slice(8))} de ${MESES[mes - 1]} de ${ano}`}
              aria-pressed={ponta}
              aria-disabled={futuro || undefined}
              aria-current={dia === hoje ? "date" : undefined}
              onClick={() => escolher(dia)}
              onPointerEnter={() => !futuro && passar(dia)}
              className={[
                "relative h-9 text-[13px] tabular-nums outline-offset-[-2px]",
                futuro ? "cursor-not-allowed text-slate-300 dark:text-slate-600" : "cursor-pointer",
                ponta
                  ? "bg-destaque-700 font-semibold text-white dark:bg-destaque-500 dark:text-slate-950"
                  : naFaixa
                    ? "bg-destaque-100 dark:bg-destaque-900"
                    : futuro
                      ? ""
                      : "hover:bg-slate-100 dark:hover:bg-slate-800",
                ehInicio && ehFim ? "rounded-md" : ehInicio ? (fimFaixa ? "rounded-l-md" : "rounded-md") : ehFim ? "rounded-r-md" : naFaixa ? "" : "rounded-md",
                dia === hoje && !ponta ? "font-bold text-destaque-700 dark:text-destaque-300" : "",
              ].join(" ")}
            >
              {Number(dia.slice(8))}
            </button>
          );
        })}
      </div>
    </div>
  );
}
