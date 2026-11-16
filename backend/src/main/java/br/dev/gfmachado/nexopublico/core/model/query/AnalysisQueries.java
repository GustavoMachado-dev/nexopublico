package br.dev.gfmachado.nexopublico.core.model.query;

import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection;

import java.util.List;

/** Analysis models: voting proximity, parliamentary front overlap and processing bottlenecks. */
public final class AnalysisQueries {

    private AnalysisQueries() {}

    /** A deputy's Sim (1) or Não (2) vote in a Plenary roll-call voting event; other choices are left out. */
    public record BinaryVote(int deputyId, int votingEventId, boolean yes) {}

    /** The deputy's most recent party and state (UF) in the legislative term. */
    public record DeputyRef(int id, String name, String party, String stateCode) {}

    /** @param groups The deputy's group in each clustering, in the order of {@link ProximityMap#groupings()}. */
    public record Point(int id, String name, String party, String stateCode, double x, double y, int votingEvents,
                        int[] groups) {}

    /**
     * @param explainedVariance Fraction of the variation in distances represented by the 2 axes (0 to 1).
     * @param varianceX         Share of it represented by the x axis; {@code varianceY}, by the y axis.
     * @param silhouettes          Mean silhouette of each k tested, to justify the choice of the number of groups.
     * @param suggestedK          The k with the highest silhouette among the returned clusterings.
     */
    public record ProximityMap(int term, int votingEvents, int deputies, double explainedVariance,
                                  double varianceX, double varianceY, List<Point> points,
                                  List<Clustering> groupings, List<Silhouette> silhouettes, int suggestedK,
                                  List<PartyAgreement> parties) {}

    public record Clustering(int k, double silhouette, List<Group> groups) {}

    /**
     * @param agreement Mean agreement between the members of this group and those of each group, in group
     *                     order (the group's own position is its internal agreement).
     */
    public record Group(int index, int deputies, int medoidId, String medoidName, double[] agreement) {}

    public record Silhouette(int k, double value) {}

    /** @param internalAgreement Mean agreement between pairs of the party's deputies who are on the map. */
    public record PartyAgreement(String party, int deputies, double internalAgreement) {}

    /**
     * Outlier lab for allowance (CEAP) expenses: each category is the comparison group for its own entries.
     *
     * @param evaluatedCount  Positive entries in the categories with a sufficient sample.
     * @param histogram Only when a category is selected; empty otherwise.
     */
    public record OutlierLab(int year, OutlierDetection.Criterion criterion, Integer category, int entries,
                                      int evaluatedCount, int above, long valueAbove, List<CategoryOutliers> categories,
                                      List<OutlierDetection.Bin> histogram) {}

    public record CategoryOutliers(int id, String name, OutlierDetection.Summary summary) {}

    /** @param agreement Fraction of voting events in common (both voted Sim or Não) with the same vote. */
    public record Similarity(int id, String name, String party, String stateCode, double agreement,
                             int votingEventsInCommon) {}

    public record FrontMembers(int frontId, String title, int[] deputies) {}

    /** @param membersA Size of front a; {@code membersB}, of front b. */
    public record Overlap(Refs.ParliamentaryFrontRef a, Refs.ParliamentaryFrontRef b, double jaccard, int inCommon, int membersA,
                               int membersB) {}

    /**
     * @param passages   How many times a legislative proposal passed through the body in the year (with a recorded
     *                   exit).
     * @param stalledNow Legislative proposals currently in the body.
     */
    public record Bottleneck(int bodyId, String acronym, String name, int passages, double medianDays, double p90Days,
                          int stalledNow) {}
}
