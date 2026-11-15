package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.model.SourceCheck.Target;
import br.dev.gfmachado.nexopublico.core.port.SourceCheckPort;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.OffsetDateTime;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** O aviso de situação da fonte, montado a partir das verificações registradas e das cargas da base de teste. */
class SourceStatusIntegrationTest extends IntegrationTest {

    @Autowired SourceCheckPort verifications;

    @AfterEach
    void clear() {
        jdbc.sql("DELETE FROM controle.verificacao_fonte").update();
    }

    @Test
    void withoutChecksStatusIsUnknownButDataHasDate() throws Exception {
        mvc.perform(get("/api/sobre/fonte"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "public, max-age=60"))
                .andExpect(jsonPath("$.api.estado").value("SEM_DADOS"))
                .andExpect(jsonPath("$.dadosAtualizadosEm").value(notNullValue()))
                .andExpect(jsonPath("$.recusas").isEmpty());
    }

    @Test
    void apiDownAndFilesUpWithPublicationDate() throws Exception {
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime published = now.minusHours(9).withNano(0);
        verifications.register(new SourceCheck(Target.API, now.minusMinutes(20), true, 200, 150, null, null));
        for (int i = 3; i >= 1; i--) {
            verifications.register(new SourceCheck(Target.API, now.minusMinutes(5L * i - 5), false, 503, 80, null, "HTTP 503"));
        }
        verifications.register(new SourceCheck(Target.ARQUIVOS, now, true, 200, 120, published, null));

        mvc.perform(get("/api/sobre/fonte"))
                .andExpect(jsonPath("$.api.estado").value("FORA"))
                .andExpect(jsonPath("$.api.detalhe").value("HTTP 503"))
                .andExpect(jsonPath("$.api.respondeuEm").value(notNullValue()))
                .andExpect(jsonPath("$.arquivos.estado").value("ONLINE"))
                .andExpect(jsonPath("$.arquivos.publicadoEm").value(notNullValue()));
    }
}
