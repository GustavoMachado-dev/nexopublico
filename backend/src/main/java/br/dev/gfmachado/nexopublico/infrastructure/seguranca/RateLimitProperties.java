package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Limite de requisições por IP na API pública (prefixo "nexopublico.limite").
 *
 * @param porMinuto   Ritmo sustentado permitido.
 * @param rajada      Requisições seguidas permitidas antes de o ritmo valer (capacidade do balde).
 * @param cabecalhoIp Cabeçalho em que o proxy reverso informa o IP do cliente (ex.: X-Real-IP). Vazio: vale o
 *                    IP da conexão. Só deve ser definido quando o backend é alcançável apenas por esse proxy e
 *                    o proxy sobrescreve o cabeçalho em toda requisição; caso contrário, o cliente escolhe o
 *                    próprio IP.
 * @param porMinutoChave Ritmo de quem envia uma chave de API pessoal (X-Nexo-Chave), num balde da chave.
 * @param rajadaChave    Capacidade do balde da chave.
 */
@ConfigurationProperties("nexopublico.limite")
public record RateLimitProperties(
        @DefaultValue("true") boolean habilitado,
        @DefaultValue("120") int porMinuto,
        @DefaultValue("40") int rajada,
        @DefaultValue("") String cabecalhoIp,
        @DefaultValue("600") int porMinutoChave,
        @DefaultValue("100") int rajadaChave
) {}
