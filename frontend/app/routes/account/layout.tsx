import { Outlet, redirect, useLocation } from "react-router";
import type { Route } from "./+types/layout";
import { IconAnalyses, IconKey, IconAccount, IconDeputies, IconDocument, IconShield, IconBell } from "~/components/icons";
import { Tabs, PageTitle } from "~/components/ui";
import { requireUser } from "~/lib/account.server";
import { pageAddress } from "~/lib/url";
import { incompleteAccount } from "~/types/account";

/** Account area: session required (without one, /entrar?volta=); an incomplete account goes to the profile first. */
export async function loader({ request }: Route.LoaderArgs) {
  const { usuario: user } = await requireUser(request);
  if (incompleteAccount(user) && pageAddress(request).caminho !== "/conta/perfil") throw redirect("/conta/perfil");
  return { usuario: user };
}

export default function Account({ loaderData }: Route.ComponentProps) {
  const { pathname } = useLocation();
  const tabs = [
    { href: "/conta", titulo: "Acesso e sessões", icone: IconAccount, ativa: pathname === "/conta" },
    { href: "/conta/perfil", titulo: "Perfil", icone: IconDeputies, ativa: pathname.startsWith("/conta/perfil") },
    { href: "/conta/seguindo", titulo: "Seguindo", icone: IconBell, ativa: pathname.startsWith("/conta/seguindo") },
    { href: "/conta/relatorios", titulo: "Relatórios", icone: IconDocument, ativa: pathname.startsWith("/conta/relatorios") },
    { href: "/conta/chaves", titulo: "Chaves de API", icone: IconKey, ativa: pathname.startsWith("/conta/chaves") },
    { href: "/conta/uso", titulo: "Uso", icone: IconAnalyses, ativa: pathname.startsWith("/conta/uso") },
    { href: "/conta/dados", titulo: "Dados e privacidade", icone: IconShield, ativa: pathname.startsWith("/conta/dados") },
  ];
  // Account menu: a row of tabs up to lg; from there on, a sticky column (3 of 12) beside the content (9 of 12).
  return (
    <>
      <PageTitle titulo="Minha conta" descricao={loaderData.usuario.email} />
      <div className="grade-12 items-start">
        <div className="col-span-12 lg:hidden">
          <Tabs tabs={tabs} />
        </div>
        <div className="hidden lg:sticky lg:top-20 lg:col-span-3 lg:block">
          <Tabs tabs={tabs} vertical />
        </div>
        <div className="col-span-12 flex min-w-0 flex-col gap-6 lg:col-span-9">
          <Outlet />
        </div>
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
