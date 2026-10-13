package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

public record Legislatura(int id, LocalDate dataInicio, LocalDate dataFim) {}
