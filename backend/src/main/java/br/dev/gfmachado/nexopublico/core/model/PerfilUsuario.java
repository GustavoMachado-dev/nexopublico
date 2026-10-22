package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/** Perfil da conta, já validado (PoliticaPerfil). */
public record PerfilUsuario(String nome, LocalDate nascimento, String uf, PerfilUso perfil) {}
