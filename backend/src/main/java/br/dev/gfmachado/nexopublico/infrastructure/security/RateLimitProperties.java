package br.dev.gfmachado.nexopublico.infrastructure.security;

import org.springframework.boot.context.properties.bind.Name;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Per-IP rate limit on the public API (prefix "nexopublico.limite").
 *
 * @param perMinute    Sustained rate allowed.
 * @param burst        Consecutive requests allowed before the rate applies (bucket capacity).
 * @param ipHeader     Header in which the reverse proxy reports the client IP (e.g. X-Real-IP). Empty: the
 *                     connection IP applies. Set it only when the backend is reachable solely through that proxy
 *                     and the proxy overwrites the header on every request; otherwise, the client picks its own
 *                     IP.
 * @param perMinuteKey Rate for callers that send a personal API key (X-Nexo-Chave), in a per-key bucket.
 * @param keyBurst     Capacity of the key's bucket.
 */
@ConfigurationProperties("nexopublico.limite")
public record RateLimitProperties(
        @Name("habilitado") @DefaultValue("true") boolean enabled,
        @Name("porMinuto") @DefaultValue("120") int perMinute,
        @Name("rajada") @DefaultValue("40") int burst,
        @Name("cabecalhoIp") @DefaultValue("") String ipHeader,
        @Name("porMinutoChave") @DefaultValue("600") int perMinuteKey,
        @Name("rajadaChave") @DefaultValue("100") int keyBurst
) {}
