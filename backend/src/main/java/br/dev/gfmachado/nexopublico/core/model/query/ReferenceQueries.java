package br.dev.gfmachado.nexopublico.core.model.query;

import br.dev.gfmachado.nexopublico.core.model.LegislativeTerm;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Lists for filters, global search and data status. */
public final class ReferenceQueries {

    private ReferenceQueries() {}

    /** Valid values for the application's filters. */
    public record References(List<LegislativeTerm> terms, List<Refs.Item> states, List<Refs.Item> parties,
                              List<Refs.Item> themes, List<Refs.Item> expenseCategories,
                              List<Refs.Item> proposalKinds, List<Refs.Item> proposalSituations,
                              List<Refs.Item> eventKinds, List<Refs.Item> bodies) {}

    public record GlobalSearch(List<Refs.Item> deputies, List<Refs.Item> proposals, List<Refs.Item> parties,
                              List<Refs.Item> bodies, List<Refs.Item> fronts, List<Refs.Item> suppliers) {}

    /**
     * Latest completed data load of a dataset (resource and year).
     *
     * @param loadId Row of {@code controle.carga}.
     * @param origin  URL of the Chamber file (or of the API, for loads through the API).
     * @param sha256  SHA-256 of the loaded file, in hexadecimal; null for loads through the API, which have no file.
     */
    public record LatestDataLoad(String resource, Integer reference, OffsetDateTime completedAt, Integer rows, int loadId,
                              String origin, String sha256) {}

    public record Totals(long deputies, long proposals, long votingEvents, long votes, long expenses, long events) {}

    /**
     * @param dates Most recent dates in the database, the reference for the default periods (see DefaultPeriod).
     */
    public record DataStatus(List<LatestDataLoad> loads, Totals totals, DatabaseDates dates) {}

    /**
     * Most recent data of each kind in the database; null when there is none.
     *
     * @param expensesYear    Most recent year with loaded expenses.
     * @param proceedingsYear Most recent year with loaded processing steps (bottleneck analysis).
     */
    public record DatabaseDates(LocalDate lastVotingEvent, LocalDate lastEvent, Integer expensesYear, Integer proceedingsYear) {}

    /**
     * Source status for the site notice.
     *
     * @param dataUpdatedAt Latest completed data load of any dataset: how far the displayed data goes.
     * @param rejections            Files whose latest data load was rejected (format or sanity).
     * @param warnings             Files whose latest completed data load recorded a header difference.
     * @param missingYears         Years not loaded yet (core/rule/DataCoverage), newest first: the automatic repair is
     *                             loading them and their pages show zeros or nothing meanwhile.
     */
    public record SourceStatus(TargetState api, TargetState files, OffsetDateTime dataUpdatedAt,
                                List<PendingItem> rejections, List<PendingItem> warnings, List<Integer> missingYears) {}

    /**
     * @param state      ONLINE, LENTA, INSTAVEL, FORA or SEM_DADOS.
     * @param since       Start of the current situation.
     * @param respondedAt Latest successful check.
     * @param publishedAt When the Chamber published the reference file (files only).
     */
    public record TargetState(String state, OffsetDateTime since, OffsetDateTime checkedAt, Integer latencyMs,
                             String detail, OffsetDateTime respondedAt, OffsetDateTime publishedAt) {}

    /**
     * @param reason         FORMATO or SANIDADE for rejections; null for warnings.
     * @param lastGoodAt    Latest completed data load of the same file: how far its data on the site goes.
     */
    public record PendingItem(String resource, Integer reference, OffsetDateTime when, String reason, String message,
                            OffsetDateTime lastGoodAt) {}

    /** What the database knows about the data loads, to build {@link SourceStatus}. */
    public record DataLoadsStatus(OffsetDateTime dataUpdatedAt, List<PendingItem> rejections, List<PendingItem> warnings) {}

    public record DataLoad(int id, String source, String resource, String origin, String status,
                        OffsetDateTime startedAt, OffsetDateTime completedAt, Integer rowsRead,
                        Integer rowsWritten, String error) {}
}
