import { useEffect, useState } from "react";
import { Link, NavLink, useLocation, useNavigation } from "react-router";
import { instante } from "~/lib/formato";
import { BuscaGlobal } from "./busca-global";
import { IconeConta, IconeAgenda, IconeAnalises, IconeBaixar, IconeCamadas, IconeDeputados, IconeExterno, IconeFechar, IconeFaisca, IconeGastos, IconeGithub, IconeInfo, IconeLogo, IconeLua, IconeMenu, IconePartidos, IconeProposicoes, IconeSol, IconeVotacoes } from "./icones";
import { IndicadorFonte } from "./fonte";
import { ResumoVisitas } from "./visitas";
import type { SituacaoFonte, Visitas } from "~/types/referencias";

const SECOES = [
  { href: "/deputados", titulo: "Deputados", Icone: IconeDeputados },
  { href: "/gastos", titulo: "Gastos", Icone: IconeGastos },
  { href: "/votacoes", titulo: "Votações", Icone: IconeVotacoes },
  { href: "/proposicoes", titulo: "Proposições", Icone: IconeProposicoes },
  { href: "/partidos", titulo: "Partidos", Icone: IconePartidos },
  { href: "/frentes", titulo: "Frentes", Icone: IconeCamadas },
  { href: "/agenda", titulo: "Agenda", Icone: IconeAgenda },
  { href: "/analises", titulo: "Análises", Icone: IconeAnalises },
  // Recarrega o documento: a página de relatórios tem uma CSP própria (connect-src com a API da Anthropic).
  { href: "/relatorios", titulo: "Relatórios", Icone: IconeFaisca, recarregar: true },
  { href: "/dados", titulo: "Downloads", Icone: IconeBaixar },
  { href: "/sobre", titulo: "Sobre o projeto", Icone: IconeInfo },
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

/** Link da conta no cabeçalho: "Entrar" ou "Minha conta". conta null: contas desligadas, sem link. */
function LinkConta({ conta }: { conta: { email: string | null } }) {
  const entrou = conta.email != null;
  return (
    <NavLink
      to={entrou ? "/conta" : "/entrar"}
      title={conta.email ?? undefined}
      className={({ isActive }) =>
        `inline-flex items-center gap-1.5 rounded-lg px-2 py-2 text-sm font-medium whitespace-nowrap ${
          isActive ? "bg-destaque-50 text-destaque-800 dark:bg-destaque-950 dark:text-destaque-200" : "text-slate-700 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
        }`
      }
    >
      <IconeConta className="size-5" />
      <span className="hidden sm:inline">{entrou ? "Minha conta" : "Entrar"}</span>
    </NavLink>
  );
}

export function Cabecalho({ conta }: { conta: { email: string | null } | null }) {
  const [menu, setMenu] = useState(false);
  const local = useLocation();
  useEffect(() => setMenu(false), [local.pathname, local.search]);

  const linkClasse = ({ isActive }: { isActive: boolean }) =>
    `inline-flex items-center gap-1.5 rounded-md px-2.5 py-1.5 text-sm font-medium whitespace-nowrap ${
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

        {/* Entre xl e 2xl, sem ícones e com a busca mais estreita: as dez seções cabem a partir de 1280 px. Relatórios (a 11ª) só aparece aqui a partir do 2xl; abaixo, fica no menu móvel, no rodapé e nos botões "Relatório com IA" das páginas. */}
        <nav aria-label="Seções" className="ml-4 hidden items-center gap-0.5 xl:flex">
          {SECOES.map((s) => (
            <NavLink key={s.href} to={s.href} reloadDocument={"recarregar" in s} className={(a) => `${linkClasse(a)}${"recarregar" in s ? " max-2xl:hidden" : ""}`}>
              <s.Icone className="hidden opacity-80 2xl:inline" />
              {s.titulo}
            </NavLink>
          ))}
        </nav>

        <div className="ml-auto hidden w-64 md:block xl:w-48 2xl:w-64">{local.pathname !== "/" && <BuscaGlobal />}</div>
        <AlternarTema />
        {conta && <LinkConta conta={conta} />}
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
              <NavLink key={s.href} to={s.href} reloadDocument={"recarregar" in s} className={linkClasse}>
                <s.Icone className="opacity-80" />
                {s.titulo}
              </NavLink>
            ))}
          </nav>
        </div>
      )}
    </header>
  );
}

export function Rodape({
  atualizadoEm,
  repositorio,
  fonte,
  visitas,
}: {
  atualizadoEm: string | null;
  repositorio: string | null;
  fonte: SituacaoFonte | null;
  visitas: Visitas | null;
}) {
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
        {fonte && <IndicadorFonte fonte={fonte} />}
        {visitas && <ResumoVisitas visitas={visitas} />}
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
