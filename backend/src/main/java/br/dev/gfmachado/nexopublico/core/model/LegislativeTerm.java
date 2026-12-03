package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * A legislative term of the Chamber and its dates.
 *
 * @param id        Term number (57 for 2023–2027).
 * @param startDate First day of the term.
 * @param endDate   Last day, fixed in advance (the Chamber publishes it also for the term in progress).
 */
public record LegislativeTerm(int id, LocalDate startDate, LocalDate endDate) {}
