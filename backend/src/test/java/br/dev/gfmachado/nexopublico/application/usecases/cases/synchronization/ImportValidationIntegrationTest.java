package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;
import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException.Reason;
import br.dev.gfmachado.nexopublico.core.port.FileImportPort;
import br.dev.gfmachado.nexopublico.core.rule.DataLoadValidation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A validação recusa arquivos fora do formato antes de qualquer gravação valer. Chama a importação direto,
 * com CSVs montados aqui: nenhuma carga é registrada e a base compartilhada termina como começou.
 */
class ImportValidationIntegrationTest extends IntegrationTest {

    private static final String HEADER = "\"id\";\"uri\";\"titulo\";\"dataCriacao\";\"idLegislatura\";\"telefone\";\"email\";"
            + "\"keywords\";\"idSituacao\";\"situacao\";\"urlWebsite\";\"urlDocumento\";\"coordenador_id\"";

    @Autowired FileImportPort fileImport;

    @Test
    void fileMissingScriptColumnIsRejectedForFormat() {
        String csv = HEADER.replace("\"titulo\";", "\"nome\";") + "\n" + line("80001", "Qualquer");

        assertThatThrownBy(() -> importFile(csv, Optional.empty()))
                .isInstanceOf(DataLoadRejectedException.class)
                .hasMessageContaining("Colunas ausentes no arquivo: titulo")
                .extracting(e -> ((DataLoadRejectedException) e).motivo()).isEqualTo(Reason.FORMATO);
    }

    @Test
    void valuesDroppedByConversionRejectAndRollBackWrites() {
        String original = frontTitle(80001);
        // A Câmara passa a prefixar os ids ("F80002"): o script descarta essas linhas em silêncio.
        // Só a 80001 continua válida e é atualizada dentro da transação, que precisa ser desfeita.
        StringBuilder csv = new StringBuilder(HEADER).append('\n').append(line("80001", "Título alterado"));
        for (int i = 0; i < 150; i++) csv.append(line("F" + (90000 + i), "Frente " + i));
        Optional<DataLoadValidation.Previous> previous = Optional.of(new DataLoadValidation.Previous(151, 151, true, null));

        assertThatThrownBy(() -> importFile(csv.toString(), previous))
                .isInstanceOf(DataLoadRejectedException.class)
                .hasMessageContaining("Só 0.7% das linhas foram gravadas (1 de 151)")
                .extracting(e -> ((DataLoadRejectedException) e).motivo()).isEqualTo(Reason.SANIDADE);
        assertThat(frontTitle(80001)).isEqualTo(original);
    }

    private void importFile(String csv, Optional<DataLoadValidation.Previous> previous) {
        int carga = jdbc.sql("SELECT min(id) FROM controle.carga WHERE recurso = 'frentes'").query(Integer.class).single();
        fileImport.importFile("frentes", new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), Map.of(), carga, previous);
    }

    private String frontTitle(int idCamara) {
        return jdbc.sql("SELECT titulo FROM core.frente WHERE id_camara = :id").param("id", idCamara).query(String.class).single();
    }

    private static String line(String id, String titulo) {
        return "\"" + id + "\";\"\";\"" + titulo + "\";\"2023-03-15\";\"57\";\"\";\"\";\"\";\"\";\"Ativa\";\"\";\"\";\"0\"\n";
    }
}
