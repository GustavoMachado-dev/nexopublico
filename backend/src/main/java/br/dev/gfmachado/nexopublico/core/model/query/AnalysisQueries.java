package br.dev.gfmachado.nexopublico.core.model.query;

import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection;

import java.util.List;

/** Modelos das análises: proximidade de voto, sobreposição de frentes e gargalos de tramitação. */
public final class AnalysisQueries {

    private AnalysisQueries() {}

    /** Vote Sim (1) ou Não (2) de um deputado numa votação nominal do Plenário; demais opções não entram. */
    public record BinaryVote(int deputyId, int votingEventId, boolean yes) {}

    /** Party e UF mais recentes do deputado na legislatura. */
    public record DeputyRef(int id, String name, String party, String stateCode) {}

    /** @param groups Group do deputado em cada agrupamento, na ordem de {@link ProximityMap#groupings()}. */
    public record Point(int id, String name, String party, String stateCode, double x, double y, int votingEvents,
                        int[] groups) {}

    /**
     * @param explainedVariance Fração da variação das distâncias representada pelos 2 eixos (0 a 1).
     * @param varianceX         Parte dela representada pelo eixo x; {@code varianciaY}, pelo eixo y.
     * @param silhouettes          Silhouette média de cada k testado, para justificar a escolha do número de grupos.
     * @param suggestedK          O k com maior silhueta entre os agrupamentos devolvidos.
     */
    public record ProximityMap(int term, int votingEvents, int deputies, double explainedVariance,
                                  double varianceX, double varianceY, List<Point> points,
                                  List<Clustering> groupings, List<Silhouette> silhouettes, int suggestedK,
                                  List<PartyAgreement> parties) {}

    public record Clustering(int k, double silhouette, List<Group> groups) {}

    /**
     * @param agreement Concordância média entre os membros deste grupo e os de cada grupo, na ordem dos
     *                     grupos (a posição do próprio grupo é a concordância interna).
     */
    public record Group(int index, int deputies, int medoidId, String medoidName, double[] agreement) {}

    public record Silhouette(int k, double value) {}

    /** @param internalAgreement Concordância média entre pares de deputados do partido que estão no mapa. */
    public record PartyAgreement(String party, int deputies, double internalAgreement) {}

    /**
     * Laboratório de outliers das despesas da cota: cada categoria é o grupo de comparação dos próprios lançamentos.
     *
     * @param evaluatedCount  Lançamentos positivos nas categorias com amostra suficiente.
     * @param histogram Só quando uma categoria é escolhida; vazio nos demais casos.
     */
    public record OutlierLab(int year, OutlierDetection.Criterion criterion, Integer category, int entries,
                                      int evaluatedCount, int above, long valueAbove, List<CategoryOutliers> categories,
                                      List<OutlierDetection.Bin> histogram) {}

    public record CategoryOutliers(int id, String name, OutlierDetection.Summary summary) {}

    /** @param agreement Fração das votações em comum (ambos votaram Sim ou Não) com o mesmo voto. */
    public record Similarity(int id, String name, String party, String stateCode, double agreement,
                             int votingEventsInCommon) {}

    public record FrontMembers(int frontId, String title, int[] deputies) {}

    /** @param membersA Tamanho da frente a; {@code membrosB}, da frente b. */
    public record Overlap(Refs.ParliamentaryFrontRef a, Refs.ParliamentaryFrontRef b, double jaccard, int inCommon, int membersA,
                               int membersB) {}

    /**
     * @param passages   Quantas vezes uma proposição passou pelo órgão no ano (com saída registrada).
     * @param stalledNow Proposições que estão no órgão agora.
     */
    public record Bottleneck(int bodyId, String acronym, String name, int passages, double medianDays, double p90Days,
                          int stalledNow) {}
}
