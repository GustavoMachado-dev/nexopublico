package br.dev.gfmachado.nexopublico.infrastructure.account;

import br.dev.gfmachado.nexopublico.core.port.account.LeakedPasswordPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Pwned Passwords por k-anonimato: só os 5 primeiros caracteres do SHA-1 da senha saem do servidor, e a resposta
 * traz todos os sufixos com esse início (com preenchimento, para o tamanho da resposta não indicar nada). Se o
 * serviço não responder em {@value #TEMPO_MAXIMO_S} s, a senha é aceita e a falha fica no log.
 */
@Component
public class PwnedPasswordsClient implements LeakedPasswordPort {

    private static final Logger log = LoggerFactory.getLogger(PwnedPasswordsClient.class);
    private static final int TEMPO_MAXIMO_S = 3;

    private final AccountsProperties propriedades;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(TEMPO_MAXIMO_S)).build();

    public PwnedPasswordsClient(AccountsProperties propriedades) {
        this.propriedades = propriedades;
    }

    @Override
    public boolean vazada(String senha) {
        if (!propriedades.verificarSenhaVazada()) return false;
        String sha1 = sha1(senha);
        String prefixo = sha1.substring(0, 5);
        String sufixo = sha1.substring(5);
        try {
            HttpRequest pedido = HttpRequest.newBuilder(URI.create("https://api.pwnedpasswords.com/range/" + prefixo))
                    .timeout(Duration.ofSeconds(TEMPO_MAXIMO_S))
                    .header("Add-Padding", "true")
                    .header("User-Agent", "NexoPublico")
                    .GET().build();
            HttpResponse<String> resposta = http.send(pedido, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resposta.statusCode() != 200) {
                log.warn("Pwned Passwords respondeu {}; senha aceita sem verificação", resposta.statusCode());
                return false;
            }
            // Linhas "SUFIXO:contagem"; o preenchimento vem com contagem 0.
            return resposta.body().lines().anyMatch(l -> {
                int dois = l.indexOf(':');
                return dois > 0 && l.substring(0, dois).equalsIgnoreCase(sufixo) && !l.substring(dois + 1).strip().equals("0");
            });
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            log.warn("Pwned Passwords indisponível ({}); senha aceita sem verificação", e.toString());
            return false;
        }
    }

    private static String sha1(String texto) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(texto.getBytes(StandardCharsets.UTF_8)))
                    .toUpperCase(Locale.ROOT);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
