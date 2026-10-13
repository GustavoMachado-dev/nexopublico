package br.dev.gfmachado.nexopublico.application.mapping;

import br.dev.gfmachado.nexopublico.core.model.ProposicaoCompleta;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.ProposicoesRaw.Autores.ServerResponseRaw.AutorRaw;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.ProposicoesRaw.BuscarPorId.ServerResponseRaw.ProposicaoDetalheRaw;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.ProposicoesRaw.BuscarPorId.ServerResponseRaw.StatusProposicaoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.ProposicoesRaw.Temas.ServerResponseRaw.TemaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.ProposicoesRaw.Tramitacoes.ServerResponseRaw.TramitacaoRaw;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProposicaoApiMapperTest {

    private static final String API = "https://dadosabertos.camara.leg.br/api/v2";
    private static final LocalDateTime DATA = LocalDateTime.of(2019, 3, 12, 15, 30);

    @Test
    void idDaUri() {
        assertThat(ProposicaoApiMapper.idDaUri(API + "/orgaos/180")).isEqualTo(180);
        assertThat(ProposicaoApiMapper.idDaUri(API + "/deputados/204554/")).isEqualTo(204554);
        assertThat(ProposicaoApiMapper.idDaUri(API + "/orgaos/abc")).isNull();
        assertThat(ProposicaoApiMapper.idDaUri("")).isNull();
        assertThat(ProposicaoApiMapper.idDaUri(null)).isNull();
    }

    @Test
    void converteDetalheAutoresTemasETramitacoes() {
        var status = new StatusProposicaoRaw(DATA, 7, "PLEN", API + "/orgaos/180", API + "/deputados/204554",
                "Ordinário", "Despacho", "100", "Aguardando Parecer", 1140, "Às comissões", null, null, null);
        var detalhe = new ProposicaoDetalheRaw(2_190_000L, null, "PL", 139, 1234, 2019, "Ementa", DATA, null, status,
                null, "Projeto de Lei", null, "  ", API + "/proposicoes/2100000", null, null, "", null, null, null);
        var autores = List.of(
                new AutorRaw(API + "/deputados/204554", "Fulano", 10000L, "Deputado(a)", 1, 1),
                new AutorRaw(API + "/orgaos/4", "Mesa Diretora", 40000L, "Órgão do Poder Legislativo", null, 0));
        var temas = List.of(new TemaRaw(40, "Educação", 1), new TemaRaw(null, "sem código", null));
        var tramitacoes = List.of(
                new TramitacaoRaw(DATA, 1, "PLEN", API + "/orgaos/180", null, "Ordinário", "Apresentação", "100",
                        null, null, "", null, null, null),
                new TramitacaoRaw(null, 2, "PLEN", null, null, null, null, null, null, null, null, null, null, null));

        ProposicaoCompleta p = ProposicaoApiMapper.toModelo(detalhe, autores, temas, tramitacoes);

        assertThat(p.idCamara()).isEqualTo(2_190_000);
        assertThat(p.keywords()).isNull();
        assertThat(p.urlInteiroTeor()).isNull();
        assertThat(p.idPrincipalCamara()).isEqualTo(2_100_000);
        assertThat(p.status()).isEqualTo(new ProposicaoCompleta.Status(DATA, 180, 204554, 1140, "Aguardando Parecer",
                "Ordinário", "Às comissões"));

        assertThat(p.autores()).containsExactly(
                new ProposicaoCompleta.Autor("Fulano", 204554, null, 10000, "Deputado(a)", 1, true),
                new ProposicaoCompleta.Autor("Mesa Diretora", null, 4, 40000, "Órgão do Poder Legislativo", 0, false));
        assertThat(p.temas()).containsExactly(new ProposicaoCompleta.Tema(40, "Educação", 1));
        // Tramitação sem data é descartada (não há como ordená-la no histórico)
        assertThat(p.tramitacoes()).containsExactly(new ProposicaoCompleta.Tramitacao(1, DATA, 180, "Apresentação",
                "100", null, null, "Ordinário", ""));
    }
}
