package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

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

    static final int MAXIMO_CHAVES = 100_000;
    private static final long HORA_MILLIS = 3_600_000L;

    /**
     * @param inicio              Início da hora (UTC).
     * @param requisicoesSite     Requisições feitas pelo servidor do site em nome de um visitante.
     * @param requisicoesDiretas  Requisições de clientes da API pública.
     * @param enderecos           Chaves de IP distintas (IPv4, ou /64 no IPv6).
     * @param enderecosCortados   Se {@code enderecos} parou em {@value #MAXIMO_CHAVES}.
     */
    record Summary(Instant inicio, long requisicoesSite, long requisicoesDiretas, int enderecos, boolean enderecosCortados,
                  long recusadasSite, long recusadasDiretas, int enderecosRecusados) {}

    private final Consumer<Summary> saida;
    private long hora = -1;
    private long requisicoesSite;
    private long requisicoesDiretas;
    private long recusadasSite;
    private long recusadasDiretas;
    private final Set<String> enderecos = new HashSet<>();
    private final Set<String> recusados = new HashSet<>();
    private boolean cortado;

    HourlySummary(Consumer<Summary> saida) {
        this.saida = saida;
    }

    synchronized void registrar(long agoraMillis, String chave, boolean site, boolean recusada) {
        long estaHora = agoraMillis / HORA_MILLIS;
        if (estaHora != hora) {
            if (hora >= 0) saida.accept(resumo());
            zerar(estaHora);
        }
        if (site) requisicoesSite++; else requisicoesDiretas++;
        if (enderecos.size() < MAXIMO_CHAVES) enderecos.add(chave); else cortado |= !enderecos.contains(chave);
        if (recusada) {
            if (site) recusadasSite++; else recusadasDiretas++;
            if (recusados.size() < MAXIMO_CHAVES) recusados.add(chave);
        }
    }

    private Summary resumo() {
        return new Summary(Instant.ofEpochMilli(hora * HORA_MILLIS), requisicoesSite, requisicoesDiretas, enderecos.size(),
                cortado, recusadasSite, recusadasDiretas, recusados.size());
    }

    private void zerar(long novaHora) {
        hora = novaHora;
        requisicoesSite = requisicoesDiretas = recusadasSite = recusadasDiretas = 0;
        enderecos.clear();
        recusados.clear();
        cortado = false;
    }
}
