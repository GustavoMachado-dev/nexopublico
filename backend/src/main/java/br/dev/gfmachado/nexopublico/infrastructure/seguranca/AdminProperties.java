package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Credencial dos endpoints /admin (prefixo "nexopublico.admin").
 *
 * @param senha Sem senha, nenhum usuário é criado e /admin fica inacessível.
 */
@ConfigurationProperties("nexopublico.admin")
public record AdminProperties(@DefaultValue("admin") String usuario, String senha) {}
