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

/** Caveats repeated across metrics, the general caveats and the pages: written once, used everywhere. */
export const SHARED_CAVEATS = {
  symbolicVotes: "As votações simbólicas não registram votos individuais e, por isso, não são consideradas.",
  plenaryOrientations: "As orientações partidárias e do Governo são registradas apenas nas votações do Plenário.",
  speaker: "O presidente da Câmara normalmente não vota, exceto em situações específicas.",
} as const;

/** Definition, source and caveats of each metric. */
export const DEFINITIONS = {
  gasto: {
    title: "Gasto da cota parlamentar",
    definition:
      "Define-se como gasto da cota parlamentar a soma dos valores líquidos dos lançamentos da cota registrados no período. O valor líquido corresponde ao valor do documento menos as " +
      "glosas. Para comparação, utiliza-se a mediana dos gastos dos deputados avaliados no mesmo período.",
    source: ALLOWANCE,
    caveats: [
      "Os lançamentos provenientes de lideranças partidárias não são atribuídos a nenhum deputado no cálculo.",
      "Considera-se a data do documento fiscal; a Câmara pode publicar os lançamentos com atraso.",
    ],
  },

  presencaVotacoes: {
    title: "Presença em votações",
    definition:
      "Define-se como presença em votações a proporção de votações nominais do Plenário em que o deputado registrou voto em relação ao total de votações " +
      "realizadas enquanto estava em exercício.",
    source: VOTING_EVENTS,
    caveats: [
      SHARED_CAVEATS.symbolicVotes,
      SHARED_CAVEATS.speaker,
      "O histórico da Câmara nem sempre registra o encerramento do mandato, como em casos de renúncia para assumir outro " +
        "cargo. Um ano sem votos registrados e sem presença em reuniões é considerado fora de exercício e excluído do cálculo.",
    ],
  },

  fidelidadePartidaria: {
    title: "Fidelidade partidária",
    definition:
      "Define-se como fidelidade partidária o número de votações em que o deputado votou de acordo com a orientação de seu partido. Consideram-se apenas as votações " +
      "em que o partido orientou voto Sim ou Não.",
    source: VOTING_EVENTS,
    caveats: [
      "As orientações partidárias são registradas apenas nas votações do Plenário.",
      'Votações sem orientação ou com a indicação "Liberado" não são consideradas.',
      'Quando o partido orienta apenas dentro de um bloco (por exemplo, "Bl UniPpPsd..."), a Câmara pode publicar ' +
        "o nome do bloco de forma truncada, sem identificar os partidos omitidos. Nesses casos, não é possível determinar " +
        "a orientação do partido, e a métrica pode ficar sem dados mesmo em legislaturas com votações. Isso " +
        "afeta principalmente partidos que raramente orientam separadamente, como MDB, Republicanos, Podemos e PSDB.",
    ],
  },

  alinhamentoGoverno: {
    title: "Alinhamento com o governo",
    definition:
      "Define-se como alinhamento com o governo o número de votações em que o deputado votou de acordo com a orientação do Governo. Consideram-se apenas as votações em que o " +
      "Governo orientou voto Sim ou Não.",
    source: VOTING_EVENTS,
    caveats: ["As orientações do Governo são registradas apenas nas votações do Plenário."],
  },

  presencaReunioes: {
    title: "Presença em reuniões",
    definition:
      "Define-se como presença em reuniões a proporção de reuniões em que o deputado registrou presença em relação ao total de reuniões realizadas " +
      "pelos órgãos dos quais era membro.",
    source: "Eventos e presenças publicados pela Câmara.",
    caveats: ["A Câmara nem sempre disponibiliza as listas de presença de todas as reuniões."],
  },

  proposicoesApresentadas: {
    title: "Proposições apresentadas",
    definition:
      "Define-se como proposições apresentadas o número de propostas legislativas dos tipos PL, PLP, PEC, MPV e PDL apresentadas na legislatura e nas quais o deputado " +
      "consta como autor proponente.",
    source: "Arquivos anuais de proposições e autores da Câmara.",
  },

  transformacaoLei: {
    title: "Taxa de transformação em lei",
    definition:
      'Define-se como taxa de transformação em lei a proporção de proposições que podem se tornar lei e que alcançaram a situação "Transformado em Norma Jurídica".',
    source: "Arquivos anuais de proposições da Câmara.",
    caveats: ["A tramitação de projetos pode levar anos; por isso, a taxa de uma legislatura em andamento tende a ser baixa."],
  },

  coesao: {
    title: "Coesão do partido",
    definition:
      "Define-se como coesão do partido o grau de unidade dos votos da bancada, medido pelo índice de Rice. O valor 0 indica uma divisão igual entre votos Sim e Não; o valor 1 indica que " +
      "todos votaram da mesma forma. A métrica corresponde à média do índice nas votações nominais do Plenário.",
    source: VOTING_EVENTS,
    caveats: ["Abstenções e obstruções não são consideradas no cálculo do índice."],
  },

  proximidade: {
    title: "Proximidade entre deputados",
    definition:
      "Define-se como proximidade entre deputados a proporção de votações em que ambos votaram da mesma forma, considerando apenas as votações em que os dois registraram Sim ou Não.",
    source: VOTING_EVENTS,
    caveats: ["A porcentagem é menos confiável quando os dois deputados possuem poucas votações em comum."],
  },

  acimaDoPadrao: {
    title: "Gasto acima do padrão",
    definition:
      "Define-se como gasto acima do padrão um lançamento cujo valor supera o padrão de sua categoria de despesa no ano. O valor é sinalizado quando sua distância em " +
      "relação à mediana ultrapassa 3,5 vezes a variação típica da categoria, calculada pelo z-score robusto com desvio absoluto " +
      "mediano. Se a categoria apresentar variação muito baixa, aplica-se o limite do percentil 90.",
    source: ALLOWANCE,
    caveats: ["O indicador aponta um valor incomum para a categoria, não uma irregularidade. O documento fiscal original pode ser consultado."],
  },

  tramitacao: {
    title: "Tempo de tramitação",
    definition:
      'Define-se como tempo de tramitação o número de dias transcorridos desde a última movimentação registrada de uma proposição até a data atual, apresentado como "parada há N dias".',
    source: "Tramitações publicadas pela Câmara.",
  },

  gargalos: {
    title: "Gargalos da tramitação",
    definition:
      "Define-se como gargalo da tramitação o tempo de permanência das proposições em cada órgão antes de seguirem para a próxima etapa. A análise " +
      "utiliza a mediana e o percentil 90 das passagens encerradas no ano.",
    source: "Tramitações publicadas pela Câmara.",
    caveats: ['O indicador "Paradas agora" considera as proposições cuja última movimentação registrada foi para o órgão analisado.'],
  },

  mapaProximidade: {
    title: "Mapa de proximidade de voto",
    definition:
      "Define-se como mapa de proximidade de voto o gráfico em que cada ponto representa um deputado. A distância entre dois deputados corresponde a 1 menos a concordância " +
      "de seus votos nas votações nominais do Plenário em que ambos votaram Sim ou Não. O escalonamento " +
      "multidimensional clássico (Torgerson) posiciona os pontos em um plano para aproximar essas " +
      "distâncias. Os eixos usam a mesma unidade: uma distância de 0,1 no plano equivale a cerca de 10 " +
      "pontos percentuais de discordância.",
    source: VOTING_EVENTS,
    caveats: [
      "Os eixos representam as duas direções que mais distinguem os deputados. Não possuem significado " +
        'político predeterminado (como "esquerda" e "direita"), e o sinal de cada eixo é arbitrário.',
      "A porcentagem indicada em cada eixo representa a parcela da variação das distâncias expressa nessa direção. A variação restante " +
        "não aparece no plano; por isso, dois pontos próximos ainda podem apresentar diferenças de voto não representadas no gráfico.",
      "Deputados que participaram de menos de 10% das votações, respeitado o mínimo de 20 votações, não são incluídos no mapa.",
    ],
  },

  agrupamento: {
    title: "Grupos de voto",
    definition:
      "Define-se como grupo de voto um conjunto de deputados formado pelo algoritmo k-medoides (PAM), aplicado às distâncias de votação utilizadas no " +
      "mapa, e não às posições dos pontos no plano. Cada grupo possui um deputado central, chamado medoide, e cada deputado é associado ao medoide " +
      "mais próximo. Os grupos são numerados do maior para o menor.",
    source: VOTING_EVENTS,
    caveats: [
      "Os grupos são formados estatisticamente a partir dos votos, sem considerar a filiação partidária.",
      "O mapa apresenta no máximo 3 grupos, pois um número maior dificulta a diferenciação das cores.",
    ],
  },

  silhueta: {
    title: "Silhueta",
    definition:
      "Define-se como silhueta a medida que compara, para cada deputado, a distância média até os integrantes de seu próprio grupo com a distância média até o grupo " +
      "vizinho mais próximo. Calcula-se (distância ao grupo vizinho − distância ao próprio grupo) dividida pela maior dessas duas distâncias. A silhueta do agrupamento é a " +
      "média dos resultados individuais e varia de −1 a 1.",
    source: VOTING_EVENTS,
    caveats: [
      "Segundo a referência de Kaufman e Rousseeuw, valores acima de 0,70 indicam estrutura forte; de 0,51 a 0,70, razoável; de 0,26 a 0,50, fraca; e " +
        "até 0,25, ausência de estrutura relevante.",
      "O número de grupos sugerido é aquele com a maior silhueta entre as opções exibíveis no mapa (2 ou 3).",
    ],
  },

  concordanciaInterna: {
    title: "Concordância interna",
    definition:
      "Define-se como concordância interna a média da proporção de votos iguais entre todos os pares de deputados de um mesmo grupo ou partido, considerando " +
      "apenas votações nominais do Plenário em que ambos votaram Sim ou Não. Entre dois grupos, calcula-se a média dos pares formados por um deputado de cada grupo.",
    source: VOTING_EVENTS,
    caveats: [
      "Pares de deputados com menos de 10 votações em comum não entram na média.",
      "A concordância interna mede a semelhança dos votos entre deputados. Já a coesão (índice de Rice) mede o quanto a bancada se dividiu em cada votação.",
    ],
  },

  sobreposicaoFrentes: {
    title: "Sobreposição de frentes",
    definition:
      "Define-se como sobreposição de frentes parlamentares a proporção de membros compartilhados por duas frentes em relação ao total de integrantes distintos das duas, medida " +
      "pelo índice de Jaccard. O valor 0 indica ausência de membros em comum; o valor 1 indica conjuntos idênticos. Por exemplo, para frentes de 100 e 80 membros, com 60 " +
      "em comum, o índice é 60 ÷ (100 + 80 − 60) = 0,50.",
    source: "Frentes parlamentares e seus membros (Dados Abertos da Câmara).",
    caveats: [
      'O indicador "Da menor na maior" representa a parcela dos membros da frente menor que também pertence à maior. Valores próximos de 100% indicam que a frente menor está quase totalmente contida na maior.',
      "São consideradas apenas frentes com pelo menos 20 membros. A filiação à frente é identificada pela assinatura de adesão e não mede a atuação parlamentar.",
    ],
  },

  laboratorioOutliers: {
    title: "Laboratório de valores incomuns",
    definition:
      "Define-se como valor incomum um lançamento que ultrapassa o limite de sua categoria de despesa no ano. Esse limite " +
      "depende do método de análise escolhido (MAD, IQR ou percentil), de seu parâmetro e da escala utilizada (valor ou " +
      'logaritmo). A configuração padrão (MAD, 3,5, escala de valor) corresponde ao critério do selo "acima do ' +
      'padrão" utilizado nas demais páginas do site.',
    source: ALLOWANCE,
    caveats: [
      "Um valor incomum não indica irregularidade; significa apenas que o lançamento é raro para sua categoria. Consulte o documento fiscal original.",
      "Categorias com menos de 30 lançamentos no ano não são avaliadas.",
      "Apenas lançamentos positivos são considerados; valores negativos representam estornos. A análise identifica somente valores acima do padrão.",
      "Lançamentos de lideranças partidárias não são considerados, conforme a regra aplicada nas demais páginas.",
    ],
  },
} satisfies Record<string, Definition>;

/** Key of a metric definition. */
export type MetricKey = keyof typeof DEFINITIONS;

/** Caveats that apply to the whole site. */
export const GENERAL_CAVEATS = [SHARED_CAVEATS.symbolicVotes, SHARED_CAVEATS.plenaryOrientations, SHARED_CAVEATS.speaker];
