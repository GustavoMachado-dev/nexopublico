package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.ChamberFile;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FileImportAdapterTest {

    @Test
    void requiredColumnsComeFromScript() {
        assertThat(FileImportAdapter.requiredColumns("votacoes_votos"))
        .containsExactly(
            "dataHoraVoto",
            "deputado_id",
            "deputado_siglaPartido",
            "deputado_uriPartido",
            "idVotacao",
            "voto"
        );

        // Without quotes, Postgres reads the name in lowercase: s.titulo requires "titulo".
        assertThat(FileImportAdapter.requiredColumns("frentes"))
        .contains("titulo", "dataCriacao", "idLegislatura");
    }

    @Test
    void everyFileHasScriptWithRequiredColumns() {
        for (ChamberFile a : ChamberFile.values()) {
            assertThat(FileImportAdapter.requiredColumns(a.resource()))
                    .as(a.resource())
            .isNotEmpty();
        }
    }
}
