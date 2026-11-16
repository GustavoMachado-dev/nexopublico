import { Outlet, useLocation } from "react-router";
import { IconAlert, IconHourglass, IconNetwork } from "~/components/icones";
import { Tabs, PageTitle } from "~/components/ui";

export default function Analyses() {
  const { pathname } = useLocation();
  return (
    <>
      <PageTitle
        titulo="Análises"
        descricao="Visões que cruzam os dados: quem vota com quem, onde os projetos param e quais gastos fogem do padrão. A sobreposição entre frentes fica em Frentes."
      />
      <Tabs
        tabs={[
          { href: "/analises", titulo: "Mapa de proximidade de voto", icone: IconNetwork, ativa: pathname === "/analises" },
          { href: "/analises/gargalos", titulo: "Gargalos da tramitação", icone: IconHourglass, ativa: pathname.startsWith("/analises/gargalos") },
          { href: "/analises/outliers", titulo: "Valores incomuns", icone: IconAlert, ativa: pathname.startsWith("/analises/outliers") },
        ]}
      />
      <div className="pt-5">
        <Outlet />
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
