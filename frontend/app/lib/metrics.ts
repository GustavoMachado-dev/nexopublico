/**
 * Metric definitions, shown in the "como é calculado" panels and in the methodology (Sobre o projeto).
 * Same rules as the backend (core/rule and the summary scripts).
 *
 * @module ~/lib/metrics
 * @layer shared
 */

/** How a metric is calculated: title, definition, data source and caveats. */
export type Definition = {
  title: string;
  definition: string;
  source: string;
  caveats?: string[];
};

const VOTING_EVENTS = "Votações nominais do Plenário (Dados Abertos da Câmara: votações, votos e orientações).";

const ALLOWANCE = "Cota para o Exercício da Atividade Parlamentar (arquivos anuais de despesas da Câmara).";

export const DEFINITIONS = {
  gasto: {
    title: "Gasto da cota parlamentar",
    definition:
      "Soma do valor líquido (valor do documento menos glosas) dos lançamentos da cota no período. " +
      "A comparação usa a mediana dos deputados no mesmo período.",
    source: ALLOWANCE,
    caveats: [
      "Lançamentos de lideranças partidárias não entram na conta de nenhum deputado.",
      "A data é a do documento fiscal; a Câmara pode publicar lançamentos com atraso.",
    ],
  },

  presencaVotacoes: {
    title: "Presença em votações",
    definition:
      "Votações nominais do Plenário em que o deputado registrou voto, divididas pelas votações que " +
      "ocorreram enquanto ele estava em exercício.",
    source: VOTING_EVENTS,
    caveats: [
      "Votações simbólicas não têm voto individual e ficam de fora.",
      "O Presidente da Câmara normalmente não vota.",
      "O histórico da Câmara nem sempre registra a saída do mandato (por exemplo, a renúncia para assumir outro cargo). " +
        "Um ano sem nenhum voto e sem nenhuma presença em reunião é tratado como fora de exercício e não entra na conta.",
    ],
  },

  fidelidadePartidaria: {
    title: "Fidelidade partidária",
    definition:
      "Em quantas votações o deputado votou igual à orientação do próprio partido, contando só aquelas " +
      "em que o partido orientou Sim ou Não.",
    source: VOTING_EVENTS,
    caveats: [
      "Orientações de partido só existem no Plenário.",
      "Votações com orientação \"Liberado\" ou sem orientação não entram na conta.",
      "Quando o partido só orienta dentro de um bloco (ex.: \"Bl UniPpPsd...\"), a própria Câmara publica o " +
        "nome do bloco cortado, sem dizer quais partidos ficaram no trecho truncado. Nesses casos não é possível " +
        "identificar a orientação do partido, e a métrica fica sem dados mesmo em legislaturas com votação " +
        "normal — isso afeta mais partidos que raramente orientam sozinhos (ex.: MDB, Republicanos, Podemos, PSDB).",
    ],
  },

  alinhamentoGoverno: {
    title: "Alinhamento com o governo",
    definition:
      "Em quantas votações o deputado votou igual à orientação do Governo, contando só aquelas em que o " +
      "Governo orientou Sim ou Não.",
    source: VOTING_EVENTS,
    caveats: ["Orientações do Governo só existem no Plenário."],
  },

  presencaReunioes: {
    title: "Presença em reuniões",
    definition:
      "Reuniões realizadas dos órgãos de que o deputado era membro em que ele registrou presença, " +
      "divididas pelo total dessas reuniões.",
    source: "Eventos e presenças publicados pela Câmara.",
    caveats: ["A Câmara nem sempre publica a lista de presença de todas as reuniões."],
  },

  proposicoesApresentadas: {
    title: "Proposições apresentadas",
    definition:
      "Proposições que podem virar lei (PL, PLP, PEC, MPV, PDL) em que o deputado é autor proponente, " +
      "apresentadas na legislatura.",
    source: "Arquivos anuais de proposições e autores da Câmara.",
  },

  transformacaoLei: {
    title: "Taxa de transformação em lei",
    definition:
      "Proposições que viraram lei (situação \"Transformado em Norma Jurídica\"), entre as que podem virar lei.",
    source: "Arquivos anuais de proposições da Câmara.",
    caveats: ["Projetos levam anos para tramitar; a taxa de uma legislatura em curso tende a ser baixa."],
  },

  coesao: {
    title: "Coesão do partido",
    definition:
      "Quanto a bancada votou unida (índice de Rice): 0 = dividida ao meio entre Sim e Não, 1 = todos " +
      "votaram igual. No partido, é a média das votações nominais do Plenário.",
    source: VOTING_EVENTS,
    caveats: ["Abstenções e obstruções não entram no índice."],
  },

  proximidade: {
    title: "Proximidade entre deputados",
    definition: "Das votações em que os dois votaram Sim ou Não, em quantas votaram igual.",
    source: VOTING_EVENTS,
    caveats: ["Com poucas votações em comum, a porcentagem é pouco confiável."],
  },

  acimaDoPadrao: {
    title: "Gasto acima do padrão",
    definition:
      "Lançamento muito acima do valor típico da mesma categoria de despesa no ano: a distância até a " +
      "mediana da categoria passa de 3,5 vezes a variação típica (z-score robusto, com o desvio absoluto " +
      "mediano). Se a categoria quase não varia, vale o que passar do percentil 90.",
    source: ALLOWANCE,
    caveats: ["Indica um valor incomum para a categoria, não uma irregularidade. O documento fiscal original pode ser consultado."],
  },

  tramitacao: {
    title: "Tempo de tramitação",
    definition: "Dias entre a última movimentação da proposição e hoje (\"parada há N dias\").",
    source: "Tramitações publicadas pela Câmara.",
  },

  gargalos: {
    title: "Gargalos da tramitação",
    definition:
      "Para cada órgão, quanto tempo as proposições ficaram nele antes de seguir adiante (mediana e o " +
      "percentil 90), considerando as passagens encerradas no ano.",
    source: "Tramitações publicadas pela Câmara.",
    caveats: ["\"Paradas agora\" conta as proposições cuja última movimentação foi para esse órgão."],
  },

  mapaProximidade: {
    title: "Mapa de proximidade de voto",
    definition:
      "Cada ponto é um deputado. A distância entre dois deputados é 1 menos a concordância entre eles nas " +
      "votações nominais do Plenário (só as votações em que os dois votaram Sim ou Não). Um escalonamento " +
      "multidimensional clássico (Torgerson) posiciona os pontos num plano de forma que as distâncias no " +
      "plano aproximem essas distâncias. Os eixos estão na mesma unidade: 0,1 no plano equivale a cerca de " +
      "10 pontos percentuais de discordância.",
    source: VOTING_EVENTS,
    caveats: [
      "Os eixos são as duas direções que mais separam os deputados. Não têm nome nem sentido político " +
        "pré-definido (não são \"esquerda\" e \"direita\"), e o sinal de cada eixo é arbitrário.",
      "A porcentagem de cada eixo é a parte da variação das distâncias que ele mostra. O que sobra não " +
        "aparece no plano: dois pontos próximos podem divergir em votações que o plano não representa.",
      "Deputados que votaram em menos de 10% das votações (mínimo de 20) ficam fora do mapa.",
    ],
  },

  agrupamento: {
    title: "Grupos de voto",
    definition:
      "Algoritmo k-medoides (PAM) aplicado às mesmas distâncias do mapa, não às posições no plano. Cada grupo " +
      "tem um deputado central (medoide), e cada deputado fica no grupo do medoide de que está mais perto. " +
      "Os grupos são numerados do maior para o menor.",
    source: VOTING_EVENTS,
    caveats: [
      "Os grupos são estatísticos: saem só dos votos e não usam o partido de ninguém.",
      "O mapa mostra no máximo 3 grupos, porque acima disso as cores deixam de ser distinguíveis.",
    ],
  },

  silhueta: {
    title: "Silhueta",
    definition:
      "Para cada deputado, compara a distância média até o próprio grupo com a distância média até o grupo " +
      "vizinho mais próximo: (vizinho − próprio) ÷ o maior dos dois. A silhueta do agrupamento é a média de " +
      "todos os deputados, de −1 a 1.",
    source: VOTING_EVENTS,
    caveats: [
      "Referência de Kaufman e Rousseeuw: acima de 0,70, estrutura forte; de 0,51 a 0,70, razoável; de 0,26 a 0,50, fraca; " +
        "até 0,25, sem estrutura relevante.",
      "O número de grupos sugerido é o de maior silhueta entre os que o mapa consegue mostrar (2 ou 3).",
    ],
  },

  concordanciaInterna: {
    title: "Concordância interna",
    definition:
      "Média da concordância entre todos os pares de deputados de um grupo ou partido, nas votações nominais " +
      "do Plenário em que os dois votaram Sim ou Não. Entre dois grupos, é a média entre pares com um deputado de cada.",
    source: VOTING_EVENTS,
    caveats: [
      "Pares com menos de 10 votações em comum ficam fora da média.",
      "Mede votos iguais entre deputados. A coesão (índice de Rice) mede outra coisa: o quanto a bancada se dividiu em cada votação.",
    ],
  },

  sobreposicaoFrentes: {
    title: "Sobreposição de frentes",
    definition:
      "Índice de Jaccard: membros em comum divididos pelos membros das duas frentes juntas. 0 = nenhum " +
      "membro em comum, 1 = mesmos membros. Exemplo: frentes de 100 e 80 membros com 60 em comum têm " +
      "60 ÷ (100 + 80 − 60) = 0,50.",
    source: "Frentes parlamentares e seus membros (Dados Abertos da Câmara).",
    caveats: [
      "\"Da menor na maior\" é a parte dos membros da frente menor que também está na maior. Perto de 100%, a menor está quase contida na maior.",
      "Entram só frentes com pelo menos 20 membros. Ser membro significa ter assinado a adesão à frente; não mede atuação.",
    ],
  },

  laboratorioOutliers: {
    title: "Laboratório de valores incomuns",
    definition:
      "Cada categoria de despesa é o grupo de comparação dos próprios lançamentos: um valor é incomum quando passa do " +
      "limite calculado para a categoria no ano. O limite depende do método (MAD, IQR ou percentil), do parâmetro e da " +
      "escala (valor ou logaritmo) escolhidos. O critério padrão (MAD, 3,5, escala de valor) é o mesmo do selo " +
      "\"acima do padrão\" usado no resto do site.",
    source: ALLOWANCE,
    caveats: [
      "Valor incomum não indica irregularidade: é só um valor raro para a categoria. Confira o documento fiscal original.",
      "Categorias com menos de 30 lançamentos no ano não são avaliadas.",
      "Só lançamentos positivos entram; valores negativos são estornos. Só a cauda de cima é avaliada.",
      "Lançamentos de lideranças partidárias não entram, como no resto do site.",
    ],
  },
} satisfies Record<string, Definition>;

/** Key of a metric definition. */
export type MetricKey = keyof typeof DEFINITIONS;

export const GENERAL_CAVEATS = [
  "Votações simbólicas não têm voto individual.",
  "Orientações de partido e do Governo só existem no Plenário.",
  "O Presidente da Câmara normalmente não vota.",
];
