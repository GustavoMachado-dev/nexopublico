package br.dev.gfmachado.nexopublico.infrastructure.security;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Totals por hora do limite de requisições, para medir se ele recusa pessoas que dividem um IP (CGNAT de
 * operadoras, redes de universidades e empresas). O resumo só tem totais: as chaves de IP ficam em memória
 * até o fim da hora e não são escritas.
 *
 * O resumo de uma hora sai na primeira requisição da hora seguinte; uma hora sem requisições não gera
 * resumo. Acima de {@value #MAXIMO_CHAVES} endereços distintos numa hora, os seguintes não são contados
 * como endereços (as requisições continuam contadas), e o resumo informa o corte.
 */
final class HourlySummary {

    static final int MAX_KEYS = 100_000;
    private static final long HOUR_MILLIS = 3_600_000L;

    /**
     * @param start              Início da hora (UTC).
     * @param siteRequests     Requisições feitas pelo servidor do site em nome de um visitante.
     * @param directRequests  Requisições de clientes da API pública.
     * @param addresses           Chaves de IP distintas (IPv4, ou /64 no IPv6).
     * @param truncatedAddresses   Se {@code enderecos} parou em {@value #MAXIMO_CHAVES}.
     */
    record Summary(Instant start, long siteRequests, long directRequests, int addresses, boolean truncatedAddresses,
                  long rejectedSite, long rejectedDirect, int rejectedAddresses) {}

    private final Consumer<Summary> output;
    private long hour = -1;
    private long siteRequests;
    private long directRequests;
    private long rejectedSite;
    private long rejectedDirect;
    private final Set<String> addresses = new HashSet<>();
    private final Set<String> rejectedItems = new HashSet<>();
    private boolean truncated;

    HourlySummary(Consumer<Summary> output) {
        this.output = output;
    }

    synchronized void register(long nowMillis, String key, boolean site, boolean rejected) {
        long thisHour = nowMillis / HOUR_MILLIS;
        if (thisHour != hour) {
            if (hour >= 0) output.accept(summary());
            reset(thisHour);
        }
        if (site) siteRequests++; else directRequests++;
        if (addresses.size() < MAX_KEYS) addresses.add(key); else truncated |= !addresses.contains(key);
        if (rejected) {
            if (site) rejectedSite++; else rejectedDirect++;
            if (rejectedItems.size() < MAX_KEYS) rejectedItems.add(key);
        }
    }

    private Summary summary() {
        return new Summary(Instant.ofEpochMilli(hour * HOUR_MILLIS), siteRequests, directRequests, addresses.size(),
                truncated, rejectedSite, rejectedDirect, rejectedItems.size());
    }

    private void reset(long newHour) {
        hour = newHour;
        siteRequests = directRequests = rejectedSite = rejectedDirect = 0;
        addresses.clear();
        rejectedItems.clear();
        truncated = false;
    }
}
