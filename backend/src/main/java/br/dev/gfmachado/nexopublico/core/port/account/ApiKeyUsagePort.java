package br.dev.gfmachado.nexopublico.core.port.account;

import java.time.LocalDate;
import java.util.List;

/** Daily usage of API keys ({@code conta.uso_chave_api}): how many requests each key made on each day. */
public interface ApiKeyUsagePort {

    /** Adds, in batch, the increments accumulated in memory to the total of each (key, day). */
    void accumulate(List<Increment> increments);

    /** Usage per key and day for an account's keys, from {@code since} (inclusive) onwards. */
    List<KeyDay> usage(long userId, LocalDate since);

    record Increment(long keyId, LocalDate day, long requestCount) {}

    record KeyDay(long keyId, LocalDate day, long requestCount) {}
}
