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

    private Conversions() {}

    /** Cents → reais with 2 decimal places, without floating-point error. */
    public static BigDecimal brl(long cents) {
        return BigDecimal.valueOf(cents, 2);
    }

    public static BigDecimal brl(Long cents) {
        return cents == null ? null : brl(cents.longValue());
    }

    public static Common.Indicator indicator(long part, long total) {
        return new Common.Indicator(Percentage.from(part, total), part, total);
    }

    public static String photoUrl(int deputyId) {
        return PHOTO_URL.formatted(deputyId);
    }

    /** Voting outcome ({@link VotingOutcome}) by name, or null. */
    public static String result(Boolean approved, String description) {
        VotingOutcome r = VotingOutcome.from(approved, description);
        return r == null ? null : r.name();
    }

    public static Long daysSince(LocalDateTime moment) {
        return moment == null ? null : Duration.between(moment, LocalDateTime.now()).toDays();
    }

    public static <T, R> PageResponse<R> page(Page<T> p, Function<T, R> conversion) {
        return new PageResponse<>(p.items().stream().map(conversion).toList(), p.page(), p.size(), p.total(),
                p.totalPages());
    }

    static Common.LegislativeProposalRef proposal(Refs.LegislativeProposalRef r) {
        return r == null ? null : new Common.LegislativeProposalRef(r.id(), r.title(), r.synopsis());
    }

    static Common.LegislativeBodyRef body(Refs.LegislativeBodyRef r) {
        return r == null ? null : new Common.LegislativeBodyRef(r.id(), r.acronym(), r.name());
    }

    static Common.DeputyRef deputy(Refs.DeputyRef r) {
        return r == null ? null : new Common.DeputyRef(r.id(), r.name(), r.party(), r.stateCode());
    }

    static Common.Item item(Refs.Item i) {
        return new Common.Item(i.id(), i.acronym(), i.name());
    }
}
