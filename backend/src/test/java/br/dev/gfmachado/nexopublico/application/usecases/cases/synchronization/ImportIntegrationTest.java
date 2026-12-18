package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO.Situation;
import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import br.dev.gfmachado.nexopublico.core.port.DataLoadPort;
import br.dev.gfmachado.nexopublico.core.port.FileImportPort;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.ChamberFilesClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * End-to-end ingestion: the test dataset loaded parliamentary fronts and expenses by downloading from
 * ChamberFileServer (TestDataLoad). Here we check what was written and the data-load control records. No test
 * modifies the data; the failure-path tests delete the data loads they open.
 */
class ImportIntegrationTest extends IntegrationTest {

    @Autowired SynchronizationService synchronization;
    @Autowired LoadFileUsecase files;
    @Autowired ChamberFilesClient chamberFiles;
    @Autowired DataLoadPort loads;
    @Autowired FileImportPort fileImport;

    @Test
    void loadsRecordedWithHashAndCounts() {
        List<Map<String, Object>> loads = jdbc.sql("""
                        SELECT recurso, status, linhas_lidas, linhas_gravadas, hash_conteudo IS NOT NULL AS com_hash
                          FROM controle.carga WHERE fonte = 'ARQUIVO_ANUAL' AND recurso <> 'base_de_teste' ORDER BY id
                        """).query().listOfRows();

        assertThat(loads).extracting(c -> c.get("recurso")).containsExactly("frentes", "frentes_deputados", "despesas");
        assertThat(loads).allSatisfy(c -> {
            assertThat(c.get("status")).isEqualTo("CONCLUIDA");
            assertThat(c.get("com_hash")).isEqualTo(true);
        });
        // The party leadership row (no deputy) is read and ignored.
        assertThat(loads.get(2)).containsEntry("linhas_lidas", 16).containsEntry("linhas_gravadas", 15);
    }

    @Test
    void expensesStoredInCentsWithNormalizedSupplier() {
        Map<String, Object> largest = jdbc.sql("""
                        SELECT d.valor_liquido, f.cnpj_cpf, p.sigla, d.uf
                          FROM core.despesa d
                          JOIN core.fornecedor f ON f.id = d.fornecedor_id
                          JOIN core.partido p    ON p.id = d.partido_id
                         WHERE d.ano = 2024 ORDER BY d.valor_liquido DESC LIMIT 1
                        """).query().singleRow();
        assertThat(largest).containsEntry("valor_liquido", 980_000)
                .containsEntry("cnpj_cpf", "11111111000111")
                .containsEntry("sigla", "PAB")
                .containsEntry("uf", "SP");

        int categories = jdbc.sql("SELECT count(*) FROM leitura.estatistica_categoria WHERE ano = 2024")
                .query(Integer.class).single();
        assertThat(categories).isEqualTo(2);
    }

    @Test
    void frontsWithCoordinatorAndMembers() {
        List<Map<String, Object>> fronts = jdbc.sql("""
                        SELECT f.id_camara, f.legislatura_id, d.id_camara AS coordenador,
                               (SELECT count(*) FROM core.membro_frente m WHERE m.frente_id = f.id) AS membros
                          FROM core.frente f LEFT JOIN core.deputado d ON d.id = f.coordenador_id
                         ORDER BY f.id_camara
                        """).query().listOfRows();

        assertThat(fronts).extracting(f -> f.get("coordenador")).containsExactly(10001, 10003, null);
        assertThat(fronts).extracting(f -> ((Number) f.get("membros")).intValue()).containsExactly(3, 3, 0);
    }

    @Test
    void unchangedFileIsNotReloaded() {
        int before = loadCount();

        assertThat(synchronization.loadExpenses(YEAR).situation()).isEqualTo(Situation.NO_CHANGES);
        assertThat(files.execute(new LoadFileUsecase.Input(ChamberFile.FRONTS, null, false)).situation())
                .isEqualTo(Situation.NO_CHANGES);

        assertThat(loadCount()).isEqualTo(before);
    }

    @Test
    void yearWithoutFileIsUnavailable() {
        int before = loadCount();

        assertThat(synchronization.loadExpenses(2023).situation()).isEqualTo(Situation.UNAVAILABLE);

        assertThat(loadCount()).isEqualTo(before);
    }

    @Test
    void missingFileIsUnavailableWithoutDataLoad() {
        int before = loadCount();

        DataLoadResultDTO result = files.execute(new LoadFileUsecase.Input(ChamberFile.PROPOSALS, 1999, false));

        assertThat(result.situation()).isEqualTo(Situation.UNAVAILABLE);
        assertThat(result.loadId()).isNull();
        assertThat(loadCount()).isEqualTo(before);
    }

    @Test
    void invalidFileIsRejectedAndPreviousDataStays() {
        List<Map<String, Object>> fronts = fronts();
        // The real import, fed a CSV without the script's columns in place of the downloaded file.
        byte[] invalid = "\"id\";\"nome\"\n\"80001\";\"Outra frente\"\n".getBytes(StandardCharsets.UTF_8);
        LoadFileUsecase loadInvalid = new LoadFileUsecase(chamberFiles, loads, (resource, csv, parameters, loadId, previous) ->
                fileImport.importFile(resource, new ByteArrayInputStream(invalid), parameters, loadId, previous));

        DataLoadResultDTO result = loadInvalid.execute(new LoadFileUsecase.Input(ChamberFile.FRONTS, null, true));

        try {
            assertThat(result.situation()).isEqualTo(Situation.REJECTED);
            assertThat(dataLoad(result.loadId()))
                    .containsEntry("status", "RECUSADA")
                    .containsEntry("motivo", "FORMATO");
            assertThat((String) dataLoad(result.loadId()).get("erro")).contains("Colunas ausentes no arquivo");
            assertThat(fronts()).isEqualTo(fronts);
        } finally {
            deleteDataLoad(result.loadId());
        }
    }

    @Test
    void importFailureMarksDataLoadFailedWithRootCause() {
        int lastId = lastLoadId();
        LoadFileUsecase loadFailing = new LoadFileUsecase(chamberFiles, loads, (resource, csv, parameters, loadId, previous) -> {
            throw new IllegalStateException("importação interrompida", new SQLException("conexão perdida"));
        });

        try {
            assertThatThrownBy(() -> loadFailing.execute(new LoadFileUsecase.Input(ChamberFile.FRONTS, null, true)))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("importação interrompida");

            // One data load opened (the identity may skip ids deleted by other tests).
            assertThat(jdbc.sql("SELECT count(*) FROM controle.carga WHERE id > :id").param("id", lastId).query(Integer.class).single())
                    .isEqualTo(1);
            Map<String, Object> failed = dataLoad(lastLoadId());
            assertThat(failed).containsEntry("status", "FALHOU").containsEntry("motivo", null);
            assertThat((String) failed.get("erro"))
                    .contains("importação interrompida")
                    .contains("causa: java.sql.SQLException: conexão perdida");
        } finally {
            jdbc.sql("DELETE FROM controle.carga WHERE id > :id").param("id", lastId).update();
        }
    }

    /** Fronts as stored, to compare before and after a load that must not write. */
    private List<Map<String, Object>> fronts() {
        return jdbc.sql("SELECT id_camara, titulo, coordenador_id FROM core.frente ORDER BY id_camara").query().listOfRows();
    }

    private Map<String, Object> dataLoad(int id) {
        return jdbc.sql("SELECT status, motivo, erro FROM controle.carga WHERE id = :id").param("id", id).query().singleRow();
    }

    private void deleteDataLoad(Integer id) {
        if (id != null) jdbc.sql("DELETE FROM controle.carga WHERE id = :id").param("id", id).update();
    }

    private int lastLoadId() {
        return jdbc.sql("SELECT coalesce(max(id), 0) FROM controle.carga").query(Integer.class).single();
    }

    private int loadCount() {
        return jdbc.sql("SELECT count(*) FROM controle.carga").query(Integer.class).single();
    }
}
