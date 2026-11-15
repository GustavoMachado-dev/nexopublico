package br.dev.gfmachado.nexopublico.infrastructure.camara;

import br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo.FileProperties;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class ChamberProbeTest {

    private final ChamberProbe sonda = new ChamberProbe(
            new ChamberProperties("http://api.invalid", Duration.ofSeconds(1), Duration.ofSeconds(1)),
            new FileProperties(null, "http://arquivos.invalid", "http://cota.invalid/{ano}", Duration.ofSeconds(1),
                    DataSize.ofGigabytes(1)),
            JsonMapper.builder().build());

    @Test
    void reconheceORespostaNoFormatoDaApi() {
        assertThat(sonda.problemaNoFormato("""
                {"dados":[{"id":57,"uri":"x","dataInicio":"2023-02-01","dataFim":"2027-01-31"}],"links":[]}
                """)).isNull();
    }

    @Test
    void apontaOQueMudouNaResposta() {
        assertThat(sonda.problemaNoFormato("<xml/>")).isEqualTo("Resposta não é JSON");
        assertThat(sonda.problemaNoFormato("{\"items\":[]}")).isEqualTo("Resposta sem a lista \"dados\"");
        assertThat(sonda.problemaNoFormato("{\"dados\":[{\"codigo\":57,\"inicio\":\"2023-02-01\"}]}"))
                .contains("sem os campos esperados");
    }

    @Test
    void semRedeAFalhaViraResultado() {
        var v = sonda.sondar(br.dev.gfmachado.nexopublico.core.model.SourceCheck.Target.ARQUIVOS);
        assertThat(v.ok()).isFalse();
        assertThat(v.detalhe()).startsWith("Sem conexão");
    }
}
