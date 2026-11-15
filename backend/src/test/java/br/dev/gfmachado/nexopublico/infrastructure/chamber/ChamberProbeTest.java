package br.dev.gfmachado.nexopublico.infrastructure.chamber;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.FileProperties;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class ChamberProbeTest {

    private final ChamberProbe probe = new ChamberProbe(
            new ChamberProperties("http://api.invalid", Duration.ofSeconds(1), Duration.ofSeconds(1)),
            new FileProperties(null, "http://arquivos.invalid", "http://cota.invalid/{ano}", Duration.ofSeconds(1),
                    DataSize.ofGigabytes(1)),
            JsonMapper.builder().build());

    @Test
    void recognizesResponseInApiFormat() {
        assertThat(probe.formatProblem("""
                {"dados":[{"id":57,"uri":"x","dataInicio":"2023-02-01","dataFim":"2027-01-31"}],"links":[]}
                """)).isNull();
    }

    @Test
    void pointsOutWhatChangedInResponse() {
        assertThat(probe.formatProblem("<xml/>")).isEqualTo("Resposta não é JSON");
        assertThat(probe.formatProblem("{\"items\":[]}")).isEqualTo("Resposta sem a lista \"dados\"");
        assertThat(probe.formatProblem("{\"dados\":[{\"codigo\":57,\"inicio\":\"2023-02-01\"}]}"))
                .contains("sem os campos esperados");
    }

    @Test
    void withoutNetworkFailureBecomesResult() {
        var v = probe.runProbe(br.dev.gfmachado.nexopublico.core.model.SourceCheck.Target.ARQUIVOS);
        assertThat(v.ok()).isFalse();
        assertThat(v.detalhe()).startsWith("Sem conexão");
    }
}
