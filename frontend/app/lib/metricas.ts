/**
 * Definições das métricas, mostradas nos painéis "como calculamos" e na metodologia (Sobre o projeto).
 * Mesmas regras do backend (core/rule e scripts de resumo).
 */

export type Definicao = {
  titulo: string;
  definicao: string;
  fonte: string;
  ressalvas?: string[];
};

const VOTACOES = "Votações nominais do Plenário (Dados Abertos da Câmara: votações, votos e orientações).";
const COTA = "Cota para o Exercício da Atividade Parlamentar (arquivos anuais de despesas da Câmara).";

export const DEFINICOES = {
  gasto: {
    titulo: "Gasto da cota parlamentar",
    definicao:
      "Soma do valor líquido (valor do documento menos glosas) dos lançamentos da cota no período. " +
      "A comparação usa a mediana dos deputados no mesmo período.",
    fonte: COTA,
    ressalvas: [
      "Lançamentos de lideranças partidárias não entram na conta de nenhum deputado.",
      "A data é a do documento fiscal; a Câmara pode publicar lançamentos com atraso.",
    ],
  },
  presencaVotacoes: {
    titulo: "Presença em votações",
    definicao:
      "Votações nominais do Plenário em que o deputado registrou voto, divididas pelas votações que " +
      "ocorreram enquanto ele estava em exercício.",
    fonte: VOTACOES,
    ressalvas: [
      "Votações simbólicas não têm voto individual e ficam de fora.",
      "O Presidente da Câmara normalmente não vota.",
    ],
  },
  fidelidadePartidaria: {
    titulo: "Fidelidade partidária",
    definicao:
      "Em quantas votações o deputado votou igual à orientação do próprio partido, contando só aquelas " +
      "em que o partido orientou Sim ou Não.",
    fonte: VOTACOES,
    ressalvas: [
      "Orientações de partido só existem no Plenário.",
      "Votações com orientação \"Liberado\" ou sem orientação não entram na conta.",
      "Quando o partido só orienta dentro de um bloco (ex.: \"Bl UniPpPsd...\"), a própria Câmara publica o " +
        "nome do bloco cortado, sem dizer quais partidos ficaram no trecho truncado. Nesses casos não dá " +
        "para saber a orientação do partido, e a métrica fica sem dados mesmo em legislaturas com votação " +
        "normal — isso afeta mais partidos que raramente orientam sozinhos (ex.: MDB, Republicanos, Podemos, PSDB).",
    ],
  },
  alinhamentoGoverno: {
    titulo: "Alinhamento com o governo",
    definicao:
      "Em quantas votações o deputado votou igual à orientação do Governo, contando só aquelas em que o " +
      "Governo orientou Sim ou Não.",
    fonte: VOTACOES,
    ressalvas: ["Orientações do Governo só existem no Plenário."],
  },
  presencaReunioes: {
    titulo: "Presença em reuniões",
    definicao:
      "Reuniões realizadas dos órgãos de que o deputado era membro em que ele registrou presença, " +
      "divididas pelo total dessas reuniões.",
    fonte: "Eventos e presenças publicados pela Câmara.",
    ressalvas: ["A Câmara nem sempre publica a lista de presença de todas as reuniões."],
  },
  proposicoesApresentadas: {
    titulo: "Proposições apresentadas",
    definicao:
      "Proposições que podem virar lei (PL, PLP, PEC, MPV, PDL) em que o deputado é autor proponente, " +
      "apresentadas na legislatura.",
    fonte: "Arquivos anuais de proposições e autores da Câmara.",
  },
  transformacaoLei: {
    titulo: "Taxa de transformação em lei",
    definicao:
      "Proposições que viraram lei (situação \"Transformado em Norma Jurídica\"), entre as que podem virar lei.",
    fonte: "Arquivos anuais de proposições da Câmara.",
    ressalvas: ["Projetos levam anos para tramitar; a taxa de uma legislatura em curso tende a ser baixa."],
  },
  coesao: {
    titulo: "Coesão do partido",
    definicao:
      "Quanto a bancada votou unida (índice de Rice): 0 = dividida ao meio entre Sim e Não, 1 = todos " +
      "votaram igual. No partido, é a média das votações nominais do Plenário.",
    fonte: VOTACOES,
    ressalvas: ["Abstenções e obstruções não entram no índice."],
  },
  proximidade: {
    titulo: "Proximidade entre deputados",
    definicao: "Das votações em que os dois votaram Sim ou Não, em quantas votaram igual.",
    fonte: VOTACOES,
    ressalvas: ["Com poucas votações em comum, a porcentagem é pouco confiável."],
  },
  acimaDoPadrao: {
    titulo: "Gasto acima do padrão",
    definicao:
      "Lançamento muito acima do valor típico da mesma categoria de despesa no ano: a distância até a " +
      "mediana da categoria passa de 3,5 vezes a variação típica (z-score robusto, com o desvio absoluto " +
      "mediano). Se a categoria quase não varia, vale o que passar do percentil 90.",
    fonte: COTA,
    ressalvas: ["Não indica irregularidade: é só um valor incomum para a categoria. Confira o documento original."],
  },
  tramitacao: {
    titulo: "Tempo de tramitação",
    definicao: "Dias entre a última movimentação da proposição e hoje (\"parada há N dias\").",
    fonte: "Tramitações publicadas pela Câmara.",
  },
  gargalos: {
    titulo: "Gargalos da tramitação",
    definicao:
      "Para cada órgão, quanto tempo as proposições ficaram nele antes de seguir adiante (mediana e o " +
      "percentil 90), considerando as passagens encerradas no ano.",
    fonte: "Tramitações publicadas pela Câmara.",
    ressalvas: ["\"Paradas agora\" conta as proposições cuja última movimentação foi para esse órgão."],
  },
  mapaProximidade: {
    titulo: "Mapa de proximidade de voto",
    definicao:
      "Cada ponto é um deputado. A distância entre dois pontos aproxima o quanto eles votam diferente: " +
      "quem vota parecido fica perto. As posições vêm de um escalonamento multidimensional sobre a " +
      "concordância nas votações nominais do Plenário.",
    fonte: VOTACOES,
    ressalvas: [
      "Os eixos não têm significado próprio (não são \"esquerda\" e \"direita\"); só as distâncias importam.",
      "Deputados que votaram em menos de 10% das votações (mínimo de 20) ficam fora do mapa.",
    ],
  },
  sobreposicaoFrentes: {
    titulo: "Sobreposição de frentes",
    definicao:
      "Índice de Jaccard: membros em comum divididos pelos membros das duas frentes juntas. 0 = nenhum " +
      "membro em comum, 1 = mesmos membros.",
    fonte: "Frentes parlamentares e seus membros (Dados Abertos da Câmara).",
  },
} satisfies Record<string, Definicao>;

export type ChaveMetrica = keyof typeof DEFINICOES;

export const RESSALVAS_GERAIS = [
  "Votações simbólicas não têm voto individual.",
  "Orientações de partido e do Governo só existem no Plenário.",
  "O Presidente da Câmara normalmente não vota.",
];
