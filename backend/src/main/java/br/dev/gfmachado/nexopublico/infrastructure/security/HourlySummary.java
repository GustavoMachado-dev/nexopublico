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
     * @param inicio              Início da hora (UTC).
     * @param requisicoesSite     Requisições feitas pelo servidor do site em nome de um visitante.
     * @param requisicoesDiretas  Requisições de clientes da API pública.
     * @param enderecos           Chaves de IP distintas (IPv4, ou /64 no IPv6).
     * @param enderecosCortados   Se {@code enderecos} parou em {@value #MAXIMO_CHAVES}.
     */
    record Summary(Instant inicio, long requisicoesSite, long requisicoesDiretas, int enderecos, boolean enderecosCortados,
                  long recusadasSite, long recusadasDiretas, int enderecosRecusados) {}

    private final Consumer<Summary> output;
    private long hour = -1;
    private long requisicoesSite;
    private long requisicoesDiretas;
    private long recusadasSite;
    private long recusadasDiretas;
    private final Set<String> enderecos = new HashSet<>();
    private final Set<String> rejectedItems = new HashSet<>();
    private boolean truncated;

    HourlySummary(Consumer<Summary> output) {
        this.output = output;
    }

    synchronized void register(long nowMillis, String chave, boolean site, boolean rejected) {
        long thisHour = nowMillis / HOUR_MILLIS;
        if (thisHour != hour) {
            if (hour >= 0) output.accept(resumo());
            reset(thisHour);
        }
        if (site) requisicoesSite++; else requisicoesDiretas++;
        if (enderecos.size() < MAX_KEYS) enderecos.add(chave); else truncated |= !enderecos.contains(chave);
        if (rejected) {
            if (site) recusadasSite++; else recusadasDiretas++;
            if (rejectedItems.size() < MAX_KEYS) rejectedItems.add(chave);
        }
    }

    private Summary resumo() {
        return new Summary(Instant.ofEpochMilli(hour * HOUR_MILLIS), requisicoesSite, requisicoesDiretas, enderecos.size(),
                truncated, recusadasSite, recusadasDiretas, rejectedItems.size());
    }

    private void reset(long newHour) {
        hour = newHour;
        requisicoesSite = requisicoesDiretas = recusadasSite = recusadasDiretas = 0;
        enderecos.clear();
        rejectedItems.clear();
        truncated = false;
    }
}
