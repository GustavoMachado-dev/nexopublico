import { Link, Outlet, useLocation } from "react-router";
import type { Route } from "./+types/layout";
import { MensagemConta } from "~/components/conta";
import { IconeConta, IconeDeputados, IconeEscudo } from "~/components/icones";
import { Abas, TituloPagina } from "~/components/ui";
import { exigirUsuario } from "~/lib/conta.server";

/** Área da conta: só com sessão (sem ela, /entrar?volta=). */
export async function loader({ request }: Route.LoaderArgs) {
  const { usuario } = await exigirUsuario(request);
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
          { href: "/conta/dados", titulo: "Dados e privacidade", icone: IconeEscudo, ativa: pathname.startsWith("/conta/dados") },
        ]}
      />
      <div className="flex flex-col gap-5 pt-5">
        {!loaderData.usuario.perfil && !pathname.startsWith("/conta/perfil") && (
          <MensagemConta tom="aviso">
            Falta completar o perfil da conta (nome, data de nascimento, UF e perfil de uso).{" "}
            <Link to="/conta/perfil" className="link">
              Completar agora
            </Link>
          </MensagemConta>
        )}
        <Outlet />
      </div>
    </div>
  );
}

export { ErrorBoundary } from "~/lib/rota";
