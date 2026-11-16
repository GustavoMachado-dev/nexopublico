package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.EmailCapture;
import br.dev.gfmachado.nexopublico.application.service.AlertsService;
import br.dev.gfmachado.nexopublico.core.port.account.EmailSendingPort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.net.URI;
import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * E-mail alerts (C2) end to end: follow, build and send, advance the marks, unsubscribe. The test dataset does not
 * change: the "news" is produced by rewinding the followed item's marks to before the latest voting events.
 */
class AlertsIntegrationTest extends AccountIntegrationTest {

    /** A Thursday: the daily frequency sends, the weekly one does not. */
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 22);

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
                .andExpect(jsonPath("$.frequencia").value("DIARIA"))
                .andExpect(jsonPath("$.itens.length()").value(2))
                .andExpect(jsonPath("$.itens[?(@.tipo == 'DEPUTADO')].nome").value("João Ação"))
                .andExpect(jsonPath("$.itens[?(@.tipo == 'PLENARIO')].nome").value("Votações do Plenário"));

        account("/deixar-de-seguir", item(session, "PLENARIO", "")).andExpect(status().isNoContent());
        account("/seguimentos", Map.of("sessao", session)).andExpect(jsonPath("$.itens.length()").value(1));
    }

    @Test
    void newsBecomesOneEmailAndMarksAdvance() throws Exception {
        String email = newEmail();
        String session = newAccount(email);
        account("/seguir", item(session, "DEPUTADO", "10001")).andExpect(status().isNoContent());
        // Followed since 2024-04-01, notified up to the 33rd voting event: the 34th and 35th are news.
        rewindMarks(email, "50001-33");

        int before = EmailCapture.ENVIADOS.size();
        alerts.send(TODAY);
        EmailSendingPort.Email alert = EmailCapture.lastFor(email).orElseThrow();
        assertThat(alert.subject()).isEqualTo("NexoPúblico: 2 novidades no que você segue (22/10/2026)");
        assertThat(alert.text()).contains("João Ação (deputado)", "Votou Sim: Votação nominal de teste nº 34",
                "/votacoes/50001-35", "/descadastro?u=");
        assertThat(alert.unsubscription()).isNotNull();

        // On the same day, nothing more; on the next day, with no news, nothing is sent.
        alerts.send(TODAY);
        alerts.send(TODAY.plusDays(1));
        assertThat(EmailCapture.ENVIADOS.stream().filter(e -> e.to().equals(email) && e.subject().contains("novidade")).count()).isEqualTo(1);
        assertThat(EmailCapture.ENVIADOS.size()).isGreaterThan(before);
        int mark = jdbc.sql("SELECT s.marca_votacao FROM conta.seguimento s JOIN conta.usuario u ON u.id = s.usuario_id WHERE u.email = :e")
                .param("e", email).query(Integer.class).single();
        int last = jdbc.sql("SELECT id FROM core.votacao WHERE id_camara = '50001-35'").query(Integer.class).single();
        assertThat(mark).isEqualTo(last);
    }

    @Test
    void weeklyOnlyOnMondayAndNoneNever() throws Exception {
        String email = newEmail();
        String session = newAccount(email);
        account("/seguir", item(session, "PLENARIO", "")).andExpect(status().isNoContent());
        rewindMarks(email, "50001-34");
        account("/frequencia", Map.of("sessao", session, "frequencia", "SEMANAL")).andExpect(status().isNoContent());

        alerts.send(TODAY);
        assertThat(EmailCapture.lastFor(email).orElseThrow().subject()).as("quinta-feira: só o código do cadastro")
                .doesNotContain("novidade");
        alerts.send(LocalDate.of(2026, 10, 26));
        assertThat(EmailCapture.lastFor(email).orElseThrow().subject()).contains("1 novidade");

        account("/frequencia", Map.of("sessao", session, "frequencia", "QUINZENAL")).andExpect(status().isBadRequest());
    }

    @Test
    void unsubscribeLinkTurnsOffAlerts() throws Exception {
        String email = newEmail();
        String session = newAccount(email);
        account("/seguir", item(session, "PLENARIO", "")).andExpect(status().isNoContent());
        rewindMarks(email, "50001-34");
        alerts.send(TODAY);

        Map<String, String> link = parameters(EmailCapture.lastFor(email).orElseThrow().unsubscription());
        account("/descadastro", Map.of("usuario", Long.parseLong(link.get("u")) + 1, "token", link.get("t"))).andExpect(status().isBadRequest());
        account("/descadastro", Map.of("usuario", link.get("u"), "token", link.get("t"))).andExpect(status().isNoContent());
        account("/seguimentos", Map.of("sessao", session)).andExpect(jsonPath("$.frequencia").value("NENHUMA"))
                .andExpect(jsonPath("$.itens.length()").value(1));
        account("/exportar", Map.of("sessao", session)).andExpect(jsonPath("$.alertas.itens[0].tipo").value("PLENARIO"));
    }

    // ---------------------------------------------------------------- helpers

    private void rewindMarks(String email, String votingEvent) {
        jdbc.sql("""
                        UPDATE conta.seguimento SET criado_em = timestamptz '2024-04-01 12:00-03',
                               marca_votacao = (SELECT id FROM core.votacao WHERE id_camara = :v)
                         WHERE usuario_id = (SELECT id FROM conta.usuario WHERE email = :e)
                        """)
                .param("v", votingEvent).param("e", email).update();
    }

    private static Map<String, Object> item(String session, String kind, String target) {
        return Map.of("sessao", session, "tipo", kind, "alvo", target);
    }

    private static Map<String, String> parameters(String url) {
        return java.util.Arrays.stream(URI.create(url).getQuery().split("&"))
                .map(p -> p.split("=", 2)).collect(Collectors.toMap(p -> p[0], p -> p[1]));
    }
}
