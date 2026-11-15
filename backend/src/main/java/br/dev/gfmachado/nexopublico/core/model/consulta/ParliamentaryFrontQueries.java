package br.dev.gfmachado.nexopublico.core.model.consulta;

import java.time.LocalDate;
import java.util.List;

/** Modelos de consulta de frentes parlamentares. */
public final class ParliamentaryFrontQueries {

    private ParliamentaryFrontQueries() {}

    public record Filter(int legislatura, String busca, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    public record Listing(int id, String titulo, int legislatura, String coordenador, int membros) {}

    public record Member(int deputadoId, String nome, String partido, String uf, String titulo) {}

    public record PartyCount(String sigla, int membros) {}

    public record Detail(int id, String titulo, int legislatura, LocalDate criacao, String telefone, String situacao,
                          String urlDocumento, Refs.DeputyRef coordenador, List<Member> membros,
                          List<PartyCount> porPartido) {}
}
