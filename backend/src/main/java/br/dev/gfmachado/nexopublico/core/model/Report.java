package br.dev.gfmachado.nexopublico.core.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Relatório com IA salvo na conta (conta.relatorio). O texto foi gerado no navegador da pessoa, com a chave dela.
 *
 * @param slices      Data enviados ao modelo: endereço na API e data da carga de cada um.
 * @param model        Modelo que respondeu.
 * @param systemVersion Versão do prompt de sistema usado.
 * @param usage           Tokens informados pelo provedor (entrada, saída, cache).
 */
public record Report(long id, String title, String input, List<DataSlice> slices, String model, String effort,
                        String systemVersion, String text, Map<String, Long> usage, OffsetDateTime createdOn) {

    /** @param source Endereço na API (ex.: "/api/deputados/220593"). @param load Data da carga dos dados. */
    public record DataSlice(@JsonProperty("fonte") String source, @JsonProperty("carga") String load) {}

    /** Sem o texto, para a lista. */
    public record Summary(long id, String title, String model, OffsetDateTime createdOn) {}
}
