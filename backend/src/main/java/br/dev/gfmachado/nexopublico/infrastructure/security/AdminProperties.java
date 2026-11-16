package br.dev.gfmachado.nexopublico.infrastructure.security;

import org.springframework.boot.context.properties.bind.Name;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Credential for the /admin endpoints (prefix "nexopublico.admin").
 *
 * @param password Without a password, no user is created and /admin stays inaccessible.
 */
@ConfigurationProperties("nexopublico.admin")
public record AdminProperties(@Name("usuario") @DefaultValue("admin") String user, @Name("senha") String password) {}
