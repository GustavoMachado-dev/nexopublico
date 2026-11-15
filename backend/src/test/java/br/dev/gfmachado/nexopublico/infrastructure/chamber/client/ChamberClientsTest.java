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
 * Chama a API real da Câmara (precisa de internet).
 * Sobe só os beans da Câmara + Jackson do Boot, sem banco. Fora do mvnw test padrão (tag "camara", ver pom.xml).
 */
@Tag("camara")
@SpringBootTest(classes = ChamberClientsTest.Context.class)
class ChamberClientsTest {

    @Configuration
    @ImportAutoConfiguration(JacksonAutoConfiguration.class)
    @Import({ChamberConfig.class, ChamberHttpClient.class})
    @ComponentScan(basePackageClasses = ParliamentaryFrontsClient.class)
    static class Context {}

    @Autowired ParliamentaryFrontsClient      frentes;
    @Autowired DeputiesClient    deputados;
    @Autowired LegislativeEventsClient      eventos;
    @Autowired LegislativeTermsClient legislaturas;

    @Test
    void frentesListarBuscarEMembros() {
        var lista = frentes.listar(new FrentesRaw.Listar.ClientRequestRaw(List.of(57), 1, 5));
        assertThat(lista.dados()).hasSize(5);
        assertThat(lista.temProximaPagina()).isTrue();

        Long id = lista.dados().getFirst().id();
        var detalhe = frentes.buscarPorId(new FrentesRaw.BuscarPorId.ClientRequestRaw(id));
        assertThat(detalhe.dados().id()).isEqualTo(id);
        assertThat(detalhe.dados().titulo()).isNotBlank();

        var membros = frentes.membros(new FrentesRaw.Membros.ClientRequestRaw(id));
        assertThat(membros.dados()).isNotEmpty();

        Long deputado = membros.dados().getFirst().id();
        var frentesDoDeputado = deputados.frentes(new DeputadosRaw.Frentes.ClientRequestRaw(deputado));
        assertThat(frentesDoDeputado.dados()).extracting(FrentesRaw.Listar.ServerResponseRaw.FrenteRaw::id).contains(id);
    }

    @Test
    void endpointsSemParametros() {
        assertThat(deputados.codSituacao().dados()).isNotEmpty();
        assertThat(eventos.tiposEvento().dados()).isNotEmpty();
    }

    @Test
    void datasDesserializadas() {
        var legislatura = legislaturas.buscarPorId(new LegislaturasRaw.BuscarPorId.ClientRequestRaw(57));
        assertThat(legislatura.dados().dataInicio()).hasToString("2023-02-01");
    }

    @Test
    void idInexistenteLancaNotFound() {
        assertThatThrownBy(() -> frentes.buscarPorId(new FrentesRaw.BuscarPorId.ClientRequestRaw(999_999_999L)))
                .isInstanceOf(HttpClientErrorException.NotFound.class);
    }
}
