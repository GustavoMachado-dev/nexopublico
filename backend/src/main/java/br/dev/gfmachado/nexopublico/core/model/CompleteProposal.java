package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Uma proposição com autores, temas e tramitações, como chega pela API (busca sob demanda).
 * Referências a outras entidades por id da Câmara; a gravação as resolve para ids internos.
 */
public record CompleteProposal(
        int idCamara, int codTipo, String siglaTipo, String descricaoTipo, int numero, int ano, String ementa,
        String keywords, LocalDateTime dataApresentacao, String urlInteiroTeor, Integer idPrincipalCamara,
        Status status, List<Author> autores, List<Topic> temas, List<ProcessingStep> tramitacoes) {

    public record Status(LocalDateTime dataHora, Integer idOrgaoCamara, Integer idRelatorCamara, Integer codSituacao,
                         String descricaoSituacao, String regime, String despacho) {}

    public record Author(String nome, Integer idDeputadoCamara, Integer idOrgaoCamara, Integer codTipo, String tipo,
                        int ordem, boolean proponente) {}

    public record Topic(int cod, String nome, Integer relevancia) {}

    public record ProcessingStep(int sequencia, LocalDateTime dataHora, Integer idOrgaoCamara, String descricaoTramitacao,
                             String codTipoTramitacao, Integer codSituacao, String descricaoSituacao, String regime,
                             String despacho) {}
}
