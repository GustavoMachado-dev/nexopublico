package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.AlertsService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.alerts.ListFollowsUsecase;
import br.dev.gfmachado.nexopublico.core.port.account.NewsPort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Following (C2) end to end: follow, list with the recent news on the site, unfollow. There are no alert e-mails.
 */
class AlertsIntegrationTest extends AccountIntegrationTest {

    @Autowired AlertsService alerts;

    @Test
    void followValidatesItemAndDoesNotDuplicate() throws Exception {
        String session = newAccount();
        account("/seguir", item(session, "DEPUTADO", "10001")).andExpect(status().isNoContent());
        account("/seguir", item(session, "DEPUTADO", "10001")).andExpect(status().isNoContent());
        account("/seguir", item(session, "PLENARIO", "")).andExpect(status().isNoContent());
        account("/seguir", item(session, "DEPUTADO", "99999")).andExpect(status().isNotFound());
        account("/seguir", item(session, "PARTIDO", "1")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("tipo"));
        account("/seguir", item(session, "TEMA", "abc")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].campo").value("alvo"));

        account("/seguimentos", Map.of("sessao", session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.frequencia").doesNotExist())
                .andExpect(jsonPath("$.itens.length()").value(2))
                .andExpect(jsonPath("$.itens[?(@.tipo == 'DEPUTADO')].nome").value("João Ação"))
                .andExpect(jsonPath("$.itens[?(@.tipo == 'DEPUTADO')].sexo").value("M"))
                .andExpect(jsonPath("$.itens[?(@.tipo == 'PLENARIO')].nome").value("Votações do Plenário"))
                .andExpect(jsonPath("$.itens[0].novidades").isArray());

        account("/deixar-de-seguir", item(session, "PLENARIO", "")).andExpect(status().isNoContent());
        account("/seguimentos", Map.of("sessao", session)).andExpect(jsonPath("$.itens.length()").value(1));
    }

    @Test
    void followedItemShowsItsRecentNewsMostRecentFirst() throws Exception {
        String email = newEmail();
        String session = newAccount(email);
        account("/seguir", item(session, "DEPUTADO", "10001")).andExpect(status().isNoContent());
        long userId = jdbc.sql("SELECT id FROM conta.usuario WHERE email = :e").param("e", email).query(Long.class).single();

        // The test votes are dated 2024-03-05 (nº 1) to 2024-04-08 (nº 35): the window of 30 days ending on
        // 2024-04-08 holds many of them, and only the 10 most recent show up.
        ListFollowsUsecase.Following following = alerts.follows(userId, LocalDate.of(2024, 4, 8));
        List<NewsPort.NewsItem> news = following.items().getFirst().news();
        List<String> votes = news.stream().map(NewsPort.NewsItem::text).filter(t -> t.startsWith("Votou")).toList();

        assertThat(news).isSortedAccordingTo(Comparator.comparing(NewsPort.NewsItem::date).reversed());
        assertThat(votes).hasSize(10);
        assertThat(votes.getFirst()).contains("Votação nominal de teste nº 35");
        assertThat(votes.getLast()).contains("Votação nominal de teste nº 26");
        assertThat(news).extracting(NewsPort.NewsItem::path).contains("/votacoes/50001-35");
        assertThat(news)
            .filteredOn(n -> n.kind() == NewsPort.NewsKind.VOTE)
            .allSatisfy(n -> {
                assertThat(n.vote()).isNotBlank();
                assertThat(n.body()).isNotBlank();
                assertThat(n.summary()).isNotBlank();
            });

        account("/exportar", Map.of("sessao", session)).andExpect(jsonPath("$.alertas.itens[0].tipo").value("DEPUTADO"));
    }

    // ---------------------------------------------------------------- helpers

    private static Map<String, Object> item(String session, String kind, String target) {
        return Map.of("sessao", session, "tipo", kind, "alvo", target);
    }
}
