package br.dev.gfmachado.nexopublico.core.model.consulta;

import java.time.LocalDate;
import java.util.List;

/** Modelos de consulta de frentes parlamentares. */
public final class FrentesConsulta {

    private FrentesConsulta() {}

    public record Filtro(int legislatura, String busca, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    public record Listagem(int id, String titulo, int legislatura, String coordenador, int membros) {}

    public record Membro(int deputadoId, String nome, String partido, String uf, String titulo) {}

    public record ContagemPartido(String sigla, int membros) {}

    public record Detalhe(int id, String titulo, int legislatura, LocalDate criacao, String telefone, String situacao,
                          String urlDocumento, Refs.DeputadoRef coordenador, List<Membro> membros,
                          List<ContagemPartido> porPartido) {}
}
