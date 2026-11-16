package br.dev.gfmachado.nexopublico.infrastructure.chamber.dto;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Types and contracts shared by all sections of the Chamber's Open Data API.
 */
public final class CamaraRaw {

    private CamaraRaw() {}

    public enum Ordem { ASC, DESC }

    /** Item of the "links" array present in every response (self, next, first, last...). */
    public record LinkRaw(
            String rel,
            String href,
            String type
    ) {}

    /** Item of "dados" for any /referencias/** endpoint (spec schema "Referencia"); cod/descricao may be empty. */
    public record ReferenciaRaw(
            String cod,
            String sigla,
            String nome,
            String descricao
    ) {}

    /**
     * Contract of every ClientRequestRaw.
     * The record component names must match the API parameters:
     * those that appear as {placeholder} in path() go into the path; the others, into the query string.
     */
    public interface RequestRaw {
        /** Endpoint template, e.g. "/deputados/{id}/despesas". */
        String path();
    }

    /** Contract of responses whose "dados" is a single object. */
    public interface ObjetoRaw<T> {
        T dados();
        List<LinkRaw> links();
    }

    /** Contract of responses whose "dados" is a pageable list. */
    public interface ListaRaw<T> {

        Pattern PAGINA = Pattern.compile("[?&]pagina=(\\d+)");

        List<T> dados();
        List<LinkRaw> links();

        default boolean temProximaPagina() {
            return link("next") != null;
        }

        /** Number of the last page, or null if the response is not paginated. */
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
