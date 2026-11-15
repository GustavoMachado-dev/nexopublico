import { Outlet, redirect, useLocation } from "react-router";
import type { Route } from "./+types/layout";
import { IconeAnalises, IconeChave, IconeConta, IconeDeputados, IconeDocumento, IconeEscudo, IconeSino } from "~/components/icones";
import { Abas, TituloPagina } from "~/components/ui";
import { exigirUsuario } from "~/lib/conta.server";
import { enderecoDaPagina } from "~/lib/url";
import { contaIncompleta } from "~/types/conta";

/** Área da conta: só com sessão (sem ela, /entrar?volta=); conta incompleta vai primeiro ao perfil. */
export async function loader({ request }: Route.LoaderArgs) {
  const { usuario } = await exigirUsuario(request);
  if (contaIncompleta(usuario) && enderecoDaPagina(request).caminho !== "/conta/perfil") throw redirect("/conta/perfil");
  return { usuario };
}

export default function Conta({ loaderData }: Route.ComponentProps) {
  const { pathname } = useLocation();
  const abas = [
    { href: "/conta", titulo: "Acesso e sessões", icone: IconeConta, ativa: pathname === "/conta" },
    { href: "/conta/perfil", titulo: "Perfil", icone: IconeDeputados, ativa: pathname.startsWith("/conta/perfil") },
    { href: "/conta/seguindo", titulo: "Seguindo", icone: IconeSino, ativa: pathname.startsWith("/conta/seguindo") },
    { href: "/conta/relatorios", titulo: "Relatórios", icone: IconeDocumento, ativa: pathname.startsWith("/conta/relatorios") },
    { href: "/conta/chaves", titulo: "Chaves de API", icone: IconeChave, ativa: pathname.startsWith("/conta/chaves") },
    { href: "/conta/uso", titulo: "Uso", icone: IconeAnalises, ativa: pathname.startsWith("/conta/uso") },
    { href: "/conta/dados", titulo: "Dados e privacidade", icone: IconeEscudo, ativa: pathname.startsWith("/conta/dados") },
  ];
  // Menu da conta: linha de abas até lg; dali em diante, coluna fixa (3 de 12) ao lado do conteúdo (9 de 12).
  return (
    <>
      <TituloPagina titulo="Minha conta" descricao={loaderData.usuario.email} />
      <div className="grade-12 items-start">
        <div className="col-span-12 lg:hidden">
          <Abas abas={abas} />
        </div>
        <div className="hidden lg:sticky lg:top-20 lg:col-span-3 lg:block">
          <Abas abas={abas} vertical />
        </div>
        <div className="col-span-12 flex min-w-0 flex-col gap-6 lg:col-span-9">
          <Outlet />
        </div>
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
