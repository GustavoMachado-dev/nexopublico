package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.VotingOutcome;
import br.dev.gfmachado.nexopublico.core.model.query.Refs;
import br.dev.gfmachado.nexopublico.core.rule.Percentage;
import br.dev.gfmachado.nexopublico.presentation.response.Common;
import br.dev.gfmachado.nexopublico.presentation.response.PageResponse;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.function.Function;

/** Conversions shared by the HTTP mappers. */
public final class Conversions {

    /** URL pattern of the Chamber's official photos. */
    static final String PHOTO_URL = "https://www.camara.leg.br/internet/deputado/bandep/%d.jpg";

    /** Static helpers only; the class is not instantiated. */
    private Conversions() {}

    /** Cents → reais with 2 decimal places, without floating-point error. */
    public static BigDecimal brl(long cents) {
        return BigDecimal.valueOf(cents, 2);
    }

    /** Same conversion for an optional amount: a missing amount stays null instead of becoming zero. */
    public static BigDecimal brl(Long cents) {
        return cents == null
            ? null
            : brl(cents.longValue());
    }

    /** Indicator with the part, the total and the percentage of the part over the total. */
    public static Common.Indicator indicator(long part, long total) {
        return new Common.Indicator(
            Percentage.from(
                part,
                total
            ),
            part,
            total
        );
    }

    /** Official photo URL of a deputy, by Chamber id. */
    public static String photoUrl(int deputyId) {
        return PHOTO_URL.formatted(deputyId);
    }

    /** Voting outcome (VotingOutcome) by code, or null. */
    public static String result(Boolean approved, String description) {
        VotingOutcome r = VotingOutcome.from(approved, description);
        return r == null ? null : r.code();
    }

    /** Whole days from the moment until now; a missing moment stays null. */
    public static Long daysSince(LocalDateTime moment) {
        return (moment == null
            ? null
            : Duration.between(
                moment,
                LocalDateTime.now()
            )
            .toDays()
        );
    }

    /** Query page → API page: each item goes through the conversion; the paging fields are copied as they are. */
    public static <T, R> PageResponse<R> page(Page<T> p, Function<T, R> conversion) {
        return new PageResponse<>(
            p.items()
                .stream()
                .map(conversion)
                .toList(),
            p.page(),
            p.size(),
            p.total(),
            p.totalPages()
        );
    }

    /** Legislative proposal reference of a response; a missing reference stays null. */
    static Common.LegislativeProposalRef proposal(Refs.LegislativeProposalRef r) {
        return r == null
            ? null
            : new Common.LegislativeProposalRef(
                r.id(),
                r.title(),
                r.synopsis()
            );
    }

    /** Legislative body reference of a response; a missing reference stays null. */
    static Common.LegislativeBodyRef body(Refs.LegislativeBodyRef r) {
        return r == null
            ? null
            : new Common.LegislativeBodyRef(
                r.id(),
                r.acronym(),
                r.name()
            );
    }

    /** Deputy reference of a response; a missing reference stays null. */
    static Common.DeputyRef deputy(Refs.DeputyRef r) {
        return r == null
            ? null
            : new Common.DeputyRef(
                r.id(),
                r.name(),
                r.party(),
                r.stateCode()
            );
    }

    /** Reference list item (id, acronym and name). */
    static Common.Item item(Refs.Item i) {
        return new Common.Item(
            i.id(),
            i.acronym(),
            i.name()
        );
    }
}
