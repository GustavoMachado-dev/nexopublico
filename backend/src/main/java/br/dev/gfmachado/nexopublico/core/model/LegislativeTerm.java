package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

public record LegislativeTerm(int id, LocalDate startDate, LocalDate endDate) {}
