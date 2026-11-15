package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/** Profile da conta, já validado (ProfilePolicy). */
public record UserProfile(String nome, LocalDate nascimento, String uf, UsageProfile perfil) {}
