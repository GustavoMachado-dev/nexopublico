package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Credencial dos endpoints /interno, usados só pelo servidor do site (prefixo "nexopublico.interno").
 *
 * @param senha Sem senha, nenhum usuário é criado e /interno fica inacessível.
 */
@ConfigurationProperties("nexopublico.interno")
public record InternalProperties(@DefaultValue("frontend") String usuario, String senha) {}
