package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Relatório com IA salvo na conta (conta.relatorio). O texto foi gerado no navegador da pessoa, com a chave dela.
 *
 * @param recortes      Dados enviados ao modelo: endereço na API e data da carga de cada um.
 * @param modelo        Modelo que respondeu.
 * @param versaoSistema Versão do prompt de sistema usado.
 * @param uso           Tokens informados pelo provedor (entrada, saída, cache).
 */
public record Relatorio(long id, String titulo, String pedido, List<Recorte> recortes, String modelo, String esforco,
                        String versaoSistema, String texto, Map<String, Long> uso, OffsetDateTime criadoEm) {

    /** @param fonte Endereço na API (ex.: "/api/deputados/220593"). @param carga Data da carga dos dados. */
    public record Recorte(String fonte, String carga) {}

    /** Sem o texto, para a lista. */
    public record Resumo(long id, String titulo, String modelo, OffsetDateTime criadoEm) {}
}
