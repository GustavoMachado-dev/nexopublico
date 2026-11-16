package br.dev.gfmachado.nexopublico.infrastructure.security;

import org.springframework.boot.context.properties.bind.Name;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Credential for the /interno endpoints, used only by the site's server (prefix "nexopublico.interno").
 *
 * @param password Without a password, no user is created and /interno stays inaccessible.
 */
@ConfigurationProperties("nexopublico.interno")
public record InternalProperties(@Name("usuario") @DefaultValue("frontend") String user, @Name("senha") String password) {}
