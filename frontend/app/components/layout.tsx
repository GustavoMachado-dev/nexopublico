import { useEffect, useRef } from "react";
import { Form, Link, NavLink, useLocation, useNavigation } from "react-router";
import { instante } from "~/lib/formato";
import { BuscaGlobal } from "./busca-global";
import { IconeConta, IconeAgenda, IconeAnalises, IconeBaixar, IconeCamadas, IconeDeputados, IconeExterno, IconeFechar, IconeFaisca, IconeFornecedores, IconeGastos, IconeGithub, IconeInfo, IconeLua, IconeMenu, IconePartidos, IconeProposicoes, IconeSair, IconeSol, IconeVotacoes } from "./icones";
import { IndicadorFonte, fonteMerecaAviso } from "./fonte";
import type { SituacaoFonte } from "~/types/referencias";

/** Navegação em três grupos: o que se consulta, o que se explora e o próprio projeto. */
const GRUPOS = [
  {
    titulo: "Consultar",
    itens: [
      { href: "/deputados", titulo: "Deputados", Icone: IconeDeputados },
      { href: "/gastos", titulo: "Gastos", Icone: IconeGastos },
      { href: "/fornecedores", titulo: "Fornecedores", Icone: IconeFornecedores },
      { href: "/votacoes", titulo: "Votações", Icone: IconeVotacoes },
      { href: "/proposicoes", titulo: "Proposições", Icone: IconeProposicoes },
    ],
  },
  {
    titulo: "Explorar",
    itens: [
      { href: "/partidos", titulo: "Partidos", Icone: IconePartidos },
      { href: "/frentes", titulo: "Frentes", Icone: IconeCamadas },
      { href: "/agenda", titulo: "Agenda", Icone: IconeAgenda },
      { href: "/analises", titulo: "Análises", Icone: IconeAnalises },
      // Recarrega o documento: a página de relatórios tem uma CSP própria (connect-src com as APIs dos provedores de IA).
      { href: "/relatorios", titulo: "Relatórios com IA", Icone: IconeFaisca, recarregar: true },
    ],
  },
  {
    titulo: "Projeto",
    itens: [
      { href: "/dados", titulo: "Downloads", Icone: IconeBaixar },
      { href: "/sobre", titulo: "Sobre o projeto", Icone: IconeInfo },
    ],
  },
];

const SECOES = GRUPOS.flatMap((g) => g.itens);

/**
 * Barra de navegação inferior, estilo app. Só aparece com o site instalado (display-mode: standalone) em telas
 * pequenas — a visibilidade é controlada pela classe `.nav-inferior` (media query em app.css). No navegador e no
 * desktop o site segue com a barra lateral e o menu normais.
 */
export function NavInferior({ conta }: { conta: { email: string | null } | null }) {
  const itens: { to: string; titulo: string; Icone: typeof IconeDeputados }[] = [
    { to: "/deputados", titulo: "Deputados", Icone: IconeDeputados },
    { to: "/gastos", titulo: "Gastos", Icone: IconeGastos },
    { to: "/votacoes", titulo: "Votações", Icone: IconeVotacoes },
    { to: "/analises", titulo: "Análises", Icone: IconeAnalises },
  ];
  if (conta) itens.push({ to: conta.email ? "/conta" : "/entrar", titulo: conta.email ? "Conta" : "Entrar", Icone: IconeConta });
  return (
    <nav
      aria-label="Navegação principal"
      className="nav-inferior fixed inset-x-0 bottom-0 z-40 items-stretch justify-around border-t border-(--barra-borda) bg-(--barra-fundo) pb-[env(safe-area-inset-bottom)] backdrop-blur"
    >
      {itens.map(({ to, titulo, Icone }) => (
        <NavLink
          key={to}
          to={to}
          end={to === "/conta"}
          className={({ isActive }) =>
            `flex flex-1 flex-col items-center gap-0.5 py-2 text-[11px] font-medium ${
              isActive ? "text-marca-700 dark:text-marca-200" : "text-slate-600 dark:text-slate-400"
            }`
          }
        >
          <Icone className="size-5" />
          {titulo}
        </NavLink>
      ))}
    </nav>
  );
}

/** Registra o service worker (PWA) só em produção; em desenvolvimento ele atrapalharia o HMR do Vite. */
export function RegistroServiceWorker() {
  useEffect(() => {
    if (!import.meta.env.PROD || !("serviceWorker" in navigator)) return;
    navigator.serviceWorker.register("/sw.js").catch(() => {});
  }, []);
  return null;
}

/** A seção do menu a que o caminho pertence (o prefixo mais longo), para a trilha da barra da página. */
export function secaoDoCaminho(caminho: string): { href: string; titulo: string } | null {
  return (
    SECOES.filter((s) => caminho === s.href || caminho.startsWith(`${s.href}/`)).sort((a, b) => b.href.length - a.href.length)[0] ?? null
  );
}

/** Script que roda antes da pintura: aplica o tema salvo (ou o do sistema) sem piscar. */
export const SCRIPT_TEMA = `(function(){try{var t=localStorage.getItem("tema");var e=t?t==="escuro":matchMedia("(prefers-color-scheme: dark)").matches;var h=document.documentElement;h.classList.toggle("dark",e);}catch(_){}})();`;

export function AlternarTema() {
  function alternar() {
    const escuro = !document.documentElement.classList.contains("dark");
    document.documentElement.classList.toggle("dark", escuro);
    try {
      localStorage.setItem("tema", escuro ? "escuro" : "claro");
    } catch {
      // Sem localStorage (modo privado): vale só para esta página.
    }
  }
  return (
    <button
      type="button"
      onClick={alternar}
      className="rounded-lg p-2 text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
      title="Alternar modo claro/escuro"
    >
      <span className="sr-only">Alternar modo claro/escuro</span>
      <IconeLua className="size-5 dark:hidden" />
      <IconeSol className="hidden size-5 dark:block" />
    </button>
  );
}

/** Barra fina no topo enquanto a próxima página carrega (aparece só se demorar). */
export function BarraProgresso() {
  const navegacao = useNavigation();
  if (navegacao.state === "idle") return null;
  return (
    <div
      role="progressbar"
      aria-label="Carregando"
      className="fixed inset-x-0 top-0 z-50 h-0.5 overflow-hidden opacity-0"
      style={{ animation: "aparecer 0s 150ms forwards" }}
    >
      <div
        className="h-full w-2/5 bg-destaque-500"
        style={{ animation: "progresso 1.1s ease-in-out infinite" }}
      />
    </div>
  );
}

const classeItem = ({ isActive }: { isActive: boolean }) =>
  `flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium ${
    isActive
      ? "bg-marca-50 text-marca-800 shadow-[inset_3px_0_0_var(--color-ouro-400)] dark:bg-marca-950 dark:text-marca-200"
      : "text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
  }`;

function NavSecoes() {
  return (
    <nav aria-label="Seções" className="flex flex-col gap-6">
      {GRUPOS.map((g) => (
        <div key={g.titulo} className="flex flex-col gap-0.5">
          <span className="rotulo px-3 pb-1 text-[11px]">{g.titulo}</span>
          {g.itens.map((s) => (
            <NavLink
              key={s.href}
              to={s.href}
              reloadDocument={"recarregar" in s}
              prefetch={"recarregar" in s ? "none" : "intent"}
              className={classeItem}
            >
              <s.Icone className="opacity-80" />
              {s.titulo}
            </NavLink>
          ))}
        </div>
      ))}
    </nav>
  );
}

/** Emblema do logo e o nome nas cores da marca: "Nexo" em verde e "Público" em amarelo. */
function Marca() {
  return (
    <Link to="/" className="flex items-center gap-2 text-lg font-extrabold tracking-tight">
      <img src="/marca/emblema.webp" alt="" width={32} height={32} className="size-8" />
      <span>
        <span className="text-marca-800 dark:text-marca-200">Nexo</span>
        <span className="text-ouro-500 dark:text-ouro-400">Público</span>
      </span>
    </Link>
  );
}

/** "Minha conta" ou "Entrar", embaixo da barra lateral. conta null: contas desligadas, sem link. */
function LinkConta({ conta }: { conta: { email: string | null } }) {
  const entrou = conta.email != null;
  return (
    <NavLink to={entrou ? "/conta" : "/entrar"} className={(a) => `${classeItem(a)} min-w-0 flex-1`}>
      <IconeConta className="size-5" />
      <span className="min-w-0">
        <span className="block">{entrou ? "Minha conta" : "Entrar"}</span>
        {conta.email && <span className="suave block truncate text-xs font-normal">{conta.email}</span>}
      </span>
    </NavLink>
  );
}

/** Sair: POST (um link GET poderia ser disparado por outro site); o servidor apaga o cookie e volta para /entrar. */
function BotaoSair({ comTexto = false }: { comTexto?: boolean }) {
  return (
    <Form method="post" action="/sair">
      <button
        type="submit"
        title="Sair da conta"
        className={`flex items-center gap-3 rounded-lg text-sm font-medium text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800 ${comTexto ? "w-full px-3 py-2" : "p-2"}`}
      >
        <IconeSair className="size-5" />
        <span className={comTexto ? "" : "sr-only"}>Sair</span>
      </button>
    </Form>
  );
}

/** Coluna da esquerda, a partir de lg: busca, navegação e, embaixo, a conta, sair e o tema. */
export function BarraLateral({ conta }: { conta: { email: string | null } | null }) {
  return (
    <aside className="sticky top-0 hidden h-dvh flex-col gap-6 overflow-y-auto border-r border-(--barra-borda) bg-(--barra-fundo) px-3 py-6 lg:flex">
      <div className="px-3">
        <Marca />
      </div>
      <BuscaGlobal />
      <NavSecoes />
      <div className="mt-auto flex items-center gap-1 border-t border-(--barra-borda) pt-3">
        {conta ? <LinkConta conta={conta} /> : <span className="flex-1" />}
        {conta?.email && <BotaoSair />}
        <AlternarTema />
      </div>
    </aside>
  );
}

/** Abaixo de lg: marca, tema, conta e o menu (um <details>, que abre sem JavaScript) com a busca e as seções. */
export function CabecalhoMovel({ conta }: { conta: { email: string | null } | null }) {
  const menu = useRef<HTMLDetailsElement>(null);
  const local = useLocation();
  useEffect(() => {
    if (menu.current) menu.current.open = false;
  }, [local.pathname, local.search]);

  return (
    <header className="sticky top-0 z-30 flex h-14 items-center gap-3 border-b border-(--barra-borda) bg-(--barra-fundo) px-3 lg:hidden">
      <details ref={menu} className="group">
        <summary className="list-none rounded-lg p-2 text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800 [&::-webkit-details-marker]:hidden">
          <span className="sr-only">Menu</span>
          <IconeMenu className="size-5 group-open:hidden" />
          <IconeFechar className="hidden size-5 group-open:block" />
        </summary>
        <div
          id="menu-movel"
          className="fixed inset-x-0 top-14 bottom-0 flex flex-col gap-6 overflow-y-auto border-t border-(--barra-borda) bg-(--barra-fundo) px-3 py-6"
        >
          <BuscaGlobal />
          <NavSecoes />
          {conta?.email && (
            <div className="mt-auto flex flex-col gap-0.5 border-t border-(--barra-borda) pt-3">
              <LinkConta conta={conta} />
              <BotaoSair comTexto />
            </div>
          )}
        </div>
      </details>
      <Marca />
      <div className="ml-auto flex items-center gap-1">
        <AlternarTema />
        {conta && (
          <NavLink
            to={conta.email ? "/conta" : "/entrar"}
            className="rounded-lg p-2 text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
          >
            <IconeConta className="size-5" />
            <span className="sr-only">{conta.email ? "Minha conta" : "Entrar"}</span>
          </NavLink>
        )}
      </div>
    </header>
  );
}

export function Rodape({ atualizadoEm, repositorio, fonte }: { atualizadoEm: string | null; repositorio: string | null; fonte: SituacaoFonte | null }) {
  return (
    <footer className="mt-9 border-t border-(--barra-borda) text-sm">
      <div className="suave flex flex-col gap-3 px-3 py-6 sm:flex-row sm:flex-wrap sm:items-center sm:gap-x-6 lg:px-6">
        <span>
          Dados atualizados em{" "}
          <span className="font-medium text-slate-800 tabular-nums dark:text-slate-200">
            {atualizadoEm ? instante(atualizadoEm) : "—"}
          </span>
        </span>
        <a
          href="https://dadosabertos.camara.leg.br/"
          target="_blank"
          rel="noreferrer"
          className="inline-flex items-center gap-1 hover:underline"
        >
          Fonte: Dados Abertos da Câmara dos Deputados <IconeExterno className="size-3.5" />
        </a>
        {fonte && fonteMerecaAviso(fonte) && <IndicadorFonte fonte={fonte} />}
        <Link to="/sobre#metodologia" className="hover:underline">
          Metodologia
        </Link>
        <Link to="/dados" className="hover:underline">
          Base para download
        </Link>
        <Link to="/relatorios" reloadDocument className="hover:underline">
          Relatórios com IA
        </Link>
        <Link to="/termos" className="hover:underline">
          Termos de uso
        </Link>
        <Link to="/privacidade" className="hover:underline">
          Privacidade
        </Link>
        {repositorio && (
          <a
            href={repositorio}
            target="_blank"
            rel="noreferrer"
            className="inline-flex items-center gap-1 hover:underline sm:ml-auto"
          >
            <IconeGithub /> Código do projeto
          </a>
        )}
      </div>
    </footer>
  );
}
