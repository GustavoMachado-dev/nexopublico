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

/*
 * Checks a password against Pwned Passwords using a SHA-1 hash prefix.
 * Sends five hexadecimal characters and compares the remaining characters
 * locally. An unavailable check follows the existing fail-open policy.
 */
@Component
public class PwnedPasswordsClient implements LeakedPasswordPort {

    private static final Logger log = LoggerFactory.getLogger(PwnedPasswordsClient.class);
    private static final int MAX_TIME_S = 3;

    private final AccountsProperties props;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(MAX_TIME_S)).build();

    /* Uses the account settings to determine whether the leak check is enabled. */
    public PwnedPasswordsClient(AccountsProperties props) {
        this.props = props;
    }

    /*
     * Confirms exposure when a successful response contains the suffix with a
     * positive count. Bounds the wait for the complete response body.
     */
    @Override
    public boolean leaked(String password) {
        if (!props.checkLeakedPassword()) return false;
        String sha1 = sha1(password);
        String prefix = sha1.substring(0, 5);
        String suffix = sha1.substring(5);
        try {
            HttpRequest input = HttpRequest.newBuilder(URI.create("https://api.pwnedpasswords.com/range/" + prefix))
                    .timeout(Duration.ofSeconds(MAX_TIME_S))
                    .header("Add-Padding", "true")
                    .header("User-Agent", "NexoPublico")
                    .GET().build();
            HttpResponse<String> reply = http.send(input, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (reply.statusCode() != 200) {
                log.warn("Pwned Passwords responded {}; password accepted without verification", reply.statusCode());
                return false;
            }
            // Lines "SUFFIX:count"; the padding comes with count 0.
            return reply.body().lines().anyMatch(l -> {
                int two = l.indexOf(':');
                return two > 0 && l.substring(0, two).equalsIgnoreCase(suffix) && !l.substring(two + 1).strip().equals("0");
            });
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            log.warn("Pwned Passwords unavailable ({}); password accepted without verification", e.toString());
            return false;
        }
    }

    private static String sha1(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(text.getBytes(StandardCharsets.UTF_8)))
                    .toUpperCase(Locale.ROOT);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}