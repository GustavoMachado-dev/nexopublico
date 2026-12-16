package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.dto.query.DeputyComparisonDTO;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
import br.dev.gfmachado.nexopublico.presentation.request.QueriesRequest;
import br.dev.gfmachado.nexopublico.presentation.response.Common;
import br.dev.gfmachado.nexopublico.presentation.response.DeputiesResponse;
import br.dev.gfmachado.nexopublico.presentation.response.DeputySpendingResponse;

import java.time.LocalDate;
import java.util.Locale;

import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversions.indicator;
import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversions.brl;
import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversions.photoUrl;

/** Requests ↔ filters and query models ↔ responses of /api/deputados. */
public final class DeputiesMapper {

    /** Static helpers only; the class is not instantiated. */
    private DeputiesMapper() {}

    /** Request → deputies filter; the term falls back to the supplied default and the paging to Pagination. */
    public static DeputyQueries.Filter filter(QueriesRequest.Deputies r, int defaultTerm) {
        /** A missing or unknown sort key sorts by name. */
        DeputyQueries.SortOrder order = switch (r.sortBy() == null ? "nome" : r.sortBy()) {
            case "gasto" -> DeputyQueries.SortOrder.SPENDING;
            case "presenca" -> DeputyQueries.SortOrder.ATTENDANCE;
            case "fidelidade" -> DeputyQueries.SortOrder.PARTY_LOYALTY;
            case "alinhamentoGoverno" -> DeputyQueries.SortOrder.GOVERNMENT_ALIGNMENT;
            case "proposicoes" -> DeputyQueries.SortOrder.PROPOSALS;
            default -> DeputyQueries.SortOrder.NAME;
        };
        /** Without an explicit order, name sorts ascending and every other key descending. */
        boolean descending = r.order() == null
            ? order != DeputyQueries.SortOrder.NAME
            : r.order().equals("desc");
        return new DeputyQueries.Filter(
            r.term() != null ? r.term() : defaultTerm,
            r.name(),
            r.party(),
            r.stateCode(),
            r.sex(),
            r.inOffice(),
            order,
            descending,
            Pagination.page(r.page()),
            Pagination.items(r.items())
        );
    }

    /** Deputy metrics: spending in reais and the voting attendance, loyalty, alignment and meeting attendance indicators. */
    public static DeputiesResponse.Metrics metrics(DeputyQueries.Metrics m) {
        return new DeputiesResponse.Metrics(
            brl(m.spent()),
            m.entries(),
            indicator(
                m.recordedVotes(),
                m.votingEventsInOffice()
            ),
            indicator(
                m.loyalToParty(),
                m.withPartyGuidance()
            ),
            indicator(
                m.governmentAligned(),
                m.withGovernmentGuidance()
            ),
            indicator(
                m.meetingAttendances(),
                m.meetingsAsMember()
            ),
            m.submittedProposals(),
            m.enactedProposals()
        );
    }

    /** Deputies listing entry with photo, metrics and the monthly spending series. */
    public static DeputiesResponse.Listing listing(DeputyQueries.Listing l) {
        /** Without monthly spending, the series is sent as null. */
        return new DeputiesResponse.Listing(
            l.id(),
            l.name(),
            l.party(),
            l.stateCode(),
            l.situation(),
            photoUrl(l.id()),
            metrics(l.metrics()),
            l.monthlySpending() == null
                ? null
                : new DeputiesResponse.MonthlySpending(
                    l.monthlySpending().year(),
                    l.monthlySpending().cents()
                        .stream()
                        .map(Conversions::brl)
                        .toList()
                )
        );
    }

    /** Distribution of the metrics among the deputies of a term, with spending in reais. */
    public static DeputiesResponse.Distribution distribution(DeputyQueries.Distribution d) {
        return new DeputiesResponse.Distribution(
            d.term(),
            d.spent()
                .stream()
                .map(Conversions::brl)
                .toList(),
            d.votingAttendance(),
            d.loyalty(),
            d.governmentAlignment(),
            d.meetingAttendance(),
            d.submittedProposals()
        );
    }

    /** Median metrics used in the profile comparison; missing medians stay null. */
    static DeputiesResponse.Medians medians(DeputyQueries.Medians m) {
        return m == null
            ? null
            : new DeputiesResponse.Medians(
                brl(m.spent()),
                m.votingAttendance(),
                m.loyalty(),
                m.governmentAlignment(),
                m.meetingAttendance(),
                m.submittedProposals()
            );
    }

    /** Mandate of a deputy; a missing mandate stays null. */
    public static DeputiesResponse.Mandate mandate(DeputyQueries.Mandate m) {
        return m == null
            ? null
            : new DeputiesResponse.Mandate(
                m.term(),
                m.party(),
                m.stateCode(),
                m.situation(),
                m.condition(),
                m.start(),
                m.end()
            );
    }

    /** Deputy profile with metrics and the comparison with the chamber and party medians. */
    public static DeputiesResponse.Profile profile(DeputyQueries.ComparedProfile c) {
        DeputyQueries.Profile p = c.profile();
        return new DeputiesResponse.Profile(
            p.id(),
            p.name(),
            p.civilName(),
            p.sex(),
            p.birth(),
            p.death(),
            new DeputiesResponse.Birthplace(
                p.birthState(),
                p.birthCity()
            ),
            p.email(),
            p.website(),
            p.socialNetworks(),
            photoUrl(p.id()),
            p.initialTerm(),
            p.finalTerm(),
            mandate(p.currentMandate()),
            p.term(),
            metrics(p.metrics()),
            new DeputiesResponse.Comparison(
                medians(c.chamberMedians()),
                medians(c.partyMedians())
            ),
            p.fronts(),
            p.currentCommittees(),
            p.rapporteurships()
        );
    }

    /** Vote of a deputy, with the party and government guidance and the voting outcome. */
    public static DeputiesResponse.Vote vote(DeputyQueries.Vote v) {
        /** A divergence only counts when the party guided "Sim" or "Não" and the deputy voted otherwise. */
        boolean diverged = ("Sim".equals(v.partyGuidanceVote()) || "Não".equals(v.partyGuidanceVote()))
                && !v.partyGuidanceVote().equals(v.vote());
        return new DeputiesResponse.Vote(
            v.votingEventId(),
            v.date(),
            v.body(),
            v.description(),
            Conversions.proposal(v.proposal()),
            v.vote(),
            v.partyGuidanceVote(),
            v.governmentGuidance(),
            diverged,
            v.approved(),
            Conversions.result(
                v.approved(),
                v.description()
            )
        );
    }

    /** Authorship of a proposal by the deputy. */
    public static DeputiesResponse.Authorship authorship(DeputyQueries.Authorship a) {
        return new DeputiesResponse.Authorship(
            a.proposalId(),
            a.title(),
            a.synopsis(),
            a.submission(),
            a.situation(),
            a.proponent(),
            a.signatureOrder()
        );
    }

    /** Activity of the deputy in a term: roles in legislative bodies, front memberships and rapporteurships. */
    public static DeputiesResponse.Activity activity(DeputyQueries.Activity a, int term) {
        LocalDate today = LocalDate.now();
        /** A body role is current when it has no end or ends today or later. */
        return new DeputiesResponse.Activity(
            term,
            a.bodies()
                .stream()
                .map(
                    o -> new DeputiesResponse.BodyRole(
                        new Common.LegislativeBodyRef(
                            o.bodyId(),
                            o.acronym(),
                            o.name()
                        ),
                        o.role(),
                        o.start(),
                        o.end(),
                        o.end() == null || !o.end().isBefore(today)
                    )
                )
                .toList(),
            a.fronts()
                .stream()
                .map(
                    f -> new DeputiesResponse.FrontMember(
                        new Common.ParliamentaryFrontRef(
                            f.frontId(),
                            f.title()
                        ),
                        f.role()
                    )
                )
                .toList(),
            a.rapporteurships()
        );
    }

    /** Deputy with a similar voting record; the agreement becomes a percentage with one decimal place. */
    public static DeputiesResponse.SimilarDeputy similar(AnalysisQueries.Similarity s) {
        return new DeputiesResponse.SimilarDeputy(
            new Common.DeputyRef(
                s.id(),
                s.name(),
                s.party(),
                s.stateCode()
            ),
            Math.round(s.agreement() * 1000) / 10.0,
            s.votingEventsInCommon()
        );
    }

    /** Comparison of deputies: profiles, agreement of each pair and spending by category in the year. */
    public static DeputiesResponse.DeputyComparison comparison(DeputyComparisonDTO c) {
        /** The pair agreement becomes a percentage with one decimal place; a missing agreement stays null. */
        return new DeputiesResponse.DeputyComparison(
            c.term(),
            c.profiles()
                .stream()
                .map(DeputiesMapper::profile)
                .toList(),
            c.pairs()
                .stream()
                .map(
                    p -> new DeputiesResponse.ComparedPair(
                        p.deputyA(),
                        p.deputyB(),
                        p.agreement() == null
                            ? null
                            : Math.round(p.agreement() * 1000) / 10.0,
                        p.votingEventsInCommon()
                    )
                )
                .toList(),
            c.year(),
            c.spending()
                .stream()
                .map(
                    g -> new DeputiesResponse.ComparedSpending(
                        g.chamberId(),
                        g.byCategory()
                            .stream()
                            .map(
                                cat -> new DeputySpendingResponse.Category(
                                    cat.expenseKindId(),
                                    cat.category(),
                                    brl(cat.netTotal()),
                                    cat.entries()
                                )
                            )
                            .toList()
                    )
                )
                .toList()
        );
    }

    /** Lowercase in the root locale; a missing text stays null. */
    static String lowercase(String s) {
        return s == null
            ? null
            : s.toLowerCase(Locale.ROOT);
    }
}
