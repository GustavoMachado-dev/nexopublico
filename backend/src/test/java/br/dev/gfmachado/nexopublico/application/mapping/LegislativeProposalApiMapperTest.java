package br.dev.gfmachado.nexopublico.application.mapping;

import br.dev.gfmachado.nexopublico.core.model.CompleteProposal;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.ProposicoesRaw.Autores.ServerResponseRaw.AutorRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.ProposicoesRaw.BuscarPorId.ServerResponseRaw.ProposicaoDetalheRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.ProposicoesRaw.BuscarPorId.ServerResponseRaw.StatusProposicaoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.ProposicoesRaw.Temas.ServerResponseRaw.TemaRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.ProposicoesRaw.Tramitacoes.ServerResponseRaw.TramitacaoRaw;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LegislativeProposalApiMapperTest {

    private static final String API = "https://dadosabertos.camara.leg.br/api/v2";
    private static final LocalDateTime DATE = LocalDateTime.of(2019, 3, 12, 15, 30);

    @Test
    void idFromUri() {
        assertThat(LegislativeProposalApiMapper.idFromUri(API + "/orgaos/180")).isEqualTo(180);
        assertThat(LegislativeProposalApiMapper.idFromUri(API + "/deputados/204554/")).isEqualTo(204554);
        assertThat(LegislativeProposalApiMapper.idFromUri(API + "/orgaos/abc")).isNull();
        assertThat(LegislativeProposalApiMapper.idFromUri("")).isNull();
        assertThat(LegislativeProposalApiMapper.idFromUri(null)).isNull();
    }

    @Test
    void convertsDetailAuthorsThemesAndProceedings() {
        var status = new StatusProposicaoRaw(DATE, 7, "PLEN", API + "/orgaos/180", API + "/deputados/204554",
                "Ordinário", "Despacho", "100", "Aguardando Parecer", 1140, "Às comissões", null, null, null);
        var detail = new ProposicaoDetalheRaw(2_190_000L, null, "PL", 139, 1234, 2019, "Ementa", DATE, null, status,
                null, "Projeto de Lei", null, "  ", API + "/proposicoes/2100000", null, null, "", null, null, null);
        var authors = List.of(
                new AutorRaw(API + "/deputados/204554", "Fulano", 10000L, "Deputado(a)", 1, 1),
                new AutorRaw(API + "/orgaos/4", "Mesa Diretora", 40000L, "Órgão do Poder Legislativo", null, 0));
        var themes = List.of(new TemaRaw(40, "Educação", 1), new TemaRaw(null, "sem código", null));
        var proceedings = List.of(
                new TramitacaoRaw(DATE, 1, "PLEN", API + "/orgaos/180", null, "Ordinário", "Apresentação", "100",
                        null, null, "", null, null, null),
                new TramitacaoRaw(null, 2, "PLEN", null, null, null, null, null, null, null, null, null, null, null));

        CompleteProposal p = LegislativeProposalApiMapper.toModel(detail, authors, themes, proceedings);

        assertThat(p.chamberId()).isEqualTo(2_190_000);
        assertThat(p.keywords()).isNull();
        assertThat(p.fullTextUrl()).isNull();
        assertThat(p.chamberMainId()).isEqualTo(2_100_000);
        assertThat(p.status()).isEqualTo(new CompleteProposal.Status(DATE, 180, 204554, 1140, "Aguardando Parecer",
                "Ordinário", "Às comissões"));

        assertThat(p.authors()).containsExactly(
                new CompleteProposal.Author("Fulano", 204554, null, 10000, "Deputado(a)", 1, true),
                new CompleteProposal.Author("Mesa Diretora", null, 4, 40000, "Órgão do Poder Legislativo", 0, false));
        assertThat(p.themes()).containsExactly(new CompleteProposal.Topic(40, "Educação", 1));
        // A processing step without a date is discarded (there is no way to order it in the history)
        assertThat(p.proceedings()).containsExactly(new CompleteProposal.ProcessingStep(1, DATE, 180, "Apresentação",
                "100", null, null, "Ordinário", ""));
    }
}
