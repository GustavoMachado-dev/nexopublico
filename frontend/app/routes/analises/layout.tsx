import { Outlet, useLocation } from "react-router";
import { IconeAlerta, IconeAmpulheta, IconeCamadas, IconeRede } from "~/components/icones";
import { Abas, TituloPagina } from "~/components/ui";

export default function Analises() {
  const { pathname } = useLocation();
  return (
    <>
      <TituloPagina
        titulo="Análises"
        descricao="Visões que cruzam os dados: quem vota com quem, quais frentes reúnem os mesmos deputados, onde os projetos param e quais gastos fogem do padrão."
      />
      <Abas
        abas={[
          { href: "/analises", titulo: "Mapa de proximidade de voto", icone: IconeRede, ativa: pathname === "/analises" },
          { href: "/analises/frentes", titulo: "Sobreposição de frentes", icone: IconeCamadas, ativa: pathname.startsWith("/analises/frentes") },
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
