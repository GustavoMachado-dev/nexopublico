/**
 * Site frame: sidebar, mobile header, bottom navigation for the installed app, footer, theme toggle, navigation
 * progress bar and service worker registration.
 *
 * @module ~/components/layout
 * @layer presentation
 */
import { useEffect, useRef, useState } from "react";
import { Form, Link, NavLink, useLocation, useNavigation } from "react-router";
import { instant } from "~/lib/format";
import { useHydrated } from "~/lib/use-hydrated";
import { GlobalSearch } from "./global-search";
import {
  IconAccount,
  IconAgenda,
  IconAnalyses,
  IconDownload,
  IconLayers,
  IconDeputies,
  IconExternal,
  IconClose,
  IconSuppliers,
  IconSpending,
  IconGithub,
  IconInfo,
  IconInstitution,
  IconMoon,
  IconMenu,
  IconParties,
  IconProposals,
  IconSignOut,
  IconSun,
  IconVotingEvents,
} from "./icons";
import { SourceIndicator, sourceDeservesNotice } from "./source";
import type { SourceStatus } from "~/types/references";

/** Navigation in three groups: what you look up, what you explore and the project itself. */
const GROUPS = [
  {
    title: "Consultar",
    items: [
      { href: "/deputados", title: "Deputados", Icon: IconDeputies },
      { href: "/gastos", title: "Gastos", Icon: IconSpending },
      { href: "/fornecedores", title: "Fornecedores", Icon: IconSuppliers },
      { href: "/votacoes", title: "Votações", Icon: IconVotingEvents },
      { href: "/proposicoes", title: "Proposições", Icon: IconProposals },
    ],
  },
  {
    title: "Explorar",
    items: [
      { href: "/partidos", title: "Partidos", Icon: IconParties },
      { href: "/frentes", title: "Frentes", Icon: IconLayers },
      { href: "/orgaos", title: "Órgãos", Icon: IconInstitution },
      { href: "/agenda", title: "Agenda", Icon: IconAgenda },
      { href: "/analises", title: "Análises", Icon: IconAnalyses },
    ],
  },
  {
    title: "Projeto",
    items: [
      { href: "/dados", title: "Downloads", Icon: IconDownload },
      { href: "/sobre", title: "Sobre o projeto", Icon: IconInfo },
    ],
  },
];

const SECTIONS = GROUPS.flatMap((g) => g.items);

interface BottomNavProps {
  account: { email: string | null } | null;
}

/**
 * App-style bottom navigation bar. Only shown when the site is installed (display-mode: standalone) on small
 * screens — visibility is controlled by the `.nav-inferior` class (media query in app.css). In the browser and on
 * desktop the site keeps the regular sidebar and menu.
 */
export function BottomNav({ account }: BottomNavProps) {
  const items: { to: string; title: string; Icon: typeof IconDeputies }[] = [
    { to: "/deputados", title: "Deputados", Icon: IconDeputies },
    { to: "/gastos", title: "Gastos", Icon: IconSpending },
    { to: "/votacoes", title: "Votações", Icon: IconVotingEvents },
    { to: "/analises", title: "Análises", Icon: IconAnalyses },
  ];
  if (account) items.push({ to: account.email ? "/conta" : "/entrar", title: account.email ? "Conta" : "Entrar", Icon: IconAccount });

  return (
    <nav
      aria-label="Navegação principal"
      className="bottom-nav fixed inset-x-0 bottom-0 z-40 items-stretch justify-around border-t border-(--bar-border) bg-(--bar-bg) pb-[env(safe-area-inset-bottom)] backdrop-blur"
    >
      {items.map(({ to, title, Icon }) => (
        <NavLink
          key={to}
          to={to}
          end={to === "/conta"}
          className={({ isActive }) =>
            `flex flex-1 flex-col items-center gap-0.5 py-2 text-[11px] font-medium ${
              isActive ? "text-brand-700 dark:text-brand-200" : "text-slate-600 dark:text-slate-400"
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
export function sectionFromPath(path: string): { href: string; title: string } | null {
  return SECTIONS.filter((s) => path === s.href || path.startsWith(`${s.href}/`)).sort((a, b) => b.href.length - a.href.length)[0] ?? null;
}

/** Script that runs before the first paint: applies the saved theme (or the system one) without flashing. */
export const THEME_SCRIPT = `(function(){try{var t=localStorage.getItem("tema");var e=t?t==="escuro":matchMedia("(prefers-color-scheme: dark)").matches;var h=document.documentElement;h.classList.toggle("dark",e);}catch(_){}})();`;

/**
 * Light/dark theme switch; the choice stays in the browser (localStorage). The accessible name says what the button
 * will do and follows the theme class through CSS, so it is right from the server HTML, before any JavaScript.
 */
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
      <span className="sr-only dark:hidden">Ativar modo escuro</span>
      <span className="hidden dark:block dark:sr-only">Ativar modo claro</span>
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
      className="fixed inset-x-0 top-0 z-50 h-0.5 animate-[appear_0s_150ms_forwards] overflow-hidden opacity-0"
    >
      {/* Reduced motion: a still, full-width bar instead of the sliding one. */}
      <div className="h-full w-2/5 animate-[progress-slide_1.1s_ease-in-out_infinite] bg-accent-500 motion-reduce:w-full motion-reduce:animate-none" />
    </div>
  );
}

const itemClass = ({ isActive }: { isActive: boolean }) =>
  `flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium ${
    isActive
      ? "bg-brand-50 text-brand-800 shadow-[inset_3px_0_0_var(--color-gold-400)] dark:bg-brand-950 dark:text-brand-200"
      : "text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
  }`;

function SectionNav() {
  return (
    <nav aria-label="Seções" className="flex flex-col gap-6">
      {GROUPS.map((g) => (
        <div key={g.title} className="flex flex-col gap-0.5">
          <span className="label px-3 pb-1 text-[11px]">{g.title}</span>
          {g.items.map((s) => (
            <NavLink key={s.href} to={s.href} reloadDocument={"reload" in s} prefetch={"reload" in s ? "none" : "intent"} className={itemClass}>
              <s.Icon className="opacity-80" />
              {s.title}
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
        <span className="text-brand-800 dark:text-brand-200">Nexo</span>
        <span className="text-gold-500 dark:text-gold-400">Público</span>
      </span>
    </Link>
  );
}

interface AccountLinkProps {
  account: { email: string | null };
}

/** "Minha conta" or "Entrar", at the bottom of the sidebar. conta null: accounts disabled, no link. */
function AccountLink({ account }: AccountLinkProps) {
  const signedIn = account.email != null;

  return (
    <NavLink to={signedIn ? "/conta" : "/entrar"} className={(a) => `${itemClass(a)} min-w-0 flex-1`}>
      <IconAccount className="size-5" />
      <span className="min-w-0">
        <span className="block">{signedIn ? "Minha conta" : "Entrar"}</span>
        {account.email && <span className="muted block truncate text-xs font-normal">{account.email}</span>}
      </span>
    </NavLink>
  );
}

interface SignOutButtonProps {
  withText?: boolean;
}

/** Sign out: POST (a GET link could be triggered by another site); the server clears the cookie and goes to /entrar. */
function SignOutButton({ withText = false }: SignOutButtonProps) {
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

interface SidebarProps {
  account: { email: string | null } | null;
}

/**
 * Left column, from lg up: search, navigation and, at the bottom, account, sign out and theme. It is the site header
 * (banner landmark) on desktop; below lg, MobileHeader takes that role.
 */
export function Sidebar({ account }: SidebarProps) {
  return (
    <header className="sticky top-0 hidden h-dvh flex-col gap-6 overflow-y-auto border-r border-(--bar-border) bg-(--bar-bg) px-3 py-6 lg:flex">
      <div className="px-3">
        <Brand />
      </div>
      <GlobalSearch searchLabel="Busca no site" />
      <SectionNav />
      <div className="mt-auto flex items-center gap-1 border-t border-(--bar-border) pt-3">
        {account ? <AccountLink account={account} /> : <span className="flex-1" />}
        {account?.email && <SignOutButton />}
        <ThemeToggle />
      </div>
    </header>
  );
}

interface MobileHeaderProps {
  account: { email: string | null } | null;
}

/**
 * Below lg: brand, theme, account and the menu (a <details>, opens without JavaScript) with search and sections.
 * While the menu is open, the content behind it (elements marked data-menu-inert) is inert, so Tab stays in the menu;
 * Esc closes it and returns focus to the button.
 */
export function MobileHeader({ account }: MobileHeaderProps) {
  const menu = useRef<HTMLDetailsElement>(null);
  const button = useRef<HTMLElement>(null);
  const [isOpen, setIsOpen] = useState(false);
  const hydrated = useHydrated();
  const local = useLocation();
  useEffect(() => {
    const m = menu.current;
    if (!m?.open) return;
    const focusInside = m.contains(document.activeElement);
    m.open = false;
    // Focus would otherwise fall to <body>; on a new page, the route announcer then takes it to the heading.
    if (focusInside) button.current?.focus();
  }, [local.pathname, local.search]);

  useEffect(() => {
    if (!isOpen) return;
    const behind = [...document.querySelectorAll<HTMLElement>("[data-menu-inert]")];
    for (const element of behind) element.inert = true;
    // From lg up the header is hidden: an open menu would leave the page inert.
    const desktop = matchMedia("(min-width: 64rem)");
    const close = () => {
      if (desktop.matches && menu.current) menu.current.open = false;
    };
    desktop.addEventListener("change", close);
    return () => {
      desktop.removeEventListener("change", close);
      for (const element of behind) element.inert = false;
    };
  }, [isOpen]);

  return (
    <header className="sticky top-0 z-30 flex h-[calc(3.5rem+env(safe-area-inset-top))] items-center gap-3 border-b border-(--bar-border) bg-(--bar-bg) px-3 pt-[env(safe-area-inset-top)] lg:hidden">
      <details
        ref={menu}
        className="group"
        onToggle={(e) => setIsOpen(e.currentTarget.open)}
        onKeyDown={(e) => {
          if (e.key !== "Escape" || !menu.current?.open) return;
          menu.current.open = false;
          button.current?.focus();
        }}
      >
        {/* Without JavaScript, the browser's own expanded state of <summary> applies. */}
        <summary
          ref={button}
          aria-expanded={hydrated ? isOpen : undefined}
          aria-controls="menu-movel"
          className="list-none rounded-lg p-2 text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800 [&::-webkit-details-marker]:hidden"
        >
          <span className="sr-only">Menu</span>
          <IconMenu className="size-5 group-open:hidden" />
          <IconClose className="hidden size-5 group-open:block" />
        </summary>
        <div
          id="menu-movel"
          className="fixed inset-x-0 top-[calc(3.5rem+env(safe-area-inset-top))] bottom-0 flex flex-col gap-6 overflow-y-auto border-t border-(--bar-border) bg-(--bar-bg) px-3 py-6"
        >
          <GlobalSearch searchLabel="Busca no site" />
          <SectionNav />
          {account?.email && (
            <div className="mt-auto flex flex-col gap-0.5 border-t border-(--bar-border) pt-3">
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

interface FooterProps {
  updatedAt: string | null;
  repository: string | null;
  source: SourceStatus | null;
}

/** Site footer: data update date, source status indicator, links and repository. */
export function Footer({ updatedAt, repository, source }: FooterProps) {
  return (
    <footer data-menu-inert className="mt-9 border-t border-(--bar-border) text-sm">
      <div className="muted flex flex-col gap-3 px-3 py-6 sm:flex-row sm:flex-wrap sm:items-center sm:gap-x-6 lg:px-6">
        <span>
          Dados atualizados em{" "}
          <span className="font-medium text-slate-800 tabular-nums dark:text-slate-200">{updatedAt ? instant(updatedAt) : "—"}</span>
        </span>
        <a href="https://dadosabertos.camara.leg.br/" target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 hover:underline">
          Fonte: Dados Abertos da Câmara dos Deputados <IconExternal className="size-3.5" />
        </a>
        {source && sourceDeservesNotice(source) && <SourceIndicator source={source} />}
        <Link to="/sobre#metodologia" className="hover:underline">
          Metodologia
        </Link>
        <Link to="/dados" className="hover:underline">
          Base para download
        </Link>
        <Link to="/termos" className="hover:underline">
          Termos de uso
        </Link>
        <Link to="/privacidade" className="hover:underline">
          Privacidade
        </Link>
        {repository && (
          <a href={repository} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 hover:underline sm:ml-auto">
            <IconGithub /> Código do projeto
          </a>
        )}
      </div>
    </footer>
  );
}
