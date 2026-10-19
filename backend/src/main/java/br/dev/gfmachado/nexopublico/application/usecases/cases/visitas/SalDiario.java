package br.dev.gfmachado.nexopublico.application.usecases.cases.visitas;

import br.dev.gfmachado.nexopublico.core.rule.EnderecoIp;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Identificador de navegador válido só dentro de um dia: SHA-256(sal + IP + User-Agent).
 *
 * O sal (32 bytes aleatórios) existe só na memória e é trocado quando o dia muda; o anterior é descartado. Sem
 * ele, nem o próprio sistema consegue ligar um hash a um IP ou a outro dia. Consequência conhecida: reiniciar o
 * backend troca o sal no meio do dia, e quem voltar depois disso conta outra visita naquele dia.
 *
 * Também conta, no dia, quantos navegadores distintos já contaram visita a partir de cada IP (IPv6 por /64),
 * para o teto de {@link #MAXIMO_NAVEGADORES_POR_IP}. A chave dessa contagem é SHA-256(sal + IP), só em memória
 * e descartada na troca do sal, como o próprio sal. Ver RegistrarVisitaUsecase.
 */
@Component
class SalDiario {

    /** Navegadores distintos (User-Agents) que contam visita, por IP, por dia. */
    static final int MAXIMO_NAVEGADORES_POR_IP = 30;
    /** IPs acompanhados por dia; acima disso, os menos recentes saem e recomeçam do zero. */
    static final int MAXIMO_IPS_ACOMPANHADOS = 200_000;

    private final SecureRandom aleatorio = new SecureRandom();
    private final Cache<String, AtomicInteger> navegadoresPorIp = Caffeine.newBuilder()
            .maximumSize(MAXIMO_IPS_ACOMPANHADOS)
            .build();
    private LocalDate dia;
    private byte[] sal;

    /** @return o hash do navegador, o do IP e se o sal acabou de ser trocado (dia novo). */
    synchronized Resultado identificar(LocalDate hoje, String ip, String userAgent) {
        boolean trocou = !hoje.equals(dia);
        if (trocou) {
            dia = hoje;
            sal = new byte[32];
            aleatorio.nextBytes(sal);
            navegadoresPorIp.invalidateAll();
        }
        byte[] navegador = sha256(ip + "\n" + userAgent);
        String chaveIp = HexFormat.of().formatHex(sha256(String.valueOf(EnderecoIp.chave(ip))));
        return new Resultado(navegador, chaveIp, trocou);
    }

    /** Se o IP ainda pode somar uma visita nova hoje. */
    boolean abaixoDoTeto(String chaveIp) {
        AtomicInteger n = navegadoresPorIp.getIfPresent(chaveIp);
        return n == null || n.get() < MAXIMO_NAVEGADORES_POR_IP;
    }

    void contarNavegador(String chaveIp) {
        navegadoresPorIp.get(chaveIp, k -> new AtomicInteger()).incrementAndGet();
    }

    private byte[] sha256(String texto) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            sha.update(sal);
            sha.update(texto.getBytes(StandardCharsets.UTF_8));
            return sha.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    /**
     * @param hash    SHA-256(sal + IP + User-Agent): o navegador no dia.
     * @param chaveIp SHA-256(sal + IP), em hexadecimal: o IP no dia, para o teto de navegadores.
     */
    record Resultado(byte[] hash, String chaveIp, boolean salNovo) {}
}
