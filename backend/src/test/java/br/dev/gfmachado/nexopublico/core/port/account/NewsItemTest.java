package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.VotingOutcome;
import br.dev.gfmachado.nexopublico.core.port.account.NewsPort.NewsItem;
import br.dev.gfmachado.nexopublico.core.port.account.NewsPort.NewsKind;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class NewsItemTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 4);

    private static NewsItem item(NewsKind kind, String title, String summary, String vote, VotingOutcome outcome, String body) {
        return new NewsItem(DAY, kind, title, summary, vote, outcome, body, "/x");
    }

    @Test
    void voteShowsTheProposalOrElseTheDescription() {
        assertThat(item(NewsKind.VOTE, "RPD 8", "Requer...", "Não", VotingOutcome.REJECTED, "CDHMIR").text())
            .isEqualTo("Votou Não: RPD 8, rejeitada (CDHMIR)");
        assertThat(item(NewsKind.VOTE, null, "Votação nominal nº 35", "Sim", null, "PLEN").text())
            .isEqualTo("Votou Sim: Votação nominal nº 35 (PLEN)");
        assertThat(item(NewsKind.VOTE, "PL 1/2026", "x", "Sim", VotingOutcome.TEXT_KEPT, null).text())
            .isEqualTo("Votou Sim: PL 1/2026, texto mantido");
    }

    @Test
    void authorshipAndProposal() {
        assertThat(item(NewsKind.AUTHORSHIP, "PL 5826/2026", "Altera a Lei", null, null, null).text())
            .isEqualTo("Apresentou PL 5826/2026: Altera a Lei");
        assertThat(item(NewsKind.CO_AUTHORSHIP, "PL 2/2026", "Institui", null, null, null).text())
            .isEqualTo("Coassinou PL 2/2026: Institui");
        assertThat(item(NewsKind.PROPOSAL, "PL 3/2026", "Dispõe", null, null, null).text())
            .isEqualTo("PL 3/2026: Dispõe");
    }

    @Test
    void proceedingAndVotingEvent() {
        assertThat(item(NewsKind.PROCEEDING, "Despacho", null, null, null, "CCJC").text())
            .isEqualTo("Despacho (CCJC)");
        assertThat(item(NewsKind.PROCEEDING, "Despacho", "Às comissões", null, null, null).text())
            .isEqualTo("Despacho: Às comissões");
        assertThat(item(NewsKind.VOTING, null, "Aprovado o requerimento", null, VotingOutcome.APPROVED, "PLEN").text())
            .isEqualTo("Votação (PLEN): Aprovado o requerimento");
        assertThat(item(NewsKind.VOTING, "PEC 6/2026", "Aprovada", null, VotingOutcome.APPROVED, "PLEN").text())
            .isEqualTo("Votação (PLEN): PEC 6/2026: Aprovada");
    }
}
