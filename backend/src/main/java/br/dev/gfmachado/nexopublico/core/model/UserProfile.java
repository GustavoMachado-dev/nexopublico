package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/** Account profile, already validated (ProfilePolicy). */
public record UserProfile(String name, LocalDate birth, String stateCode, UsageProfile profile) {}
