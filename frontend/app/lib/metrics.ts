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
  symbolicVotes: "Votações simbólicas não registram o voto de cada deputado e, por isso, ficam de fora.",
  plenaryOrientations: "As orientações dos partidos e do Governo só são registradas nas votações do Plenário.",
  speaker: "O presidente da Câmara normalmente não vota, salvo em casos específicos.",
} as const;

/** Definition, source and caveats of each metric. */
export const DEFINITIONS = {
  gasto: {
    title: "Gasto da cota parlamentar",
    definition:
      "Soma dos valores líquidos dos lançamentos da cota no período. O valor líquido é o valor do documento menos as glosas (o que a Câmara " +
      "não reembolsou). A referência para comparar é a mediana dos deputados no mesmo período.",
    source: ALLOWANCE,
    caveats: [
      "Lançamentos feitos pelas lideranças partidárias não são atribuídos a nenhum deputado.",
      "Vale a data do documento fiscal, e a Câmara pode publicar lançamentos com atraso.",
    ],
  },

  presencaVotacoes: {
    title: "Presença em votações",
    definition:
      "Parte das votações nominais do Plenário em que o deputado registrou voto, entre todas as realizadas enquanto ele estava em exercício.",
    source: VOTING_EVENTS,
    caveats: [
      SHARED_CAVEATS.symbolicVotes,
      SHARED_CAVEATS.speaker,
      "O histórico da Câmara nem sempre registra o fim do mandato, como na renúncia para assumir outro cargo. Por isso, um ano sem nenhum " +
        "voto e sem presença em reuniões conta como fora de exercício e sai do cálculo.",
    ],
  },

  fidelidadePartidaria: {
    title: "Fidelidade partidária",
    definition: "Número de votações em que o deputado votou como o seu partido orientou. Entram só as votações em que o partido orientou Sim ou Não.",
    source: VOTING_EVENTS,
    caveats: [
      "As orientações dos partidos só são registradas nas votações do Plenário.",
      'Votações sem orientação, ou com o partido "Liberado", ficam de fora.',
      'Quando o partido orienta só dentro de um bloco (por exemplo, "Bl UniPpPsd..."), a Câmara pode publicar o nome do bloco cortado, ' +
        "sem dizer quais partidos ele inclui. Aí não dá para saber a orientação do partido, e a métrica pode ficar sem dados mesmo em " +
        "legislaturas com votações. Isso afeta sobretudo partidos que raramente orientam sozinhos, como MDB, Republicanos, Podemos e PSDB.",
    ],
  },

  alinhamentoGoverno: {
    title: "Alinhamento com o governo",
    definition: "Número de votações em que o deputado votou como o Governo orientou. Entram só as votações em que o Governo orientou Sim ou Não.",
    source: VOTING_EVENTS,
    caveats: ["As orientações do Governo só são registradas nas votações do Plenário."],
  },

  presencaReunioes: {
    title: "Presença em reuniões",
    definition: "Parte das reuniões dos órgãos de que o deputado era membro em que ele registrou presença.",
    source: "Eventos e presenças publicados pela Câmara.",
    caveats: ["A Câmara não publica a lista de presença de todas as reuniões."],
  },

  proposicoesApresentadas: {
    title: "Proposições apresentadas",
    definition: "Número de propostas dos tipos PL, PLP, PEC, MPV e PDL apresentadas na legislatura em que o deputado consta como autor proponente.",
    source: "Arquivos anuais de proposições e autores da Câmara.",
  },

  transformacaoLei: {
    title: "Taxa de transformação em lei",
    definition: 'Parte das proposições que podem virar lei e que chegaram à situação "Transformado em Norma Jurídica".',
    source: "Arquivos anuais de proposições da Câmara.",
    caveats: ["Um projeto pode levar anos para tramitar, por isso a taxa de uma legislatura em andamento tende a ser baixa."],
  },

  coesao: {
    title: "Coesão do partido",
    definition:
      "O quanto a bancada vota unida, pelo índice de Rice: 0 quando ela se divide igualmente entre Sim e Não, 1 quando todos votam igual. " +
      "É a média do índice nas votações nominais do Plenário.",
    source: VOTING_EVENTS,
    caveats: ["Abstenções e obstruções ficam fora do índice."],
  },

  proximidade: {
    title: "Proximidade entre deputados",
    definition: "Parte das votações em que os dois deputados votaram igual, entre aquelas em que ambos votaram Sim ou Não.",
    source: VOTING_EVENTS,
    caveats: ["Com poucas votações em comum, a porcentagem é menos confiável."],
  },

  acimaDoPadrao: {
    title: "Gasto acima do padrão",
    definition:
      "Lançamento bem acima do comum para a sua categoria de despesa no ano: a distância até a mediana passa de 3,5 vezes a variação " +
      "típica da categoria (z-score robusto, com desvio absoluto mediano). Se a categoria quase não varia, o limite passa a ser o percentil 90.",
    source: ALLOWANCE,
    caveats: ["Indica um valor incomum para a categoria, não uma irregularidade. O documento fiscal original pode ser consultado."],
  },

  tramitacao: {
    title: "Tempo de tramitação",
    definition: 'Dias desde a última movimentação registrada da proposição até hoje, mostrados como "parada há N dias".',
    source: "Tramitações publicadas pela Câmara.",
  },

  gargalos: {
    title: "Gargalos da tramitação",
    definition:
      "Quanto tempo as proposições ficam em cada órgão antes de seguir para a próxima etapa, pela mediana e pelo percentil 90 das " +
      "passagens encerradas no ano.",
    source: "Tramitações publicadas pela Câmara.",
    caveats: ['"Paradas agora" conta as proposições cuja última movimentação foi para o órgão.'],
  },

  mapaProximidade: {
    title: "Mapa de proximidade de voto",
    definition:
      "Cada ponto é um deputado, e quem vota parecido fica perto. A distância entre dois deputados é 1 menos a concordância dos seus " +
      "votos nas votações nominais do Plenário em que ambos votaram Sim ou Não. O escalonamento multidimensional clássico (Torgerson) " +
      "coloca os pontos num plano de modo a respeitar essas distâncias. Os dois eixos usam a mesma unidade: 0,1 no plano equivale a " +
      "cerca de 10 pontos percentuais de discordância.",
    source: VOTING_EVENTS,
    caveats: [
      'Os eixos são as duas direções que mais separam os deputados. Não têm significado político prévio (como "esquerda" e ' +
        '"direita"), e o sentido de cada eixo é arbitrário.',
      "A porcentagem de cada eixo é a parte da variação das distâncias que ele mostra. O resto não cabe no plano, então dois pontos " +
        "próximos ainda podem ter diferenças de voto que o gráfico não mostra.",
      "Deputados que votaram em menos de 10% das votações (ou em menos de 20) ficam fora do mapa.",
    ],
  },

  agrupamento: {
    title: "Grupos de voto",
    definition:
      "Conjuntos de deputados que votam de forma parecida, formados pelo algoritmo k-medoides (PAM) a partir das distâncias de voto do " +
      "mapa, e não das posições no plano. Cada grupo tem um deputado central, o medoide, e cada deputado entra no grupo do medoide mais " +
      "próximo. Os grupos são numerados do maior para o menor.",
    source: VOTING_EVENTS,
    caveats: [
      "Os grupos saem só dos votos, sem olhar o partido.",
      "O mapa mostra no máximo 3 grupos: com mais, as cores ficam difíceis de distinguir.",
    ],
  },

  silhueta: {
    title: "Silhueta",
    definition:
      "Mede se os grupos estão bem separados. Para cada deputado, compara a distância média até o próprio grupo com a distância média " +
      "até o grupo vizinho mais próximo: (distância ao vizinho − distância ao próprio grupo) ÷ a maior das duas. A silhueta do " +
      "agrupamento é a média desses valores e vai de −1 a 1.",
    source: VOTING_EVENTS,
    caveats: [
      "Pela referência de Kaufman e Rousseeuw: acima de 0,70, estrutura forte; de 0,51 a 0,70, razoável; de 0,26 a 0,50, fraca; até " +
        "0,25, sem estrutura relevante.",
      "O número de grupos sugerido é o de maior silhueta entre os que o mapa mostra (2 ou 3).",
    ],
  },

  concordanciaInterna: {
    title: "Concordância interna",
    definition:
      "Média, entre todos os pares de deputados do mesmo grupo ou partido, da parte das votações em que votaram igual (só votações " +
      "nominais do Plenário em que ambos votaram Sim ou Não). Entre dois grupos, usa-se cada par formado por um deputado de cada lado.",
    source: VOTING_EVENTS,
    caveats: [
      "Pares com menos de 10 votações em comum ficam fora da média.",
      "A concordância interna mede o quanto os deputados votam parecido entre si; a coesão (índice de Rice) mede o quanto a bancada se dividiu em cada votação.",
    ],
  },

  sobreposicaoFrentes: {
    title: "Sobreposição de frentes",
    definition:
      "Quanto duas frentes parlamentares compartilham membros, pelo índice de Jaccard: os membros em comum divididos pelo total de " +
      "membros distintos das duas. 0 quando não há ninguém em comum, 1 quando são as mesmas pessoas. Exemplo: frentes de 100 e 80 " +
      "membros, com 60 em comum, dão 60 ÷ (100 + 80 − 60) = 0,50.",
    source: "Frentes parlamentares e seus membros (Dados Abertos da Câmara).",
    caveats: [
      '"Da menor na maior" é a parte dos membros da frente menor que também está na maior. Perto de 100%, a menor está quase toda dentro da maior.',
      "Só entram frentes com pelo menos 20 membros. Ser membro significa ter assinado a adesão, o que não mede atuação na frente.",
    ],
  },

  laboratorioOutliers: {
    title: "Laboratório de valores incomuns",
    definition:
      "Lançamento que passa do limite da sua categoria de despesa no ano. O limite depende do método escolhido (MAD, IQR ou " +
      'percentil), do seu parâmetro e da escala (valor ou logaritmo). A configuração padrão (MAD, 3,5, valor) é a mesma do selo "acima ' +
      'do padrão" das outras páginas.',
    source: ALLOWANCE,
    caveats: [
      "Valor incomum não é irregularidade: só quer dizer que o lançamento é raro na categoria. Consulte o documento fiscal original.",
      "Categorias com menos de 30 lançamentos no ano não são avaliadas.",
      "Só entram lançamentos positivos (os negativos são estornos), e a análise aponta só valores acima do padrão.",
      "Lançamentos das lideranças partidárias ficam de fora, como nas outras páginas.",
    ],
  },
} satisfies Record<string, Definition>;

/** Key of a metric definition. */
export type MetricKey = keyof typeof DEFINITIONS;

/** Caveats that apply to the whole site. */
export const GENERAL_CAVEATS = [SHARED_CAVEATS.symbolicVotes, SHARED_CAVEATS.plenaryOrientations, SHARED_CAVEATS.speaker];
