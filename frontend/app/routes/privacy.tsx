import { Link, useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";
import { PageMeta } from "~/components/sharing";
import { Subparagraphs, Highlight, LegalDocument, LegalTable, type Clause } from "~/components/legal-document";
import { TERMS_VERSION } from "~/lib/terms";

/*
 * Privacy policy. Every piece of data, retention period and processor matches what the system actually does (`conta`
 * schema, V9 to V11; AccountCleanup; lib/visits.server.ts; implantacao/: Hetzner, Brevo, Cloudflare and 14-day
 * backups). When the processing changes, change this text and the version (lib/terms.ts and PrivacyPolicy.VERSION),
 * which asks accounts for a new acceptance.
 *
 * @module ~/routes/privacy
 * @layer presentation
 * @route /privacidade
 */

function clauses(contact: string): Clause[] {
  const email = (
    <a href={`mailto:${contact}`} className="link">
      {contact}
    </a>
  );
  return [
    {
      id: "definicoes",
      title: "Definições",
      items: [
        "Para os fins desta Política, aplicam-se as definições do art. 5º da Lei nº 13.709/2018 (Lei Geral de Proteção de Dados Pessoais — LGPD), em especial:",
        {
          block: (
            <Subparagraphs
              items={[
                <>
                  <strong>Dado pessoal:</strong> informação relacionada a pessoa natural identificada ou identificável;
                </>,
                <>
                  <strong>Titular:</strong> pessoa natural a quem se referem os dados pessoais objeto de tratamento;
                </>,
                <>
                  <strong>Controlador:</strong> a quem competem as decisões referentes ao tratamento de dados pessoais;
                </>,
                <>
                  <strong>Operador:</strong> quem realiza o tratamento de dados pessoais em nome do Controlador;
                </>,
                <>
                  <strong>Tratamento:</strong> toda operação realizada com dados pessoais, como coleta, utilização, acesso, armazenamento, eliminação
                  e transferência;
                </>,
                <>
                  <strong>ANPD:</strong> Autoridade Nacional de Proteção de Dados;
                </>,
                <>
                  <strong>Plataforma:</strong> o site NexoPúblico, sua interface de programação (API) pública e os serviços a eles associados;
                </>,
                <>
                  <strong>Usuário:</strong> titular que mantém conta na Plataforma; <strong>Visitante:</strong> quem acessa a Plataforma sem conta.
                </>,
              ]}
            />
          ),
        },
      ],
    },
    {
      id: "controlador",
      title: "Controlador e canal de atendimento",
      items: [
        <>O Controlador dos dados pessoais tratados na Plataforma é Gustavo Machado, responsável pelo projeto NexoPúblico.</>,
        <>
          Na qualidade de agente de tratamento de pequeno porte, nos termos da Resolução CD/ANPD nº 2/2022, o Controlador está dispensado da indicação
          de encarregado e disponibiliza o seguinte canal de comunicação com os titulares: {email}.
        </>,
      ],
    },
    {
      id: "dados",
      title: "Dados pessoais tratados",
      items: [
        "A navegação na Plataforma e o uso da API pública independem de cadastro. Nessas situações, são tratados, de forma transitória, o endereço IP e as informações técnicas do navegador (User-Agent), exclusivamente para segurança, prevenção de abuso e contagem agregada de acessos. Esses dados não são armazenados de forma associada ao Visitante.",
        "Na criação e no uso de conta, são tratados os seguintes dados:",
        {
          block: (
            <LegalTable
              columns={["Categoria", "Dados"]}
              rows={[
                ["Identificação e contato", "Nome completo e endereço de e-mail"],
                ["Perfil", "Data de nascimento, Unidade da Federação de residência e perfil de uso declarado"],
                ["Autenticação", "Senha, armazenada exclusivamente sob forma de resumo criptográfico irreversível"],
                ["Sessão e acesso", "Identificador de sessão, descrição do navegador e do sistema operacional, datas de criação, último acesso e expiração"],
                ["Segurança", "Endereço IP associado a tentativas de autenticação"],
                ["Comunicações", "Registro do tipo, data e situação dos e-mails enviados, sem o seu conteúdo"],
                ["Consentimento", "Versão destes documentos aceita pelo Usuário e data e hora do aceite"],
                ["Alertas", "Itens seguidos (deputados, proposições, temas e votações do Plenário), data em que passaram a ser seguidos e frequência escolhida para os e-mails"],
                ["Relatórios salvos", "Pedido, texto gerado, modelo utilizado, origem dos dados e quantidade de tokens informada pelo provedor, quando o Usuário opta por salvar o relatório"],
                ["Chaves de API", "Nome atribuído pelo Usuário, prefixo identificador, resumo criptográfico irreversível da chave e datas de criação, último uso e revogação"],
              ]}
            />
          ),
        },
        "A Plataforma não trata dados pessoais sensíveis, nos termos do art. 5º, II, da LGPD, e não solicita documentos de identificação.",
      ],
    },
    {
      id: "dados-publicos",
      title: "Dados pessoais de acesso público",
      items: [
        "A Plataforma disponibiliza dados publicados pela Câmara dos Deputados com fundamento na Lei nº 12.527/2011 (Lei de Acesso à Informação), entre os quais dados pessoais de parlamentares e de fornecedores pagos com recursos da cota para o exercício da atividade parlamentar, inclusive pessoas naturais identificadas pelo nome e pelo número de inscrição no Cadastro de Pessoas Físicas (CPF).",
        "O tratamento desses dados observa a finalidade, a boa-fé e o interesse público que justificaram a sua disponibilização, nos termos do art. 7º, §§ 3º e 7º, da LGPD, e restringe-se à transparência e ao controle social dos gastos e da atividade parlamentar.",
        "Como medidas de minimização, as páginas de fornecedores pessoas naturais não são incluídas no mapa do site nem indexadas por mecanismos de busca, não geram imagens de prévia nem feeds, e o número de CPF é parcialmente mascarado nos arquivos disponibilizados para download.",
        "O titular desses dados pode exercer os direitos previstos no art. 18 da LGPD pelo canal indicado na cláusula 2. A correção de dados inexatos na origem compete à Câmara dos Deputados, e as correções publicadas pela Fonte são incorporadas na atualização seguinte da Plataforma.",
      ],
    },
    {
      id: "finalidades",
      title: "Finalidades e bases legais",
      items: [
        "Os dados pessoais são tratados para as finalidades e com as bases legais indicadas a seguir:",
        {
          block: (
            <LegalTable
              columns={["Finalidade", "Dados", "Base legal (LGPD)"]}
              rows={[
                ["Criação, manutenção e autenticação da conta", "Identificação, autenticação, sessão", "Execução de contrato (art. 7º, V)"],
                ["Envio de comunicações necessárias à conta (códigos de verificação, avisos de segurança e de inatividade)", "E-mail, comunicações", "Execução de contrato (art. 7º, V)"],
                ["Envio de alertas por e-mail sobre os itens seguidos", "E-mail, alertas", "Consentimento (art. 7º, I), manifestado ao seguir cada item e revogável a qualquer momento em Minha conta ou pelo link presente em cada e-mail"],
                ["Armazenamento de relatórios e de chaves de API a pedido do Usuário", "Relatórios salvos, chaves de API", "Execução de contrato (art. 7º, V)"],
                ["Elaboração e divulgação de estatísticas agregadas sobre o público da Plataforma e o uso das funcionalidades da conta", "Perfil e existência de alertas, relatórios salvos e chaves de API", "Consentimento (art. 7º, I)"],
                ["Segurança da conta e prevenção a fraudes e a acessos não autorizados", "Segurança, sessão", "Legítimo interesse (art. 7º, IX)"],
                ["Comprovação do consentimento e exercício regular de direitos", "Consentimento", "Cumprimento de obrigação legal (art. 7º, II, e art. 8º, § 2º) e exercício regular de direitos (art. 7º, VI)"],
                ["Contagem agregada de acessos e proteção contra uso abusivo", "Endereço IP e User-Agent, de forma transitória", "Legítimo interesse (art. 7º, IX)"],
              ]}
            />
          ),
        },
        {
          block: (
            <Highlight>
              <strong>Informação em destaque (LGPD, art. 9º, § 3º; Lei nº 12.965/2014, art. 7º, IX).</strong> O fornecimento dos dados de perfil e o consentimento para o seu tratamento são
              condição para a criação e a manutenção de conta. O Visitante pode utilizar todas as funcionalidades públicas da Plataforma sem conta.
              A revogação do consentimento implica a exclusão da conta, que pode ser realizada a qualquer momento em Minha conta.
            </Highlight>
          ),
        },
        "As estatísticas de público e de uso das funcionalidades da conta são divulgadas exclusivamente de forma agregada, por Unidade da Federação, faixa etária e perfil de uso, e somente para grupos com no mínimo 5 (cinco) contas. Grupos menores são agregados na categoria “Outros”, e funcionalidades utilizadas por menos de 5 (cinco) contas não são divulgadas. Nome, e-mail, data de nascimento, itens seguidos e conteúdo de relatórios nunca são divulgados.",
        "Os dados pessoais não são utilizados para publicidade, perfilamento comercial ou decisões tomadas unicamente com base em tratamento automatizado, nos termos do art. 20 da LGPD.",
      ],
    },
    {
      id: "idade",
      title: "Idade mínima",
      items: [
        "A criação de conta é restrita a pessoas naturais com idade igual ou superior a 18 (dezoito) anos. A Plataforma não é direcionada a crianças e adolescentes e não trata, de forma intencional, dados pessoais cadastrais de pessoas com idade inferior a 18 anos.",
        "As funcionalidades públicas da Plataforma permanecem acessíveis sem cadastro e sem coleta de dados cadastrais, em observância ao art. 14 da LGPD e à Lei nº 15.211/2025 (Estatuto Digital da Criança e do Adolescente).",
        "Constatada a criação de conta em desacordo com a idade mínima, a conta e os dados a ela associados serão eliminados.",
      ],
    },
    {
      id: "compartilhamento",
      title: "Compartilhamento com terceiros",
      items: [
        "Os dados pessoais não são vendidos, alugados ou cedidos para fins comerciais. O compartilhamento ocorre apenas com os Operadores necessários à prestação do serviço, que tratam os dados em nome do Controlador e segundo suas instruções:",
        {
          block: (
            <LegalTable
              columns={["Operador", "Atividade", "Localização"]}
              rows={[
                ["Hetzner Online GmbH", "Hospedagem da aplicação e do banco de dados", "União Europeia (Alemanha ou Finlândia)"],
                ["Sendinblue SAS, sob o nome comercial Brevo", "Envio de e-mails transacionais", "União Europeia (França)"],
                ["Cloudflare, Inc.", "Resolução de nomes (DNS), proteção de rede, entrega de conteúdo, encaminhamento de e-mails e armazenamento de cópias de segurança cifradas", "Estados Unidos e rede global"],
              ]}
            />
          ),
        },
        "Os dados poderão ainda ser compartilhados com autoridades públicas, mediante requisição legal ou ordem judicial, ou para o exercício regular de direitos em processo judicial, administrativo ou arbitral.",
      ],
    },
    {
      id: "relatorios-ia",
      title: "Relatórios com inteligência artificial",
      items: [
        "Na funcionalidade de relatórios com inteligência artificial, os dados públicos escolhidos pelo Usuário e o pedido por ele redigido são enviados pelo navegador do próprio Usuário diretamente ao provedor de modelo de linguagem por ele escolhido dentre os indicados na página da funcionalidade, com chave de API pertencente ao Usuário e sob os termos por ele contratados com aquele provedor.",
        "O Controlador não recebe, não armazena e não tem acesso à chave de API do provedor, nem participa da relação entre o Usuário e o provedor escolhido, que não atua como Operador do Controlador nessa funcionalidade. O tratamento eventualmente realizado pelo provedor rege-se pela política de privacidade dele.",
        "Os dados enviados pela Plataforma ao navegador para essa finalidade são exclusivamente dados públicos já disponíveis nas demais páginas, sem lançamentos individuais de despesas. Recomenda-se que o Usuário não inclua dados pessoais no pedido.",
        "O relatório gerado só é armazenado pela Plataforma se o Usuário optar por salvá-lo em sua conta, sem a chave de API e sem os dados enviados ao provedor, apenas com a indicação da origem desses dados.",
      ],
    },
    {
      id: "transferencia",
      title: "Transferência internacional",
      items: [
        "Em razão da localização dos Operadores indicados na cláusula 7, os dados pessoais são armazenados e tratados fora do Brasil, na União Europeia e nos Estados Unidos.",
        "A transferência internacional é realizada com fundamento no art. 33, II, “b”, da LGPD, mediante a adoção das cláusulas-padrão contratuais aprovadas pela Resolução CD/ANPD nº 19/2024 (Regulamento de Transferência Internacional de Dados), que asseguram nível de proteção compatível com a legislação brasileira.",
      ],
    },
    {
      id: "cookies",
      title: "Cookies e tecnologias semelhantes",
      items: [
        "A Plataforma não utiliza cookies de análise, de publicidade ou de terceiros, nem ferramentas de rastreamento entre sites.",
        "É utilizado exclusivamente o cookie estritamente necessário descrito a seguir, criado apenas quando o Usuário acessa a sua conta:",
        {
          block: (
            <LegalTable
              columns={["Cookie", "Finalidade", "Duração"]}
              rows={[["__Host-nexo_sessao", "Manter a sessão autenticada do Usuário", "30 dias, renovados a cada acesso; removido ao sair da conta"]]}
            />
          ),
        },
        "As preferências de exibição (tema claro ou escuro e tamanho do texto) são armazenadas apenas no próprio navegador e não são transmitidas à Plataforma.",
        "Na página de relatórios com inteligência artificial, a chave de API do provedor informada pelo Usuário é armazenada apenas no próprio navegador: durante a sessão da aba, por padrão, ou de forma persistente, se o Usuário assim optar, podendo ser apagada a qualquer momento. Essa chave não é transmitida à Plataforma.",
      ],
    },
    {
      id: "retencao",
      title: "Armazenamento, retenção e eliminação",
      items: [
        "Os dados pessoais são mantidos pelo período necessário ao cumprimento das finalidades desta Política, conforme os prazos a seguir:",
        {
          block: (
            <LegalTable
              columns={["Dados", "Prazo de retenção"]}
              rows={[
                ["Identificação, perfil, autenticação e consentimento", "Enquanto a conta existir"],
                ["Itens seguidos e frequência dos alertas", "Até o Usuário deixar de seguir o item ou até a exclusão da conta"],
                ["Relatórios salvos", "Até a exclusão do relatório pelo Usuário ou da conta"],
                ["Chaves de API", "Enquanto a conta existir; chaves revogadas permanecem registradas, sem possibilidade de uso, até a exclusão da conta"],
                ["Cadastro não confirmado", "Até 24 horas"],
                ["Códigos de verificação", "Até 24 horas"],
                ["Sessões", "Até 7 dias após o encerramento ou a expiração"],
                ["Endereço IP de tentativas de autenticação", "1 dia"],
                ["Registros de envio de e-mail", "90 dias, desvinculados da conta após a sua exclusão"],
                ["Cópias de segurança", "Até 14 dias, de forma cifrada"],
              ]}
            />
          ),
        },
        "O Controlador, pessoa natural que não explora a Plataforma com fins econômicos, não está sujeito ao dever de guarda de registros de acesso a aplicações de internet previsto no art. 15 da Lei nº 12.965/2014 (Marco Civil da Internet), sem prejuízo do cumprimento de ordem judicial ou de requerimento cautelar formulados nos termos dos §§ 1º e 2º do mesmo artigo.",
        "Contas sem acesso por 12 (doze) meses consecutivos são excluídas, mediante aviso prévio enviado ao e-mail cadastrado com antecedência de 30 (trinta) dias.",
        "A exclusão da conta, por iniciativa do Usuário ou do Controlador, elimina imediatamente os dados a ela associados, ressalvadas as cópias de segurança, que são substituídas no prazo indicado acima, e as hipóteses de conservação previstas no art. 16 da LGPD.",
      ],
    },
    {
      id: "seguranca",
      title: "Segurança da informação",
      items: [
        "O Controlador adota medidas técnicas e administrativas aptas a proteger os dados pessoais de acessos não autorizados e de situações acidentais ou ilícitas de destruição, perda, alteração, comunicação ou difusão, nos termos do art. 46 da LGPD e do art. 13 do Decreto nº 8.771/2016, entre as quais:",
        {
          block: (
            <Subparagraphs
              items={[
                "criptografia das comunicações entre o navegador e a Plataforma;",
                "armazenamento de senhas, identificadores de sessão, códigos de verificação e chaves de API apenas sob forma de resumo criptográfico irreversível;",
                "verificação de senhas expostas em vazamentos públicos, sem transmissão da senha ou de dado que permita identificá-la;",
                "limitação de tentativas de autenticação e de solicitações de códigos;",
                "segregação dos dados de contas em relação aos demais dados da Plataforma e restrição de acesso administrativo;",
                "cifragem das cópias de segurança armazenadas fora do servidor principal;",
                "retenção da menor quantidade possível de dados e registros, eliminados ao término da finalidade, nos termos do art. 13, § 2º, do Decreto nº 8.771/2016.",
              ]}
            />
          ),
        },
        "Nenhum sistema é inteiramente imune a incidentes. Na ocorrência de incidente de segurança que possa acarretar risco ou dano relevante aos titulares, o Controlador comunicará a ANPD e os titulares afetados, nos termos do art. 48 da LGPD e da Resolução CD/ANPD nº 15/2024 (Regulamento de Comunicação de Incidente de Segurança).",
      ],
    },
    {
      id: "direitos",
      title: "Direitos do titular",
      items: [
        "Nos termos do art. 18 da LGPD, o titular tem direito a obter do Controlador, mediante requisição:",
        {
          block: (
            <Subparagraphs
              items={[
                "confirmação da existência de tratamento;",
                "acesso aos dados;",
                "correção de dados incompletos, inexatos ou desatualizados;",
                "anonimização, bloqueio ou eliminação de dados desnecessários, excessivos ou tratados em desconformidade com a LGPD;",
                "portabilidade dos dados;",
                "eliminação dos dados tratados com o seu consentimento;",
                "informação sobre as entidades com as quais o Controlador compartilhou dados;",
                "informação sobre a possibilidade de não fornecer consentimento e sobre as consequências da negativa;",
                "revogação do consentimento.",
              ]}
            />
          ),
        },
        <>
          A consulta, a correção e a exportação dos dados, bem como a exclusão da conta, podem ser realizadas diretamente em{" "}
          <Link to="/conta/dados" className="link">
            Minha conta
          </Link>
          . As demais solicitações devem ser encaminhadas ao canal {email}, e serão respondidas no prazo do art. 19 da LGPD.
        </>,
        "O atendimento das requisições é gratuito, nos termos do art. 18, § 5º, da LGPD. Para a proteção do titular, poderá ser solicitada a confirmação de identidade antes do atendimento.",
        "Ao término da relação, o Usuário tem direito à exclusão definitiva dos dados pessoais fornecidos à Plataforma, nos termos do art. 7º, X, da Lei nº 12.965/2014.",
        "O titular pode, ainda, peticionar à Autoridade Nacional de Proteção de Dados (ANPD), nos termos do art. 18, § 1º, da LGPD.",
      ],
    },
    {
      id: "alteracoes",
      title: "Alterações desta Política",
      items: [
        "Esta Política poderá ser atualizada para refletir alterações na Plataforma ou na legislação. A versão vigente e a sua data constam do início deste documento.",
        "Alterações relativas à finalidade, à forma e à duração do tratamento, à identificação do Controlador ou ao compartilhamento de dados serão informadas com destaque, nos termos do art. 8º, § 6º, da LGPD, e submetidas a novo aceite no primeiro acesso à conta após a sua publicação. O titular que discordar poderá revogar o consentimento mediante a exclusão da conta.",
      ],
    },
    {
      id: "legislacao",
      title: "Legislação aplicável",
      items: [
        "Esta Política é regida pela legislação brasileira, em especial pela Lei nº 13.709/2018 (LGPD), pela Lei nº 12.965/2014 (Marco Civil da Internet) e seu regulamento, o Decreto nº 8.771/2016, e pela regulamentação editada pela ANPD.",
      ],
    },
  ];
}

export default function Privacy() {
  const contact = useRouteLoaderData<typeof rootLoader>("root")?.privacyEmail ?? "privacidade@gfmachado.dev.br";

  return (
    <>
      <PageMeta
        title="Política de privacidade"
        description="Tratamento de dados pessoais na Plataforma NexoPúblico, nos termos da Lei nº 13.709/2018 (LGPD)."
      />
      <LegalDocument
        title="Política de privacidade"
        version={TERMS_VERSION}
        preamble={
          <>
            <p>
              Esta Política de privacidade descreve como são tratados os dados pessoais dos Visitantes e Usuários da Plataforma NexoPúblico, em
              conformidade com a Lei nº 13.709/2018 (Lei Geral de Proteção de Dados Pessoais — LGPD).
            </p>
            <p>
              Esta Política integra os{" "}
              <Link to="/termos" className="link">
                Termos de uso
              </Link>{" "}
              e deve ser lida em conjunto com eles.
            </p>
          </>
        }
        clauses={clauses(contact)}
      />
    </>
  );
}

export { ErrorBoundary } from "~/lib/route";
