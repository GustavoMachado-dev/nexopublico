package br.dev.gfmachado.nexopublico.infrastructure.security;

import org.springframework.boot.context.properties.bind.Name;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Limite de requisições por IP na API pública (prefixo "nexopublico.limite").
 *
 * @param perMinute   Ritmo sustentado permitido.
 * @param burst      Requisições seguidas permitidas antes de o ritmo valer (capacidade do balde).
 * @param ipHeader Cabeçalho em que o proxy reverso informa o IP do cliente (ex.: X-Real-IP). Vazio: vale o
 *                    IP da conexão. Só deve ser definido quando o backend é alcançável apenas por esse proxy e
 *                    o proxy sobrescreve o cabeçalho em toda requisição; caso contrário, o cliente escolhe o
 *                    próprio IP.
 * @param perMinuteKey Ritmo de quem envia uma chave de API pessoal (X-Nexo-Chave), num balde da chave.
 * @param keyBurst    Capacidade do balde da chave.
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
