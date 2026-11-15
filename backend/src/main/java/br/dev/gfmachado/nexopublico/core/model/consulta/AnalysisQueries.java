package br.dev.gfmachado.nexopublico.core.model.consulta;

import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection;

import java.util.List;

/** Modelos das análises: proximidade de voto, sobreposição de frentes e gargalos de tramitação. */
public final class AnalysisQueries {

    private AnalysisQueries() {}

    /** Vote Sim (1) ou Não (2) de um deputado numa votação nominal do Plenário; demais opções não entram. */
    public record BinaryVote(int deputadoId, int votacaoId, boolean sim) {}

    /** Party e UF mais recentes do deputado na legislatura. */
    public record DeputyRef(int id, String nome, String partido, String uf) {}

    /** @param grupos Group do deputado em cada agrupamento, na ordem de {@link ProximityMap#agrupamentos()}. */
    public record Point(int id, String nome, String partido, String uf, double x, double y, int votacoes,
                        int[] grupos) {}

    /**
     * @param varianciaExplicada Fração da variação das distâncias representada pelos 2 eixos (0 a 1).
     * @param varianciaX         Parte dela representada pelo eixo x; {@code varianciaY}, pelo eixo y.
     * @param silhuetas          Silhouette média de cada k testado, para justificar a escolha do número de grupos.
     * @param kSugerido          O k com maior silhueta entre os agrupamentos devolvidos.
     */
    public record ProximityMap(int legislatura, int votacoes, int deputados, double varianciaExplicada,
                                  double varianciaX, double varianciaY, List<Point> pontos,
                                  List<Clustering> agrupamentos, List<Silhouette> silhuetas, int kSugerido,
                                  List<PartyAgreement> partidos) {}

    public record Clustering(int k, double silhueta, List<Group> grupos) {}

    /**
     * @param concordancia Concordância média entre os membros deste grupo e os de cada grupo, na ordem dos
     *                     grupos (a posição do próprio grupo é a concordância interna).
     */
    public record Group(int indice, int deputados, int medoideId, String medoideNome, double[] concordancia) {}

    public record Silhouette(int k, double valor) {}

    /** @param concordanciaInterna Concordância média entre pares de deputados do partido que estão no mapa. */
    public record PartyAgreement(String partido, int deputados, double concordanciaInterna) {}

    /**
     * Laboratório de outliers das despesas da cota: cada categoria é o grupo de comparação dos próprios lançamentos.
     *
     * @param avaliados  Lançamentos positivos nas categorias com amostra suficiente.
     * @param histograma Só quando uma categoria é escolhida; vazio nos demais casos.
     */
    public record OutlierLab(int ano, OutlierDetection.Criterion criterio, Integer categoria, int lancamentos,
                                      int avaliados, int acima, long valorAcima, List<CategoryOutliers> categorias,
                                      List<OutlierDetection.Bin> histograma) {}

    public record CategoryOutliers(int id, String nome, OutlierDetection.Summary resumo) {}

    /** @param concordancia Fração das votações em comum (ambos votaram Sim ou Não) com o mesmo voto. */
    public record Similarity(int id, String nome, String partido, String uf, double concordancia,
                             int votacoesEmComum) {}

    public record FrontMembers(int frenteId, String titulo, int[] deputados) {}

    /** @param membrosA Tamanho da frente a; {@code membrosB}, da frente b. */
    public record Overlap(Refs.ParliamentaryFrontRef a, Refs.ParliamentaryFrontRef b, double jaccard, int emComum, int membrosA,
                               int membrosB) {}

    /**
     * @param passagens   Quantas vezes uma proposição passou pelo órgão no ano (com saída registrada).
     * @param paradasAgora Proposições que estão no órgão agora.
     */
    public record Bottleneck(int orgaoId, String sigla, String nome, int passagens, double medianaDias, double p90Dias,
                          int paradasAgora) {}
}
