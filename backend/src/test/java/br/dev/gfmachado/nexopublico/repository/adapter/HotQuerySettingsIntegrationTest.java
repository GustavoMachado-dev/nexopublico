package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the hot queries depend on (V18 and the connection options; docs/relatorios/22): a later migration or a change in
 * the datasource properties must not undo them unnoticed. The test dataset is too small for the planner to pick the
 * same plans as with real data, so the test checks the settings, not the plans.
 */
class HotQuerySettingsIntegrationTest extends IntegrationTest {

    @Test
    void connectionsPlanEveryExecutionWithItsParameters() {
        assertThat(jdbc.sql("SHOW plan_cache_mode").query(String.class).single()).isEqualTo("force_custom_plan");
    }

    @Test
    void proposalIndexesForTheDetailAndTheHomeListExist() {
        List<String> indexes = jdbc.sql("SELECT indexdef FROM pg_indexes WHERE schemaname = 'core' AND tablename = 'proposicao'")
                .query(String.class).list();
        assertThat(indexes)
                .anyMatch(d -> d.contains("(proposicao_principal_id)") && d.contains("WHERE (proposicao_principal_id IS NOT NULL)"))
                .anyMatch(d -> d.contains("(ultima_tramitacao_em DESC NULLS LAST, id DESC)"));
    }

    @Test
    void loadTablesAreVacuumedSooner() {
        List<String> options = jdbc.sql("SELECT array_to_string(reloptions, ',') FROM pg_class WHERE oid = 'core.proposicao'::regclass")
                .query(String.class).list();
        assertThat(options).singleElement().asString()
                .contains("autovacuum_vacuum_scale_factor=0.02")
                .contains("autovacuum_analyze_scale_factor=0.01");
    }
}
