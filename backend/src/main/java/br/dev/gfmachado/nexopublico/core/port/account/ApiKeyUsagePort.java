package br.dev.gfmachado.nexopublico.core.port.account;

import java.time.LocalDate;
import java.util.List;

/** Usage diário das chaves de API (conta.uso_chave_api): quantas requisições cada chave fez em cada dia. */
public interface ApiKeyUsagePort {

    /** Soma, em lote, os incrementos acumulados em memória ao total de cada (chave, dia). */
    void accumulate(List<Increment> increments);

    /** Usage por chave e dia das chaves de uma conta, de {@code desde} (inclusive) em diante. */
    List<KeyDay> usage(long userId, LocalDate since);

    record Increment(long keyId, LocalDate day, long requestCount) {}

    record KeyDay(long keyId, LocalDate day, long requestCount) {}
}
