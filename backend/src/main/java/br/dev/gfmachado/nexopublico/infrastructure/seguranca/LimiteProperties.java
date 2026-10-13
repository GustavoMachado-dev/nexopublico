package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Limite de requisições por IP na API pública (prefixo "nexopublico.limite").
 *
 * @param porMinuto             Ritmo sustentado permitido.
 * @param rajada                Requisições seguidas permitidas antes de o ritmo valer (capacidade do balde).
 * @param confiarXForwardedFor  Usar o IP de X-Forwarded-For (só atrás de um proxy confiável).
 */
@ConfigurationProperties("nexopublico.limite")
public record LimiteProperties(
        @DefaultValue("true") boolean habilitado,
        @DefaultValue("120") int porMinuto,
        @DefaultValue("40") int rajada,
        @DefaultValue("false") boolean confiarXForwardedFor
) {}
