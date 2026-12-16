package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.CodedEnum;
import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.model.VotingOutcome;
import com.fasterxml.jackson.annotation.JsonValue;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/** News in the database after the marks of a followed item (docs/spec-contas-ia-infra.md, 4.3). */
public interface NewsPort {

    /** What happened: the site shows each kind with its own label and fields. */
    enum NewsKind implements CodedEnum {
        VOTE("VOTO"), AUTHORSHIP("AUTORIA"), CO_AUTHORSHIP("COAUTORIA"), PROPOSAL("PROPOSICAO"), PROCEEDING("TRAMITACAO"), VOTING("VOTACAO");

        private final String code;

        NewsKind(String code) { this.code = code; }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue @Override public String code() { return code; }
        @Override public String toString() { return code; }
        public static NewsKind fromCode(String code) { return CodedEnum.fromCode(NewsKind.class, code); }
    }

    /**
     * A new fact, in parts, so that the site can lay it out; {@link #text()} renders it as one sentence.
     *
     * @param title   Proposal ("PL 5826/2026"; without "/0" when the Chamber has no year) or, for a proceeding, its
     *                kind ("Despacho"); null when there is none (a voting event of the followed proposal itself).
     * @param summary Proposal summary (ementa), the voting event's description or the proceeding's dispatch, in full.
     * @param vote    The deputy's vote ("Sim", "Não"...); only for {@link NewsKind#VOTE}.
     * @param outcome Outcome of the voting event; null when unknown or not a vote.
     * @param body    Acronym of the body ("PLEN", "CCJC"); null when not applicable.
     * @param path    Site page with the fact (e.g. "/votacoes/2355879-47").
     */
    record NewsItem(
        LocalDate date,
        NewsKind kind,
        String title,
        String summary,
        String vote,
        VotingOutcome outcome,
        String body,
        String path
    ) {

        /** The fact as one sentence: "Votou Não: PL 1/2026, rejeitada (CCJC)", "Apresentou PL 2/2026: ementa". */
        public String text() {
            return switch (kind) {
                case VOTE -> "Votou " + vote + ": " + (title != null ? title : summary) + outcomeText() + where();
                case AUTHORSHIP -> "Apresentou " + title + ": " + summary;
                case CO_AUTHORSHIP -> "Coassinou " + title + ": " + summary;
                case PROPOSAL -> title + ": " + summary;
                case PROCEEDING -> title + where() + (summary == null ? "" : ": " + summary);
                case VOTING -> "Votação" + where() + ": " + (title == null ? "" : title + ": ") + summary;
            };
        }

        private String outcomeText() {
            return outcome == null ? "" : ", " + outcome.code().toLowerCase(Locale.ROOT).replace('_', ' ');
        }

        private String where() {
            return body == null ? "" : " (" + body + ")";
        }
    }

    /**
     * News for the item and the marks that cover them. Only facts dated from {@code since} onwards: a data load of
     * old years creates new rows, but that is not news for followers.
     */
    record Result(List<NewsItem> news, int votingMark, int proposalMark, int proceedingMark) {}

    Result find(Follow followEntry, LocalDate since, int limit);
}
