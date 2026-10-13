package br.dev.gfmachado.nexopublico.core.model.consulta;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Modelos de consulta de proposições. */
public final class ProposicoesConsulta {

    private ProposicoesConsulta() {}

    public enum Ordem { RELEVANCIA, APRESENTACAO, ULTIMA_TRAMITACAO }

    /**
     * @param texto         Busca textual na ementa e nas palavras-chave (português, sem acento).
     * @param tipos         Siglas de tipo (PL, PEC...).
     * @param autor         Id do deputado autor.
     * @param partidoAutor  Sigla do partido de algum deputado autor na data da apresentação.
     * @param tema          Código do tema na Câmara.
     * @param situacao      Código da situação na Câmara.
     * @param orgao         Id do órgão onde está agora.
     * @param paradaHaDias  Sem tramitação há pelo menos N dias.
     */
    public record Filtro(String texto, List<String> tipos, Integer ano, Integer numero, Integer autor,
                         String partidoAutor, Integer tema, Integer situacao, Integer orgao, Integer paradaHaDias,
                         LocalDate apresentacaoInicio, LocalDate apresentacaoFim, Ordem ordem, int pagina,
                         int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    public record Listagem(int id, String titulo, String tipo, String ementa, LocalDateTime apresentacao,
                           String situacao, String orgaoAtual, LocalDateTime ultimaTramitacao, String primeiroAutor) {}

    /** @param deputadoId Null quando o autor não é deputado (órgão, Senado, Executivo...). */
    public record Autor(String nome, Integer deputadoId, String tipo, boolean proponente) {}

    public record Tramitacao(int sequencia, LocalDateTime dataHora, String orgao, String tipo, String situacao,
                             String despacho) {}

    public record Detalhe(int id, String titulo, String siglaTipo, String tipo, int numero, int ano, String ementa,
                          String keywords, LocalDateTime apresentacao, String situacao, Refs.OrgaoRef orgaoAtual,
                          Refs.DeputadoRef relator, String regime, String despacho, LocalDateTime ultimaTramitacao,
                          String urlInteiroTeor, Refs.ProposicaoRef principal, int apensadas, List<Autor> autores,
                          List<String> temas, List<Tramitacao> tramitacoes, List<Refs.VotacaoRef> votacoes) {}
}
