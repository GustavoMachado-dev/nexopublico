package br.dev.gfmachado.nexopublico.core.model.consulta;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Modelos de consulta de órgãos (comissões etc.) e da agenda de eventos. */
public final class OrgaosConsulta {

    private OrgaosConsulta() {}

    /** @param tipo Código do tipo de órgão na Câmara. */
    public record Filtro(String busca, Integer tipo, boolean soAtivos, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    public record Listagem(int id, String sigla, String nome, String tipo, String situacao, int membrosAtuais) {}

    public record Membro(int deputadoId, String nome, String partido, String uf, String cargo, LocalDate inicio) {}

    public record ProposicaoParada(int id, String titulo, String ementa, LocalDateTime desde, long dias) {}

    /**
     * @param presencaMedia Presenças registradas ÷ presenças esperadas (membros na data) nas reuniões
     *                      realizadas do ano; null sem reuniões.
     */
    public record Detalhe(int id, String sigla, String nome, String apelido, String tipo, String situacao,
                          String casa, String sala, int ano, List<Membro> membros, int reunioesRealizadas,
                          int reunioesCanceladas, Double presencaMedia, int proposicoesAguardando,
                          List<ProposicaoParada> maisParadas) {}

    /** @param orgao Sigla do órgão. */
    public record FiltroEventos(LocalDate inicio, LocalDate fim, String orgao, String tipo, String situacao,
                                int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    public record Evento(int id, LocalDateTime inicio, LocalDateTime fim, String tipo, String situacao,
                         String descricao, String local, List<String> orgaos, String urlPauta) {}
}
