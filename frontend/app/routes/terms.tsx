/**
 * Terms of use. When the text changes, change the version (lib/terms.ts and PrivacyPolicy.VERSION), which asks
 * accounts for a new acceptance.
 *
 * @module ~/routes/terms
 * @layer presentation
 * @route /termos
 */
import { Link, useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";
import { PageMeta } from "~/components/sharing";
import { Subparagraphs, LegalDocument, type Clause } from "~/components/legal-document";
import { TERMS_VERSION } from "~/lib/terms";

function clauses(contact: string): Clause[] {
  return [
    {
      id: "aceitacao",
      title: "Aceitação",
      items: [
        "Estes Termos de uso regulam o acesso e a utilização da Plataforma NexoPúblico. O acesso à Plataforma implica a ciência destes Termos, e a criação de conta depende da sua aceitação expressa.",
        <>
          A{" "}
          <Link to="/privacidade" className="link">
            Política de privacidade
          </Link>{" "}
          integra estes Termos para todos os fins.
        </>,
        "Quem não concordar com estes Termos não deve criar conta, e pode excluir a conta existente a qualquer momento.",
      ],
    },
    {
      id: "definicoes",
      title: "Definições",
      items: [
        "Para os fins destes Termos, considera-se:",
        {
          block: (
            <Subparagraphs
              items={[
                <>
                  <strong>Plataforma:</strong> o site NexoPúblico, sua interface de programação (API) pública, os arquivos disponibilizados para
                  download e os serviços a eles associados;
                </>,
                <>
                  <strong>Responsável:</strong> Gustavo Machado, responsável pelo desenvolvimento e pela manutenção da Plataforma;
                </>,
                <>
                  <strong>Visitante:</strong> pessoa que acessa a Plataforma sem conta;
                </>,
                <>
                  <strong>Usuário:</strong> pessoa natural que mantém conta na Plataforma;
                </>,
                <>
                  <strong>Fonte:</strong> os Dados Abertos da Câmara dos Deputados, publicados nos termos da Lei nº 12.527/2011 (Lei de Acesso à
                  Informação);
                </>,
                <>
                  <strong>Base processada:</strong> os dados da Fonte organizados pela Plataforma, acompanhados das métricas por ela calculadas.
                </>,
              ]}
            />
          ),
        },
      ],
    },
    {
      id: "servico",
      title: "Objeto e natureza do serviço",
      items: [
        "A Plataforma reúne, organiza e disponibiliza para consulta dados públicos da Fonte relativos a deputados federais, despesas da cota parlamentar, votações, proposições, órgãos, frentes parlamentares e eventos, acompanhados de análises e métricas cuja metodologia é publicada na própria Plataforma.",
        "A Plataforma é independente e não possui vínculo com a Câmara dos Deputados, com partidos políticos ou com qualquer órgão ou entidade pública. Seu conteúdo não constitui publicação oficial.",
        "Em caso de divergência entre a Base processada e a Fonte, prevalece a informação oficial publicada pela Câmara dos Deputados.",
        "O acesso às funcionalidades públicas é gratuito e independe de cadastro.",
      ],
    },
    {
      id: "dados-metricas",
      title: "Dados, métricas e interpretação",
      items: [
        "Os dados pessoais de parlamentares e de fornecedores exibidos na Plataforma são de acesso público e tratados exclusivamente para fins de transparência e controle social, nos termos da Política de privacidade. É vedada a sua utilização para fins discriminatórios, de assédio ou de exposição indevida de pessoas.",
        "Os dados exibidos dependem da disponibilidade, da exatidão e da tempestividade da Fonte, e estão sujeitos a atrasos de publicação, correções posteriores e eventuais falhas de processamento.",
        "As métricas e análises têm caráter exclusivamente descritivo e são calculadas segundo a metodologia publicada. Não constituem juízo de valor, avaliação de desempenho, acusação ou indicação de irregularidade na conduta de qualquer parlamentar ou pessoa.",
        "Cabe a quem utiliza os dados verificar a sua adequação ao uso pretendido e, quando necessário, confrontá-los com a Fonte.",
      ],
    },
    {
      id: "conta",
      title: "Cadastro e conta de usuário",
      items: [
        "A criação de conta é facultativa e restrita a pessoas naturais com idade igual ou superior a 18 (dezoito) anos.",
        "O Usuário declara que as informações fornecidas no cadastro são verdadeiras, exatas e atuais, e compromete-se a mantê-las atualizadas.",
        "A conta é pessoal e intransferível. O Usuário é responsável pela guarda e pelo sigilo de sua senha e pelas atividades realizadas com a sua conta, devendo comunicar imediatamente ao Responsável qualquer uso não autorizado.",
        "O Usuário pode excluir a sua conta a qualquer momento, em Minha conta, com a eliminação dos dados pessoais nos termos da Política de privacidade.",
      ],
    },
    {
      id: "uso",
      title: "Condições de uso",
      items: [
        "É vedado ao Visitante e ao Usuário:",
        {
          block: (
            <Subparagraphs
              items={[
                "utilizar a Plataforma para fins ilícitos ou contrários à moral, aos bons costumes ou à ordem pública;",
                "acessar ou tentar acessar áreas, sistemas ou dados não disponibilizados publicamente, ou contornar mecanismos de segurança e de limitação de uso;",
                "realizar acessos automatizados em volume que comprometa o funcionamento da Plataforma, devendo o uso automatizado ser feito por meio da API pública ou dos arquivos de download;",
                "introduzir códigos maliciosos ou praticar atos que causem dano ou sobrecarga à infraestrutura da Plataforma;",
                "criar conta em nome de terceiros ou com dados falsos;",
                "apresentar o conteúdo da Plataforma de forma adulterada, ou atribuir-lhe conclusões que ela não contém, inclusive com o objetivo de difundir desinformação.",
              ]}
            />
          ),
        },
      ],
    },
    {
      id: "api",
      title: "API pública e arquivos para download",
      items: [
        "A API pública e os arquivos para download estão sujeitos a limites técnicos de utilização, que podem ser alterados para preservar a estabilidade da Plataforma.",
        <>
          A Base processada pode ser reproduzida, distribuída e adaptada nos termos da licença Creative Commons Atribuição 4.0 Internacional (CC BY
          4.0), mediante atribuição ao NexoPúblico e à Fonte, na forma indicada em{" "}
          <Link to="/dados" className="link">
            Downloads
          </Link>
          .
        </>,
        "Os dados originais da Fonte permanecem sujeitos às condições de uso estabelecidas pela Câmara dos Deputados.",
      ],
    },
    {
      id: "chave-api",
      title: "Chave de API pessoal",
      items: [
        "O Usuário pode criar chaves de API pessoais em Minha conta, para utilizar a API pública com limite de requisições próprio, em lugar do limite aplicado ao endereço IP.",
        "A chave é pessoal e intransferível e é exibida uma única vez, no momento da criação. O Usuário é responsável pela sua guarda e pelas requisições realizadas com ela, devendo revogá-la imediatamente em caso de exposição.",
        "O Responsável poderá revogar chaves utilizadas em violação a estes Termos, em especial às condições da cláusula 6, e alterar os limites aplicáveis para preservar a estabilidade da Plataforma.",
      ],
    },
    {
      id: "relatorios-ia",
      title: "Relatórios com inteligência artificial",
      items: [
        "A Plataforma permite ao Visitante e ao Usuário gerar relatórios por meio de modelo de linguagem de provedor por eles escolhido dentre os indicados na página da funcionalidade, a partir de dados da Base processada por eles escolhidos, mediante chave de API pertencente ao próprio Visitante ou Usuário.",
        "A chamada ao modelo é realizada a partir do navegador de quem gera o relatório, sob a conta e os termos por ele contratados com o provedor, que cobra diretamente os valores correspondentes. As estimativas de custo exibidas na Plataforma são aproximadas.",
        "O texto gerado é produzido automaticamente, não é revisado pelo Responsável e pode conter erros, omissões ou interpretações inadequadas dos dados. Todo relatório é identificado como texto gerado por modelo de linguagem, com a indicação do modelo, da data, do pedido e dos dados utilizados, e essa identificação deve ser mantida na sua reprodução ou divulgação.",
        "Cabe a quem gera o relatório conferir as informações nas fontes indicadas antes de utilizá-lo ou divulgá-lo, observadas as vedações da cláusula 6.",
      ],
    },
    {
      id: "propriedade",
      title: "Propriedade intelectual",
      items: [
        "O nome NexoPúblico, a identidade visual, os textos e o código-fonte da Plataforma são protegidos pela legislação de propriedade intelectual, ressalvados os dados públicos da Fonte e as licenças expressamente concedidas.",
        "O código-fonte, quando disponibilizado em repositório público, rege-se pela licença indicada no respectivo repositório.",
      ],
    },
    {
      id: "disponibilidade",
      title: "Disponibilidade e alterações do serviço",
      items: [
        "A Plataforma é oferecida no estado em que se encontra, sem garantia de disponibilidade ininterrupta. O acesso poderá ser suspenso, temporariamente, para manutenção, atualização ou por indisponibilidade da Fonte ou de prestadores de serviço.",
        "O Responsável poderá modificar, suspender ou descontinuar funcionalidades da Plataforma, ou a Plataforma como um todo, mediante aviso prévio aos Usuários quando a alteração afetar a conta.",
      ],
    },
    {
      id: "responsabilidade",
      title: "Limitação de responsabilidade",
      items: [
        "Na extensão permitida pela legislação aplicável, o Responsável não responde por:",
        {
          block: (
            <Subparagraphs
              items={[
                "erros, omissões, atrasos ou indisponibilidade da Fonte;",
                "decisões tomadas, ou interpretações formuladas, com base no conteúdo da Plataforma;",
                "danos decorrentes do uso da Plataforma em desacordo com estes Termos;",
                "danos decorrentes de acesso não autorizado à conta resultante de falha do Usuário na guarda de suas credenciais;",
                "conteúdo de sites de terceiros acessados a partir de links disponibilizados na Plataforma;",
                "conteúdo gerado por modelos de linguagem na funcionalidade de relatórios, indisponibilidade dos provedores desses modelos e valores por eles cobrados.",
              ]}
            />
          ),
        },
      ],
    },
    {
      id: "suspensao",
      title: "Suspensão e encerramento de conta",
      items: [
        "O Responsável poderá suspender ou excluir contas utilizadas em violação a estes Termos ou à legislação, mediante comunicação ao e-mail cadastrado, ressalvados os casos em que a comunicação prévia comprometa a segurança da Plataforma ou de terceiros.",
        "Contas sem acesso por 12 (doze) meses consecutivos serão excluídas, nos termos da Política de privacidade.",
      ],
    },
    {
      id: "comunicacoes",
      title: "Comunicações",
      items: [
        "As comunicações relativas à conta são enviadas ao e-mail cadastrado pelo Usuário, que se compromete a mantê-lo válido e atualizado.",
        "Os alertas sobre itens seguidos são enviados somente ao Usuário que optar por seguir algum item, na frequência por ele escolhida, e podem ser interrompidos a qualquer momento em Minha conta ou pelo link presente em cada e-mail.",
        <>
          As comunicações dirigidas ao Responsável devem ser encaminhadas a{" "}
          <a href={`mailto:${contact}`} className="link">
            {contact}
          </a>
          .
        </>,
      ],
    },
    {
      id: "alteracoes",
      title: "Alterações destes Termos",
      items: [
        "Estes Termos poderão ser alterados a qualquer tempo. A versão vigente e a sua data constam do início deste documento.",
        "Alterações relevantes serão submetidas a novo aceite do Usuário no primeiro acesso à conta após a sua publicação. A recusa impede a continuidade do uso da conta, sem prejuízo da sua exclusão a pedido do Usuário.",
      ],
    },
    {
      id: "gerais",
      title: "Disposições gerais",
      items: [
        "A tolerância quanto ao descumprimento de qualquer disposição destes Termos não implica renúncia ao direito de exigi-la.",
        "A invalidade de qualquer disposição destes Termos não afeta a validade das demais.",
      ],
    },
    {
      id: "foro",
      title: "Legislação aplicável e foro",
      items: [
        "Estes Termos são regidos pela legislação brasileira, em especial pela Lei nº 12.965/2014 (Marco Civil da Internet), pela Lei nº 13.709/2018 (LGPD) e, no que couber, pela Lei nº 8.078/1990 (Código de Defesa do Consumidor).",
        "Fica eleito o foro do domicílio do Usuário para dirimir quaisquer controvérsias decorrentes destes Termos.",
      ],
    },
  ];
}

export default function Terms() {
  const contact = useRouteLoaderData<typeof rootLoader>("root")?.privacyEmail ?? "privacidade@gfmachado.dev.br";

  return (
    <>
      <PageMeta title="Termos de uso" description="Condições de acesso e de utilização da Plataforma NexoPúblico." />
      <LegalDocument
        title="Termos de uso"
        version={TERMS_VERSION}
        preamble={
          <p>
            Estes Termos de uso estabelecem as condições de acesso e de utilização da Plataforma NexoPúblico, que disponibiliza para consulta dados
            abertos publicados pela Câmara dos Deputados. Leia-os com atenção antes de criar uma conta.
          </p>
        }
        clauses={clauses(contact)}
      />
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
