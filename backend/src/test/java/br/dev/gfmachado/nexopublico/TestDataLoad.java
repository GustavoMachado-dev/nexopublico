package br.dev.gfmachado.nexopublico;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.ChamberFile;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.LoadFileUsecase;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

/**
 * Base de teste, carregada uma vez por contexto do Spring (cada contexto tem um banco próprio). Os dados são
 * fictícios (src/test/resources/fixtures/base.sql e arquivos-camara/):
 *   1. cadastros, proposições, eventos e votações: SQL direto;
 *   2. frentes e despesas: pelo caminho real de ingestão, baixando do {@link ChamberFileServer};
 *   3. resumos de atividade: pelo recálculo real.
 */
@TestConfiguration(proxyBeanMethods = false)
class TestDataLoad {

    @Bean
    ApplicationRunner carregarBaseDeTeste(DataSource dataSource, LoadFileUsecase arquivos,
                                          SynchronizationService sincronizacao) {
        return args -> {
            ResourceDatabasePopulator sql = new ResourceDatabasePopulator(new ClassPathResource("fixtures/base.sql"));
            sql.setSqlScriptEncoding("UTF-8");
            sql.execute(dataSource);

            concluida(arquivos.executar(new LoadFileUsecase.Input(ChamberFile.FRENTES, null, false)));
            concluida(arquivos.executar(new LoadFileUsecase.Input(ChamberFile.FRENTES_DEPUTADOS, null, false)));
            concluida(sincronizacao.carregarDespesas(IntegrationTest.ANO));
            concluida(sincronizacao.recalcularResumos(IntegrationTest.ANO));
        };
    }

    private static void concluida(DataLoadResultDTO resultado) {
        if (resultado.situacao() != DataLoadResultDTO.Situation.CONCLUIDA) {
            throw new IllegalStateException("Carga da base de teste não concluiu: " + resultado);
        }
    }
}
