package br.dev.gfmachado.nexopublico.infrastructure.chamber;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Configuração da API de Data Abertos da Câmara (prefixo "camara.api").
 *
 * @param baseUrl        URL base da API v2, sem barra no final.
 * @param connectTimeout Tempo máximo para abrir a conexão.
 * @param readTimeout    Tempo máximo para receber a resposta; a API costuma ser lenta em listas grandes.
 */
@ConfigurationProperties("camara.api")
public record ChamberProperties(
        @DefaultValue("https://dadosabertos.camara.leg.br/api/v2") String   baseUrl,
        @DefaultValue("5s")                                        Duration connectTimeout,
        @DefaultValue("30s")                                       Duration readTimeout
) {}
