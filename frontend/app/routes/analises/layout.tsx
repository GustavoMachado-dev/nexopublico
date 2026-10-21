import { Outlet, useLocation } from "react-router";
import { IconeAlerta, IconeAmpulheta, IconeRede } from "~/components/icones";
import { Abas, TituloPagina } from "~/components/ui";

export default function Analises() {
  const { pathname } = useLocation();
  return (
    <>
      <TituloPagina
        titulo="Análises"
        descricao="Visões que cruzam os dados: quem vota com quem, onde os projetos param e quais gastos fogem do padrão. A sobreposição entre frentes fica em Frentes."
      />
      <Abas
        abas={[
          { href: "/analises", titulo: "Mapa de proximidade de voto", icone: IconeRede, ativa: pathname === "/analises" },
          { href: "/analises/gargalos", titulo: "Gargalos da tramitação", icone: IconeAmpulheta, ativa: pathname.startsWith("/analises/gargalos") },
          { href: "/analises/outliers", titulo: "Valores incomuns", icone: IconeAlerta, ativa: pathname.startsWith("/analises/outliers") },
        ]}
      />
      <div className="pt-5">
        <Outlet />
      </div>
    </>
  );
}

export { ErrorBoundary } from "~/lib/rota";
