package br.dev.gfmachado.nexopublico.infrastructure.security;

import org.springframework.boot.context.properties.bind.Name;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Credencial dos endpoints /admin (prefixo "nexopublico.admin").
 *
 * @param password Sem senha, nenhum usuário é criado e /admin fica inacessível.
 */
@ConfigurationProperties("nexopublico.admin")
public record AdminProperties(@Name("usuario") @DefaultValue("admin") String user, @Name("senha") String password) {}
