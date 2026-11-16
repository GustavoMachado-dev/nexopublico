package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.Follow;

import java.time.LocalDate;
import java.util.List;

/** News in the database after the marks of a followed item (docs/spec-contas-ia-infra.md, 4.3). */
public interface NewsPort {

    /**
     * A new fact, already rendered as text.
     *
     * @param path Site page with the fact (e.g. "/votacoes/2355879-47").
     */
    record NewsItem(LocalDate date, String text, String path) {}

    /**
     * News for the item and the marks that cover them. Only facts dated from {@code since} onwards: a data load of
     * old years creates new rows, but that is not news for followers.
     */
    record Result(List<NewsItem> news, int votingMark, int proposalMark, int proceedingMark) {}

    Result find(Follow followEntry, LocalDate since, int limit);
}
