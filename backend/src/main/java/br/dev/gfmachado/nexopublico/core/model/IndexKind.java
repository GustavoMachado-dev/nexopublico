package br.dev.gfmachado.nexopublico.core.model;

import java.util.Arrays;
import java.util.Optional;

/** Tipos de página de detalhe listados no índice do site (sitemap). O caminho é o da URL das páginas. */
public enum IndexKind {
    DEPUTADOS("deputados"),
    PROPOSICOES("proposicoes"),
    VOTACOES("votacoes"),
    PARTIDOS("partidos"),
    FRENTES("frentes"),
    ORGAOS("orgaos"),
    FORNECEDORES("fornecedores");

    private final String path;

    IndexKind(String path) {
        this.path = path;
    }

    public String path() {
        return path;
    }

    public static Optional<IndexKind> fromPath(String path) {
        return Arrays.stream(values()).filter(t -> t.path.equals(path)).findFirst();
    }
}
