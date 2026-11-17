package br.dev.gfmachado.nexopublico.core.model;

import java.util.Arrays;
import java.util.Optional;

/** Kinds of detail page listed in the site index (sitemap). The path is the one in the pages' URL. */
public enum IndexKind {
    DEPUTIES("deputados"),
    PROPOSALS("proposicoes"),
    VOTING_EVENTS("votacoes"),
    PARTIES("partidos"),
    FRONTS("frentes"),
    BODIES("orgaos"),
    SUPPLIERS("fornecedores");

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
