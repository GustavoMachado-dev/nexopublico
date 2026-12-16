package br.dev.gfmachado.nexopublico.infrastructure.account;

import br.dev.gfmachado.nexopublico.core.port.account.LeakedPasswordPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Checks a password against Pwned Passwords using a SHA-1 hash prefix.
 * Sends five hexadecimal characters and compares the remaining characters
 * locally. An unavailable check follows the existing fail-open policy.
 */
@Component
public class PwnedPasswordsClient implements LeakedPasswordPort {

    private static final Logger log = LoggerFactory.getLogger(PwnedPasswordsClient.class);
    private static final int MAX_TIME_S = 3;
    private static final Duration TIMEOUT = Duration.ofSeconds(MAX_TIME_S);
    private static final int PREFIX_LENGTH = 5;
    private static final String RANGE_ENDPOINT = "https://api.pwnedpasswords.com/range/";

    private final AccountsProperties props;
    private final HttpClient http = (HttpClient.newBuilder()
        .connectTimeout(TIMEOUT)
        .build()
    );

    /** Uses the account settings to determine whether the leak check is enabled. */
    public PwnedPasswordsClient(AccountsProperties props) {
        this.props = props;
    }

    /**
     * Confirms exposure when a successful response contains the suffix with a
     * positive count. Bounds the wait for the complete response body.
     */
    @Override
    public boolean leaked(String password) {
        if (!props.checkLeakedPassword()) {
            return false;
        }

        String sha1 = sha1(password);
        String prefix = sha1.substring(0, PREFIX_LENGTH);
        String suffix = sha1.substring(PREFIX_LENGTH);
        HttpRequest input = rangeRequest(prefix);

        var exchange = http.sendAsync(
            input,
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
        );

        try {
            HttpResponse<String> reply = exchange.get(MAX_TIME_S, TimeUnit.SECONDS);
            int status = reply.statusCode();
            if (status != 200) {
                log.warn("Pwned Passwords returned HTTP {}. Leak check unavailable.", status);
                return false;
            }

            return (reply.body()
                .lines()
                .anyMatch(line -> matchesLeakedSuffix(line, suffix))
            );
        } catch (TimeoutException e) {
            exchange.cancel(true);
            log.warn("Pwned Passwords response exceeded {} seconds. Leak check unavailable.", MAX_TIME_S);
            return false;
        } catch (InterruptedException e) {
            exchange.cancel(true);
            Thread.currentThread().interrupt();
            log.warn("Pwned Passwords check interrupted. Leak check unavailable.");
            return false;
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof IOException io) {
                log.warn(
                    "Pwned Passwords request failed ({}). Leak check unavailable.",
                    io.getClass().getSimpleName()
                );
                return false;
            }
            if (cause instanceof RuntimeException failure) {
                throw failure;
            }
            if (cause instanceof Error failure) {
                throw failure;
            }
            throw new IllegalStateException("Unexpected Pwned Passwords request failure", cause);
        }
    }

    /** Requests a padded range for the hash prefix. */
    private static HttpRequest rangeRequest(String prefix) {
        return HttpRequest.newBuilder(
            URI.create(RANGE_ENDPOINT + prefix)
        ).timeout(TIMEOUT)
        .header("Add-Padding", "true")
        .header("User-Agent", "NexoPublico")
        .GET()
        .build();
    }

    /**
     * Confirms a matching suffix only for a positive ASCII decimal count.
     * Padding, empty counts and malformed counts are ignored.
     */
    private static boolean matchesLeakedSuffix(String line, String suffix) {
        int separator = line.indexOf(':');
        if (separator != suffix.length()
            || !line.regionMatches(true, 0, suffix, 0, separator)) {
            return false;
        }

        String count = line.substring(separator + 1).strip();
        boolean positive = false;
        for (int i = 0; i < count.length(); i++) {
            char digit = count.charAt(i);
            if (digit < '0' || digit > '9') {
                return false;
            }
            positive |= digit != '0';
        }
        return positive;
    }

    /** Encodes the SHA-1 lookup digest as uppercase hexadecimal. */
    private static String sha1(String text) {
        try {
            byte[] digest = (MessageDigest.getInstance("SHA-1")
                .digest(text.getBytes(StandardCharsets.UTF_8))
            );

            return (HexFormat.of()
                .withUpperCase()
                .formatHex(digest)
            );
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
