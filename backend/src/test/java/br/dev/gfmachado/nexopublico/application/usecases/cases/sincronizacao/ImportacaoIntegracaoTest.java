package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.IntegracaoTest;
import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO.Situacao;
import br.dev.gfmachado.nexopublico.application.service.SincronizacaoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ingestão de ponta a ponta: a base de teste carregou frentes e despesas baixando de ServidorArquivosCamara
 * (CargaDeTeste). Aqui se confere o que ficou gravado e o controle de cargas. Nenhum teste altera os dados.
 */
class ImportacaoIntegracaoTest extends IntegracaoTest {

    @Autowired SincronizacaoService sincronizacao;
    @Autowired CarregarArquivoUsecase arquivos;

    @Test
    void cargasRegistradasComHashEContagens() {
        List<Map<String, Object>> cargas = jdbc.sql("""
                        SELECT recurso, status, linhas_lidas, linhas_gravadas, hash_conteudo IS NOT NULL AS com_hash
                          FROM controle.carga WHERE fonte = 'ARQUIVO_ANUAL' AND recurso <> 'base_de_teste' ORDER BY id
                        """).query().listOfRows();

        assertThat(cargas).extracting(c -> c.get("recurso")).containsExactly("frentes", "frentes_deputados", "despesas");
        assertThat(cargas).allSatisfy(c -> {
            assertThat(c.get("status")).isEqualTo("CONCLUIDA");
            assertThat(c.get("com_hash")).isEqualTo(true);
        });
        // A linha da liderança partidária (sem deputado) é lida e ignorada.
        assertThat(cargas.get(2)).containsEntry("linhas_lidas", 16).containsEntry("linhas_gravadas", 15);
    }

    @Test
    void despesasGravadasEmCentavosComFornecedorNormalizado() {
        Map<String, Object> maior = jdbc.sql("""
                        SELECT d.valor_liquido, f.cnpj_cpf, p.sigla, d.uf
                          FROM core.despesa d
                          JOIN core.fornecedor f ON f.id = d.fornecedor_id
                          JOIN core.partido p    ON p.id = d.partido_id
                         WHERE d.ano = 2024 ORDER BY d.valor_liquido DESC LIMIT 1
                        """).query().singleRow();
        assertThat(maior).containsEntry("valor_liquido", 980_000)
                .containsEntry("cnpj_cpf", "11111111000111")
                .containsEntry("sigla", "PAB")
                .containsEntry("uf", "SP");

        int categorias = jdbc.sql("SELECT count(*) FROM leitura.estatistica_categoria WHERE ano = 2024")
                .query(Integer.class).single();
        assertThat(categorias).isEqualTo(2);
    }

    @Test
    void frentesComCoordenadorEMembros() {
        List<Map<String, Object>> frentes = jdbc.sql("""
                        SELECT f.id_camara, f.legislatura_id, d.id_camara AS coordenador,
                               (SELECT count(*) FROM core.membro_frente m WHERE m.frente_id = f.id) AS membros
                          FROM core.frente f LEFT JOIN core.deputado d ON d.id = f.coordenador_id
                         ORDER BY f.id_camara
                        """).query().listOfRows();

        assertThat(frentes).extracting(f -> f.get("coordenador")).containsExactly(10001, 10003, null);
        assertThat(frentes).extracting(f -> ((Number) f.get("membros")).intValue()).containsExactly(3, 3, 0);
    }

    @Test
    void arquivoIgualNaoEhRecarregado() {
        int antes = totalDeCargas();

        assertThat(sincronizacao.carregarDespesas(ANO).situacao()).isEqualTo(Situacao.SEM_MUDANCAS);
        assertThat(arquivos.executar(new CarregarArquivoUsecase.Pedido(ArquivoCamara.FRENTES, null, false)).situacao())
                .isEqualTo(Situacao.SEM_MUDANCAS);

        assertThat(totalDeCargas()).isEqualTo(antes);
    }

    @Test
    void anoSemArquivoFicaIndisponivel() {
        int antes = totalDeCargas();

        assertThat(sincronizacao.carregarDespesas(2023).situacao()).isEqualTo(Situacao.INDISPONIVEL);

        assertThat(totalDeCargas()).isEqualTo(antes);
    }

    private int totalDeCargas() {
        return jdbc.sql("SELECT count(*) FROM controle.carga").query(Integer.class).single();
    }
}
