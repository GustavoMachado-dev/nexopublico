package br.dev.gfmachado.nexopublico.application.usecases.cases.visitas;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDate;

/**
 * Identificador de navegador válido só dentro de um dia: SHA-256(sal + IP + User-Agent).
 *
 * O sal (32 bytes aleatórios) existe só na memória e é trocado quando o dia muda; o anterior é descartado. Sem
 * ele, nem o próprio sistema consegue ligar um hash a um IP ou a outro dia. Consequência conhecida: reiniciar o
 * backend troca o sal no meio do dia, e quem voltar depois disso conta outra visita naquele dia.
 */
@Component
class SalDiario {

    private final SecureRandom aleatorio = new SecureRandom();
    private LocalDate dia;
    private byte[] sal;

    /** @return o hash e se o sal acabou de ser trocado (dia novo). */
    synchronized Resultado identificar(LocalDate hoje, String ip, String userAgent) {
        boolean trocou = !hoje.equals(dia);
        if (trocou) {
            dia = hoje;
            sal = new byte[32];
            aleatorio.nextBytes(sal);
        }
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            sha.update(sal);
            sha.update((ip + "\n" + userAgent).getBytes(StandardCharsets.UTF_8));
            return new Resultado(sha.digest(), trocou);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    record Resultado(byte[] hash, boolean salNovo) {}
}
