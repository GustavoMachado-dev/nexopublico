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

    private DeputiesMapper() {}

    public static DeputyQueries.Filter filter(QueriesRequest.Deputies r, int defaultTerm) {
        DeputyQueries.SortOrder order = switch (r.sortBy() == null ? "nome" : r.sortBy()) {
            case "gasto" -> DeputyQueries.SortOrder.SPENDING;
            case "presenca" -> DeputyQueries.SortOrder.ATTENDANCE;
            case "fidelidade" -> DeputyQueries.SortOrder.PARTY_LOYALTY;
            case "alinhamentoGoverno" -> DeputyQueries.SortOrder.GOVERNMENT_ALIGNMENT;
            case "proposicoes" -> DeputyQueries.SortOrder.PROPOSALS;
            default -> DeputyQueries.SortOrder.NAME;
        };
        boolean descending = r.order() == null ? order != DeputyQueries.SortOrder.NAME : r.order().equals("desc");
        return new DeputyQueries.Filter(r.term() != null ? r.term() : defaultTerm, r.name(),
                r.party(), r.stateCode(), r.sex(), r.inOffice(), order, descending, Pagination.page(r.page()),
                Pagination.items(r.items()));
    }

    public static DeputiesResponse.Metrics metrics(DeputyQueries.Metrics m) {
        return new DeputiesResponse.Metrics(brl(m.spent()), m.entries(),
                indicator(m.recordedVotes(), m.votingEventsInOffice()),
                indicator(m.loyalToParty(), m.withPartyGuidance()),
                indicator(m.governmentAligned(), m.withGovernmentGuidance()),
                indicator(m.meetingAttendances(), m.meetingsAsMember()),
                m.submittedProposals(), m.enactedProposals());
    }

    public static DeputiesResponse.Listing listing(DeputyQueries.Listing l) {
        return new DeputiesResponse.Listing(l.id(), l.name(), l.party(), l.stateCode(), l.situation(), photoUrl(l.id()),
                metrics(l.metrics()), l.monthlySpending() == null ? null : new DeputiesResponse.MonthlySpending(
                        l.monthlySpending().year(), l.monthlySpending().cents().stream().map(Conversions::brl).toList()));
    }

    public static DeputiesResponse.Distribution distribution(DeputyQueries.Distribution d) {
        return new DeputiesResponse.Distribution(d.term(), d.spent().stream().map(Conversions::brl).toList(),
                d.votingAttendance(), d.loyalty(), d.governmentAlignment(), d.meetingAttendance(),
                d.submittedProposals());
    }

    static DeputiesResponse.Medians medians(DeputyQueries.Medians m) {
        return m == null ? null : new DeputiesResponse.Medians(brl(m.spent()), m.votingAttendance(),
                m.loyalty(), m.governmentAlignment(), m.meetingAttendance(), m.submittedProposals());
    }

    public static DeputiesResponse.Mandate mandate(DeputyQueries.Mandate m) {
        return m == null ? null : new DeputiesResponse.Mandate(m.term(), m.party(), m.stateCode(), m.situation(),
                m.condition(), m.start(), m.end());
    }

    public static DeputiesResponse.Profile profile(DeputyQueries.ComparedProfile c) {
        DeputyQueries.Profile p = c.profile();
        return new DeputiesResponse.Profile(p.id(), p.name(), p.civilName(), p.sex(), p.birth(),
                p.death(), new DeputiesResponse.Birthplace(p.birthState(), p.birthCity()),
                p.email(), p.website(), p.socialNetworks(), photoUrl(p.id()), p.initialTerm(),
                p.finalTerm(), mandate(p.currentMandate()), p.term(), metrics(p.metrics()),
                new DeputiesResponse.Comparison(medians(c.chamberMedians()), medians(c.partyMedians())),
                p.fronts(), p.currentCommittees(), p.rapporteurships());
    }

    public static DeputiesResponse.Vote vote(DeputyQueries.Vote v) {
        boolean diverged = ("Sim".equals(v.partyGuidanceVote()) || "Não".equals(v.partyGuidanceVote()))
                && !v.partyGuidanceVote().equals(v.vote());
        return new DeputiesResponse.Vote(v.votingEventId(), v.date(), v.body(), v.description(),
                Conversions.proposal(v.proposal()), v.vote(), v.partyGuidanceVote(), v.governmentGuidance(),
                diverged, v.approved(), Conversions.result(v.approved(), v.description()));
    }

    public static DeputiesResponse.Authorship authorship(DeputyQueries.Authorship a) {
        return new DeputiesResponse.Authorship(a.proposalId(), a.title(), a.synopsis(), a.submission(), a.situation(),
                a.proponent(), a.signatureOrder());
    }

    public static DeputiesResponse.Activity activity(DeputyQueries.Activity a, int term) {
        LocalDate today = LocalDate.now();
        return new DeputiesResponse.Activity(term,
                a.bodies().stream().map(o -> new DeputiesResponse.BodyRole(
                        new Common.LegislativeBodyRef(o.bodyId(), o.acronym(), o.name()), o.role(), o.start(), o.end(),
                        o.end() == null || !o.end().isBefore(today))).toList(),
                a.fronts().stream().map(f -> new DeputiesResponse.FrontMember(
                        new Common.ParliamentaryFrontRef(f.frontId(), f.title()), f.role())).toList(),
                a.rapporteurships());
    }

    public static DeputiesResponse.SimilarDeputy similar(AnalysisQueries.Similarity s) {
        return new DeputiesResponse.SimilarDeputy(new Common.DeputyRef(s.id(), s.name(), s.party(), s.stateCode()),
                Math.round(s.agreement() * 1000) / 10.0, s.votingEventsInCommon());
    }

    public static DeputiesResponse.DeputyComparison comparison(DeputyComparisonDTO c) {
        return new DeputiesResponse.DeputyComparison(c.term(),
                c.profiles().stream().map(DeputiesMapper::profile).toList(),
                c.pairs().stream().map(p -> new DeputiesResponse.ComparedPair(p.deputyA(), p.deputyB(),
                        p.agreement() == null ? null : Math.round(p.agreement() * 1000) / 10.0,
                        p.votingEventsInCommon())).toList(),
                c.year(),
                c.spending().stream().map(g -> new DeputiesResponse.ComparedSpending(g.chamberId(),
                        g.byCategory().stream().map(cat -> new DeputySpendingResponse.Category(
                                cat.expenseKindId(), cat.category(), brl(cat.netTotal()), cat.entries())).toList()))
                        .toList());
    }

    static String lowercase(String s) {
        return s == null ? null : s.toLowerCase(Locale.ROOT);
    }
}
