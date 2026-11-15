package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tipos e contratos comuns a todas as frentes da API de Dados Abertos da Câmara.
 */
public final class CamaraRaw {

    private CamaraRaw() {}

    public enum Ordem { ASC, DESC }

    /** Item do array "links" presente em todas as respostas (self, next, first, last...). */
    public record LinkRaw(
            String rel,
            String href,
            String type
    ) {}

    /** Item do "dados" de qualquer endpoint /referencias/** (schema "Referencia" na spec). cod e descricao podem vir vazios. */
    public record ReferenciaRaw(
            String cod,
            String sigla,
            String nome,
            String descricao
    ) {}

    /**
     * Contrato de todo ClientRequestRaw.
     * Os nomes dos componentes do record devem ser iguais aos parâmetros da API:
     * os que aparecem como {placeholder} em path() vão para o path; os demais, para a query string.
     */
    public interface RequestRaw {
        /** Template do endpoint, ex.: "/deputados/{id}/despesas". */
        String path();
    }

    /** Contrato de respostas cujo "dados" é um único objeto. */
    public interface ObjetoRaw<T> {
        T dados();
        List<LinkRaw> links();
    }

    /** Contrato de respostas cujo "dados" é uma lista paginável. */
    public interface ListaRaw<T> {

        Pattern PAGINA = Pattern.compile("[?&]pagina=(\\d+)");

        List<T> dados();
        List<LinkRaw> links();

        default boolean temProximaPagina() {
            return link("next") != null;
        }

        /** Número da última página, ou null se a resposta não for paginada. */
        default Integer ultimaPagina() {
            LinkRaw last = link("last");
            if (last == null || last.href() == null) return null;
            Matcher m = PAGINA.matcher(last.href());
            return m.find() ? Integer.valueOf(m.group(1)) : null;
        }

        private LinkRaw link(String rel) {
            if (links() == null) return null;
            return links().stream().filter(l -> rel.equals(l.rel())).findFirst().orElse(null);
        }
    }
}
