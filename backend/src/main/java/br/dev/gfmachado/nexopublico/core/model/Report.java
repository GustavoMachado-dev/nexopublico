package br.dev.gfmachado.nexopublico.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * AI report saved in the account ({@code conta.relatorio}). The text was generated in the person's browser, with
 * their own key.
 *
 * @param slices      Data sent to the model: API address and data load date of each slice.
 * @param model        Model that answered.
 * @param systemVersion Version of the system prompt used.
 * @param usage           Tokens reported by the provider (input, output, cache).
 */
public record Report(long id, String title, String input, List<DataSlice> slices, String model, String effort,
                        String systemVersion, String text, Map<String, Long> usage, OffsetDateTime createdOn) {

    /** @param source API address (e.g. "/api/deputados/220593"). @param load Date of the data load. */
    public record DataSlice(@JsonProperty("fonte") String source, @JsonProperty("carga") String load) {}

    /** Without the text, for the list. */
    public record Summary(long id, String title, String model, OffsetDateTime createdOn) {}
}
