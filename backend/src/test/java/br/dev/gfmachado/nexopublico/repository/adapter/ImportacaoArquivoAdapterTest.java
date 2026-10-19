package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao.ArquivoCamara;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ImportacaoArquivoAdapterTest {

    @Test
    void colunasExigidasSaemDoScript() {
        assertThat(ImportacaoArquivoAdapter.colunasExigidas("votacoes_votos")).containsExactly(
                "dataHoraVoto", "deputado_id", "deputado_siglaPartido", "deputado_uriPartido", "idVotacao", "voto");
        // Sem aspas, o Postgres lê o nome em minúsculas: s.titulo exige "titulo".
        assertThat(ImportacaoArquivoAdapter.colunasExigidas("frentes")).contains("titulo", "dataCriacao", "idLegislatura");
    }

    @Test
    void todoArquivoTemScriptComColunasExigidas() {
        for (ArquivoCamara a : ArquivoCamara.values()) {
            assertThat(ImportacaoArquivoAdapter.colunasExigidas(a.recurso())).as(a.recurso()).isNotEmpty();
        }
    }
}
