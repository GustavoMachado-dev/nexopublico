package br.dev.gfmachado.nexopublico.core.model;

import java.util.Arrays;
import java.util.Optional;

/** Tipos de página de detalhe listados no índice do site (sitemap). O caminho é o da URL das páginas. */
public enum TipoIndice {
    DEPUTADOS("deputados"),
    PROPOSICOES("proposicoes"),
    VOTACOES("votacoes"),
    PARTIDOS("partidos"),
    FRENTES("frentes"),
    ORGAOS("orgaos"),
    FORNECEDORES("fornecedores");

    private final String caminho;

    TipoIndice(String caminho) {
        this.caminho = caminho;
    }

    public String caminho() {
        return caminho;
    }

    public static Optional<TipoIndice> doCaminho(String caminho) {
        return Arrays.stream(values()).filter(t -> t.caminho.equals(caminho)).findFirst();
    }
}
