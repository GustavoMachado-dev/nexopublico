package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberConfig;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.DeputadosRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.FrentesRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.LegislaturasRaw;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.HttpClientErrorException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Calls the Chamber's real API (needs internet access).
 * Starts only the Chamber beans + Boot's Jackson, with no database. Excluded from the default mvnw test run
 * (tag "camara", see pom.xml).
 */
@Tag("camara")
@SpringBootTest(classes = ChamberClientsTest.Context.class)
class ChamberClientsTest {

    @Configuration
    @ImportAutoConfiguration(JacksonAutoConfiguration.class)
    @Import({ChamberConfig.class, ChamberHttpClient.class})
    @ComponentScan(basePackageClasses = ParliamentaryFrontsClient.class)
    static class Context {}

    @Autowired ParliamentaryFrontsClient      fronts;
    @Autowired DeputiesClient    deputies;
    @Autowired LegislativeEventsClient      events;
    @Autowired LegislativeTermsClient terms;

    @Test
    void frontsListFindAndMembers() {
        var items = fronts.list(new FrentesRaw.Listar.ClientRequestRaw(List.of(57), 1, 5));
        assertThat(items.dados()).hasSize(5);
        assertThat(items.temProximaPagina()).isTrue();

        Long id = items.dados().getFirst().id();
        var detail = fronts.findById(new FrentesRaw.BuscarPorId.ClientRequestRaw(id));
        assertThat(detail.dados().id()).isEqualTo(id);
        assertThat(detail.dados().titulo()).isNotBlank();

        var members = fronts.members(new FrentesRaw.Membros.ClientRequestRaw(id));
        assertThat(members.dados()).isNotEmpty();

        Long deputy = members.dados().getFirst().id();
        var deputyFronts = deputies.fronts(new DeputadosRaw.Frentes.ClientRequestRaw(deputy));
        assertThat(deputyFronts.dados()).extracting(FrentesRaw.Listar.ServerResponseRaw.FrenteRaw::id).contains(id);
    }

    @Test
    void endpointsWithoutParameters() {
        assertThat(deputies.situationCode().dados()).isNotEmpty();
        assertThat(events.eventKinds().dados()).isNotEmpty();
    }

    @Test
    void deserializedDates() {
        var term = terms.findById(new LegislaturasRaw.BuscarPorId.ClientRequestRaw(57));
        assertThat(term.dados().dataInicio()).hasToString("2023-02-01");
    }

    @Test
    void missingIdThrowsNotFound() {
        assertThatThrownBy(() -> fronts.findById(new FrentesRaw.BuscarPorId.ClientRequestRaw(999_999_999L)))
                .isInstanceOf(HttpClientErrorException.NotFound.class);
    }
}
