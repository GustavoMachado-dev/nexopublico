package br.dev.gfmachado.nexopublico.infrastructure.security;

import org.springframework.boot.context.properties.bind.Name;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Credencial dos endpoints /interno, usados só pelo servidor do site (prefixo "nexopublico.interno").
 *
 * @param password Sem senha, nenhum usuário é criado e /interno fica inacessível.
 */
@ConfigurationProperties("nexopublico.interno")
public record InternalProperties(@Name("usuario") @DefaultValue("frontend") String user, @Name("senha") String password) {}
