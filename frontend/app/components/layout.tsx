import { useEffect, useState } from "react";
import { Link, NavLink, useLocation, useNavigation } from "react-router";
import { instante } from "~/lib/formato";
import { BuscaGlobal } from "./busca-global";
import { IconeExterno, IconeFechar, IconeGithub, IconeLogo, IconeLua, IconeMenu, IconeSol } from "./icones";

const SECOES = [
  { href: "/deputados", titulo: "Deputados" },
  { href: "/gastos", titulo: "Gastos" },
  { href: "/votacoes", titulo: "Votações" },
  { href: "/proposicoes", titulo: "Proposições" },
  { href: "/partidos", titulo: "Partidos" },
  { href: "/agenda", titulo: "Agenda" },
  { href: "/analises", titulo: "Análises" },
  { href: "/sobre", titulo: "Sobre o projeto" },
];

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

export function Cabecalho() {
  const [menu, setMenu] = useState(false);
  const local = useLocation();
  useEffect(() => setMenu(false), [local.pathname, local.search]);

  const linkClasse = ({ isActive }: { isActive: boolean }) =>
    `rounded-md px-2.5 py-1.5 text-sm font-medium whitespace-nowrap ${
      isActive
        ? "bg-destaque-50 text-destaque-800 dark:bg-destaque-950 dark:text-destaque-200"
        : "text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
    }`;

  return (
    <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/90 backdrop-blur dark:border-slate-800 dark:bg-slate-950/90">
      <a href="#conteudo" className="sr-only-focavel">
        Pular para o conteúdo
      </a>
      <div className="mx-auto flex max-w-[1680px] items-center gap-3 px-4 py-2.5">
        <Link to="/" className="flex items-center gap-2 font-semibold tracking-tight">
          <IconeLogo />
          <span className="text-lg">NexoPúblico</span>
        </Link>

        <nav aria-label="Seções" className="ml-4 hidden items-center gap-0.5 xl:flex">
          {SECOES.map((s) => (
            <NavLink key={s.href} to={s.href} className={linkClasse}>
              {s.titulo}
            </NavLink>
          ))}
        </nav>

        <div className="ml-auto hidden w-64 md:block">{local.pathname !== "/" && <BuscaGlobal />}</div>
        <AlternarTema />
        <button
          type="button"
          className="rounded-lg p-2 text-slate-700 hover:bg-slate-100 xl:hidden dark:text-slate-300 dark:hover:bg-slate-800"
          aria-expanded={menu}
          aria-controls="menu-movel"
          onClick={() => setMenu((m) => !m)}
        >
          <span className="sr-only">{menu ? "Fechar menu" : "Abrir menu"}</span>
          {menu ? <IconeFechar className="size-5" /> : <IconeMenu className="size-5" />}
        </button>
      </div>

      {menu && (
        <div id="menu-movel" className="border-t border-slate-200 px-4 pt-3 pb-4 xl:hidden dark:border-slate-800">
          <div className="mb-3 md:hidden">
            <BuscaGlobal />
          </div>
          <nav aria-label="Seções" className="grid grid-cols-2 gap-1 sm:grid-cols-4">
            {SECOES.map((s) => (
              <NavLink key={s.href} to={s.href} className={linkClasse}>
                {s.titulo}
              </NavLink>
            ))}
          </nav>
        </div>
      )}
    </header>
  );
}

export function Rodape({ atualizadoEm, repositorio }: { atualizadoEm: string | null; repositorio: string | null }) {
  return (
    <footer className="mt-16 border-t border-slate-200 bg-white text-sm dark:border-slate-800 dark:bg-slate-900">
      <div className="suave mx-auto flex max-w-[1680px] flex-col gap-2 px-4 py-6 sm:flex-row sm:flex-wrap sm:items-center sm:gap-x-6">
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
        <Link to="/sobre#metodologia" className="hover:underline">
          Metodologia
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
