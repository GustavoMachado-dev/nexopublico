import { useEffect, useRef } from "react";
import { Form, Link, NavLink, useLocation, useNavigation } from "react-router";
import { instant } from "~/lib/formato";
import { GlobalSearch } from "./busca-global";
import { IconAccount, IconAgenda, IconAnalyses, IconDownload, IconLayers, IconDeputies, IconExternal, IconClose, IconSpark, IconSuppliers, IconSpending, IconGithub, IconInfo, IconMoon, IconMenu, IconParties, IconProposals, IconSignOut, IconSun, IconVotingEvents } from "./icones";
import { SourceIndicator, sourceDeservesNotice } from "./fonte";
import type { SourceStatus } from "~/types/referencias";

/** Navigation in three groups: what you look up, what you explore and the project itself. */
const GROUPS = [
  {
    titulo: "Consultar",
    itens: [
      { href: "/deputados", titulo: "Deputados", Icone: IconDeputies },
      { href: "/gastos", titulo: "Gastos", Icone: IconSpending },
      { href: "/fornecedores", titulo: "Fornecedores", Icone: IconSuppliers },
      { href: "/votacoes", titulo: "Votações", Icone: IconVotingEvents },
      { href: "/proposicoes", titulo: "Proposições", Icone: IconProposals },
    ],
  },
  {
    titulo: "Explorar",
    itens: [
      { href: "/partidos", titulo: "Partidos", Icone: IconParties },
      { href: "/frentes", titulo: "Frentes", Icone: IconLayers },
      { href: "/agenda", titulo: "Agenda", Icone: IconAgenda },
      { href: "/analises", titulo: "Análises", Icone: IconAnalyses },
      // Reloads the document: the reports page has its own CSP (connect-src with the AI providers' APIs).
      { href: "/relatorios", titulo: "Relatórios com IA", Icone: IconSpark, recarregar: true },
    ],
  },
  {
    titulo: "Projeto",
    itens: [
      { href: "/dados", titulo: "Downloads", Icone: IconDownload },
      { href: "/sobre", titulo: "Sobre o projeto", Icone: IconInfo },
    ],
  },
];

const SECTIONS = GROUPS.flatMap((g) => g.itens);

/**
 * App-style bottom navigation bar. Only shown when the site is installed (display-mode: standalone) on small
 * screens — visibility is controlled by the `.nav-inferior` class (media query in app.css). In the browser and on
 * desktop the site keeps the regular sidebar and menu.
 */
export function BottomNav({ account: account }: { account: { email: string | null } | null }) {
  const items: { to: string; titulo: string; Icone: typeof IconDeputies }[] = [
    { to: "/deputados", titulo: "Deputados", Icone: IconDeputies },
    { to: "/gastos", titulo: "Gastos", Icone: IconSpending },
    { to: "/votacoes", titulo: "Votações", Icone: IconVotingEvents },
    { to: "/analises", titulo: "Análises", Icone: IconAnalyses },
  ];
  if (account) items.push({ to: account.email ? "/conta" : "/entrar", titulo: account.email ? "Conta" : "Entrar", Icone: IconAccount });
  return (
    <nav
      aria-label="Navegação principal"
      className="nav-inferior fixed inset-x-0 bottom-0 z-40 items-stretch justify-around border-t border-(--barra-borda) bg-(--barra-fundo) pb-[env(safe-area-inset-bottom)] backdrop-blur"
    >
      {items.map(({ to, titulo: title, Icone: Icon }) => (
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
          <Icon className="size-5" />
          {title}
        </NavLink>
      ))}
    </nav>
  );
}

/** Registers the service worker (PWA) in production only; in development it would interfere with Vite's HMR. */
export function ServiceWorkerRegistrar() {
  useEffect(() => {
    if (!import.meta.env.PROD || !("serviceWorker" in navigator)) return;
    navigator.serviceWorker.register("/sw.js").catch(() => {});
  }, []);
  return null;
}

/** The menu section the path belongs to (the longest prefix), for the breadcrumb in the page bar. */
export function sectionFromPath(path: string): { href: string; titulo: string } | null {
  return (
    SECTIONS.filter((s) => path === s.href || path.startsWith(`${s.href}/`)).sort((a, b) => b.href.length - a.href.length)[0] ?? null
  );
}

/** Script that runs before the first paint: applies the saved theme (or the system one) without flashing. */
export const THEME_SCRIPT = `(function(){try{var t=localStorage.getItem("tema");var e=t?t==="escuro":matchMedia("(prefers-color-scheme: dark)").matches;var h=document.documentElement;h.classList.toggle("dark",e);}catch(_){}})();`;

export function ThemeToggle() {
  function toggle() {
    const dark = !document.documentElement.classList.contains("dark");
    document.documentElement.classList.toggle("dark", dark);
    try {
      localStorage.setItem("tema", dark ? "escuro" : "claro");
    } catch {
      // No localStorage (private mode): applies to this page only.
    }
  }
  return (
    <button
      type="button"
      onClick={toggle}
      className="rounded-lg p-2 text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
      title="Alternar modo claro/escuro"
    >
      <span className="sr-only">Alternar modo claro/escuro</span>
      <IconMoon className="size-5 dark:hidden" />
      <IconSun className="hidden size-5 dark:block" />
    </button>
  );
}

/** Thin bar at the top while the next page loads (shown only if it takes a while). */
export function ProgressBar() {
  const navigation = useNavigation();
  if (navigation.state === "idle") return null;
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

const itemClass = ({ isActive }: { isActive: boolean }) =>
  `flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium ${
    isActive
      ? "bg-marca-50 text-marca-800 shadow-[inset_3px_0_0_var(--color-ouro-400)] dark:bg-marca-950 dark:text-marca-200"
      : "text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
  }`;

function SectionNav() {
  return (
    <nav aria-label="Seções" className="flex flex-col gap-6">
      {GROUPS.map((g) => (
        <div key={g.titulo} className="flex flex-col gap-0.5">
          <span className="rotulo px-3 pb-1 text-[11px]">{g.titulo}</span>
          {g.itens.map((s) => (
            <NavLink
              key={s.href}
              to={s.href}
              reloadDocument={"recarregar" in s}
              prefetch={"recarregar" in s ? "none" : "intent"}
              className={itemClass}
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

/** Logo emblem and the name in the brand colors: "Nexo" in green and "Público" in yellow. */
function Brand() {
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

/** "Minha conta" or "Entrar", at the bottom of the sidebar. conta null: accounts disabled, no link. */
function AccountLink({ account: account }: { account: { email: string | null } }) {
  const signedIn = account.email != null;
  return (
    <NavLink to={signedIn ? "/conta" : "/entrar"} className={(a) => `${itemClass(a)} min-w-0 flex-1`}>
      <IconAccount className="size-5" />
      <span className="min-w-0">
        <span className="block">{signedIn ? "Minha conta" : "Entrar"}</span>
        {account.email && <span className="suave block truncate text-xs font-normal">{account.email}</span>}
      </span>
    </NavLink>
  );
}

/** Sign out: POST (a GET link could be triggered by another site); the server clears the cookie and goes to /entrar. */
function SignOutButton({ withText: withText = false }: { withText?: boolean }) {
  return (
    <Form method="post" action="/sair">
      <button
        type="submit"
        title="Sair da conta"
        className={`flex items-center gap-3 rounded-lg text-sm font-medium text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800 ${withText ? "w-full px-3 py-2" : "p-2"}`}
      >
        <IconSignOut className="size-5" />
        <span className={withText ? "" : "sr-only"}>Sair</span>
      </button>
    </Form>
  );
}

/** Left column, from lg up: search, navigation and, at the bottom, account, sign out and theme. */
export function Sidebar({ account: account }: { account: { email: string | null } | null }) {
  return (
    <aside className="sticky top-0 hidden h-dvh flex-col gap-6 overflow-y-auto border-r border-(--barra-borda) bg-(--barra-fundo) px-3 py-6 lg:flex">
      <div className="px-3">
        <Brand />
      </div>
      <GlobalSearch />
      <SectionNav />
      <div className="mt-auto flex items-center gap-1 border-t border-(--barra-borda) pt-3">
        {account ? <AccountLink account={account} /> : <span className="flex-1" />}
        {account?.email && <SignOutButton />}
        <ThemeToggle />
      </div>
    </aside>
  );
}

/** Below lg: brand, theme, account and the menu (a <details>, opens without JavaScript) with search and sections. */
export function MobileHeader({ account: account }: { account: { email: string | null } | null }) {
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
          <IconMenu className="size-5 group-open:hidden" />
          <IconClose className="hidden size-5 group-open:block" />
        </summary>
        <div
          id="menu-movel"
          className="fixed inset-x-0 top-14 bottom-0 flex flex-col gap-6 overflow-y-auto border-t border-(--barra-borda) bg-(--barra-fundo) px-3 py-6"
        >
          <GlobalSearch />
          <SectionNav />
          {account?.email && (
            <div className="mt-auto flex flex-col gap-0.5 border-t border-(--barra-borda) pt-3">
              <AccountLink account={account} />
              <SignOutButton withText />
            </div>
          )}
        </div>
      </details>
      <Brand />
      <div className="ml-auto flex items-center gap-1">
        <ThemeToggle />
        {account && (
          <NavLink
            to={account.email ? "/conta" : "/entrar"}
            className="rounded-lg p-2 text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
          >
            <IconAccount className="size-5" />
            <span className="sr-only">{account.email ? "Minha conta" : "Entrar"}</span>
          </NavLink>
        )}
      </div>
    </header>
  );
}

export function Footer({ updatedAt: updatedAt, repository: repository, source: source }: { updatedAt: string | null; repository: string | null; source: SourceStatus | null }) {
  return (
    <footer className="mt-9 border-t border-(--barra-borda) text-sm">
      <div className="suave flex flex-col gap-3 px-3 py-6 sm:flex-row sm:flex-wrap sm:items-center sm:gap-x-6 lg:px-6">
        <span>
          Dados atualizados em{" "}
          <span className="font-medium text-slate-800 tabular-nums dark:text-slate-200">
            {updatedAt ? instant(updatedAt) : "—"}
          </span>
        </span>
        <a
          href="https://dadosabertos.camara.leg.br/"
          target="_blank"
          rel="noreferrer"
          className="inline-flex items-center gap-1 hover:underline"
        >
          Fonte: Dados Abertos da Câmara dos Deputados <IconExternal className="size-3.5" />
        </a>
        {source && sourceDeservesNotice(source) && <SourceIndicator source={source} />}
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
        {repository && (
          <a
            href={repository}
            target="_blank"
            rel="noreferrer"
            className="inline-flex items-center gap-1 hover:underline sm:ml-auto"
          >
            <IconGithub /> Código do projeto
          </a>
        )}
      </div>
    </footer>
  );
}
