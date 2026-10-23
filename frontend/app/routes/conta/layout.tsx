import { Outlet, redirect, useLocation } from "react-router";
import type { Route } from "./+types/layout";
import { IconeChave, IconeConta, IconeDeputados, IconeDocumento, IconeEscudo, IconeSino } from "~/components/icones";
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
  return (
    <div className="mx-auto max-w-4xl">
      <TituloPagina titulo="Minha conta" descricao={loaderData.usuario.email} />
      <Abas
        abas={[
          { href: "/conta", titulo: "Acesso e sessões", icone: IconeConta, ativa: pathname === "/conta" },
          { href: "/conta/perfil", titulo: "Perfil", icone: IconeDeputados, ativa: pathname.startsWith("/conta/perfil") },
          { href: "/conta/seguindo", titulo: "Seguindo", icone: IconeSino, ativa: pathname.startsWith("/conta/seguindo") },
          { href: "/conta/relatorios", titulo: "Relatórios", icone: IconeDocumento, ativa: pathname.startsWith("/conta/relatorios") },
          { href: "/conta/chaves", titulo: "Chaves de API", icone: IconeChave, ativa: pathname.startsWith("/conta/chaves") },
          { href: "/conta/dados", titulo: "Dados e privacidade", icone: IconeEscudo, ativa: pathname.startsWith("/conta/dados") },
        ]}
      />
      <div className="flex flex-col gap-6 pt-6">
        <Outlet />
      </div>
    </div>
  );
}

export { ErrorBoundary } from "~/lib/rota";
