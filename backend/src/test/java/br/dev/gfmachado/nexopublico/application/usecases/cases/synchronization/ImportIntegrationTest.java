package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO.Situation;
import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end ingestion: the test dataset loaded parliamentary fronts and expenses by downloading from
 * ChamberFileServer (TestDataLoad). Here we check what was written and the data-load control records. No test
 * modifies the data.
 */
class ImportIntegrationTest extends IntegrationTest {

    @Autowired SynchronizationService synchronization;
    @Autowired LoadFileUsecase files;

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

        assertThat(synchronization.loadExpenses(YEAR).situation()).isEqualTo(Situation.SEM_MUDANCAS);
        assertThat(files.execute(new LoadFileUsecase.Input(ChamberFile.FRENTES, null, false)).situation())
                .isEqualTo(Situation.SEM_MUDANCAS);

        assertThat(loadCount()).isEqualTo(before);
    }

    @Test
    void yearWithoutFileIsUnavailable() {
        int before = loadCount();

        assertThat(synchronization.loadExpenses(2023).situation()).isEqualTo(Situation.INDISPONIVEL);

        assertThat(loadCount()).isEqualTo(before);
    }

    private int loadCount() {
        return jdbc.sql("SELECT count(*) FROM controle.carga").query(Integer.class).single();
    }
}
