package br.dev.gfmachado.nexopublico.infrastructure.chamber;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Configuration of the Chamber's Open Data API (prefix "camara.api").
 *
 * @param baseUrl        Base URL of the v2 API, without a trailing slash.
 * @param connectTimeout Maximum time to open the connection.
 * @param readTimeout    Maximum time to receive the response; the API tends to be slow on large lists.
 */
@ConfigurationProperties("camara.api")
public record ChamberProperties(
        @DefaultValue("https://dadosabertos.camara.leg.br/api/v2") String   baseUrl,
        @DefaultValue("5s")                                        Duration connectTimeout,
        @DefaultValue("30s")                                       Duration readTimeout
) {}
