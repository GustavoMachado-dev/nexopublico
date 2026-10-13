package br.dev.gfmachado.nexopublico.core.model.consulta;

import java.time.LocalDate;

/** Referências curtas a outras entidades, usadas dentro dos modelos de consulta. Ids são os da Câmara. */
public final class Refs {

    private Refs() {}

    public record DeputadoRef(int id, String nome, String partido, String uf) {}

    public record OrgaoRef(int id, String sigla, String nome) {}

    /** @param titulo Ex.: "PL 1234/2024". */
    public record ProposicaoRef(int id, String titulo, String ementa) {}

    public record VotacaoRef(String id, LocalDate data, String orgao, String descricao, Boolean aprovada) {}

    public record FrenteRef(int id, String titulo) {}

    /** Item genérico de listas de referência e da busca global. */
    public record Item(String id, String sigla, String nome) {}
}
