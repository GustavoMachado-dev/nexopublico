import { Link, useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";
import { MetaPagina } from "~/components/compartilhamento";
import { Secao, TituloPagina } from "~/components/ui";
import { data } from "~/lib/formato";
import { VERSAO_TERMOS } from "~/lib/termos";

const SECOES: { titulo: string; itens: React.ReactNode[] }[] = [
  {
    titulo: "1. Objeto",
    itens: [
      "O NexoPúblico é um projeto independente, mantido por Gustavo Machado, que reúne e organiza dados abertos publicados pela Câmara dos Deputados.",
      "O NexoPúblico não tem vínculo com a Câmara dos Deputados nem com qualquer partido ou órgão público.",
    ],
  },
  {
    titulo: "2. Dados exibidos",
    itens: [
      "Os dados têm origem nos Dados Abertos da Câmara dos Deputados. O projeto os organiza e calcula as métricas descritas na metodologia, sem alterar o conteúdo publicado pela fonte.",
      <>
        A base processada pode ser reutilizada nos termos da licença CC BY 4.0, com atribuição, conforme a página{" "}
        <Link to="/dados" className="link">
          Downloads
        </Link>
        .
      </>,
    ],
  },
  {
    titulo: "3. Limitação de responsabilidade",
    itens: [
      "As informações podem conter erros ou atrasos da fonte ou do processamento e não representam posição oficial da Câmara dos Deputados.",
      "As métricas descrevem dados públicos e não constituem juízo sobre a conduta de parlamentares.",
      "O serviço é oferecido sem garantia de disponibilidade contínua.",
    ],
  },
  {
    titulo: "4. Conta de usuário",
    itens: [
      "A conta é opcional, pessoal e intransferível, e exige idade mínima de 16 anos.",
      "O titular deve informar dados verdadeiros e é responsável pela guarda da senha.",
      "O titular pode excluir a conta a qualquer momento, em Minha conta.",
    ],
  },
  {
    titulo: "5. Uso aceitável",
    itens: [
      "É vedado usar o serviço para fins ilícitos, tentar acessar áreas ou dados não públicos e realizar acessos automatizados que comprometam o funcionamento do site.",
      "Para uso automatizado, devem ser utilizados a API pública ou os arquivos de Downloads.",
    ],
  },
  {
    titulo: "6. Suspensão",
    itens: ["Contas utilizadas em desacordo com estes termos podem ser suspensas ou excluídas."],
  },
  {
    titulo: "7. Alterações",
    itens: ["Estes termos podem ser atualizados. Em caso de alteração, o novo texto será solicitado para aceite no próximo acesso à conta."],
  },
  {
    titulo: "8. Legislação e foro",
    itens: ["Aplica-se a legislação brasileira. Fica eleito o foro do domicílio do usuário."],
  },
];

export default function Termos() {
  const contato = useRouteLoaderData<typeof rootLoader>("root")?.emailPrivacidade;
  return (
    <div className="mx-auto flex max-w-4xl flex-col gap-5">
      <MetaPagina titulo="Termos de uso" descricao="Condições de uso do NexoPúblico." />
      <TituloPagina titulo="Termos de uso" descricao={`Versão de ${data(VERSAO_TERMOS)}.`} />
      {SECOES.map((s) => (
        <Secao key={s.titulo} titulo={s.titulo}>
          <ul className="list-disc space-y-1.5 pl-5 text-sm">
            {s.itens.map((item, i) => (
              <li key={i}>{item}</li>
            ))}
          </ul>
        </Secao>
      ))}
      {contato && (
        <Secao titulo="9. Contato">
          <p className="text-sm">
            <a href={`mailto:${contato}`} className="link">
              {contato}
            </a>
          </p>
        </Secao>
      )}
    </div>
  );
}

export { ErrorBoundary } from "~/lib/rota";
