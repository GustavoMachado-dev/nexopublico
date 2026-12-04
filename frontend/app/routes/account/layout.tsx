/**
 * Account area frame: requires a session and the accepted terms, and shows the tabs of the account pages.
 *
 * @module ~/routes/account/layout
 * @layer presentation
 * @route /conta
 */
import { Outlet, redirect, useLocation } from "react-router";
import type { Route } from "./+types/layout";
import { IconAnalyses, IconKey, IconAccount, IconDeputies, IconDocument, IconShield, IconBell } from "~/components/icons";
import { Tabs, PageTitle } from "~/components/ui";
import { requireUser } from "~/lib/account.server";
import { pageAddress } from "~/lib/url";
import { incompleteAccount } from "~/types/account";

/** Account area: session required (without one, /entrar?volta=); an incomplete account goes to the profile first. */
export async function loader({ request }: Route.LoaderArgs) {
  const { user: user } = await requireUser(request);
  if (incompleteAccount(user) && pageAddress(request).path !== "/conta/perfil") throw redirect("/conta/perfil");
  return { user: user };
}

export default function Account({ loaderData }: Route.ComponentProps) {
  const { pathname } = useLocation();
  const tabs = [
    { href: "/conta", title: "Acesso e sessões", icon: IconAccount, active: pathname === "/conta" },
    { href: "/conta/perfil", title: "Perfil", icon: IconDeputies, active: pathname.startsWith("/conta/perfil") },
    { href: "/conta/seguindo", title: "Seguindo", icon: IconBell, active: pathname.startsWith("/conta/seguindo") },
    { href: "/conta/relatorios", title: "Relatórios", icon: IconDocument, active: pathname.startsWith("/conta/relatorios") },
    { href: "/conta/chaves", title: "Chaves de API", icon: IconKey, active: pathname.startsWith("/conta/chaves") },
    { href: "/conta/uso", title: "Uso", icon: IconAnalyses, active: pathname.startsWith("/conta/uso") },
    { href: "/conta/dados", title: "Dados e privacidade", icon: IconShield, active: pathname.startsWith("/conta/dados") },
  ];

  // Account menu: a row of tabs up to lg; from there on, a sticky column (3 of 12) beside the content (9 of 12).
  return (
    <>
      <PageTitle title="Minha conta" description={loaderData.user.email} />
      <div className="grid-12 items-start">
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
