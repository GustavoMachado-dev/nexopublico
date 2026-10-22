package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.core.exception.LimiteExcedidoException;
import br.dev.gfmachado.nexopublico.core.model.ParametrosConta;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Limites contra abuso dos envios de código (docs/spec-contas-ia-infra.md, 2.5), em memória como os demais
 * contadores por IP: por e-mail, 5 por hora com intervalo mínimo entre dois (60 s por padrão); por IP, 20 por hora; cadastros por
 * IP, 5 por dia. Impedem usar o site para encher a caixa de terceiros. As tentativas de senha ficam no banco
 * (TentativaSenhaPorta), porque precisam sobreviver a reinícios.
 */
@Component
public class LimitesConta {

    static final int CODIGOS_POR_EMAIL_HORA = 5;
    static final int CODIGOS_POR_IP_HORA = 20;
    static final int CADASTROS_POR_IP_DIA = 5;

    private final Duration intervalo;
    private final Cache<String, Deque<Instant>> porEmail = janela(Duration.ofHours(1));
    private final Cache<String, Deque<Instant>> porIp = janela(Duration.ofHours(1));
    private final Cache<String, Deque<Instant>> cadastrosPorIp = janela(Duration.ofDays(1));

    public LimitesConta(ParametrosConta parametros) {
        this.intervalo = parametros.intervaloCodigos();
    }

    private static Cache<String, Deque<Instant>> janela(Duration d) {
        return Caffeine.newBuilder().expireAfterAccess(d).maximumSize(100_000).build();
    }

    /** Confere e conta um envio de código para o e-mail (chave) a partir do IP (chave); 429 se passar do limite. */
    public void envioDeCodigo(String chaveEmail, String chaveIp) {
        Instant agora = Instant.now();
        Deque<Instant> doEmail = porEmail.get(chaveEmail, k -> new ArrayDeque<>());
        Deque<Instant> doIp = chaveIp == null ? null : porIp.get(chaveIp, k -> new ArrayDeque<>());
        synchronized (this) {
            podar(doEmail, agora.minus(Duration.ofHours(1)));
            if (doIp != null) podar(doIp, agora.minus(Duration.ofHours(1)));
            if (!doEmail.isEmpty() && doEmail.peekLast().isAfter(agora.minus(intervalo))) {
                throw new LimiteExcedidoException("Espere um minuto antes de pedir outro código.", 60);
            }
            if (doEmail.size() >= CODIGOS_POR_EMAIL_HORA || (doIp != null && doIp.size() >= CODIGOS_POR_IP_HORA)) {
                throw new LimiteExcedidoException("Muitos códigos pedidos na última hora. Tente de novo mais tarde.", 3600);
            }
            doEmail.addLast(agora);
            if (doIp != null) doIp.addLast(agora);
        }
    }

    /** Confere e conta um cadastro a partir do IP; 429 acima de {@value #CADASTROS_POR_IP_DIA} por dia. */
    public void cadastro(String chaveIp) {
        if (chaveIp == null) return;
        Instant agora = Instant.now();
        Deque<Instant> doIp = cadastrosPorIp.get(chaveIp, k -> new ArrayDeque<>());
        synchronized (this) {
            podar(doIp, agora.minus(Duration.ofDays(1)));
            if (doIp.size() >= CADASTROS_POR_IP_DIA) {
                throw new LimiteExcedidoException("Muitos cadastros a partir deste endereço IP hoje. Tente amanhã.", 86400);
            }
            doIp.addLast(agora);
        }
    }

    private static void podar(Deque<Instant> fila, Instant antesDe) {
        while (!fila.isEmpty() && fila.peekFirst().isBefore(antesDe)) fila.pollFirst();
    }
}
