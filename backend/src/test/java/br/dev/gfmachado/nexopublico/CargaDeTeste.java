package br.dev.gfmachado.nexopublico;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.application.service.SincronizacaoService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao.ArquivoCamara;
import br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao.CarregarArquivoUsecase;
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
 *   2. frentes e despesas: pelo caminho real de ingestão, baixando do {@link ServidorArquivosCamara};
 *   3. resumos de atividade: pelo recálculo real.
 */
@TestConfiguration(proxyBeanMethods = false)
class CargaDeTeste {

    @Bean
    ApplicationRunner carregarBaseDeTeste(DataSource dataSource, CarregarArquivoUsecase arquivos,
                                          SincronizacaoService sincronizacao) {
        return args -> {
            ResourceDatabasePopulator sql = new ResourceDatabasePopulator(new ClassPathResource("fixtures/base.sql"));
            sql.setSqlScriptEncoding("UTF-8");
            sql.execute(dataSource);

            concluida(arquivos.executar(new CarregarArquivoUsecase.Pedido(ArquivoCamara.FRENTES, null, false)));
            concluida(arquivos.executar(new CarregarArquivoUsecase.Pedido(ArquivoCamara.FRENTES_DEPUTADOS, null, false)));
            concluida(sincronizacao.carregarDespesas(IntegracaoTest.ANO));
            concluida(sincronizacao.recalcularResumos(IntegracaoTest.ANO));
        };
    }

    private static void concluida(ResultadoCargaDTO resultado) {
        if (resultado.situacao() != ResultadoCargaDTO.Situacao.CONCLUIDA) {
            throw new IllegalStateException("Carga da base de teste não concluiu: " + resultado);
        }
    }
}
